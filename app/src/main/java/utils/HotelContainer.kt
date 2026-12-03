package com.example.hotel.utils

import android.content.Context
import androidx.room.Room
import com.example.hotel.repositories.BurgerRepository
import com.example.hotel.data.local.HotelOfflineDatabase
import utils.RetrofitInstance

object HotelContainer {
    lateinit var database: HotelOfflineDatabase
        private set
    lateinit var repository: BurgerRepository
        private set

    @Synchronized
    fun initialize(context: Context) {
        if (::database.isInitialized) return
        database = Room.databaseBuilder(
            context.applicationContext,
            HotelOfflineDatabase::class.java,
            "hotel_offline.db"
        ).build()
        repository = BurgerRepository(
            api = RetrofitInstance.api,
            dao = database.burgerDao()
        )
    }
}
