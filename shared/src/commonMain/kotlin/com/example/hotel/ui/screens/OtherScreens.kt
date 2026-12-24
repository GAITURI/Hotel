package com.example.hotel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hotel.ui.components.PrimaryButton
import com.example.hotel.ui.theme.HotelColors

@Composable
fun OrderPlacedScreen(orderNumber: String, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(96.dp).background(HotelColors.Red, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(52.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("Order placed!", fontWeight = FontWeight.Black, fontSize = 26.sp)
        Spacer(Modifier.height(8.dp))
        Text("Order #$orderNumber", color = HotelColors.Muted)
        Text("We're getting it ready for you.", color = HotelColors.Muted)
        Spacer(Modifier.height(32.dp))
        PrimaryButton("Back to home", onDone)
    }
}

/** Design placeholder from the reference's "Rewards" tab; no backend yet. */
@Composable
fun RewardsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().statusBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Star, null, tint = HotelColors.Red, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text("Hotel Rewards", fontWeight = FontWeight.Black, fontSize = 24.sp)
        Spacer(Modifier.height(6.dp))
        Text("Earn points with every order. Coming soon.", color = HotelColors.Muted)
    }
}

@Composable
fun ProfileScreen(email: String?, onSignOut: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().statusBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(88.dp).background(HotelColors.RedTint, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Person, null, tint = HotelColors.Red, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(email ?: "Signed in", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(28.dp))
        OutlinedButton(onClick = onSignOut) { Text("Sign out", color = HotelColors.Red) }
    }
}
