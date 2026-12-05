package com.example.hotel.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CartTest {
    private val a = Burger(1, "Smokehouse", 6.99, "", null)
    private val b = Burger(2, "Classic", 4.50, "", null)

    @Test fun addingSameBurgerIncrementsQuantity() {
        val cart = Cart()
        cart.add(a); cart.add(a); cart.add(b)
        assertEquals(listOf(2, 1), cart.items.value.map { it.quantity })
        assertEquals(3, cart.items.value.totalQuantity())
    }

    @Test fun totalsAreLineSums() {
        val cart = Cart()
        cart.add(a); cart.add(a); cart.add(b)
        assertEquals(6.99 * 2 + 4.50, cart.items.value.totalPrice(), 1e-9)
    }

    @Test fun zeroQuantityRemovesLine() {
        val cart = Cart()
        cart.add(a); cart.add(b)
        cart.setQuantity(1, 0)
        assertEquals(listOf(2), cart.items.value.map { it.burger.id })
    }

    @Test fun clearEmptiesCart() {
        val cart = Cart(); cart.add(a); cart.clear()
        assertTrue(cart.items.value.isEmpty())
    }

    @Test fun kshFormatting() {
        assertEquals("Ksh 6.99", 6.99.asKsh())
        assertEquals("Ksh 3.50", 3.5.asKsh())
        assertEquals("Ksh 10.00", 10.0.asKsh())
        assertEquals("Ksh 0.05", 0.05.asKsh())
    }
}
