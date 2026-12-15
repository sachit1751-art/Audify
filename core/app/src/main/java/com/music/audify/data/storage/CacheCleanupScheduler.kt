package com.music.audify.data.storage

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.audify.data.canvas.CanvasCache
import com.music.audify.data.AppUpdateChecker
import com.music.audify.data.remote.RemoteArtworkStore
import com.music.audify.data.settings.AppSettings
import com.music.audify.playback.AudioCache
import com.music.audify.ui.replay.ReplayClipCache
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Periodically reclaims only disposable cache data; user media is never in scope. */
object CacheCleanupScheduler {
    private const val UNIQUE_WORK = "audify-temporary-cache-cleanup"
    private const val MANUAL_WORK = "audify-manual-temporary-cache-cleanup"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<CacheCleanupWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    /** Queue the same conservative expiry pass on demand; never clears playback or offline data. */
    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<CacheCleanupWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            MANUAL_WORK,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }
}

class CacheCleanupWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (!AppSettings.automaticCacheCleanup.value) return Result.success()
        return try {
            val ageMs = TimeUnit.DAYS.toMillis(AppSettings.automaticCacheCleanupAgeDays.value.toLong())
            if (ageMs <= 0L) return Result.success()
            // The canvas cache is opened during Application startup. AudioCache
            // is deliberately lazy; cleanup skips it until playback has opened it.
            if (!CanvasCache.isReady) return Result.retry()
            CanvasCache.cleanupExpired(ageMs)
            AudioCache.cleanupExpiredAnalysisEntries(ageMs)
            RemoteArtworkStore.cleanupExpired(applicationContext, ageMs)
            ReplayClipCache.cleanupExpired(applicationContext, ageMs)
            AppUpdateChecker.cleanupExpiredCache(applicationContext, ageMs)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.e("CacheCleanup", "Temporary cache cleanup failed; it will retry", error)
            Result.retry()
        }
    }
}
