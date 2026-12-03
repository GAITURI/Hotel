package com.example.hotel.data.local
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [BurgerEntity::class, ApiQuotaState::class],
    version = 1,
    exportSchema = true
)
abstract class HotelOfflineDatabase : RoomDatabase() {
    abstract fun burgerDao(): BurgerDao
}
