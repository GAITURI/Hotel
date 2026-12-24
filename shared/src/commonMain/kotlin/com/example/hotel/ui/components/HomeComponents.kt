package com.example.hotel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hotel.domain.Burger
import com.example.hotel.domain.asKsh
import com.example.hotel.platform.RemoteImage
import com.example.hotel.shared.resources.Res
import com.example.hotel.shared.resources.burgerr
import com.example.hotel.shared.resources.meal
import com.example.hotel.ui.theme.HotelColors
import org.jetbrains.compose.resources.painterResource

/** Promo carousel: one page per featured burger (max 3), with page dots. */
@Composable
fun HeroBanner(featured: List<Burger>, onOrderNow: () -> Unit, modifier: Modifier = Modifier) {
    val pageCount = featured.size.coerceIn(1, 3)
    val pager = rememberPagerState(pageCount = { pageCount })
    val fallback = painterResource(Res.drawable.burgerr)

    Box(
        modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(listOf(HotelColors.RedDark, HotelColors.Red))),
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            val burger = featured.getOrNull(page)
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.align(Alignment.CenterEnd).offset(x = 28.dp).size(176.dp)
                        .clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
                ) {
                    RemoteImage(
                        url = burger?.imageUrl,
                        contentDescription = burger?.name,
                        modifier = Modifier.fillMaxSize().padding(10.dp).clip(CircleShape),
                        fallback = fallback,
                    )
                }
                Column(Modifier.align(Alignment.CenterStart).padding(start = 18.dp).width(175.dp)) {
                    Text(
                        "FRESH. BOLD.\nDELIVERED.",
                        color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 26.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        burger?.name ?: "Big flavor. Bold choices.",
                        color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onOrderNow,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = HotelColors.Red),
                        shape = RoundedCornerShape(24.dp),
                    ) { Text("Order Now  \u2192", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                }
            }
        }
        Row(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(pageCount) { i ->
                Box(
                    Modifier.size(6.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.45f)),
                )
            }
        }
    }
}

@Composable
fun PopularPickCard(burger: Burger, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(20.dp), color = HotelColors.Card, shadowElevation = 2.dp, modifier = modifier.width(150.dp)) {
        Column(Modifier.padding(10.dp)) {
            RemoteImage(
                url = burger.imageUrl, contentDescription = burger.name,
                modifier = Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(14.dp)),
                fallback = painterResource(Res.drawable.meal),
            )
            Spacer(Modifier.height(8.dp))
            Text(burger.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(burger.price.asKsh(), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                AddButton(onAdd)
            }
        }
    }
}

/** Design-only for now: there is no rewards backend in the app yet. */
@Composable
fun RewardsBanner(onJoin: () -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(20.dp), color = HotelColors.Card, shadowElevation = 2.dp, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).border(2.dp, HotelColors.Red, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Star, null, tint = HotelColors.Red, modifier = Modifier.size(26.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("HOTEL REWARDS", color = HotelColors.Red, fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text("Earn points with every order and unlock exclusive rewards.", fontSize = 11.sp, color = HotelColors.Muted, lineHeight = 14.sp)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onJoin,
                colors = ButtonDefaults.buttonColors(containerColor = HotelColors.Red, contentColor = Color.White),
                shape = RoundedCornerShape(20.dp),
            ) { Text("Join Now", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }
    }
}

enum class MainTab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Menu("Menu", Icons.Filled.Menu),
    Cart("Cart", Icons.Filled.ShoppingCart),
    Rewards("Rewards", Icons.Filled.Star),
    Profile("Profile", Icons.Filled.Person),
}

/** Floating pill bar with a raised cart button + item-count badge (as in the reference). */
@Composable
fun HotelBottomBar(selected: MainTab, cartCount: Int, onSelect: (MainTab) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 8.dp, top = 22.dp)) {
        Surface(shape = RoundedCornerShape(34.dp), color = HotelColors.Card, shadowElevation = 10.dp, modifier = Modifier.fillMaxWidth().height(68.dp)) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                BarItem(MainTab.Home, selected == MainTab.Home, Modifier.weight(1f)) { onSelect(MainTab.Home) }
                BarItem(MainTab.Menu, selected == MainTab.Menu, Modifier.weight(1f)) { onSelect(MainTab.Menu) }
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    Text(
                        MainTab.Cart.label, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                        color = if (selected == MainTab.Cart) HotelColors.Red else HotelColors.Muted,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                BarItem(MainTab.Rewards, selected == MainTab.Rewards, Modifier.weight(1f)) { onSelect(MainTab.Rewards) }
                BarItem(MainTab.Profile, selected == MainTab.Profile, Modifier.weight(1f)) { onSelect(MainTab.Profile) }
            }
        }
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-20).dp)) {
            Surface(
                onClick = { onSelect(MainTab.Cart) },
                shape = CircleShape, color = HotelColors.Red, shadowElevation = 8.dp,
                modifier = Modifier.size(60.dp).border(4.dp, HotelColors.Card, CircleShape),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.ShoppingCart, "Cart", tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
            if (cartCount > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).size(22.dp)
                        .background(Color.White, CircleShape).padding(2.dp).background(HotelColors.Red, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (cartCount > 99) "99+" else cartCount.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BarItem(tab: MainTab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxSize().clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (selected) HotelColors.Red else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tab.icon, tab.label, tint = if (selected) Color.White else HotelColors.Ink, modifier = Modifier.size(22.dp))
        }
        Text(tab.label, fontSize = 11.sp, color = if (selected) HotelColors.Red else HotelColors.Muted, fontWeight = FontWeight.Medium)
    }
}
