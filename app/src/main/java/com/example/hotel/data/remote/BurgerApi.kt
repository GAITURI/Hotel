package com.example.hotel.data.remote

import com.example.hotel.domain.Burger
import retrofit2.http.GET

interface BurgerApi {
    @GET(".")
    suspend fun getAllBurgers(): List<BurgerDto>
}

/** Gson DTOs: every field nullable because Gson bypasses Kotlin null-safety. */
data class BurgerDto(
    val id: Int?,
    val name: String?,
    val price: Double?,
    val description: String?,
    val images: List<ImageDto>?,
)

data class ImageDto(val sm: String?)

fun BurgerDto.toDomain(): Burger? {
    val id = id ?: return null
    return Burger(
        id = id,
        name = name ?: "Unknown burger",
        price = price ?: 0.0,
        description = description.orEmpty(),
        imageUrl = images?.firstOrNull()?.sm,
    )
}
