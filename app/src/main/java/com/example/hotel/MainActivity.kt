package com.example.hotel

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.hotel.domain.PaymentSheetOutcome
import com.example.hotel.ui.HotelApp
import com.stripe.android.PaymentConfiguration

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val publishableKey = BuildConfig.STRIPE_PUBLISHABLE_KEY
        val stripeController = if (publishableKey.isNotBlank()) {
            PaymentConfiguration.init(applicationContext, publishableKey)
            StripePaymentSheetController(this)
        } else null

        val deps = (application as HotelApplication).container.dependencies
        setContent {
            HotelApp(
                deps = deps,
                stripeAvailable = stripeController != null,
                paymentSheetPresenter = { clientSecret, callback ->
                    if (stripeController == null) {
                        callback(PaymentSheetOutcome.Failed, "Stripe is not configured in this Android build.")
                    } else {
                        stripeController.present(clientSecret, callback)
                    }
                },
                openExternalCheckout = { checkoutUrl ->
                    runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(checkoutUrl)))
                    }.onFailure {
                        // The checkout remains pending; the user can return and refresh its status.
                    }
                },
            )
        }
    }
}
