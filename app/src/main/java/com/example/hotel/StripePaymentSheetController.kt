
package com.example.hotel

import androidx.activity.ComponentActivity
import com.example.hotel.domain.PaymentSheetOutcome
import com.stripe.android.paymentsheet.PaymentSheet
import com.stripe.android.paymentsheet.PaymentSheetResult

class StripePaymentSheetController(
    activity: ComponentActivity
) {

    private var pendingCallback:
            ((PaymentSheetOutcome, String?) -> Unit)? = null

    private val paymentSheet: PaymentSheet =
        PaymentSheet.Builder(::handlePaymentSheetResult)
            .build(activity)

    fun present(
        clientSecret: String,
        callback: (PaymentSheetOutcome, String?) -> Unit
    ) {
        if (clientSecret.isBlank()) {
            callback(
                PaymentSheetOutcome.Failed,
                "The Stripe PaymentIntent client secret is missing."
            )
            return
        }

        if (pendingCallback != null) {
            callback(
                PaymentSheetOutcome.Failed,
                "A Stripe payment session is already active."
            )
            return
        }

        pendingCallback = callback

        try {
            val configuration = PaymentSheet.Configuration.Builder(
                merchantDisplayName = "Hotel"
            ).build()

            paymentSheet.presentWithPaymentIntent(
                paymentIntentClientSecret = clientSecret,
                configuration = configuration
            )
        } catch (exception: Exception) {
            pendingCallback = null

            callback(
                PaymentSheetOutcome.Failed,
                exception.localizedMessage ?: "Unable to open Stripe checkout."
            )
        }
    }

    private fun handlePaymentSheetResult(
        result: PaymentSheetResult
    ) {
        val callback = pendingCallback ?: return
        pendingCallback = null

        when (result) {
            is PaymentSheetResult.Completed -> {
                callback(PaymentSheetOutcome.Completed, null)
            }

            is PaymentSheetResult.Canceled -> {
                callback(PaymentSheetOutcome.Canceled, null)
            }

            is PaymentSheetResult.Failed -> {
                callback(
                    PaymentSheetOutcome.Failed,
                    result.error.localizedMessage
                        ?: "Stripe payment failed."
                )
            }
        }
    }
}
