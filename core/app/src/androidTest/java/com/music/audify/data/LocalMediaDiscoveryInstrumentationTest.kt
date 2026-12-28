package com.music.audify.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalMediaDiscoveryInstrumentationTest {

    @Test
    fun metadataCacheSurvivesCacheRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = "content://audify.test/cache/persistence-check"
        val modifiedMillis = 1_800_000_000_123L
        val sizeBytes = 12_345L
        val expected = LocalMediaMetadata(
            title = "Cached title",
            artist = "Cached artist",
            album = "Cached album",
            durationMs = 183_000L,
            trackNumber = 7,
        )

        LocalMediaMetadataCache(context).apply {
            put(uri, modifiedMillis, sizeBytes, expected)
            flush()
        }

        val reloaded = LocalMediaMetadataCache(context).get(uri, modifiedMillis, sizeBytes)
        assertEquals(expected, reloaded)
    }

    @Test
    fun repositoryScanPublishesRuntimeMetrics() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalMediaRepository.getLocalMusicScan(context)

        val metrics = LocalMediaDiscoveryMetrics.snapshot()
        assertTrue("scan duration must be recorded", metrics.scanDurationMs >= 0L)
        assertTrue("heap sampling must be available", metrics.peakObservedHeapBytes > 0L)
        assertTrue("extractor concurrency must never exceed four", metrics.maxConcurrentExtractions <= 4)
    }
}
