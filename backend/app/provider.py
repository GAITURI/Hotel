from typing import Any
import stripe
from fastapi import HTTPException
from .config import settings


class StripeProvider:
    """Platform-charge + later Connect transfer adapter.

    This adapter remains disabled until the Kenyan platform account, Connect
    country support and PaymentSheet compatibility are explicitly approved.
    """

    def __init__(self) -> None:
        if not settings.stripe_ready:
            raise HTTPException(status_code=503, detail="Payment provider is not enabled for this environment")
        stripe.api_key = settings.stripe_secret_key

    def create_payment_intent(self, *, amount: int, currency: str, order_id: str, seller_uid: str) -> Any:
        return stripe.PaymentIntent.create(
            amount=amount,
            currency=currency.lower(),
            automatic_payment_methods={"enabled": True},
            transfer_group=f"order_{order_id}",
            metadata={"order_id": order_id, "seller_uid": seller_uid},
            idempotency_key=f"checkout:{order_id}",
        )

    def retrieve_payment_intent(self, payment_intent_id: str) -> Any:
        return stripe.PaymentIntent.retrieve(payment_intent_id)

    def retrieve_payout(self, payout_id: str, connected_account_id: str) -> Any:
        return stripe.Payout.retrieve(payout_id, stripe_account=connected_account_id)

    def create_seller_transfer(self, *, amount: int, currency: str, destination: str, order_id: str, payment_intent_id: str) -> Any:
        intent = stripe.PaymentIntent.retrieve(payment_intent_id, expand=["latest_charge"])
        charge = intent.get("latest_charge")
        charge_id = charge.get("id") if isinstance(charge, dict) else charge
        if not charge_id:
            raise RuntimeError("The payment charge is not yet available for seller transfer")
        return stripe.Transfer.create(
            amount=amount,
            currency=currency.lower(),
            destination=destination,
            source_transaction=charge_id,
            transfer_group=f"order_{order_id}",
            idempotency_key=f"seller-transfer:{order_id}",
        )


def provider_or_503() -> StripeProvider:
    return StripeProvider()
