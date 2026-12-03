package com.example.hotel.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A per-install safety guard. The API provider/backend remains the authoritative quota owner. */
@Entity(tableName = "api_quota_state")
data class ApiQuotaState(
    @PrimaryKey val id: Int = 1,
    val quotaDateUtc: String = "",
    val requestsUsed: Int = 0,
    val lastSuccessfulSync: Long? = null
)
