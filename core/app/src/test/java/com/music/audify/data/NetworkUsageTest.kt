package com.music.audify.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkUsageTest {
    @Test
    fun totalsOnlyWhenBothUidCountersAreAvailable() {
        val measured = NetworkUsageSnapshot(receivedBytes = 120L, sentBytes = 80L, sampledAtMs = 1L)
        assertTrue(measured.isSupported)
        assertEquals(200L, measured.totalBytes)

        val unsupported = NetworkUsageSnapshot(receivedBytes = null, sentBytes = 80L, sampledAtMs = 1L)
        assertFalse(unsupported.isSupported)
        assertNull(unsupported.totalBytes)
    }

    @Test
    fun byteFormattingUsesStableUnits() {
        assertEquals("999 B", formatNetworkBytes(999L, java.util.Locale.US))
        assertEquals("1.0 KB", formatNetworkBytes(1_000L, java.util.Locale.US))
        assertEquals("1.0 MB", formatNetworkBytes(1_000_000L, java.util.Locale.US))
        assertEquals("—", formatNetworkBytes(null, java.util.Locale.US))
    }
}
