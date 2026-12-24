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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hotel.domain.Burger
import com.example.hotel.domain.CartItem
import com.example.hotel.domain.MenuCategory
import com.example.hotel.domain.asKsh
import com.example.hotel.platform.RemoteImage
import com.example.hotel.presentation.MenuUiState
import com.example.hotel.shared.resources.Res
import com.example.hotel.shared.resources.meal
import com.example.hotel.ui.components.AddButton
import com.example.hotel.ui.components.CategoryChips
import com.example.hotel.ui.components.LoadingState
import com.example.hotel.ui.components.MessageState
import com.example.hotel.ui.components.QuantityStepper
import com.example.hotel.ui.theme.HotelColors
import org.jetbrains.compose.resources.painterResource

@Composable
fun MenuScreen(
    state: MenuUiState,
    cartItems: List<CartItem>,
    onQuery: (String) -> Unit,
    onCategory: (MenuCategory) -> Unit,
    onSetQuantity: (burgerId: Int, quantity: Int) -> Unit,
    onAdd: (Burger) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Menu", fontWeight = FontWeight.Black, fontSize = 26.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.query, onValueChange = onQuery, singleLine = true,
            placeholder = { Text("Search burgers") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = HotelColors.Card, unfocusedContainerColor = HotelColors.Card,
                focusedBorderColor = HotelColors.Red, unfocusedBorderColor = HotelColors.Outline,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        CategoryChips(state.category, onCategory)
        Spacer(Modifier.height(12.dp))

        when {
            state.loading -> LoadingState()
            state.error != null -> MessageState(state.error, actionLabel = "Retry", onAction = onRetry, isError = true)
            !state.category.hasMenu -> MessageState("${state.category.label} are coming soon", "For now, try our burgers.")
            state.visible.isEmpty() -> MessageState("No items match your search")
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 110.dp), // floating bottom bar
            ) {
                items(state.visible, key = { it.id }) { burger ->
                    MenuItemCard(
                        burger,
                        quantity = cartItems.firstOrNull { it.burger.id == burger.id }?.quantity ?: 0,
                        onAdd = { onAdd(burger) },
                        onSetQuantity = { onSetQuantity(burger.id, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuItemCard(burger: Burger, quantity: Int, onAdd: () -> Unit, onSetQuantity: (Int) -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = HotelColors.Card, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteImage(
                url = burger.imageUrl, contentDescription = burger.name,
                modifier = Modifier.size(92.dp).clip(RoundedCornerShape(16.dp)),
                fallback = painterResource(Res.drawable.meal),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(burger.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (burger.description.isNotBlank()) {
                    Text(burger.description, color = HotelColors.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(burger.price.asKsh(), fontWeight = FontWeight.Bold, color = HotelColors.Red, modifier = Modifier.weight(1f))
                    if (quantity == 0) AddButton(onAdd) else QuantityStepper(quantity, onSetQuantity)
                }
            }
        }
    }
}
