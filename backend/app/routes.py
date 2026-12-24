from uuid import UUID
from hashlib import sha256
from datetime import datetime, timezone
from fastapi import APIRouter, Depends, Header, HTTPException, Request
from sqlalchemy import func
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session
import stripe
from .auth import current_user
from .config import settings
from .database import get_db
from .models import Product, SellerAccount, Order, OrderItem, LedgerEntry, OutboxEvent, ProviderEvent, Payout
from .provider import provider_or_503
from .money import calculate_commission
from .schemas import CheckoutRequest, CheckoutResponse, OrderStatusResponse, CompleteOrderResponse, EarningsResponse, PayoutResponse

router = APIRouter(prefix="/v1")


def _enqueue_order_status_sync(db: Session, order_id: UUID) -> None:
    db.add(OutboxEvent(
        aggregate_id=str(order_id), event_type="ORDER_STATUS_SYNC",
        payload={"order_id": str(order_id)},
    ))


def _require_provider() -> None:
    if not settings.stripe_ready:
        raise HTTPException(status_code=503, detail="Payments are not enabled. Complete provider onboarding and configure test credentials first.")


@router.post("/checkout-sessions", response_model=CheckoutResponse)
def create_checkout_session(
    payload: CheckoutRequest,
    idempotency_key: str = Header(..., alias="Idempotency-Key", min_length=16, max_length=128),
    uid: str = Depends(current_user),
    db: Session = Depends(get_db),
):
    _require_provider()
    request_fingerprint = sha256(
        "|".join(sorted(f"{item.product_id}:{item.quantity}" for item in payload.items)).encode("utf-8")
    ).hexdigest()
    existing = db.query(Order).filter_by(customer_uid=uid, idempotency_key=idempotency_key).one_or_none()
    if existing:
        if existing.request_fingerprint != request_fingerprint:
            raise HTTPException(status_code=409, detail="Idempotency key was already used for a different cart")
        order = existing
    else:
        product_ids = list({item.product_id for item in payload.items})
        products = db.query(Product).filter(Product.id.in_(product_ids), Product.active.is_(True)).all()
        by_id = {product.id: product for product in products}
        if len(by_id) != len(product_ids):
            raise HTTPException(status_code=422, detail="One or more products are unavailable")
        sellers = {by_id[item.product_id].seller_uid for item in payload.items}
        currencies = {by_id[item.product_id].currency.lower() for item in payload.items}
        if len(sellers) != 1:
            raise HTTPException(status_code=422, detail="Checkout currently supports one seller per order")
        if len(currencies) != 1:
            raise HTTPException(status_code=422, detail="All items in an order must use the same currency")
        seller_uid = next(iter(sellers))
        currency = next(iter(currencies))
        if currency != settings.default_currency.lower():
            raise HTTPException(status_code=422, detail="This checkout environment only supports its configured default currency")
        seller_account = db.query(SellerAccount).filter_by(seller_uid=seller_uid, provider="stripe").one_or_none()
        if seller_account is None or not seller_account.payouts_enabled:
            raise HTTPException(status_code=409, detail="This seller is not yet enabled to receive payouts")
        if seller_account.payout_schedule != "daily":
            raise HTTPException(status_code=409, detail="This seller's payout schedule is not configured for daily settlement")
        if seller_account.currency.lower() != currency:
            raise HTTPException(status_code=422, detail="Product currency does not match the seller settlement currency")
        amount_minor = sum(by_id[item.product_id].unit_amount_minor * item.quantity for item in payload.items)
        if amount_minor <= 0:
            raise HTTPException(status_code=422, detail="Order amount must be positive")
        order = Order(
            customer_uid=uid, seller_uid=seller_uid, idempotency_key=idempotency_key,
            request_fingerprint=request_fingerprint, amount_minor=amount_minor, currency=currency, order_status="PENDING_PAYMENT",
            payment_status="CREATED", provider="stripe",
        )
        db.add(order)
        try:
            db.flush()
            for item in payload.items:
                product = by_id[item.product_id]
                db.add(OrderItem(
                    order_id=order.id, product_id=product.id, product_name=product.name,
                    quantity=item.quantity, unit_amount_minor=product.unit_amount_minor,
                    line_amount_minor=product.unit_amount_minor * item.quantity,
                ))
            db.commit()
        except IntegrityError:
            db.rollback()
            order = db.query(Order).filter_by(customer_uid=uid, idempotency_key=idempotency_key).one_or_none()
            if order is None:
                raise HTTPException(status_code=409, detail="Could not safely create checkout") from None
            if order.request_fingerprint != request_fingerprint:
                raise HTTPException(status_code=409, detail="Idempotency key was already used for a different cart")

    provider = provider_or_503()
    try:
        if order.provider_payment_id:
            intent = provider.retrieve_payment_intent(order.provider_payment_id)
        else:
            intent = provider.create_payment_intent(
                amount=order.amount_minor, currency=order.currency,
                order_id=str(order.id), seller_uid=order.seller_uid,
            )
            # Re-lock after the remote call: a very fast webhook may already have
            # marked the order paid. Never overwrite a webhook-confirmed success.
            persisted_order = db.query(Order).filter(Order.id == order.id).with_for_update().one()
            persisted_order.provider_payment_id = intent.id
            if persisted_order.payment_status != "SUCCEEDED":
                persisted_order.payment_status = str(intent.status).upper()
            if intent.status == "succeeded":
                persisted_order.payment_status = "SUCCEEDED"
                if persisted_order.order_status == "PENDING_PAYMENT":
                    persisted_order.order_status = "PAID"
                _enqueue_order_status_sync(db, persisted_order.id)
            db.commit()
            order = persisted_order
        if not intent.client_secret:
            raise RuntimeError("Provider did not return a client secret")
        return CheckoutResponse(
            order_id=str(order.id), provider="stripe", amount_minor=order.amount_minor,
            currency=order.currency, payment_intent_client_secret=intent.client_secret,
            payment_status=str(intent.status).upper(),
        )
    except HTTPException:
        raise
    except Exception:
        db.rollback()
        # Do not create a fresh order/key after a provider timeout. The same
        # checkout request must be retried with this exact Idempotency-Key.
        raise HTTPException(status_code=502, detail="Payment session could not be confirmed. Retry the same checkout request.") from None


@router.get("/orders/{order_id}", response_model=OrderStatusResponse)
def get_order(order_id: UUID, uid: str = Depends(current_user), db: Session = Depends(get_db)):
    order = db.query(Order).filter(Order.id == order_id).one_or_none()
    if order is None or uid not in (order.customer_uid, order.seller_uid):
        raise HTTPException(status_code=404, detail="Order not found")
    # A provider retrieve closes the gap where PaymentSheet completed but the
    # webhook is delayed. It never trusts the Android callback as proof.
    if order.provider == "stripe" and order.payment_status != "SUCCEEDED" and order.provider_payment_id and settings.stripe_ready:
        try:
            intent = provider_or_503().retrieve_payment_intent(order.provider_payment_id)
            current_order = db.query(Order).filter(Order.id == order.id).with_for_update().one()
            if current_order.payment_status != "SUCCEEDED":
                if intent.status == "succeeded":
                    current_order.payment_status = "SUCCEEDED"
                    if current_order.order_status == "PENDING_PAYMENT":
                        current_order.order_status = "PAID"
                    _enqueue_order_status_sync(db, current_order.id)
                elif intent.status == "processing":
                    current_order.payment_status = "PROCESSING"
                elif intent.status == "requires_payment_method":
                    current_order.payment_status = "REQUIRES_PAYMENT_METHOD"
                elif intent.status == "canceled":
                    current_order.payment_status = "CANCELED"
                db.commit()
            order = current_order
        except Exception:
            db.rollback()
    return OrderStatusResponse(
        order_id=str(order.id), order_status=order.order_status,
        payment_status=order.payment_status, amount_minor=order.amount_minor, currency=order.currency,
    )


@router.get("/orders/{order_id}/checkout-session", response_model=CheckoutResponse)
def recover_checkout_session(order_id: UUID, uid: str = Depends(current_user), db: Session = Depends(get_db)):
    order = db.query(Order).filter(Order.id == order_id).one_or_none()
    if order is None or order.customer_uid != uid:
        raise HTTPException(status_code=404, detail="Checkout session not found")
    if order.provider != "stripe" or not order.provider_payment_id:
        raise HTTPException(status_code=409, detail="No recoverable payment session exists")
    provider = provider_or_503()
    try:
        intent = provider.retrieve_payment_intent(order.provider_payment_id)
    except Exception:
        raise HTTPException(status_code=502, detail="Could not recover payment session") from None
    return CheckoutResponse(
        order_id=str(order.id), provider="stripe", amount_minor=order.amount_minor,
        currency=order.currency, payment_intent_client_secret=intent.client_secret,
        payment_status=str(intent.status).upper(),
    )


@router.post("/orders/{order_id}/complete", response_model=CompleteOrderResponse)
def complete_order(order_id: UUID, uid: str = Depends(current_user), db: Session = Depends(get_db)):
    order = db.query(Order).filter(Order.id == order_id).with_for_update().one_or_none()
    if order is None or order.seller_uid != uid:
        raise HTTPException(status_code=404, detail="Order not found")
    if order.payment_status != "SUCCEEDED" or order.order_status not in {"PAID", "COMPLETED"}:
        raise HTTPException(status_code=409, detail="Only a paid order can be completed")
    existing = db.query(LedgerEntry).filter_by(order_id=order.id, entry_type="ORDER_EARNING").one_or_none()
    if existing:
        return CompleteOrderResponse(order_id=str(order.id), order_status=order.order_status, earning_status=existing.transfer_status)
    if settings.platform_commission_bps is None:
        raise HTTPException(status_code=503, detail="Platform commission policy has not been configured")
    try:
        commission = calculate_commission(order.amount_minor, settings.platform_commission_bps)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from None
    net_amount = order.amount_minor - commission
    if net_amount <= 0:
        raise HTTPException(status_code=422, detail="Seller net amount must be positive")
    order.order_status = "COMPLETED"
    order.completed_at = datetime.now(timezone.utc)
    earning = LedgerEntry(
        order_id=order.id, seller_uid=order.seller_uid, entry_type="ORDER_EARNING",
        gross_amount_minor=order.amount_minor, commission_amount_minor=commission,
        net_amount_minor=net_amount, currency=order.currency, transfer_status="TRANSFER_PENDING",
    )
    db.add(earning)
    db.add(OutboxEvent(
        aggregate_id=str(order.id), event_type="SELLER_TRANSFER_REQUESTED",
        payload={"order_id": str(order.id), "seller_uid": order.seller_uid,
                 "amount_minor": net_amount, "currency": order.currency,
                 "payment_intent_id": order.provider_payment_id},
    ))
    db.add(OutboxEvent(
        aggregate_id=str(order.id), event_type="ORDER_STATUS_SYNC",
        payload={"order_id": str(order.id)},
    ))
    db.commit()
    return CompleteOrderResponse(order_id=str(order.id), order_status=order.order_status, earning_status="TRANSFER_PENDING")


@router.get("/me/earnings", response_model=EarningsResponse)
def get_earnings(uid: str = Depends(current_user), db: Session = Depends(get_db)):
    rows = db.query(LedgerEntry.currency, LedgerEntry.transfer_status, func.sum(LedgerEntry.net_amount_minor)).filter_by(seller_uid=uid).group_by(LedgerEntry.currency, LedgerEntry.transfer_status).all()
    currency = settings.default_currency.lower()
    eligible = transferred = 0
    for row_currency, status, amount in rows:
        currency = row_currency
        if status in {"ELIGIBLE", "TRANSFER_PENDING"}:
            eligible += int(amount or 0)
        elif status == "TRANSFERRED":
            transferred += int(amount or 0)
    return EarningsResponse(currency=currency, eligible_minor=eligible, transferred_minor=transferred)


@router.get("/me/payouts", response_model=list[PayoutResponse])
def get_payouts(uid: str = Depends(current_user), db: Session = Depends(get_db)):
    rows = db.query(Payout).filter_by(seller_uid=uid).order_by(Payout.created_at.desc()).limit(100).all()
    return [PayoutResponse(provider_payout_id=row.provider_payout_id, amount_minor=row.amount_minor, currency=row.currency, status=row.status) for row in rows]


@router.post("/webhooks/provider")
async def provider_webhook(request: Request, stripe_signature: str | None = Header(default=None, alias="Stripe-Signature"), db: Session = Depends(get_db)):
    if not settings.stripe_ready:
        raise HTTPException(status_code=503, detail="Provider webhook is not configured")
    raw_body = await request.body()
    try:
        event = stripe.Webhook.construct_event(raw_body, stripe_signature, settings.stripe_webhook_secret)
    except Exception:
        raise HTTPException(status_code=400, detail="Invalid webhook signature") from None
    event_id = event["id"]
    if db.query(ProviderEvent).filter_by(id=event_id).one_or_none():
        return {"received": True, "duplicate": True}
    try:
        db.add(ProviderEvent(id=event_id, event_type=event["type"]))
        event_type = event["type"]
        obj = event["data"]["object"]
        if event_type in {"payment_intent.succeeded", "payment_intent.payment_failed", "payment_intent.canceled", "payment_intent.processing"}:
            order_id = (obj.get("metadata") or {}).get("order_id")
            try:
                order_uuid = UUID(str(order_id)) if order_id else None
            except ValueError:
                order_uuid = None
            order = db.query(Order).filter_by(id=order_uuid).with_for_update().one_or_none() if order_uuid else None
            if order:
                if order.provider_payment_id and order.provider_payment_id != obj.get("id"):
                    raise RuntimeError("Webhook payment intent does not match the stored order")
                if not order.provider_payment_id:
                    order.provider_payment_id = obj.get("id")
                if event_type == "payment_intent.succeeded":
                    if int(obj.get("amount", -1)) != order.amount_minor or str(obj.get("currency", "")).lower() != order.currency.lower():
                        raise RuntimeError("Webhook amount or currency does not match the stored order")
                    order.payment_status = "SUCCEEDED"
                    if order.order_status == "PENDING_PAYMENT":
                        order.order_status = "PAID"
                    _enqueue_order_status_sync(db, order.id)
                elif event_type == "payment_intent.processing" and order.payment_status != "SUCCEEDED":
                    order.payment_status = "PROCESSING"
                elif order.payment_status != "SUCCEEDED":
                    order.payment_status = "FAILED" if event_type.endswith("failed") else "CANCELED"
        elif event_type == "account.updated":
            connected_account = obj.get("id")
            seller = db.query(SellerAccount).filter_by(provider_account_id=connected_account).one_or_none() if connected_account else None
            if seller:
                seller.payouts_enabled = bool(obj.get("payouts_enabled", False))
        elif event_type in {"payout.created", "payout.updated", "payout.paid", "payout.failed", "payout.canceled"}:
            connected_account = event.get("account")
            seller = db.query(SellerAccount).filter_by(provider_account_id=connected_account).one_or_none() if connected_account else None
            if seller:
                status = "PAID" if event_type.endswith("paid") else ("FAILED" if event_type.endswith("failed") else ("CANCELED" if event_type.endswith("canceled") else str(obj.get("status", "PENDING")).upper()))
                payout_obj = db.query(Payout).filter_by(provider_payout_id=obj["id"]).one_or_none()
                if payout_obj is None:
                    db.add(Payout(seller_uid=seller.seller_uid, provider_payout_id=obj["id"], amount_minor=obj["amount"], currency=obj["currency"], status=status))
                elif payout_obj.status != "PAID":
                    payout_obj.status = status
        db.commit()
    except IntegrityError:
        db.rollback()
        return {"received": True, "duplicate": True}
    except Exception:
        db.rollback()
        raise HTTPException(status_code=500, detail="Webhook processing failed; provider should retry") from None
    return {"received": True}
