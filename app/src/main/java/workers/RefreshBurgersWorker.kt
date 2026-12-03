package com.example.hotel.workers
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.hotel.repositories.BurgerRepository
import com.example.hotel.repositories.RefreshResult
import com.example.hotel.utils.HotelContainer

class RefreshBurgersWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository: BurgerRepository = HotelContainer.repository
        return when (val result = repository.refreshIfStale()) {
            RefreshResult.Updated,
            RefreshResult.AlreadyFresh,
            RefreshResult.DailyLimitReached -> Result.success()
            is RefreshResult.NetworkFailure -> Result.retry()
            is RefreshResult.HttpFailure -> {
                // Do not blindly retry 429 or server errors: retries can burn the provider quota.
                Result.success()
            }
            is RefreshResult.UnexpectedFailure -> Result.failure()
        }
    }
}
