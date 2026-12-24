package com.example.hotel.data.remote

import com.example.hotel.domain.Burger
import com.example.hotel.domain.BurgerRepository
import kotlinx.coroutines.CancellationException

class RetrofitBurgerRepository(private val api: BurgerApi) : BurgerRepository {
    override suspend fun getBurgers(): Result<List<Burger>> = try {
        Result.success(api.getAllBurgers().mapNotNull { it.toDomain() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
