package com.example.hotel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hotel.domain.AuthRepository
import com.example.hotel.domain.AuthResult
import com.example.hotel.domain.Cart
import com.example.hotel.domain.ConnectivityChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)

class AuthViewModel(
    private val auth: AuthRepository,
    private val connectivity: ConnectivityChecker,
    private val cart: Cart = Cart(),
) : ViewModel() {

    private val _ui = MutableStateFlow(AuthUiState())
    val ui: StateFlow<AuthUiState> = _ui.asStateFlow()

    private val _signedIn = MutableStateFlow(auth.currentUserId != null)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    val email: String? get() = auth.currentUserEmail

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) return fail("Fill in all fields")
        run(offlineCheck = true) {
            when (val r = auth.signIn(email.trim(), password)) {
                AuthResult.Success -> _signedIn.value = true
                is AuthResult.Failure -> fail(r.message)
            }
        }
    }

    fun signUp(email: String, password: String, confirm: String) {
        if (email.isBlank() || password.isBlank() || confirm.isBlank()) return fail("Fill in all fields")
        if (password != confirm) return fail("Passwords do not match")
        run(offlineCheck = true) {
            when (val r = auth.signUp(email.trim(), password)) {
                // Firebase signs the new user in, so go straight to the app.
                AuthResult.Success -> { _ui.update { it.copy(info = "Account created") }; _signedIn.value = true }
                is AuthResult.Failure -> fail(r.message)
            }
        }
    }

    fun resetPassword(email: String) {
        if (email.isBlank()) return fail("Enter your email address")
        run(offlineCheck = true) {
            when (val r = auth.sendPasswordReset(email.trim())) {
                AuthResult.Success -> _ui.update { it.copy(info = "Password reset email sent") }
                is AuthResult.Failure -> fail(r.message)
            }
        }
    }

    fun signOut() {
        auth.signOut()
        cart.clear()
        _signedIn.value = false
    }

    fun messageShown() = _ui.update { it.copy(error = null, info = null) }

    private fun fail(message: String) = _ui.update { it.copy(loading = false, error = message) }

    private fun run(offlineCheck: Boolean, block: suspend () -> Unit) {
        if (offlineCheck && !connectivity.isOnline()) return fail("No internet connection")
        _ui.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            block()
            _ui.update { it.copy(loading = false) }
        }
    }
}
