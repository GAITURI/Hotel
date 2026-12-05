package com.example.hotel.domain

import kotlin.math.roundToLong

/** A menu item. Mapped from the Retrofit DTO in :app, so :shared never sees Gson/Retrofit types. */
data class Burger(
    val id: Int,
    val name: String,
    val price: Double,
    val description: String,
    /** Small image URL (the API's `images[0].sm`), loaded through Glide on Android. */
    val imageUrl: String?,
)

data class CartItem(val burger: Burger, val quantity: Int = 1) {
    val lineTotal: Double get() = burger.price * quantity
}

fun List<CartItem>.totalQuantity(): Int = sumOf { it.quantity }
fun List<CartItem>.totalPrice(): Double = sumOf { it.lineTotal }

/** "Ksh 1234.50" - no String.format so it works in commonMain. */
fun Double.asKsh(): String {
    val cents = (this * 100).roundToLong()
    return "Ksh ${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
}

/** Categories from the old Booking screen. Only burgers are backed by the API today. */
enum class MenuCategory(val label: String, val emoji: String, val hasMenu: Boolean) {
    Featured("Featured", "⭐", true),
    Burgers("Burgers", "🍔", true),
    MeatJoints("Meat Joints", "🥩", false),
    Pizza("Pizza", "🍕", false),
    Drinks("Drinks", "🥤", false),
    Cuisines("Cuisines", "🍽️", false),
    Delivery("Delivery", "🛵", false),
}
