"""Daily reconciliation for provider payment references and delayed transfers."""
from datetime import datetime, timedelta, timezone
from .config import settings
from .database import _SessionLocal
from .models import Order, Payout, SellerAccount, OutboxEvent, LedgerEntry
from .provider import get_provider


def reconcile() -> dict[str, int]:
    if _SessionLocal is None or not settings.payments_enabled:
        return {"payments_checked": 0, "payouts_checked": 0}
    db = _SessionLocal(); payments_checked = payouts_checked = 0
    try:
        cutoff = datetime.now(timezone.utc) - timedelta(minutes=15)
        stale = db.query(Order).filter(Order.provider_payment_id.is_not(None), Order.created_at <= cutoff,
                                       Order.order_status == "PENDING_PAYMENT", Order.payment_status.notin_(["SUCCEEDED", "CANCELED", "FAILED"])).limit(500).all()
        for order in stale:
            try:
                if order.provider == "paystack" and settings.paystack_ready:
                    data = get_provider("paystack").verify_transaction(order.provider_payment_id)
                    if int(data.get("amount", -1)) != order.amount_minor or str(data.get("currency", "")).lower() != order.currency.lower():
                        raise RuntimeError("Payment amount/currency mismatch")
                    status = str(data.get("status", "")).lower()
                    current = db.query(Order).filter_by(id=order.id).with_for_update().one()
                    if status == "success":
                        current.payment_status = "SUCCEEDED"; current.order_status = "PAID"
                        db.add(OutboxEvent(aggregate_id=str(current.id), event_type="ORDER_STATUS_SYNC", payload={"order_id": str(current.id)}))
                    elif status in {"failed", "abandoned"}: current.payment_status = "FAILED"
                    else: current.payment_status = "PROCESSING"
                elif order.provider == "stripe" and settings.stripe_ready:
                    intent = get_provider("stripe").retrieve_payment_intent(order.provider_payment_id)
                    current = db.query(Order).filter_by(id=order.id).with_for_update().one()
                    if intent.status == "succeeded":
                        current.payment_status = "SUCCEEDED"; current.order_status = "PAID"
                        db.add(OutboxEvent(aggregate_id=str(current.id), event_type="ORDER_STATUS_SYNC", payload={"order_id": str(current.id)}))
                    else: current.payment_status = str(intent.status).upper()
                else:
                    continue
                db.commit(); payments_checked += 1
            except Exception:
                db.rollback(); continue

        pending = db.query(Payout).filter(Payout.status.in_(["TRANSFER_PENDING", "PENDING", "OTP_REQUIRED", "IN_TRANSIT"])).limit(500).all()
        for payout in pending:
            try:
                ledger = db.query(LedgerEntry).filter_by(provider_transfer_id=payout.provider_payout_id).one_or_none()
                if ledger is None: continue
                order = db.query(Order).filter_by(id=ledger.order_id).one()
                if order.provider == "paystack" and settings.paystack_ready:
                    data = get_provider("paystack").verify_transfer(payout.provider_payout_id)
                    status = str(data.get("status", "pending")).upper()
                    mapped = "TRANSFERRED" if status in {"SUCCESS", "SUCCEEDED"} else ("TRANSFER_FAILED" if status in {"FAILED", "REVERSED"} else ("OTP_REQUIRED" if status == "OTP" else "TRANSFER_PENDING"))
                    ledger.transfer_status = mapped; payout.status = mapped
                elif order.provider == "stripe" and settings.stripe_ready:
                    # Stripe Transfer creation is synchronous; connected-account bank payouts are separate events.
                    continue
                db.commit(); payouts_checked += 1
            except Exception:
                db.rollback(); continue
        return {"payments_checked": payments_checked, "payouts_checked": payouts_checked}
    finally:
        db.close()


if __name__ == "__main__":
    print(reconcile())
