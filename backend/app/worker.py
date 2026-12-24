"""Outbox worker for seller transfers and non-authoritative RTDB order mirrors."""
from datetime import datetime, timedelta, timezone
from uuid import UUID
from sqlalchemy import or_
from firebase_admin import db as firebase_db
from .auth import _firebase_app
from .config import settings
from .database import _SessionLocal
from .models import OutboxEvent, LedgerEntry, SellerAccount, Order, OrderItem
from .provider import provider_or_503


def _sync_order_to_realtime_database(db, order_id: str) -> None:
    """Mirror order visibility for legacy restaurant clients; PostgreSQL remains authoritative."""
    if not settings.firebase_database_url:
        raise RuntimeError("FIREBASE_DATABASE_URL is not configured for the legacy order mirror")
    order = db.query(Order).filter_by(id=UUID(str(order_id))).one()
    items = db.query(OrderItem).filter_by(order_id=order.id).all()
    item_map = {}
    for item in items:
        item_map[str(item.id)] = {
            "burger_name": item.product_name,
            "quantity": item.quantity,
            # Compatibility/display mirror only. Use *_minor fields for any accounting.
            "item_cost": item.line_amount_minor / 100,
            "item_cost_minor": item.line_amount_minor,
        }
    status = "completed" if order.order_status == "COMPLETED" else "placed"
    payload = {
        "order_id": str(order.id),
        "user_id": order.customer_uid,
        "seller_id": order.seller_uid,
        "order_number": str(order.id)[:8],
        "total_cost": order.amount_minor / 100,
        "amount_minor": order.amount_minor,
        "currency": order.currency,
        "items": item_map,
        "status": status,
        "payment_status": order.payment_status.lower(),
        "timestamp": int(order.created_at.timestamp() * 1000),
    }
    firebase_db.reference(f"orders/{order.id}", app=_firebase_app()).set(payload)


def process_one() -> bool:
    if _SessionLocal is None:
        return False
    db = _SessionLocal()
    claimed_event_id = None
    try:
        stale_before = datetime.now(timezone.utc) - timedelta(minutes=5)
        event_types = ["ORDER_STATUS_SYNC"]
        if settings.stripe_ready:
            event_types.append("SELLER_TRANSFER_REQUESTED")
        event = (
            db.query(OutboxEvent)
            .filter(
                OutboxEvent.event_type.in_(event_types),
                or_(
                    (OutboxEvent.status == "PENDING") & ((OutboxEvent.available_at.is_(None)) | (OutboxEvent.available_at <= datetime.now(timezone.utc))),
                    (OutboxEvent.status == "PROCESSING") & (OutboxEvent.locked_at < stale_before),
                ),
            )
            .order_by(OutboxEvent.created_at)
            .with_for_update(skip_locked=True)
            .first()
        )
        if event is None:
            return False
        claimed_event_id = event.id
        event.status = "PROCESSING"
        event.locked_at = datetime.now(timezone.utc)
        event.attempts += 1
        db.commit()

        payload = event.payload
        if event.event_type == "ORDER_STATUS_SYNC":
            _sync_order_to_realtime_database(db, payload["order_id"])
        elif event.event_type == "SELLER_TRANSFER_REQUESTED":
            seller = db.query(SellerAccount).filter_by(seller_uid=payload["seller_uid"]).one_or_none()
            if seller is None or not seller.payouts_enabled or seller.payout_schedule != "daily":
                raise RuntimeError("Seller's connected account is not payout-enabled for daily settlement")
            transfer = provider_or_503().create_seller_transfer(
                amount=int(payload["amount_minor"]), currency=payload["currency"],
                destination=seller.provider_account_id, order_id=payload["order_id"],
                payment_intent_id=payload["payment_intent_id"],
            )
            ledger = db.query(LedgerEntry).filter_by(order_id=payload["order_id"], entry_type="ORDER_EARNING").one()
            ledger.transfer_status = "TRANSFERRED"
            ledger.provider_transfer_id = transfer.id
        else:
            raise RuntimeError("Unsupported outbox event")

        event.status = "PROCESSED"
        event.last_error = None
        event.locked_at = None
        db.commit()
        return True
    except Exception as exc:
        db.rollback()
        retry = db.query(OutboxEvent).filter_by(id=claimed_event_id).one_or_none() if claimed_event_id else None
        if retry:
            retry.status = "PENDING"
            retry.last_error = type(exc).__name__
            retry.locked_at = None
            delay_seconds = min(30 * (2 ** min(max(retry.attempts - 1, 0), 7)), 3_600)
            retry.available_at = datetime.now(timezone.utc) + timedelta(seconds=delay_seconds)
            db.commit()
        return False
    finally:
        db.close()


def run_forever() -> None:
    import time
    while True:
        processed = process_one()
        if not processed:
            time.sleep(5)


if __name__ == "__main__":
    run_forever()
