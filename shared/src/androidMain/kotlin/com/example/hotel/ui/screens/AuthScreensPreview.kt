package com.example.hotel.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.hotel.presentation.AuthUiState
import com.example.hotel.ui.theme.HotelTheme

// Previews live in androidMain: Android Studio renders them reliably here, and the
// androidx @Preview (showBackground, name, ...) is allowed. commonMain's @Preview takes no parameters.

@Preview(showBackground = true, name = "Login Screen")
@Composable
private fun LoginScreenPreview() {
    HotelTheme {
        LoginScreen(state = AuthUiState(), onLogin = { _, _ -> }, onForgotPassword = {}, onGoToSignup = {})
    }
}

@Preview(showBackground = true, name = "Signup Screen")
@Composable
private fun SignupScreenPreview() {
    HotelTheme {
        SignupScreen(state = AuthUiState(), onSignup = { _, _, _ -> }, onBackToLogin = {})
    }
}
