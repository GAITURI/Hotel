"""Provider adapters. Provider secrets stay on the server; amounts are KES subunits."""
from __future__ import annotations

from typing import Any
import hashlib
import hmac
import json
import re
import time
import httpx
from fastapi import HTTPException
from .config import settings


class PaystackProvider:
    def __init__(self) -> None:
        if not settings.paystack_ready:
            raise HTTPException(status_code=503, detail="Paystack is not enabled or configured")
        self.base_url = settings.paystack_base_url.rstrip("/")
        self.headers = {"Authorization": f"Bearer {settings.paystack_secret_key}", "Content-Type": "application/json"}

    def _request(self, method: str, path: str, *, params: dict | None = None, body: dict | None = None) -> dict:
        try:
            response = httpx.request(method, f"{self.base_url}{path}", headers=self.headers,
                                     params=params, json=body, timeout=25.0)
            response.raise_for_status()
            payload = response.json()
            if not payload.get("status"):
                raise RuntimeError(payload.get("message") or "Paystack request failed")
            return payload.get("data") or {}
        except httpx.HTTPStatusError as exc:
            detail = "Paystack rejected the request"
            try:
                detail = exc.response.json().get("message") or detail
            except Exception:
                pass
            raise RuntimeError(detail) from None
        except (httpx.HTTPError, ValueError):
            raise RuntimeError("Could not communicate with Paystack") from None

    def create_mpesa_charge(self, *, amount: int, currency: str, email: str, phone: str, reference: str) -> dict:
        # Paystack's Kenya STK Push endpoint is /charge (not transaction/initialize).
        normalized = re.sub(r"[^0-9+]", "", phone)
        if normalized.startswith("0"):
            normalized = "254" + normalized[1:]
        elif normalized.startswith("+"):
            normalized = normalized[1:]
        if not normalized.startswith("254") or len(normalized) != 12:
            raise ValueError("Enter a valid Kenyan M-Pesa number, e.g. 07XXXXXXXX")
        return self._request("POST", "/charge", body={
            "amount": amount, "currency": currency.upper(), "email": email,
            "reference": reference,
            "mobile_money": {"phone": normalized, "provider": "mpesa"},
        })

    def initialize_card_checkout(self, *, amount: int, currency: str, email: str, order_id: str, reference: str) -> dict:
        return self._request("POST", "/transaction/initialize", body={
            "amount": amount, "currency": currency.upper(), "email": email,
            "reference": reference, "channels": ["card"],
            "metadata": {"order_id": order_id, "provider": "paystack"},
        })

    def verify_transaction(self, reference: str) -> dict:
        return self._request("GET", f"/transaction/verify/{reference}")

    def create_transfer_recipient(self, *, name: str, account_number: str, bank_code: str, recipient_type: str = "mobile_money", currency: str = "KES") -> dict:
        return self._request("POST", "/transferrecipient", body={
            "type": recipient_type, "name": name, "account_number": account_number,
            "bank_code": bank_code, "currency": currency.upper(),
        })

    def create_seller_transfer(self, *, amount: int, currency: str, destination: str, order_id: str, payment_intent_id: str | None = None) -> dict:
        reference = f"hotel-order-{order_id}"
        try:
            return self.verify_transfer(reference)
        except Exception:
            return self._request("POST", "/transfer", body={
                "source": "balance", "amount": amount, "recipient": destination,
                "reason": f"Seller settlement for order {order_id}",
                "reference": reference, "currency": currency.upper(),
            })

    def verify_transfer(self, reference: str) -> dict:
        return self._request("GET", f"/transfer/verify/{reference}")

    @staticmethod
    def verify_webhook(raw_body: bytes, legacy_signature: str | None, signing_signature: str | None = None) -> bool:
        # Preferred current format: Paystack-Signature using a whsec_ signing secret.
        if signing_signature and settings.paystack_webhook_secret:
            try:
                fields = [part.strip() for part in signing_signature.split(",")]
                timestamp = next(part.split("=", 1)[1] for part in fields if part.startswith("t="))
                signatures = [part.split("=", 1)[1] for part in fields if part.startswith("v1=")]
                if abs(time.time() - int(timestamp)) > 300:
                    return False
                signed_payload = timestamp.encode("utf-8") + b"." + raw_body
                expected = hmac.new(settings.paystack_webhook_secret.encode("utf-8"), signed_payload, hashlib.sha512).hexdigest()
                if any(hmac.compare_digest(expected, value.split(":", 1)[-1]) for value in signatures):
                    return True
            except (StopIteration, ValueError, IndexError):
                return False
        # Backwards compatibility: X-Paystack-Signature signed with the API secret key.
        if legacy_signature and settings.paystack_secret_key:
            expected = hmac.new(settings.paystack_secret_key.encode("utf-8"), raw_body, hashlib.sha512).hexdigest()
            return hmac.compare_digest(expected, legacy_signature)
        return False


class StripeProvider:
    """Optional Stripe adapter for markets/accounts approved for Stripe Connect."""
    def __init__(self) -> None:
        if not settings.stripe_ready:
            raise HTTPException(status_code=503, detail="Stripe is not enabled or configured")
        import stripe
        self.stripe = stripe
        self.stripe.api_key = settings.stripe_secret_key

    def create_payment_intent(self, *, amount: int, currency: str, order_id: str, seller_uid: str) -> Any:
        return self.stripe.PaymentIntent.create(
            amount=amount, currency=currency.lower(), automatic_payment_methods={"enabled": True},
            transfer_group=f"order_{order_id}", metadata={"order_id": order_id, "seller_uid": seller_uid},
            idempotency_key=f"checkout:{order_id}",
        )

    def retrieve_payment_intent(self, payment_intent_id: str) -> Any:
        return self.stripe.PaymentIntent.retrieve(payment_intent_id)

    def create_seller_transfer(self, *, amount: int, currency: str, destination: str, order_id: str, payment_intent_id: str | None = None) -> Any:
        if not payment_intent_id:
            raise RuntimeError("Stripe transfer requires the originating PaymentIntent")
        intent = self.stripe.PaymentIntent.retrieve(payment_intent_id, expand=["latest_charge"])
        charge = intent.get("latest_charge")
        charge_id = charge.get("id") if isinstance(charge, dict) else charge
        if not charge_id:
            raise RuntimeError("The payment charge is not yet available for seller transfer")
        return self.stripe.Transfer.create(
            amount=amount, currency=currency.lower(), destination=destination,
            source_transaction=charge_id, transfer_group=f"order_{order_id}",
            idempotency_key=f"seller-transfer:{order_id}",
        )


def get_provider(name: str | None = None):
    selected = (name or settings.payment_provider).lower()
    if selected == "paystack":
        return PaystackProvider()
    if selected == "stripe":
        return StripeProvider()
    raise HTTPException(status_code=400, detail="Unsupported payment provider")


def provider_enabled(name: str) -> bool:
    return settings.paystack_ready if name == "paystack" else settings.stripe_ready if name == "stripe" else False


def provider_or_503():
    return get_provider()
