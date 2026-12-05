package com.example.hotel.platform

import androidx.compose.runtime.Composable

/** System back. Android actual = androidx.activity BackHandler. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

// Stage 2 adds: expect fun RemoteImage(...)  (Android actual = Glide).
