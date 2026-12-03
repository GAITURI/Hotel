package com.example.hotel.repositories

import android.os.Build
import androidx.annotation.RequiresApi
import com.example.hotel.data.local.BurgerDao
import com.example.hotel.data.local.ApiQuotaState
import com.example.hotel.data.local.BurgerEntity
import com.example.hotel.data.local.toEntity
import interfaces.Api
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset

sealed interface RefreshResult {
    data object Updated : RefreshResult
    data object AlreadyFresh : RefreshResult
    data object DailyLimitReached : RefreshResult
    data class HttpFailure(val code: Int) : RefreshResult
    data class NetworkFailure(val cause: IOException) : RefreshResult
    data class UnexpectedFailure(val cause: Throwable) : RefreshResult
}

class BurgerRepository(
    private val api: Api,
    private val dao: BurgerDao,
    private val freshnessMillis: Long = 24 * 60 * 60 * 1000L,
    private val dailyLimit: Int = 6
) {
    private val refreshMutex = Mutex()

    fun observeBurgers() = dao.observeBurgers()

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun refreshIfStale(): RefreshResult = refresh(force = false)

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun forceRefresh(): RefreshResult = refresh(force = true)

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun refresh(force: Boolean): RefreshResult = refreshMutex.withLock {
        dao.ensureQuotaRow(ApiQuotaState())
        val now = System.currentTimeMillis()
        val quotaDate = LocalDate.now(ZoneOffset.UTC).toString()
        val quota = dao.getQuotaState()
        val lastSync = quota?.lastSuccessfulSync

        if (!force && lastSync != null && now - lastSync < freshnessMillis) {
            return@withLock RefreshResult.AlreadyFresh
        }

        if (dao.reserveDailyRequest(quotaDate, dailyLimit) == 0) {
            return@withLock RefreshResult.DailyLimitReached
        }

        try {
            val response = api.getAllBurgers()
            if (!response.isSuccessful) {
                return@withLock RefreshResult.HttpFailure(response.code())
            }
            val remoteItems = response.body()
                ?: return@withLock RefreshResult.UnexpectedFailure(
                    IllegalStateException("Successful API response contained an empty body")
                )
            val entities: List<BurgerEntity> =
                remoteItems.map { it.toEntity(now) }
            dao.replaceAll(entities)
            dao.markSyncSuccessful(now)
            RefreshResult.Updated
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            // No HTTP response: release the local reservation so a temporary offline state
            // does not consume one of the six local request slots.
            dao.releaseRequest(quotaDate)
            RefreshResult.NetworkFailure(error)
        } catch (error: HttpException) {
            RefreshResult.HttpFailure(error.code())
        } catch (error: Throwable) {
            RefreshResult.UnexpectedFailure(error)
        }
    }
}
