package com.example.hotel.domain

interface BurgerRepository {
    suspend fun getBurgers(): Result<List<Burger>>
}

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val message: String) : AuthResult
}

interface AuthRepository {
    val currentUserId: String?
    val currentUserEmail: String?
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun signUp(email: String, password: String): AuthResult
    suspend fun sendPasswordReset(email: String): AuthResult
    fun signOut()
}

enum class PaymentMethod(val apiValue: String, val provider: String) {
    MPESA("mpesa", "paystack"),
    PAYSTACK_CARD("card", "paystack"),
    STRIPE_CARD("card", "stripe"),
}

data class CheckoutSession(
    val orderId: String,
    val provider: String,
    val amountMinor: Long,
    val currency: String,
    val paymentIntentClientSecret: String? = null,
    val checkoutUrl: String? = null,
    val accessCode: String? = null,
    val providerReference: String? = null,
    val paymentStatus: String,
    val paymentInstruction: String? = null,
)

data class OrderPaymentStatus(
    val orderId: String,
    val orderStatus: String,
    val paymentStatus: String,
    val amountMinor: Long? = null,
    val currency: String? = null,
)

interface CheckoutRepository {
    suspend fun createCheckoutSession(
        items: List<CartItem>,
        customerEmail: String,
        paymentMethod: PaymentMethod,
        phoneNumber: String?,
    ): Result<CheckoutSession>
    suspend fun getOrderPaymentStatus(orderId: String): Result<OrderPaymentStatus>
    suspend fun recoverPendingCheckout(): Result<CheckoutSession?>
    fun clearPendingCheckoutKey()
}

@Deprecated("Do not create orders directly from Android; use CheckoutRepository.")
interface OrderRepository {
    suspend fun placeOrder(userId: String, items: List<CartItem>, total: Double): Result<String>
}

enum class PaymentSheetOutcome { Completed, Canceled, Failed }

fun interface ConnectivityChecker {
    fun isOnline(): Boolean
}

class AppDependencies(
    val burgers: BurgerRepository,
    val auth: AuthRepository,
    val checkout: CheckoutRepository,
    val connectivity: ConnectivityChecker,
    val cart: Cart = Cart(),
)
