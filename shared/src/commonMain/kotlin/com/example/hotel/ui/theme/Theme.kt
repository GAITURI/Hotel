package com.example.hotel.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Palette sampled from the reference screenshot. */
object HotelColors {
    val Cream = Color(0xFFF4EEE8)
    val Card = Color(0xFFFFFFFF)
    val Red = Color(0xFFB81818)
    val RedDark = Color(0xFF7E1010)
    val RedTint = Color(0xFFFBE5DD)
    val Ink = Color(0xFF2B1A17)
    val Muted = Color(0xFF7A6A64)
    val Outline = Color(0xFFE6DCD2)
}

@Composable
fun HotelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = HotelColors.Red,
            onPrimary = Color.White,
            primaryContainer = HotelColors.RedTint,
            onPrimaryContainer = HotelColors.RedDark,
            background = HotelColors.Cream,
            onBackground = HotelColors.Ink,
            surface = HotelColors.Card,
            onSurface = HotelColors.Ink,
            surfaceVariant = HotelColors.Cream,
            onSurfaceVariant = HotelColors.Muted,
            outline = HotelColors.Outline,
        ),
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
