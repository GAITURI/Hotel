package com.example.hotel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hotel.presentation.AuthUiState
import com.example.hotel.ui.components.HotelWordmark
import com.example.hotel.ui.components.PrimaryButton
import com.example.hotel.ui.theme.HotelColors

@Composable
private fun AuthField(
    value: String, onChange: (String) -> Unit, label: String,
    keyboardType: KeyboardType = KeyboardType.Text, password: Boolean = false,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
        visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (password) {
            { TextButton(onClick = { visible = !visible }) { Text(if (visible) "Hide" else "Show", color = HotelColors.Red) } }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = HotelColors.Red, focusedLabelColor = HotelColors.Red, cursorColor = HotelColors.Red,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AuthScaffold(subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        HotelWordmark()
        Text(subtitle, fontWeight = FontWeight.Bold, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
        Surface(shape = RoundedCornerShape(24.dp), color = HotelColors.Card, shadowElevation = 2.dp) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

@Composable
fun LoginScreen(
    state: AuthUiState,
    onLogin: (email: String, password: String) -> Unit,
    onForgotPassword: (email: String) -> Unit,
    onGoToSignup: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showReset by rememberSaveable { mutableStateOf(false) }

    AuthScaffold("Welcome back") {
        AuthField(email, { email = it }, "Email", KeyboardType.Email)
        AuthField(password, { password = it }, "Password", password = true)
        PrimaryButton("Log in", { onLogin(email, password) }, loading = state.loading)
        TextButton(onClick = { showReset = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Forgot password?", color = HotelColors.Red)
        }
        TextButton(onClick = onGoToSignup, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("New here? Create an account", color = HotelColors.Red, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showReset) {
        var resetEmail by rememberSaveable { mutableStateOf(email) }
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset password") },
            text = { AuthField(resetEmail, { resetEmail = it }, "Email", KeyboardType.Email) },
            confirmButton = { TextButton(onClick = { showReset = false; onForgotPassword(resetEmail) }) { Text("Send link", color = HotelColors.Red) } },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun SignupScreen(
    state: AuthUiState,
    onSignup: (email: String, password: String, confirm: String) -> Unit,
    onBackToLogin: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }

    AuthScaffold("Create your account") {
        AuthField(email, { email = it }, "Email", KeyboardType.Email)
        AuthField(password, { password = it }, "Password", password = true)
        AuthField(confirm, { confirm = it }, "Confirm password", password = true)
        PrimaryButton("Sign up", { onSignup(email, password, confirm) }, loading = state.loading)
        TextButton(onClick = onBackToLogin, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Already have an account? Log in", color = HotelColors.Red, fontWeight = FontWeight.SemiBold)
        }
    }
}
