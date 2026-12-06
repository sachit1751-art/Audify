package com.music.audify.data.storage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheExpiryPolicyTest {
    @Test
    fun expiresOnlyAfterConfiguredAge() {
        val now = 100_000_000L
        assertFalse(isCacheEntryExpired(now - 86_399_999L, now, 86_400_000L))
        assertTrue(isCacheEntryExpired(now - 86_400_000L, now, 86_400_000L))
    }

    @Test
    fun missingFutureAndDisabledTimestampsAreKept() {
        val now = 100_000_000L
        assertFalse(isCacheEntryExpired(null, now, 1L))
        assertFalse(isCacheEntryExpired(0L, now, 1L))
        assertFalse(isCacheEntryExpired(now + 1L, now, 1L))
        assertFalse(isCacheEntryExpired(now - 100L, now, 0L))
    }

    @Test
    fun playbackAndPlayedEntriesAreNeverClassifiedAsDisposable() {
        assertTrue(isDisposableAnalysisCacheEntry(hasAnalysis = true, hasPlayback = false, hasBeenPlayed = false))
        assertFalse(isDisposableAnalysisCacheEntry(hasAnalysis = true, hasPlayback = true, hasBeenPlayed = false))
        assertFalse(isDisposableAnalysisCacheEntry(hasAnalysis = true, hasPlayback = false, hasBeenPlayed = true))
        assertFalse(isDisposableAnalysisCacheEntry(hasAnalysis = false, hasPlayback = false, hasBeenPlayed = false))
    }
}
