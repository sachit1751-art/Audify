// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.playlist

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.audify.data.settings.AppSettings
import com.music.audify.data.spotify.LocalPlaylist
import com.music.audify.data.spotify.LocalPlaylistStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Refreshes generated smart playlists once per day without running work on the UI thread. */
class SmartPlaylistRefreshWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val definitions = SmartPlaylistStore.definitions.value
            if (definitions.isEmpty()) return@withContext Result.success()
            val candidates = SmartPlaylistRepository.loadCandidates(applicationContext)
            val results = SmartPlaylistRepository.evaluateAll(candidates)
            LocalPlaylistStore.syncSmartPlaylists(
                definitions.map { definition ->
                    LocalPlaylist(
                        id = SmartPlaylistRepository.snapshotPlaylistId(definition),
                        title = definition.title,
                        songs = results[definition.id].orEmpty(),
                    )
                },
            )
            if (AppSettings.syncSmartPlaylistsToYouTubeMusic.value) AppSettings.enqueueSmartPlaylistSync()
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("Audify", "Smart Playlist background refresh failed; WorkManager will retry", error)
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "audify_smart_playlist_refresh"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SmartPlaylistRefreshWorker>(1, TimeUnit.DAYS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
