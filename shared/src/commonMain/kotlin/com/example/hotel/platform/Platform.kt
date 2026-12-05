package com.example.hotel.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale

/**
 * Remote image. Android actual = Glide (Compose integration) running on the
 * app's OkHttp client; see androidMain.
 */
@Composable
expect fun RemoteImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallback: Painter? = null,
)

/** System back. Android actual = androidx.activity BackHandler. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
