package com.example.hotel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hotel.domain.Cart
import com.example.hotel.domain.CartItem
import com.example.hotel.domain.CheckoutRepository
import com.example.hotel.domain.CheckoutSession
import com.example.hotel.domain.ConnectivityChecker
import com.example.hotel.domain.PaymentMethod
import com.example.hotel.domain.PaymentSheetOutcome
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CheckoutUiState(
    val placing: Boolean = false,
    val checkingPayment: Boolean = false,
    val paymentSheetOpen: Boolean = false,
    val error: String? = null,
    val paymentMessage: String? = null,
    val placedOrderNumber: String? = null,
    val paymentSession: CheckoutSession? = null,
    val paymentLaunchId: Int = -1,
    val selectedMethod: PaymentMethod = PaymentMethod.MPESA,
    val mpesaPhone: String = "",
)

class CartViewModel(
    private val cart: Cart,
    private val checkout: CheckoutRepository,
    private val connectivity: ConnectivityChecker,
) : ViewModel() {
    val items: StateFlow<List<CartItem>> = cart.items
    private val _ui = MutableStateFlow(CheckoutUiState())
    val ui: StateFlow<CheckoutUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            checkout.recoverPendingCheckout()
                .onFailure { fail("A previous checkout could not be refreshed. Connect to the internet and reopen your cart.") }
                .onSuccess { session ->
                    if (session != null) {
                        val status = checkout.getOrderPaymentStatus(session.orderId).getOrNull()
                        if (status?.paymentStatus?.isPaid() == true) {
                            finishPaidOrder(session.orderId)
                        } else {
                            _ui.value = CheckoutUiState(
                                paymentSession = session.copy(paymentStatus = status?.paymentStatus ?: session.paymentStatus),
                                paymentLaunchId = -1,
                                paymentMessage = session.paymentInstruction ?: "A previous payment is awaiting confirmation. Check its status before trying again.",
                                selectedMethod = if (session.provider == "stripe") PaymentMethod.STRIPE_CARD else if (session.checkoutUrl != null) PaymentMethod.PAYSTACK_CARD else PaymentMethod.MPESA,
                            )
                        }
                    }
                }
        }
    }

    fun setQuantity(burgerId: Int, quantity: Int) = cart.setQuantity(burgerId, quantity)
    fun remove(burgerId: Int) = cart.remove(burgerId)

    fun selectPaymentMethod(method: PaymentMethod) {
        if (_ui.value.paymentSession == null) _ui.update { it.copy(selectedMethod = method, error = null) }
    }

    fun updateMpesaPhone(value: String) {
        if (_ui.value.paymentSession == null) _ui.update { it.copy(mpesaPhone = value.take(18), error = null) }
    }

    fun placeOrder(customerEmail: String) {
        val current = _ui.value
        if (current.placing || current.checkingPayment || current.paymentSheetOpen) return
        val existing = current.paymentSession
        if (existing != null) {
            checkPaymentStatus()
            return
        }
        val snapshot = cart.items.value
        if (snapshot.isEmpty()) return fail("Your cart is empty.")
        if (!connectivity.isOnline()) return fail("An internet connection is required to pay.")
        if (customerEmail.isBlank() || !customerEmail.contains('@')) return fail("Add a valid email address to your account before checkout.")
        if (current.selectedMethod == PaymentMethod.MPESA && current.mpesaPhone.filter(Char::isDigit).length !in 9..12) {
            return fail("Enter a valid Kenyan M-Pesa phone number, e.g. 0712345678.")
        }

        _ui.update { it.copy(placing = true, error = null, paymentMessage = null) }
        viewModelScope.launch {
            checkout.createCheckoutSession(
                items = snapshot,
                customerEmail = customerEmail.trim(),
                paymentMethod = current.selectedMethod,
                phoneNumber = current.mpesaPhone.takeIf { current.selectedMethod == PaymentMethod.MPESA },
            ).fold(
                onSuccess = { session ->
                    val launchesExternalOrSheet = session.provider == "stripe" || !session.checkoutUrl.isNullOrBlank()
                    _ui.update {
                        it.copy(
                            placing = false,
                            paymentSession = session,
                            paymentLaunchId = if (launchesExternalOrSheet) it.paymentLaunchId + 1 else -1,
                            paymentMessage = session.paymentInstruction,
                        )
                    }
                    if (session.provider == "paystack" && session.checkoutUrl.isNullOrBlank()) {
                        pollMpesaStatus(session)
                    }
                },
                onFailure = { error -> fail(error.message ?: "Unable to start secure checkout.") },
            )
        }
    }

    fun paymentSheetLaunchStarted() = _ui.update { it.copy(paymentSheetOpen = true, paymentLaunchId = -1) }

    fun externalCheckoutLaunched() = _ui.update {
        it.copy(paymentSheetOpen = false, paymentLaunchId = -1, paymentMessage = "Paystack checkout opened. Complete the payment, return here and check the order status.")
    }

    fun onPaymentSheetResult(outcome: PaymentSheetOutcome, errorMessage: String? = null) {
        val session = _ui.value.paymentSession ?: return
        _ui.update { it.copy(paymentSheetOpen = false) }
        when (outcome) {
            PaymentSheetOutcome.Canceled -> _ui.update { it.copy(paymentMessage = "Payment was cancelled. Your order has not been confirmed. You can check status or try again.") }
            PaymentSheetOutcome.Failed -> _ui.update { it.copy(error = errorMessage ?: "Payment could not be completed. You can retry securely.") }
            PaymentSheetOutcome.Completed -> {
                _ui.update { it.copy(checkingPayment = true, paymentMessage = "Payment submitted. Confirming with the provider…", error = null) }
                viewModelScope.launch {
                    repeat(12) {
                        delay(1_500)
                        val status = checkout.getOrderPaymentStatus(session.orderId).getOrNull()?.paymentStatus.orEmpty()
                        if (status.isPaid()) { finishPaidOrder(session.orderId); return@launch }
                        if (status.isTerminalFailure()) { markPaymentFailed(status); return@launch }
                    }
                    _ui.update { it.copy(checkingPayment = false, paymentSession = it.paymentSession?.copy(paymentStatus = "UNKNOWN"), paymentMessage = "Payment confirmation is taking longer than expected. Check its status before retrying.") }
                }
            }
        }
    }

    fun checkPaymentStatus() {
        val session = _ui.value.paymentSession ?: return
        if (_ui.value.checkingPayment || _ui.value.paymentSheetOpen) return
        if (!connectivity.isOnline()) return fail("Connect to the internet to check payment status.")
        _ui.update { it.copy(checkingPayment = true, error = null) }
        viewModelScope.launch {
            val result = checkout.getOrderPaymentStatus(session.orderId)
            result.fold(
                onSuccess = { status ->
                    when {
                        status.paymentStatus.isPaid() -> finishPaidOrder(session.orderId)
                        status.paymentStatus.isTerminalFailure() -> markPaymentFailed(status.paymentStatus)
                        else -> _ui.update {
                            it.copy(
                                checkingPayment = false,
                                paymentSession = it.paymentSession?.copy(paymentStatus = status.paymentStatus),
                                paymentMessage = if (session.provider == "paystack" && session.checkoutUrl == null)
                                    "M-Pesa request sent. Approve the STK prompt on your phone; this screen will not mark it paid until the server confirms it."
                                else "Payment is still awaiting provider confirmation. Return here and check again shortly.",
                            )
                        }
                    }
                },
                onFailure = { error -> _ui.update { it.copy(checkingPayment = false, error = error.message ?: "Unable to refresh payment status.") } },
            )
        }
    }

    private fun pollMpesaStatus(session: CheckoutSession) {
        if (!connectivity.isOnline()) return
        _ui.update { it.copy(checkingPayment = true) }
        viewModelScope.launch {
            repeat(12) {
                delay(5_000)
                val status = checkout.getOrderPaymentStatus(session.orderId).getOrNull()?.paymentStatus.orEmpty()
                if (status.isPaid()) { finishPaidOrder(session.orderId); return@launch }
                if (status.isTerminalFailure()) { markPaymentFailed(status); return@launch }
                _ui.update { it.copy(paymentSession = it.paymentSession?.copy(paymentStatus = status.ifBlank { "PENDING" })) }
            }
            _ui.update { it.copy(checkingPayment = false, paymentMessage = "The M-Pesa request is still pending. Approve it on your phone, then tap Check payment status.") }
        }
    }

    private fun finishPaidOrder(orderId: String) {
        checkout.clearPendingCheckoutKey()
        cart.clear()
        _ui.value = CheckoutUiState(placedOrderNumber = orderId.take(8))
    }

    private fun markPaymentFailed(status: String) {
        checkout.clearPendingCheckoutKey()
        _ui.update {
            it.copy(
                checkingPayment = false,
                paymentSession = null,
                paymentMessage = "Payment was not completed ($status). Your cart is unchanged; you can start checkout again.",
                paymentLaunchId = -1,
            )
        }
    }

    fun errorShown() = _ui.update { it.copy(error = null) }
    fun orderAcknowledged() { _ui.value = CheckoutUiState() }

    private fun fail(message: String) = _ui.update { it.copy(placing = false, checkingPayment = false, error = message) }

    private fun String.isPaid() = equals("SUCCEEDED", ignoreCase = true)
    private fun String.isTerminalFailure() = uppercase() in setOf("FAILED", "CANCELED", "CANCELLED", "REVERSED")
}
