package com.example.hotel.utils


import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.hotel.workers.RefreshBurgersWorker
import java.util.concurrent.TimeUnit

class HotelApp : Application() {
    override fun onCreate() {
        super.onCreate()
        HotelContainer.initialize(this)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val dailyRefresh = PeriodicWorkRequestBuilder<RefreshBurgersWorker>(
            24, TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setBackoffCriteria(
                androidx.work.BackoffPolicy.EXPONENTIAL,
                30, TimeUnit.MINUTES
            )
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "daily_burger_refresh",
            ExistingPeriodicWorkPolicy.KEEP,
            dailyRefresh
        )
    }
}
