package com.example.hotel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hotel.domain.Burger
import com.example.hotel.domain.BurgerRepository
import com.example.hotel.domain.Cart
import com.example.hotel.domain.CartItem
import com.example.hotel.domain.MenuCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MenuUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val burgers: List<Burger> = emptyList(),
    val query: String = "",
    val category: MenuCategory = MenuCategory.Featured,
) {
    val visible: List<Burger>
        get() = if (!category.hasMenu) emptyList() else burgers.filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
        }
}

/** Shared by the Home and Menu tabs. */
class MenuViewModel(
    private val repository: BurgerRepository,
    private val cart: Cart,
) : ViewModel() {

    private val _ui = MutableStateFlow(MenuUiState())
    val ui: StateFlow<MenuUiState> = _ui.asStateFlow()
    val cartItems: StateFlow<List<CartItem>> = cart.items

    init { load() }

    fun load() {
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repository.getBurgers().fold(
                onSuccess = { list -> _ui.update { it.copy(loading = false, burgers = list) } },
                onFailure = {
                    _ui.update { s ->
                        s.copy(loading = false, error = "Couldn't load the menu. Check your connection and try again.")
                    }
                },
            )
        }
    }

    fun onQuery(q: String) = _ui.update { it.copy(query = q) }
    fun onCategory(c: MenuCategory) = _ui.update { it.copy(category = c) }

    fun add(burger: Burger) = cart.add(burger)
    fun setQuantity(burgerId: Int, quantity: Int) = cart.setQuantity(burgerId, quantity)
}
