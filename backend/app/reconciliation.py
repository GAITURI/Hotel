"""Scheduled reconciliation for stale payments and provider payouts."""
from datetime import datetime, timedelta, timezone
from .config import settings
from .database import _SessionLocal
from .models import Order, Payout, SellerAccount, OutboxEvent
from .provider import provider_or_503


def reconcile() -> dict[str, int]:
    if _SessionLocal is None or not settings.stripe_ready:
        return {"payments_checked": 0, "payouts_checked": 0}
    db = _SessionLocal()
    payments_checked = payouts_checked = 0
    try:
        cutoff = datetime.now(timezone.utc) - timedelta(minutes=15)
        stale_orders = db.query(Order).filter(
            Order.provider == "stripe",
            Order.provider_payment_id.is_not(None),
            Order.created_at <= cutoff,
            Order.order_status == "PENDING_PAYMENT",
            Order.payment_status.notin_(["SUCCEEDED", "CANCELED"]),
        ).limit(500).all()
        provider = provider_or_503()
        for order in stale_orders:
            try:
                intent = provider.retrieve_payment_intent(order.provider_payment_id)
                current = db.query(Order).filter(Order.id == order.id).with_for_update().one()
                if current.payment_status != "SUCCEEDED":
                    if intent.status == "succeeded":
                        current.payment_status = "SUCCEEDED"
                        if current.order_status == "PENDING_PAYMENT":
                            current.order_status = "PAID"
                        db.add(OutboxEvent(
                            aggregate_id=str(current.id), event_type="ORDER_STATUS_SYNC",
                            payload={"order_id": str(current.id)},
                        ))
                    elif intent.status == "processing":
                        current.payment_status = "PROCESSING"
                    elif intent.status == "requires_payment_method":
                        current.payment_status = "REQUIRES_PAYMENT_METHOD"
                    elif intent.status == "canceled":
                        current.payment_status = "CANCELED"
                    db.commit()
                payments_checked += 1
            except Exception:
                db.rollback()
                continue

        pending_payouts = db.query(Payout).filter(Payout.status.in_(["PENDING", "IN_TRANSIT"])).limit(500).all()
        for payout in pending_payouts:
            seller = db.query(SellerAccount).filter_by(seller_uid=payout.seller_uid).one_or_none()
            if seller is None:
                continue
            try:
                current = provider.retrieve_payout(payout.provider_payout_id, seller.provider_account_id)
                payout_row = db.query(Payout).filter_by(provider_payout_id=payout.provider_payout_id).with_for_update().one()
                payout_row.status = str(current.status).upper()
                arrival_date = current.get("arrival_date")
                if arrival_date:
                    payout_row.arrival_date = datetime.fromtimestamp(int(arrival_date), tz=timezone.utc)
                db.commit()
                payouts_checked += 1
            except Exception:
                db.rollback()
                continue
        return {"payments_checked": payments_checked, "payouts_checked": payouts_checked}
    finally:
        db.close()


if __name__ == "__main__":
    print(reconcile())
