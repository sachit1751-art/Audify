// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.spotify.spotifyHomeCacheIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SpotifyHomeCacheIdentityTest {
    @Test
    fun identityIsStableForOneSessionAndChangesWhenTheAccountChanges() {
        val first = "sp_dc=account-one-secret-cookie"
        val second = "sp_dc=account-two-secret-cookie"

        assertEquals(spotifyHomeCacheIdentity(first), spotifyHomeCacheIdentity(first))
        assertNotEquals(spotifyHomeCacheIdentity(first), spotifyHomeCacheIdentity(second))
        assertNotEquals(spotifyHomeCacheIdentity(""), spotifyHomeCacheIdentity(first))
        assertFalse(spotifyHomeCacheIdentity(first).contains(first))
    }
}
