package com.example.hotel.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.hotel.presentation.AuthUiState
import com.example.hotel.ui.theme.HotelTheme

// Previews live in androidMain: Android Studio renders them reliably here, and the
// androidx @Preview (showBackground, name, ...) is allowed. commonMain's @Preview takes no parameters.

private const val PHONE = "spec:width=393dp,height=852dp,dpi=420"

// ---- Login ---------------------------------------------------------------

@Preview(showBackground = true, name = "Login - default")
@Composable
private fun LoginScreenPreview() {
    HotelTheme {
        LoginScreen(state = AuthUiState(), onLogin = { _, _ -> }, onForgotPassword = {}, onGoToSignup = {})
    }
}

@Preview(showBackground = true, device = PHONE, name = "Login - phone")
@Composable
private fun LoginScreenPhonePreview() {
    HotelTheme {
        LoginScreen(state = AuthUiState(), onLogin = { _, _ -> }, onForgotPassword = {}, onGoToSignup = {})
    }
}

@Preview(showBackground = true, device = PHONE, name = "Login - loading")
@Composable
private fun LoginScreenLoadingPreview() {
    HotelTheme {
        LoginScreen(state = AuthUiState(loading = true), onLogin = { _, _ -> }, onForgotPassword = {}, onGoToSignup = {})
    }
}

// ---- Signup --------------------------------------------------------------

@Preview(showBackground = true, name = "Signup - default")
@Composable
private fun SignupScreenPreview() {
    HotelTheme {
        SignupScreen(state = AuthUiState(), onSignup = { _, _, _ -> }, onBackToLogin = {})
    }
}

@Preview(showBackground = true, device = PHONE, name = "Signup - phone")
@Composable
private fun SignupScreenPhonePreview() {
    HotelTheme {
        SignupScreen(state = AuthUiState(), onSignup = { _, _, _ -> }, onBackToLogin = {})
    }
}

@Preview(showBackground = true, device = PHONE, name = "Signup - loading")
@Composable
private fun SignupScreenLoadingPreview() {
    HotelTheme {
        SignupScreen(state = AuthUiState(loading = true), onSignup = { _, _, _ -> }, onBackToLogin = {})
    }
}