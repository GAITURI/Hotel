from pydantic import BaseModel, Field, ConfigDict


class CheckoutItem(BaseModel):
    product_id: str = Field(min_length=1, max_length=100)
    quantity: int = Field(ge=1, le=50)


class CheckoutRequest(BaseModel):
    items: list[CheckoutItem] = Field(min_length=1, max_length=50)
    customer_email: str = Field(min_length=5, max_length=254, pattern=r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
    payment_method: str = Field(default="card", pattern="^(mpesa|card)$")
    phone_number: str | None = Field(default=None, max_length=32)
    provider: str | None = Field(default=None, pattern="^(paystack|stripe)$")


class CheckoutResponse(BaseModel):
    order_id: str
    provider: str
    amount_minor: int
    currency: str
    payment_intent_client_secret: str | None = None
    checkout_url: str | None = None
    access_code: str | None = None
    provider_reference: str | None = None
    payment_status: str
    payment_instruction: str | None = None


class SellerPayoutRecipientRequest(BaseModel):
    name: str = Field(min_length=2, max_length=120)
    account_number: str = Field(min_length=5, max_length=40)
    bank_code: str = Field(min_length=2, max_length=24)
    recipient_type: str = Field(default="mobile_money", pattern="^(mobile_money|kepss)$")
    currency: str = Field(default="KES", min_length=3, max_length=3)


class SellerPayoutRecipientResponse(BaseModel):
    provider: str
    recipient_code: str
    payouts_enabled: bool


class OrderStatusResponse(BaseModel):
    order_id: str
    order_status: str
    payment_status: str
    amount_minor: int
    currency: str


class CompleteOrderResponse(BaseModel):
    order_id: str
    order_status: str
    earning_status: str


class EarningsResponse(BaseModel):
    currency: str
    eligible_minor: int
    transferred_minor: int


class PayoutResponse(BaseModel):
    provider_payout_id: str
    amount_minor: int
    currency: str
    status: str


class ErrorResponse(BaseModel):
    model_config = ConfigDict(extra="allow")
    detail: str
