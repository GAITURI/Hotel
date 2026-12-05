package com.example.hotel.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-memory cart (same behaviour as the old MealCart/CheckOut flow). */
class Cart {
    private val _items = MutableStateFlow<List<CartItem>>(emptyList())
    val items: StateFlow<List<CartItem>> = _items.asStateFlow()

    fun add(burger: Burger) = _items.update { list ->
        if (list.any { it.burger.id == burger.id }) {
            list.map { if (it.burger.id == burger.id) it.copy(quantity = it.quantity + 1) else it }
        } else {
            list + CartItem(burger)
        }
    }

    /** quantity <= 0 removes the line. */
    fun setQuantity(burgerId: Int, quantity: Int) = _items.update { list ->
        if (quantity <= 0) list.filterNot { it.burger.id == burgerId }
        else list.map { if (it.burger.id == burgerId) it.copy(quantity = quantity) else it }
    }

    fun remove(burgerId: Int) = _items.update { list -> list.filterNot { it.burger.id == burgerId } }

    fun clear() { _items.value = emptyList() }
}
