package com.music.audify.data

import com.music.audify.ui.networkRetryDelayMs
import com.music.audify.ui.NETWORK_RECOVERY_MAX_ATTEMPTS
import com.music.audify.ui.shouldRecoverOnNetworkTransition
import com.music.audify.ui.isRetryableHttpStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkConnectivityTest {
    @Test
    fun onlineRequiresAnActiveValidatedInternetRoute() {
        assertFalse(NetworkConnectivity.Status().isOnline)
        assertFalse(NetworkConnectivity.Status(hasNetwork = true).isOnline)
        assertFalse(NetworkConnectivity.Status(hasNetwork = true, hasInternet = true).isOnline)
        assertTrue(
            NetworkConnectivity.Status(
                hasNetwork = true,
                hasInternet = true,
                validated = true,
            ).isOnline,
        )
    }

    @Test
    fun meteringDoesNotChangeReachability() {
        val unmetered = NetworkConnectivity.Status(true, true, true, false)
        val metered = NetworkConnectivity.Status(true, true, true, true)
        assertTrue(unmetered.isOnline)
        assertTrue(metered.isOnline)
    }

    @Test
    fun retryDelayGrowsExponentiallyAndIsBounded() {
        assertEquals(1_000L, networkRetryDelayMs(0, 0.5))
        assertEquals(2_000L, networkRetryDelayMs(1, 0.5))
        assertEquals(4_000L, networkRetryDelayMs(2, 0.5))
        assertEquals(8_000L, networkRetryDelayMs(3, 0.5))
        assertEquals(16_000L, networkRetryDelayMs(4, 0.5))
        assertEquals(16_000L, networkRetryDelayMs(9, 0.5))
        assertEquals(800L, networkRetryDelayMs(0, 0.0))
        assertEquals(1_200L, networkRetryDelayMs(0, 1.0))
        assertTrue(networkRetryDelayMs(4, 1.0) <= 20_000L)
        assertEquals(5, NETWORK_RECOVERY_MAX_ATTEMPTS)
    }

    @Test
    fun recoveryRunsOnlyWhenValidatedConnectivityReturns() {
        assertFalse(shouldRecoverOnNetworkTransition(false, false))
        assertTrue(shouldRecoverOnNetworkTransition(false, true))
        assertFalse(shouldRecoverOnNetworkTransition(true, true))
        assertFalse(shouldRecoverOnNetworkTransition(true, false))
    }

    @Test
    fun authenticationAndPermanentClientErrorsAreNotRetried() {
        assertFalse(isRetryableHttpStatus(400))
        assertFalse(isRetryableHttpStatus(401))
        assertFalse(isRetryableHttpStatus(403))
        assertFalse(isRetryableHttpStatus(404))
        assertTrue(isRetryableHttpStatus(408))
        assertTrue(isRetryableHttpStatus(425))
        assertTrue(isRetryableHttpStatus(429))
        assertTrue(isRetryableHttpStatus(500))
        assertTrue(isRetryableHttpStatus(null))
    }
}
