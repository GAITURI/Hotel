package com.example.hotel.data.local
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Room persistence model for cart rows; keep the Parcelable CartItem UI/navigation model separate. */
@Entity(tableName = "cart_items")
data class CartEntity(
    @PrimaryKey val productId: Int,
    val name: String,
    val price: Double,
    val imageUrl: String?,
    val quantity: Int
)
