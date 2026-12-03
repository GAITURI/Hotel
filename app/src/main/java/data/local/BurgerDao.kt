package com.example.hotel.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class BurgerDao {
    @Query("SELECT * FROM burger_cache ORDER BY name COLLATE NOCASE")
    abstract fun observeBurgers(): Flow<List<BurgerEntity>>

    @Query("SELECT COUNT(*) FROM burger_cache")
    abstract suspend fun getBurgerCount(): Int

    @Upsert
    abstract suspend fun upsertBurgers(items: List<BurgerEntity>)

    @Query("DELETE FROM burger_cache")
    abstract suspend fun deleteAllBurgers()

    @Transaction
    open suspend fun replaceAll(items: List<BurgerEntity>) {
        deleteAllBurgers()
        if (items.isNotEmpty()) upsertBurgers(items)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun ensureQuotaRow(state: ApiQuotaState)

    /** Atomically reserves one of the locally allowed requests for the UTC day. */
    @Query("""
        UPDATE api_quota_state
        SET quotaDateUtc = :todayUtc,
            requestsUsed = CASE WHEN quotaDateUtc != :todayUtc THEN 1 ELSE requestsUsed + 1 END
        WHERE id = 1
          AND (quotaDateUtc != :todayUtc OR requestsUsed < :dailyLimit)
    """)
    abstract suspend fun reserveDailyRequest(todayUtc: String, dailyLimit: Int): Int

    /** Release a reservation only when no HTTP response was received (e.g. no connection). */
    @Query("""
        UPDATE api_quota_state
        SET requestsUsed = CASE WHEN requestsUsed > 0 THEN requestsUsed - 1 ELSE 0 END
        WHERE id = 1 AND quotaDateUtc = :todayUtc
    """)
    abstract suspend fun releaseRequest(todayUtc: String)

    @Query("UPDATE api_quota_state SET lastSuccessfulSync = :syncedAt WHERE id = 1")
    abstract suspend fun markSyncSuccessful(syncedAt: Long)

    @Query("SELECT * FROM api_quota_state WHERE id = 1")
    abstract suspend fun getQuotaState(): ApiQuotaState?
}
