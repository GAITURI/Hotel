from uuid import UUID
from hashlib import sha256
from datetime import datetime, timezone
import json
import importlib
from fastapi import APIRouter, Depends, Header, HTTPException, Request
from sqlalchemy import func
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session
from .auth import current_user
from .config import settings
from .database import get_db
from .models import Product, SellerAccount, Order, OrderItem, LedgerEntry, OutboxEvent, ProviderEvent, Payout
from .provider import get_provider, provider_enabled, PaystackProvider
from .money import calculate_commission
from .schemas import (CheckoutRequest, CheckoutResponse, OrderStatusResponse, CompleteOrderResponse,
                      EarningsResponse, PayoutResponse, SellerPayoutRecipientRequest, SellerPayoutRecipientResponse)

router = APIRouter(prefix="/v1")


def _enqueue_order_status_sync(db: Session, order_id: UUID) -> None:
    db.add(OutboxEvent(aggregate_id=str(order_id), event_type="ORDER_STATUS_SYNC", payload={"order_id": str(order_id)}))


def _mark_paid(db: Session, order: Order) -> None:
    order.payment_status = "SUCCEEDED"
    if order.order_status == "PENDING_PAYMENT":
        order.order_status = "PAID"
    _enqueue_order_status_sync(db, order.id)


def _verify_paystack_payment(db: Session, reference: str, event_data: dict | None = None) -> None:
    order = db.query(Order).filter_by(provider="paystack", provider_payment_id=reference).with_for_update().one_or_none()
    if order is None:
        return
    data = event_data
    if data is None:
        data = get_provider("paystack").verify_transaction(reference)
    if int(data.get("amount", -1)) != order.amount_minor or str(data.get("currency", "")).lower() != order.currency.lower():
        raise RuntimeError("Paystack payment amount or currency does not match the order")
    status = str(data.get("status", "")).lower()
    if status == "success":
        _mark_paid(db, order)
    elif order.payment_status != "SUCCEEDED":
        order.payment_status = "FAILED" if status in {"failed", "abandoned"} else "PROCESSING"


def _process_stripe_event(db: Session, event: dict) -> None:
    event_type = event["type"]
    obj = event["data"]["object"]
    if event_type in {"payment_intent.succeeded", "payment_intent.payment_failed", "payment_intent.canceled", "payment_intent.processing"}:
        order_id = (obj.get("metadata") or {}).get("order_id")
        try:
            order_uuid = UUID(str(order_id)) if order_id else None
        except ValueError:
            order_uuid = None
        order = db.query(Order).filter_by(id=order_uuid, provider="stripe").with_for_update().one_or_none() if order_uuid else None
        if order:
            if order.provider_payment_id and order.provider_payment_id != obj.get("id"):
                raise RuntimeError("Stripe payment does not match stored order")
            order.provider_payment_id = obj.get("id")
            if event_type == "payment_intent.succeeded":
                if int(obj.get("amount", -1)) != order.amount_minor or str(obj.get("currency", "")).lower() != order.currency.lower():
                    raise RuntimeError("Stripe amount or currency does not match order")
                _mark_paid(db, order)
            elif order.payment_status != "SUCCEEDED":
                order.payment_status = "PROCESSING" if event_type.endswith("processing") else ("FAILED" if event_type.endswith("failed") else "CANCELED")
    elif event_type in {"account.updated", "payout.created", "payout.updated", "payout.paid", "payout.failed", "payout.canceled"}:
        connected_account = obj.get("id") if event_type == "account.updated" else event.get("account")
        seller = db.query(SellerAccount).filter_by(provider="stripe", provider_account_id=connected_account).one_or_none() if connected_account else None
        if seller and event_type == "account.updated":
            seller.payouts_enabled = bool(obj.get("payouts_enabled", False))
        elif seller and event_type.startswith("payout."):
            status = "PAID" if event_type.endswith("paid") else ("FAILED" if event_type.endswith("failed") else ("CANCELED" if event_type.endswith("canceled") else str(obj.get("status", "PENDING")).upper()))
            row = db.query(Payout).filter_by(provider_payout_id=obj["id"]).one_or_none()
            if row is None:
                db.add(Payout(seller_uid=seller.seller_uid, provider_payout_id=obj["id"], amount_minor=obj["amount"], currency=obj["currency"], status=status))
            else:
                row.status = status


@router.post("/sellers/me/payout-recipient", response_model=SellerPayoutRecipientResponse)
def create_paystack_seller_recipient(payload: SellerPayoutRecipientRequest, uid: str = Depends(current_user), db: Session = Depends(get_db)):
    """Seller registers their Paystack payout destination. Store only Paystack's recipient code."""
    if not settings.paystack_ready:
        raise HTTPException(status_code=503, detail="Paystack transfers are not enabled")
    if payload.currency.upper() != "KES":
        raise HTTPException(status_code=422, detail="Paystack Kenya seller settlements currently require KES")
    existing = db.query(SellerAccount).filter_by(seller_uid=uid, provider="paystack").one_or_none()
    if existing and existing.provider_account_id and existing.payouts_enabled:
        return SellerPayoutRecipientResponse(provider="paystack", recipient_code=existing.provider_account_id, payouts_enabled=True)
    try:
        recipient = get_provider("paystack").create_transfer_recipient(
            name=payload.name, account_number=payload.account_number,
            bank_code=payload.bank_code, recipient_type=payload.recipient_type,
            currency=payload.currency,
        )
        recipient_code = recipient.get("recipient_code")
        if not recipient_code or not recipient.get("active", True):
            raise RuntimeError("Paystack did not activate the seller recipient")
        if existing is None:
            existing = SellerAccount(seller_uid=uid, provider="paystack", provider_account_id=recipient_code,
                                     country="KE", currency="KES", payouts_enabled=True, payout_schedule="manual")
            db.add(existing)
        else:
            existing.provider_account_id = recipient_code
            existing.currency = "KES"
            existing.country = "KE"
            existing.payouts_enabled = True
            existing.payout_schedule = "manual"
        db.commit()
        return SellerPayoutRecipientResponse(provider="paystack", recipient_code=recipient_code, payouts_enabled=True)
    except HTTPException:
        raise
    except Exception as exc:
        db.rollback()
        raise HTTPException(status_code=502, detail=f"Could not register seller payout destination: {str(exc)[:180]}") from None


@router.post("/checkout-sessions", response_model=CheckoutResponse)
def create_checkout_session(
        payload: CheckoutRequest,
        idempotency_key: str = Header(..., alias="Idempotency-Key", min_length=16, max_length=128),
        uid: str = Depends(current_user), db: Session = Depends(get_db),
):
    selected_provider = (payload.provider or ("paystack" if payload.payment_method == "mpesa" else settings.payment_provider)).lower()
    if payload.payment_method == "mpesa":
        selected_provider = "paystack"
    if not provider_enabled(selected_provider):
        raise HTTPException(status_code=503, detail=f"{selected_provider.title()} is not enabled for this environment")
    if selected_provider == "stripe" and payload.payment_method != "card":
        raise HTTPException(status_code=422, detail="Stripe currently supports card checkout only in this integration")
    if selected_provider == "paystack" and payload.payment_method == "mpesa" and not payload.phone_number:
        raise HTTPException(status_code=422, detail="A Kenyan M-Pesa phone number is required")

    fingerprint_payload = "|".join(sorted(f"{item.product_id}:{item.quantity}" for item in payload.items))
    request_fingerprint = sha256(f"{fingerprint_payload}|{selected_provider}|{payload.payment_method}".encode()).hexdigest()
    existing = db.query(Order).filter_by(customer_uid=uid, idempotency_key=idempotency_key).one_or_none()
    if existing:
        if existing.request_fingerprint != request_fingerprint:
            raise HTTPException(status_code=409, detail="Idempotency key was already used for a different cart")
        if existing.provider != selected_provider:
            raise HTTPException(status_code=409, detail="Retry this order with its original payment provider")
        order = existing
    else:
        product_ids = list({item.product_id for item in payload.items})
        products = db.query(Product).filter(Product.id.in_(product_ids), Product.active.is_(True)).all()
        by_id = {product.id: product for product in products}
        if len(by_id) != len(product_ids):
            raise HTTPException(status_code=422, detail="One or more products are unavailable")
        sellers = {by_id[item.product_id].seller_uid for item in payload.items}
        currencies = {by_id[item.product_id].currency.lower() for item in payload.items}
        if len(sellers) != 1 or len(currencies) != 1:
            raise HTTPException(status_code=422, detail="Checkout requires one seller and one currency")
        seller_uid, currency = next(iter(sellers)), next(iter(currencies))
        if currency != settings.default_currency.lower():
            raise HTTPException(status_code=422, detail="Unsupported checkout currency")
        seller = db.query(SellerAccount).filter_by(seller_uid=seller_uid, provider=selected_provider).one_or_none()
        if seller is None or not seller.payouts_enabled or not seller.provider_account_id:
            raise HTTPException(status_code=409, detail="Seller has not configured an active payout recipient for this provider")
        if seller.currency.lower() != currency:
            raise HTTPException(status_code=422, detail="Product currency does not match seller settlement currency")
        if selected_provider == "stripe" and seller.payout_schedule != "daily":
            raise HTTPException(status_code=409, detail="Stripe seller account is not configured for daily payouts")
        amount_minor = sum(by_id[item.product_id].unit_amount_minor * item.quantity for item in payload.items)
        if amount_minor <= 0:
            raise HTTPException(status_code=422, detail="Order amount must be positive")
        order = Order(customer_uid=uid, seller_uid=seller_uid, idempotency_key=idempotency_key,
                      request_fingerprint=request_fingerprint, amount_minor=amount_minor, currency=currency,
                      order_status="PENDING_PAYMENT", payment_status="CREATED", provider=selected_provider)
        db.add(order)
        try:
            db.flush()
            for item in payload.items:
                product = by_id[item.product_id]
                db.add(OrderItem(order_id=order.id, product_id=product.id, product_name=product.name,
                                 quantity=item.quantity, unit_amount_minor=product.unit_amount_minor,
                                 line_amount_minor=product.unit_amount_minor * item.quantity))
            db.commit()
        except IntegrityError:
            db.rollback()
            order = db.query(Order).filter_by(customer_uid=uid, idempotency_key=idempotency_key).one_or_none()
            if order is None or order.request_fingerprint != request_fingerprint:
                raise HTTPException(status_code=409, detail="Could not safely create checkout") from None

    try:
        if selected_provider == "paystack":
            provider = get_provider("paystack")
            if order.provider_payment_id:
                result = provider.verify_transaction(order.provider_payment_id)
                reference = order.provider_payment_id
            else:
                reference = f"hotel-{order.id.hex}"
                if payload.payment_method == "mpesa":
                    result = provider.create_mpesa_charge(amount=order.amount_minor, currency=order.currency,
                                                          email=payload.customer_email, phone=payload.phone_number or "",
                                                          reference=reference)
                    reference = str(result.get("reference") or reference)
                    payment_status = str(result.get("status", "pending")).upper()
                    instruction = result.get("display_text") or "Check your phone and approve the M-Pesa prompt."
                    checkout_url = None
                    access_code = None
                else:
                    result = provider.initialize_card_checkout(amount=order.amount_minor, currency=order.currency,
                                                               email=payload.customer_email, order_id=str(order.id),
                                                               reference=reference)
                    reference = str(result.get("reference") or reference)
                    payment_status = "PENDING"
                    instruction = "Complete your card payment on the secure Paystack checkout page."
                    checkout_url = result.get("authorization_url")
                    access_code = result.get("access_code")
                persisted = db.query(Order).filter(Order.id == order.id).with_for_update().one()
                persisted.provider_payment_id = reference
                if payload.payment_method == "card":
                    persisted.provider_checkout_url = checkout_url
                    persisted.provider_access_code = access_code
                if persisted.payment_status != "SUCCEEDED":
                    persisted.payment_status = payment_status
                db.commit()
                order = persisted
                return CheckoutResponse(order_id=str(order.id), provider="paystack", amount_minor=order.amount_minor,
                                        currency=order.currency, checkout_url=checkout_url, access_code=access_code,
                                        provider_reference=reference, payment_status=order.payment_status,
                                        payment_instruction=instruction)
            if str(result.get("status", "")).lower() == "success":
                _verify_paystack_payment(db, reference, result)
                db.commit()
            return CheckoutResponse(order_id=str(order.id), provider="paystack", amount_minor=order.amount_minor,
                                    currency=order.currency, checkout_url=order.provider_checkout_url,
                                    access_code=order.provider_access_code, provider_reference=reference,
                                    payment_status=order.payment_status,
                                    payment_instruction="Payment status refreshed. Check the order status before retrying.")

        provider = get_provider("stripe")
        intent = provider.retrieve_payment_intent(order.provider_payment_id) if order.provider_payment_id else provider.create_payment_intent(
            amount=order.amount_minor, currency=order.currency, order_id=str(order.id), seller_uid=order.seller_uid)
        persisted = db.query(Order).filter(Order.id == order.id).with_for_update().one()
        persisted.provider_payment_id = intent.id
        if persisted.payment_status != "SUCCEEDED":
            persisted.payment_status = str(intent.status).upper()
        if intent.status == "succeeded":
            _mark_paid(db, persisted)
        db.commit()
        return CheckoutResponse(order_id=str(order.id), provider="stripe", amount_minor=order.amount_minor,
                                currency=order.currency, payment_intent_client_secret=intent.client_secret,
                                payment_status=str(intent.status).upper())
    except HTTPException:
        raise
    except Exception:
        db.rollback()
        raise HTTPException(status_code=502, detail="Payment session could not be created or verified. Retry with the same Idempotency-Key.") from None


@router.get("/orders/{order_id}", response_model=OrderStatusResponse)
def get_order(order_id: UUID, uid: str = Depends(current_user), db: Session = Depends(get_db)):
    order = db.query(Order).filter_by(id=order_id).one_or_none()
    if order is None or uid not in (order.customer_uid, order.seller_uid):
        raise HTTPException(status_code=404, detail="Order not found")
    if order.provider == "paystack" and order.payment_status != "SUCCEEDED" and order.provider_payment_id and settings.paystack_ready:
        try:
            data = get_provider("paystack").verify_transaction(order.provider_payment_id)
            _verify_paystack_payment(db, order.provider_payment_id, data)
            db.commit()
            db.refresh(order)
        except Exception:
            db.rollback()
    elif order.provider == "stripe" and order.payment_status != "SUCCEEDED" and order.provider_payment_id and settings.stripe_ready:
        try:
            intent = get_provider("stripe").retrieve_payment_intent(order.provider_payment_id)
            current = db.query(Order).filter(Order.id == order.id).with_for_update().one()
            if intent.status == "succeeded": _mark_paid(db, current)
            elif current.payment_status != "SUCCEEDED": current.payment_status = str(intent.status).upper()
            db.commit(); order = current
        except Exception:
            db.rollback()
    return OrderStatusResponse(order_id=str(order.id), order_status=order.order_status,
                               payment_status=order.payment_status, amount_minor=order.amount_minor, currency=order.currency)


@router.get("/orders/{order_id}/checkout-session", response_model=CheckoutResponse)
def recover_checkout_session(order_id: UUID, uid: str = Depends(current_user), db: Session = Depends(get_db)):
    order = db.query(Order).filter_by(id=order_id, customer_uid=uid).one_or_none()
    if order is None: raise HTTPException(status_code=404, detail="Checkout session not found")
    if order.provider == "paystack":
        if not order.provider_payment_id: raise HTTPException(status_code=409, detail="No recoverable payment session exists")
        try:
            data = get_provider("paystack").verify_transaction(order.provider_payment_id)
            _verify_paystack_payment(db, order.provider_payment_id, data); db.commit(); db.refresh(order)
        except Exception:
            db.rollback()
        return CheckoutResponse(order_id=str(order.id), provider="paystack", amount_minor=order.amount_minor,
                                currency=order.currency, checkout_url=order.provider_checkout_url,
                                access_code=order.provider_access_code, provider_reference=order.provider_payment_id,
                                payment_status=order.payment_status,
                                payment_instruction="Resume payment only if the provider confirms it is still pending.")
    if not order.provider_payment_id: raise HTTPException(status_code=409, detail="No recoverable payment session exists")
    intent = get_provider("stripe").retrieve_payment_intent(order.provider_payment_id)
    return CheckoutResponse(order_id=str(order.id), provider="stripe", amount_minor=order.amount_minor,
                            currency=order.currency, payment_intent_client_secret=intent.client_secret,
                            payment_status=str(intent.status).upper())


@router.post("/orders/{order_id}/complete", response_model=CompleteOrderResponse)
def complete_order(order_id: UUID, uid: str = Depends(current_user), db: Session = Depends(get_db)):
    order = db.query(Order).filter(Order.id == order_id).with_for_update().one_or_none()
    if order is None or order.seller_uid != uid: raise HTTPException(status_code=404, detail="Order not found")
    if order.payment_status != "SUCCEEDED" or order.order_status not in {"PAID", "COMPLETED"}:
        raise HTTPException(status_code=409, detail="Only a paid order can be completed")
    existing = db.query(LedgerEntry).filter_by(order_id=order.id, entry_type="ORDER_EARNING").one_or_none()
    if existing: return CompleteOrderResponse(order_id=str(order.id), order_status=order.order_status, earning_status=existing.transfer_status)
    if settings.platform_commission_bps is None: raise HTTPException(status_code=503, detail="Platform commission policy has not been configured")
    try: commission = calculate_commission(order.amount_minor, settings.platform_commission_bps)
    except ValueError as exc: raise HTTPException(status_code=422, detail=str(exc)) from None
    net_amount = order.amount_minor - commission
    if net_amount <= 0: raise HTTPException(status_code=422, detail="Seller net amount must be positive")
    seller = db.query(SellerAccount).filter_by(seller_uid=order.seller_uid, provider=order.provider).one_or_none()
    if seller is None or not seller.payouts_enabled or not seller.provider_account_id:
        raise HTTPException(status_code=409, detail="Seller payout recipient is not configured")
    order.order_status = "COMPLETED"; order.completed_at = datetime.now(timezone.utc)
    db.add(LedgerEntry(order_id=order.id, seller_uid=order.seller_uid, entry_type="ORDER_EARNING",
                       gross_amount_minor=order.amount_minor, commission_amount_minor=commission,
                       net_amount_minor=net_amount, currency=order.currency, transfer_status="TRANSFER_PENDING"))
    db.add(OutboxEvent(aggregate_id=str(order.id), event_type="SELLER_TRANSFER_REQUESTED",
                       payload={"order_id": str(order.id), "seller_uid": order.seller_uid,
                                "provider": order.provider, "recipient_code": seller.provider_account_id,
                                "amount_minor": net_amount, "currency": order.currency,
                                "payment_intent_id": order.provider_payment_id}))
    db.add(OutboxEvent(aggregate_id=str(order.id), event_type="ORDER_STATUS_SYNC", payload={"order_id": str(order.id)}))
    db.commit()
    return CompleteOrderResponse(order_id=str(order.id), order_status=order.order_status, earning_status="TRANSFER_PENDING")


@router.get("/me/earnings", response_model=EarningsResponse)
def get_earnings(uid: str = Depends(current_user), db: Session = Depends(get_db)):
    rows = db.query(LedgerEntry.currency, LedgerEntry.transfer_status, func.sum(LedgerEntry.net_amount_minor)).filter_by(seller_uid=uid).group_by(LedgerEntry.currency, LedgerEntry.transfer_status).all()
    currency = settings.default_currency.lower(); eligible = transferred = 0
    for row_currency, status, amount in rows:
        currency = row_currency
        if status in {"ELIGIBLE", "TRANSFER_PENDING", "OTP_REQUIRED", "TRANSFER_FAILED"}: eligible += int(amount or 0)
        elif status == "TRANSFERRED": transferred += int(amount or 0)
    return EarningsResponse(currency=currency, eligible_minor=eligible, transferred_minor=transferred)


@router.get("/me/payouts", response_model=list[PayoutResponse])
def get_payouts(uid: str = Depends(current_user), db: Session = Depends(get_db)):
    rows = db.query(Payout).filter_by(seller_uid=uid).order_by(Payout.created_at.desc()).limit(100).all()
    return [PayoutResponse(provider_payout_id=r.provider_payout_id, amount_minor=r.amount_minor, currency=r.currency, status=r.status) for r in rows]


@router.post("/webhooks/paystack")
async def paystack_webhook(
        request: Request,
        x_paystack_signature: str | None = Header(default=None, alias="x-paystack-signature"),
        paystack_signature: str | None = Header(default=None, alias="Paystack-Signature"),
        db: Session = Depends(get_db),
):
    if not settings.paystack_ready: raise HTTPException(status_code=503, detail="Paystack webhook is not enabled")
    raw = await request.body()
    if not PaystackProvider.verify_webhook(raw, x_paystack_signature, paystack_signature):
        raise HTTPException(status_code=401, detail="Invalid Paystack webhook signature")
    try:
        event = json.loads(raw.decode("utf-8")); event_type = event.get("event", "unknown"); data = event.get("data") or {}
        reference = str(data.get("reference") or data.get("transfer_code") or data.get("id") or "")
        event_id = sha256(f"{event_type}:{reference}:{data.get('status')}".encode()).hexdigest()
        if db.query(ProviderEvent).filter_by(id=event_id).one_or_none(): return {"received": True, "duplicate": True}
        db.add(ProviderEvent(id=event_id, event_type=event_type))
        if event_type == "charge.success":
            _verify_paystack_payment(db, str(data.get("reference", "")), data)
        elif event_type in {"charge.failed", "charge.reversed"}:
            order = db.query(Order).filter_by(provider="paystack", provider_payment_id=data.get("reference")).with_for_update().one_or_none()
            if order and order.payment_status != "SUCCEEDED": order.payment_status = "FAILED"
        elif event_type in {"transfer.success", "transfer.failed", "transfer.reversed", "transfer.otp"}:
            transfer_ref = data.get("reference")
            ledger = db.query(LedgerEntry).filter_by(provider_transfer_id=transfer_ref).with_for_update().one_or_none()
            if ledger:
                mapped_status = "TRANSFERRED" if event_type == "transfer.success" else ("OTP_REQUIRED" if event_type == "transfer.otp" else "TRANSFER_FAILED")
                ledger.transfer_status = mapped_status
                payout = db.query(Payout).filter_by(provider_payout_id=transfer_ref).one_or_none()
                if payout: payout.status = mapped_status
        db.commit()
    except IntegrityError:
        db.rollback(); return {"received": True, "duplicate": True}
    except Exception:
        db.rollback(); raise HTTPException(status_code=500, detail="Paystack webhook processing failed; provider should retry") from None
    return {"received": True}


@router.post("/webhooks/stripe")
@router.post("/webhooks/provider", include_in_schema=False)
async def stripe_webhook(request: Request, stripe_signature: str | None = Header(default=None, alias="Stripe-Signature"), db: Session = Depends(get_db)):
    if not settings.stripe_ready: raise HTTPException(status_code=503, detail="Stripe webhook is not enabled")
    raw = await request.body()
    try:
        stripe = importlib.import_module("stripe")
        event = stripe.Webhook.construct_event(raw, stripe_signature, settings.stripe_webhook_secret)
    except Exception: raise HTTPException(status_code=400, detail="Invalid Stripe webhook signature") from None
    try:
        if db.query(ProviderEvent).filter_by(id=event["id"]).one_or_none(): return {"received": True, "duplicate": True}
        db.add(ProviderEvent(id=event["id"], event_type=event["type"]))
        _process_stripe_event(db, event); db.commit()
    except IntegrityError:
        db.rollback(); return {"received": True, "duplicate": True}
    except Exception:
        db.rollback(); raise HTTPException(status_code=500, detail="Stripe webhook processing failed") from None
    return {"received": True}
