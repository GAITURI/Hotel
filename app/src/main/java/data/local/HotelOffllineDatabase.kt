package com.example.hotel.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [BurgerEntity::class, ApiQuotaState::class],
    version = 1,
    exportSchema = true
)
abstract class HotelOfflineDatabase : RoomDatabase() {

    abstract fun burgerDao(): BurgerDao

    companion object {

        @Volatile
        private var INSTANCE: HotelOfflineDatabase? = null

        fun getDatabase(context: Context): HotelOfflineDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HotelOfflineDatabase::class.java,
                    "hotel_offline_database"
                ).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}