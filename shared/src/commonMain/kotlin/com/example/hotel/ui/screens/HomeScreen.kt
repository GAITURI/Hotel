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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.hotel.domain.Burger
import com.example.hotel.domain.MenuCategory
import com.example.hotel.presentation.MenuUiState
import com.example.hotel.ui.components.CategoryChips
import com.example.hotel.ui.components.CircleIconButton
import com.example.hotel.ui.components.DeliveryPill
import com.example.hotel.ui.components.HeroBanner
import com.example.hotel.ui.components.HotelWordmark
import com.example.hotel.ui.components.LoadingState
import com.example.hotel.ui.components.MessageState
import com.example.hotel.ui.components.PopularPickCard
import com.example.hotel.ui.components.RewardsBanner
import com.example.hotel.ui.components.SectionHeader
import com.example.hotel.ui.theme.HotelColors

@Composable
fun HomeScreen(
    state: MenuUiState,
    onAdd: (Burger) -> Unit,
    onCategory: (MenuCategory) -> Unit,
    onOpenMenu: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenProfile: () -> Unit,
    onRetry: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var address by rememberSaveable { mutableStateOf("") }
    var editingAddress by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            HotelWordmark(Modifier.weight(1f))
            CircleIconButton(Icons.Filled.Notifications, "Notifications", { onMessage("No new notifications") })
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Filled.Person, "Profile", onOpenProfile)
        }

        DeliveryPill(address, onEditAddress = { editingAddress = true }, onSearch = onOpenMenu)
        HeroBanner(state.burgers.take(3), onOrderNow = onOpenMenu)
        CategoryChips(state.category, onCategory)

        SectionHeader("Popular Picks", "View All", onOpenMenu)
        when {
            state.loading -> LoadingState()
            state.error != null -> MessageState(state.error, actionLabel = "Retry", onAction = onRetry, isError = true)
            !state.category.hasMenu -> MessageState("${state.category.label} are coming soon", "For now, try our burgers.")
            else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 6.dp)) {
                items(state.visible.take(10), key = { it.id }) { b -> PopularPickCard(b, onAdd = { onAdd(b) }) }
            }
        }

        RewardsBanner(onJoin = onOpenRewards)
        Spacer(Modifier.height(96.dp)) // clears the floating bottom bar
    }

    if (editingAddress) {
        var draft by rememberSaveable { mutableStateOf(address) }
        AlertDialog(
            onDismissRequest = { editingAddress = false },
            title = { Text("Deliver to") },
            text = { OutlinedTextField(draft, { draft = it }, singleLine = true, label = { Text("Address") }) },
            confirmButton = { TextButton(onClick = { address = draft.trim(); editingAddress = false }) { Text("Save", color = HotelColors.Red) } },
            dismissButton = { TextButton(onClick = { editingAddress = false }) { Text("Cancel") } },
        )
    }
}
