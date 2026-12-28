package com.example.hotel.data.payments

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

data class CheckoutItemRequest(
    @SerializedName("product_id") val productId: String,
    val quantity: Int,
)

data class CheckoutRequest(
    val items: List<CheckoutItemRequest>,
    @SerializedName("customer_email") val customerEmail: String,
    @SerializedName("payment_method") val paymentMethod: String,
    @SerializedName("phone_number") val phoneNumber: String? = null,
    val provider: String,
)

data class CheckoutSessionResponse(
    @SerializedName("order_id") val orderId: String?,
    val provider: String?,
    @SerializedName("amount_minor") val amountMinor: Long?,
    val currency: String?,
    @SerializedName("payment_intent_client_secret") val paymentIntentClientSecret: String?,
    @SerializedName("checkout_url") val checkoutUrl: String?,
    @SerializedName("access_code") val accessCode: String?,
    @SerializedName("provider_reference") val providerReference: String?,
    @SerializedName("payment_status") val paymentStatus: String?,
    @SerializedName("payment_instruction") val paymentInstruction: String?,
)

data class OrderPaymentStatusResponse(
    @SerializedName("order_id") val orderId: String?,
    @SerializedName("order_status") val orderStatus: String?,
    @SerializedName("payment_status") val paymentStatus: String?,
    @SerializedName("amount_minor") val amountMinor: Long?,
    val currency: String?,
)

interface PaymentsApi {
    @POST("v1/checkout-sessions")
    suspend fun createCheckoutSession(
        @Header("Authorization") authorization: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CheckoutRequest,
    ): Response<CheckoutSessionResponse>

    @GET("v1/orders/{orderId}/checkout-session")
    suspend fun recoverCheckoutSession(
        @Header("Authorization") authorization: String,
        @Path("orderId") orderId: String,
    ): Response<CheckoutSessionResponse>

    @GET("v1/orders/{orderId}")
    suspend fun getOrderStatus(
        @Header("Authorization") authorization: String,
        @Path("orderId") orderId: String,
    ): Response<OrderPaymentStatusResponse>
}
