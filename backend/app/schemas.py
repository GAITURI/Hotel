from pydantic import BaseModel, Field, ConfigDict


class CheckoutItem(BaseModel):
    product_id: str = Field(min_length=1, max_length=100)
    quantity: int = Field(ge=1, le=50)


class CheckoutRequest(BaseModel):
    items: list[CheckoutItem] = Field(min_length=1, max_length=50)


class CheckoutResponse(BaseModel):
    order_id: str
    provider: str
    amount_minor: int
    currency: str
    payment_intent_client_secret: str
    payment_status: str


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

# error response
class ErrorResponse(BaseModel):
    model_config = ConfigDict(extra="allow")
    detail: str
