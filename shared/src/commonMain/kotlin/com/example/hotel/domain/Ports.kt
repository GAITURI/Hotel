package com.example.hotel.domain

/**
 * Ports implemented per platform. On Android they live in :app and use
 * Retrofit/OkHttp (burgers) and Firebase (auth, orders).
 */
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

interface OrderRepository {
    /** Persists the order and returns the human-readable order number. */
    suspend fun placeOrder(userId: String, items: List<CartItem>, total: Double): Result<String>
}

fun interface ConnectivityChecker {
    fun isOnline(): Boolean
}

class AppDependencies(
    val burgers: BurgerRepository,
    val auth: AuthRepository,
    val orders: OrderRepository,
    val connectivity: ConnectivityChecker,
    val cart: Cart = Cart(),
)
