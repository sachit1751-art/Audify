package com.music.audify.data.sources

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SourceTrackKeysTest {
    @Test
    fun `parses a source backed track key`() {
        assertEquals("config-a" to "track-123", SourceTrackKeys.parse("src:config-a::track-123"))
    }

    @Test
    fun `preserves separators inside the provider track id`() {
        assertEquals("config-a" to "album::track-123", SourceTrackKeys.parse("src:config-a::album::track-123"))
    }

    @Test
    fun `rejects ordinary and malformed track keys`() {
        assertNull(SourceTrackKeys.parse("youtube-video-id"))
        assertNull(SourceTrackKeys.parse("src:config-without-separator"))
        assertNull(SourceTrackKeys.parse("src:::track-only"))
    }
}
