package com.music.audify.playback.dsd

import org.junit.Assert.assertEquals
import org.junit.Test

class DsdExtractorTextTest {
    private val extractor = DsdExtractor()

    @Test
    fun decodesUtf8DffMetadataWithoutLosingScripts() {
        val title = "東京の音楽 — नमस्ते"

        assertEquals(title, extractor.decodeDffText(title.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun decodesLegacyWesternDffMetadata() {
        val artist = "Beyoncé"
        val encoded = artist.toByteArray(java.nio.charset.Charset.forName("windows-1252"))

        assertEquals(artist, extractor.decodeDffText(encoded))
    }

    @Test
    fun trimsDffNullPadding() {
        val bytes = "Café".toByteArray(Charsets.UTF_8) + byteArrayOf(0, 0)

        assertEquals("Café", extractor.decodeDffText(bytes))
    }
}