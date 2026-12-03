package com.example.hotel.data.local
import androidx.room.Entity
import androidx.room.PrimaryKey
import data.Burgers
import data.ImageSize

@Entity(tableName = "burger_cache")
data class BurgerEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val price: Double,
    val description: String,
    val imageUrl: String?,
    val cachedAt: Long
)

fun Burgers.toEntity(now: Long = System.currentTimeMillis()) = BurgerEntity(
    id = id,
    name = name ?: "Unknown burger",
    price = price ?: 0.0,
    description = description ?: "No description available",
    imageUrl = images?.firstOrNull()?.sm,
    cachedAt = now
)

fun BurgerEntity.toDomain() = Burgers(
    id = id,
    name = name,
    price = price,
    images = imageUrl?.let { listOf(ImageSize(sm = it)) } ?: emptyList(),
    description = description
)
