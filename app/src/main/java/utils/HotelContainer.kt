package com.example.hotel.utils

import android.content.Context
import com.example.hotel.data.local.HotelOfflineDatabase
import com.example.hotel.repositories.BurgerRepository
import utils.RetrofitInstance

object HotelContainer {

    @Volatile
    private var instance: BurgerRepository? = null

    fun getRepository(context: Context): BurgerRepository {

        return instance ?: synchronized(this) {

            instance ?: run {

                val database = HotelOfflineDatabase.getDatabase(
                    context.applicationContext
                )

                BurgerRepository(
                    api = RetrofitInstance.api,
                    dao = database.burgerDao()
                ).also {
                    instance = it
                }
            }
        }
    }
}