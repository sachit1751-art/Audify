package com.music.audify.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMediaDiscoveryRuntimeTest {

    @Test
    fun metadataCacheIdentityChangesWhenFileStateChanges() {
        val original = localMediaMetadataCacheIdentity("content://provider/document/track", 1_800_000_000_123, 8_192)
        assertEquals(
            original,
            localMediaMetadataCacheIdentity("content://provider/document/track", 1_800_000_000_123, 8_192),
        )
        assertNotEquals(original, localMediaMetadataCacheIdentity("content://provider/document/track", 1_800_000_000_124, 8_192))
        assertNotEquals(original, localMediaMetadataCacheIdentity("content://provider/document/track", 1_800_000_000_123, 8_193))
        assertNotEquals(original, localMediaMetadataCacheIdentity("content://provider/document/replaced", 1_800_000_000_123, 8_192))
        assertNull(localMediaMetadataCacheIdentity("content://provider/document/track", null, 8_192))
    }

    @Test
    fun mediaStorePathQueriesStayBoundedAcrossRepresentativeLibrarySizes() {
        val sizes = listOf(1, 50, 250, 300, 301, 1_000, 5_000)
        val expectedQueries = listOf(1, 1, 1, 1, 2, 4, 17)
        sizes.zip(expectedQueries).forEach { (size, expected) ->
            val batches = localMediaPathBatches(List(size) { "/storage/emulated/0/Music/$it.mp3" })
            assertEquals("library size=$size", expected, batches.size)
            assertTrue(batches.all { it.size <= 300 })
            assertEquals(size, batches.sumOf { it.size })
        }
    }

    @Test
    fun metricsCaptureCacheHitsAndBoundedMetadataConcurrency() {
        LocalMediaDiscoveryMetrics.beginScan()
        LocalMediaDiscoveryMetrics.recordProviderQuery()
        LocalMediaDiscoveryMetrics.recordMetadataExtraction()
        LocalMediaDiscoveryMetrics.recordCacheHit()
        repeat(4) { LocalMediaDiscoveryMetrics.extractionStarted() }
        repeat(4) { LocalMediaDiscoveryMetrics.extractionFinished() }
        LocalMediaDiscoveryMetrics.finishScan(System.nanoTime())

        val snapshot = LocalMediaDiscoveryMetrics.snapshot()
        assertEquals(1L, snapshot.providerQueries)
        assertEquals(1L, snapshot.metadataExtractions)
        assertEquals(1L, snapshot.cacheHits)
        assertEquals(4, snapshot.maxConcurrentExtractions)
        assertEquals(0.5, snapshot.cacheHitRate, 0.0001)
        assertTrue(snapshot.peakObservedHeapBytes > 0)
    }
}
