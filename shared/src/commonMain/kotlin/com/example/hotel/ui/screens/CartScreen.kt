package com.example.hotel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hotel.domain.CartItem
import com.example.hotel.domain.PaymentMethod
import com.example.hotel.domain.asKsh
import com.example.hotel.domain.totalPrice
import com.example.hotel.domain.totalQuantity
import com.example.hotel.platform.RemoteImage
import com.example.hotel.presentation.CheckoutUiState
import com.example.hotel.shared.resources.Res
import com.example.hotel.shared.resources.meal
import com.example.hotel.ui.components.MessageState
import com.example.hotel.ui.components.PrimaryButton
import com.example.hotel.ui.components.QuantityStepper
import com.example.hotel.ui.theme.HotelColors
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.hotel.domain.Burger
import com.example.hotel.ui.theme.HotelTheme
@Composable
fun CartScreen(
    items: List<CartItem>,
    checkout: CheckoutUiState,
    customerEmail: String,
    stripeAvailable: Boolean,
    onSetQuantity: (burgerId: Int, quantity: Int) -> Unit,
    onRemove: (burgerId: Int) -> Unit,
    onSelectPaymentMethod: (PaymentMethod) -> Unit,
    onMpesaPhoneChange: (String) -> Unit,
    onPlaceOrder: (customerEmail: String) -> Unit,
    onCheckPaymentStatus: () -> Unit,
    onBrowseMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<CartItem?>(null) }
    val session = checkout.paymentSession
    val paymentPending = session != null

    Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Your Cart", fontWeight = FontWeight.Black, fontSize = 26.sp)
        Spacer(Modifier.height(12.dp))

        if (items.isEmpty() && session == null) {
            MessageState("Your cart is empty", "Add something tasty from the menu.", "Browse menu", onBrowseMenu)
        } else {
            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 18.dp),
            ) {
                items(items, key = { it.burger.id }) { item ->
                    CartRow(
                        item = item,
                        editable = !paymentPending,
                        showPrice = !paymentPending,
                        onSetQuantity = { onSetQuantity(item.burger.id, it) },
                        onDelete = { pendingDelete = item },
                    )
                }

                if (!paymentPending) {
                    item {
                        Text("Payment method", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Spacer(Modifier.height(4.dp))
                        PaymentMethodRow(
                            title = "M-Pesa",
                            subtitle = "Receive an STK Push on your Kenyan phone number",
                            selected = checkout.selectedMethod == PaymentMethod.MPESA,
                            onClick = { onSelectPaymentMethod(PaymentMethod.MPESA) },
                        )
                        PaymentMethodRow(
                            title = "Debit / credit card · Paystack",
                            subtitle = "Continue to Paystack's secure checkout page",
                            selected = checkout.selectedMethod == PaymentMethod.PAYSTACK_CARD,
                            onClick = { onSelectPaymentMethod(PaymentMethod.PAYSTACK_CARD) },
                        )
                        if (stripeAvailable) {
                            PaymentMethodRow(
                                title = "Debit / credit card · Stripe",
                                subtitle = "Use Stripe PaymentSheet (only where your Stripe account is eligible)",
                                selected = checkout.selectedMethod == PaymentMethod.STRIPE_CARD,
                                onClick = { onSelectPaymentMethod(PaymentMethod.STRIPE_CARD) },
                            )
                        }
                        if (checkout.selectedMethod == PaymentMethod.MPESA) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = checkout.mpesaPhone,
                                onValueChange = onMpesaPhoneChange,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("M-Pesa phone number") },
                                placeholder = { Text("0712345678") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(14.dp),
                            )
                            Text("We will send a payment request to this number. Never share your M-Pesa PIN.", color = HotelColors.Muted, fontSize = 12.sp)
                        }
                        Text("Receipt email: ${customerEmail.ifBlank { "Add an email to your account" }}", color = HotelColors.Muted, fontSize = 12.sp)
                    }
                }

                if (session != null) {
                    item { PaymentStatusPanel(checkout, onCheckPaymentStatus) }
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = HotelColors.Card,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row {
                        Text("Items (${items.totalQuantity()})", color = HotelColors.Muted, modifier = Modifier.weight(1f))
                        if (session == null) Text(items.totalPrice().asKsh(), fontWeight = FontWeight.SemiBold)
                    }
                    Row {
                        Text(if (session == null) "Estimated total" else "Server-calculated total", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        val totalLabel = if (session == null) items.totalPrice().asKsh() else session.amountMinor.asCurrency(session.currency)
                        Text(totalLabel, fontWeight = FontWeight.Black, color = HotelColors.Red, fontSize = 18.sp)
                    }
                    if (session == null) {
                        PrimaryButton(
                            "Continue to payment",
                            { onPlaceOrder(customerEmail) },
                            loading = checkout.placing,
                        )
                    } else {
                        PrimaryButton(
                            if (checkout.checkingPayment) "Checking payment…" else "Check payment status",
                            onCheckPaymentStatus,
                            loading = checkout.checkingPayment || checkout.paymentSheetOpen,
                        )
                    }
                    checkout.paymentMessage?.let { Text(it, color = HotelColors.Muted, fontSize = 12.sp) }
                    checkout.error?.let { Text(it, color = HotelColors.Red, fontSize = 12.sp) }
                }
            }
            Spacer(Modifier.height(108.dp))
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove item") },
            text = { Text("Remove ${item.burger.name} from your cart?") },
            confirmButton = { TextButton(onClick = { onRemove(item.burger.id); pendingDelete = null }) { Text("Remove", color = HotelColors.Red) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PaymentMethodRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) HotelColors.Card else HotelColors.Cream,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) HotelColors.Red else HotelColors.Muted.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick)
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = HotelColors.Muted, fontSize = 11.sp)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun PaymentStatusPanel(checkout: CheckoutUiState, onCheckPaymentStatus: () -> Unit) {
    val session = checkout.paymentSession ?: return
    Surface(shape = RoundedCornerShape(20.dp), color = HotelColors.Card, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (session.provider == "paystack" && session.checkoutUrl == null) "Approve your M-Pesa payment" else "Payment awaiting confirmation",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
            Text(
                session.paymentInstruction ?: if (session.checkoutUrl == null) "Check your phone for the M-Pesa STK prompt and enter your M-Pesa PIN there." else "Complete the payment in the secure provider checkout, then return to this app.",
                color = HotelColors.Muted,
            )
            session.providerReference?.let { Text("Payment reference: $it", fontSize = 11.sp, color = HotelColors.Muted) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (checkout.checkingPayment) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("Status: ${session.paymentStatus}", fontWeight = FontWeight.SemiBold)
            }
            Text("Your cart is kept until the server confirms successful payment.", color = HotelColors.Muted, fontSize = 12.sp)
            TextButton(onClick = onCheckPaymentStatus, enabled = !checkout.checkingPayment) {
                Text("I have completed payment — check status", color = HotelColors.Red)
            }
        }
    }
}

private fun Long.asCurrency(currency: String): String {
    val major = this / 100
    val minor = (this % 100).toString().padStart(2, '0')
    return if (currency.equals("KES", ignoreCase = true)) "Ksh $major.$minor" else "${currency.uppercase()} $major.$minor"
}

@Composable
private fun CartRow(item: CartItem, editable: Boolean, showPrice: Boolean, onSetQuantity: (Int) -> Unit, onDelete: () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = HotelColors.Card, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteImage(
                url = item.burger.imageUrl, contentDescription = item.burger.name,
                modifier = Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)),
                fallback = painterResource(Res.drawable.meal),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.burger.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showPrice) Text(item.burger.price.asKsh() + " each", color = HotelColors.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (editable) QuantityStepper(item.quantity, onSetQuantity) else Text("Qty ${item.quantity}", color = HotelColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    if (showPrice) Text(item.lineTotal.asKsh(), fontWeight = FontWeight.Bold)
                }
            }
            if (editable) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Remove ${item.burger.name}", tint = HotelColors.Muted) }
        }
    }
}


@Preview(showBackground = true, name = "Empty Cart")
@Composable
fun CartScreenEmptyPreview() {
    HotelTheme {
        CartScreen(
            items = emptyList(),
            checkout = CheckoutUiState(),
            customerEmail = "user@example.com",
            stripeAvailable = true,
            onSetQuantity = { _, _ -> },
            onRemove = { _ -> },
            onSelectPaymentMethod = {},
            onMpesaPhoneChange = {},
            onPlaceOrder = {},
            onCheckPaymentStatus = {},
            onBrowseMenu = {}
        )
    }
}

@Preview(showBackground = true, name = "Cart with Items")
@Composable
fun CartScreenContentPreview() {
    val mockItems = listOf(
        CartItem(
            burger = Burger(id = 1, name = "Cheese Burger", price = 850.0, imageUrl = "", description = ""),
            quantity = 2
        ),
        CartItem(
            burger = Burger(id = 2, name = "Veggie Delight", price = 700.0, imageUrl = "", description = ""),
            quantity = 1
        )
    )

    HotelTheme {
        CartScreen(
            items = mockItems,
            checkout = CheckoutUiState(
                selectedMethod = PaymentMethod.MPESA,
                mpesaPhone = "0712345678"
            ),
            customerEmail = "customer@hotel.com",
            stripeAvailable = true,
            onSetQuantity = { _, _ -> },
            onRemove = { _ -> },
            onSelectPaymentMethod = {},
            onMpesaPhoneChange = {},
            onPlaceOrder = {},
            onCheckPaymentStatus = {},
            onBrowseMenu = {}
        )
    }
}

@Preview(showBackground = true, name = "Payment Pending State")
@Composable
fun CartScreenPaymentPendingPreview() {
    HotelTheme {
        CartScreen(
            items = listOf(
                CartItem(Burger(1, "Cheese Burger", 850.0, "", ""), 1)
            ),
            checkout = CheckoutUiState(
                // Mocking a payment session
                paymentSession = com.example
                    .hotel
                    .domain
                    .PaymentSession(
                        id = "ref_123",
                        amountMinor = 85000,
                        currency = "KES",
                        provider = "mpesa",
                        paymentStatus = "PENDING"
                    ),
                checkingPayment = true
            ),
            customerEmail = "user@example.com",
            stripeAvailable = false,
            onSetQuantity = { _, _ -> },
            onRemove = { _ -> },
            onSelectPaymentMethod = {},
            onMpesaPhoneChange = {},
            onPlaceOrder = {},
            onCheckPaymentStatus = {},
            onBrowseMenu = {}
        )
    }
}
