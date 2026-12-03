package com.example.hotel.workers
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.hotel.repositories.BurgerRepository
import com.example.hotel.repositories.RefreshResult
import com.example.hotel.utils.HotelContainer

class RefreshBurgersWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    @RequiresApi(Build.VERSION_CODES.O)
    override suspend fun doWork(): Result {
        val repository: BurgerRepository = HotelContainer.getRepository(applicationContext)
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
