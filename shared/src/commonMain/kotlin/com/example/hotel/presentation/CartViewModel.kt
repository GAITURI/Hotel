package com.example.hotel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hotel.domain.AuthRepository
import com.example.hotel.domain.Cart
import com.example.hotel.domain.CartItem
import com.example.hotel.domain.ConnectivityChecker
import com.example.hotel.domain.OrderRepository
import com.example.hotel.domain.totalPrice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CheckoutUiState(
    val placing: Boolean = false,
    val error: String? = null,
    val placedOrderNumber: String? = null,
)

class CartViewModel(
    private val cart: Cart,
    private val orders: OrderRepository,
    private val auth: AuthRepository,
    private val connectivity: ConnectivityChecker,
) : ViewModel() {

    val items: StateFlow<List<CartItem>> = cart.items

    private val _ui = MutableStateFlow(CheckoutUiState())
    val ui: StateFlow<CheckoutUiState> = _ui.asStateFlow()

    fun setQuantity(burgerId: Int, quantity: Int) = cart.setQuantity(burgerId, quantity)
    fun remove(burgerId: Int) = cart.remove(burgerId)

    fun placeOrder() {
        val snapshot = cart.items.value
        if (snapshot.isEmpty()) return fail("Your cart is empty")
        if (!connectivity.isOnline()) return fail("No internet connection")
        val uid = auth.currentUserId ?: return fail("User not logged in")

        _ui.update { it.copy(placing = true, error = null) }
        viewModelScope.launch {
            orders.placeOrder(uid, snapshot, snapshot.totalPrice()).fold(
                onSuccess = { number ->
                    cart.clear()
                    _ui.value = CheckoutUiState(placedOrderNumber = number)
                },
                onFailure = { fail("Error placing order") },
            )
        }
    }

    fun errorShown() = _ui.update { it.copy(error = null) }
    fun orderAcknowledged() { _ui.value = CheckoutUiState() }

    private fun fail(message: String) = _ui.update { it.copy(placing = false, error = message) }
}
