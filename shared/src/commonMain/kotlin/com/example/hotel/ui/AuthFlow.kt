package com.example.hotel.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.hotel.domain.AuthRepository
import com.example.hotel.domain.ConnectivityChecker
import com.example.hotel.platform.PlatformBackHandler
import com.example.hotel.presentation.AuthViewModel
import com.example.hotel.ui.screens.LoginScreen
import com.example.hotel.ui.screens.SignupScreen
import com.example.hotel.ui.theme.HotelColors
import com.example.hotel.ui.theme.HotelTheme

private enum class AuthRoute { Login, Signup }

/**
 * Login + Signup + forgot-password, self-contained. The host (an Activity today) only supplies
 * the platform adapters and decides where to go once the user is signed in.
 */
@Composable
fun AuthFlow(auth: AuthRepository, connectivity: ConnectivityChecker, onSignedIn: () -> Unit) {
    HotelTheme {
        val vm: AuthViewModel = viewModel { AuthViewModel(auth, connectivity) }
        val state by vm.ui.collectAsState()
        val signedIn by vm.signedIn.collectAsState()
        var route by rememberSaveable { mutableStateOf(AuthRoute.Login) }
        val snackbar = remember { SnackbarHostState() }

        LaunchedEffect(state.error, state.info) {
            val msg = state.error ?: state.info
            if (msg != null) { snackbar.showSnackbar(msg); vm.messageShown() }
        }
        LaunchedEffect(signedIn) { if (signedIn) onSignedIn() }

        Scaffold(
            containerColor = HotelColors.Cream,
            contentWindowInsets = WindowInsets(0), // screens apply their own insets
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (route) {
                    AuthRoute.Login -> LoginScreen(
                        state = state,
                        onLogin = vm::signIn,
                        onForgotPassword = vm::resetPassword,
                        onGoToSignup = { route = AuthRoute.Signup },
                    )
                    AuthRoute.Signup -> {
                        PlatformBackHandler(true) { route = AuthRoute.Login }
                        SignupScreen(state, vm::signUp, onBackToLogin = { route = AuthRoute.Login })
                    }
                }
            }
        }
    }
}
