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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hotel.domain.CartItem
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

@Composable
fun CartScreen(
    items: List<CartItem>,
    checkout: CheckoutUiState,
    onSetQuantity: (burgerId: Int, quantity: Int) -> Unit,
    onRemove: (burgerId: Int) -> Unit,
    onPlaceOrder: () -> Unit,
    onBrowseMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<CartItem?>(null) }

    Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Your Cart", fontWeight = FontWeight.Black, fontSize = 26.sp)
        Spacer(Modifier.height(12.dp))

        if (items.isEmpty()) {
            MessageState("Your cart is empty", "Add something tasty from the menu.", "Browse menu", onBrowseMenu)
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                items(items, key = { it.burger.id }) { item ->
                    CartRow(item, onSetQuantity = { onSetQuantity(item.burger.id, it) }, onDelete = { pendingDelete = item })
                }
            }
            Surface(shape = RoundedCornerShape(24.dp), color = HotelColors.Card, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row {
                        Text("Items (${items.totalQuantity()})", color = HotelColors.Muted, modifier = Modifier.weight(1f))
                        Text(items.totalPrice().asKsh(), fontWeight = FontWeight.SemiBold)
                    }
                    Row {
                        Text("Total", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(items.totalPrice().asKsh(), fontWeight = FontWeight.Black, color = HotelColors.Red, fontSize = 18.sp)
                    }
                    PrimaryButton("Place order", onPlaceOrder, loading = checkout.placing)
                }
            }
            Spacer(Modifier.height(112.dp)) // floating bottom bar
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
private fun CartRow(item: CartItem, onSetQuantity: (Int) -> Unit, onDelete: () -> Unit) {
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
                Text(item.burger.price.asKsh() + " each", color = HotelColors.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuantityStepper(item.quantity, onSetQuantity)
                    Spacer(Modifier.weight(1f))
                    Text(item.lineTotal.asKsh(), fontWeight = FontWeight.Bold)
                }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Remove ${item.burger.name}", tint = HotelColors.Muted) }
        }
    }
}
