package com.example.hotel.data.payments

import android.content.Context
import com.example.hotel.BuildConfig
import com.example.hotel.domain.CartItem
import com.example.hotel.domain.CheckoutRepository
import com.example.hotel.domain.CheckoutSession
import com.example.hotel.domain.OrderPaymentStatus
import com.example.hotel.domain.PaymentMethod
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Authenticated Android adapter for the Render payment API. No provider secret is stored here. */
class BackendCheckoutRepository(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : CheckoutRepository {
    private val preferences = context.getSharedPreferences("checkout_recovery", Context.MODE_PRIVATE)

    private val api: PaymentsApi? by lazy {
        val baseUrl = BuildConfig.PAYMENTS_API_BASE_URL
        if (baseUrl.isBlank()) null else Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/")
            .client(OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build())
            .addConverterFactory(GsonConverterFactory.create(Gson()))
            .build()
            .create(PaymentsApi::class.java)
    }

    override suspend fun createCheckoutSession(
        items: List<CartItem>,
        customerEmail: String,
        paymentMethod: PaymentMethod,
        phoneNumber: String?,
    ): Result<CheckoutSession> = try {
        val endpoint = api ?: error("Payment API URL is not configured. Set PAYMENTS_API_BASE_URL in local.properties.")
        val user = auth.currentUser ?: error("Your session has expired. Sign in again.")
        val token = user.getIdToken(false).await()?.token ?: error("Your session has expired. Sign in again.")
        require(customerEmail.contains('@')) { "Add a valid email address to your account before checkout." }
        require(items.isNotEmpty()) { "Your cart is empty." }
        if (paymentMethod == PaymentMethod.MPESA) {
            require(!phoneNumber.isNullOrBlank()) { "Enter the M-Pesa phone number that should receive the STK prompt." }
        }

        val idempotencyKey = stableKey(items, paymentMethod, phoneNumber)
        val response = endpoint.createCheckoutSession(
            authorization = "Bearer $token",
            idempotencyKey = idempotencyKey,
            request = CheckoutRequest(
                items = items.map { CheckoutItemRequest(it.burger.id.toString(), it.quantity) },
                customerEmail = customerEmail.trim(),
                paymentMethod = paymentMethod.apiValue,
                phoneNumber = phoneNumber?.takeIf { paymentMethod == PaymentMethod.MPESA }?.normalizeKenyanPhone(),
                provider = paymentMethod.provider,
            ),
        )
        if (!response.isSuccessful) {
            val detail = response.errorBody()?.string()?.take(400)
            error(detail?.takeIf { it.isNotBlank() } ?: "Checkout could not be started (${response.code()}).")
        }
        val session = response.body()?.toDomain() ?: error("The payment server returned an empty response.")
        preferences.edit()
            .putString(KEY_PENDING_ORDER_ID, session.orderId)
            .putString(KEY_USER_UID, user.uid)
            .putString(KEY_PENDING_PROVIDER, session.provider)
            .apply()
        Result.success(session)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun getOrderPaymentStatus(orderId: String): Result<OrderPaymentStatus> = try {
        val endpoint = api ?: error("Payment API URL is not configured.")
        val user = auth.currentUser ?: error("Your session has expired. Sign in again.")
        val token = user.getIdToken(false).await()?.token ?: error("Your session has expired. Sign in again.")
        val response = endpoint.getOrderStatus("Bearer $token", orderId)
        if (!response.isSuccessful) error("Could not refresh payment status (${response.code()}).")
        val body = response.body() ?: error("The payment server returned an empty status.")
        Result.success(OrderPaymentStatus(
            orderId = body.orderId ?: orderId,
            orderStatus = body.orderStatus.orEmpty(),
            paymentStatus = body.paymentStatus.orEmpty(),
            amountMinor = body.amountMinor,
            currency = body.currency,
        ))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun recoverPendingCheckout(): Result<CheckoutSession?> = try {
        val orderId = preferences.getString(KEY_PENDING_ORDER_ID, null)
        val user = auth.currentUser
        if (orderId.isNullOrBlank() || user == null) {
            Result.success(null)
        } else if (preferences.getString(KEY_USER_UID, null) != user.uid) {
            clearPendingCheckoutKey()
            Result.success(null)
        } else {
            val endpoint = api ?: error("Payment API URL is not configured.")
            val token = user.getIdToken(false).await()?.token ?: error("Your session has expired. Sign in again.")
            val response = endpoint.recoverCheckoutSession("Bearer $token", orderId)
            if (!response.isSuccessful) error("Could not recover checkout (${response.code()}).")
            val body = response.body() ?: error("The payment server returned an empty checkout session.")
            Result.success(body.toDomain())
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    override fun clearPendingCheckoutKey() {
        preferences.edit()
            .remove(KEY_FINGERPRINT)
            .remove(KEY_IDEMPOTENCY)
            .remove(KEY_PENDING_ORDER_ID)
            .remove(KEY_USER_UID)
            .remove(KEY_PENDING_PROVIDER)
            .apply()
    }

    private fun stableKey(items: List<CartItem>, method: PaymentMethod, phone: String?): String {
        val products = items.sortedBy { it.burger.id }.joinToString("|") { "${it.burger.id}:${it.quantity}" }
        val fingerprintInput = "$products|${method.provider}|${method.apiValue}|${phone.orEmpty()}"
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest(fingerprintInput.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val existingFingerprint = preferences.getString(KEY_FINGERPRINT, null)
        val existingKey = preferences.getString(KEY_IDEMPOTENCY, null)
        if (existingFingerprint == fingerprint && !existingKey.isNullOrBlank()) return existingKey
        val newKey = UUID.randomUUID().toString()
        preferences.edit().putString(KEY_FINGERPRINT, fingerprint).putString(KEY_IDEMPOTENCY, newKey).apply()
        return newKey
    }

    private fun CheckoutSessionResponse.toDomain() = CheckoutSession(
        orderId = orderId ?: error("Missing order reference."),
        provider = provider ?: error("Missing payment provider."),
        amountMinor = amountMinor ?: error("Missing server-calculated amount."),
        currency = currency ?: error("Missing currency."),
        paymentIntentClientSecret = paymentIntentClientSecret,
        checkoutUrl = checkoutUrl,
        accessCode = accessCode,
        providerReference = providerReference,
        paymentStatus = paymentStatus.orEmpty(),
        paymentInstruction = paymentInstruction,
    )

    private fun String.normalizeKenyanPhone(): String {
        val digits = filter { it.isDigit() || it == '+' }
        return when {
            digits.startsWith("+254") -> digits
            digits.startsWith("254") -> "+$digits"
            digits.startsWith("0") -> "+254${digits.drop(1)}"
            else -> digits
        }
    }

    private companion object {
        const val KEY_FINGERPRINT = "cart_fingerprint"
        const val KEY_IDEMPOTENCY = "checkout_idempotency_key"
        const val KEY_PENDING_ORDER_ID = "pending_order_id"
        const val KEY_USER_UID = "checkout_user_uid"
        const val KEY_PENDING_PROVIDER = "checkout_provider"
    }
}
