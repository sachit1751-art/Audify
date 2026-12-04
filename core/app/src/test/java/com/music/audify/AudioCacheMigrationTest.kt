// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.playback.moveLegacyAudioCache
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioCacheMigrationTest {

    @Test
    fun `existing destination never causes legacy offline cache to be deleted`() {
        val root = Files.createTempDirectory("audify-cache-migration").toFile()
        try {
            val legacy = File(root, "cache/audio").apply { mkdirs() }
            val cachedTrack = File(legacy, "track.cache").apply { writeText("offline audio") }
            val destination = File(root, "no-backup/audio").apply { mkdirs() }
            File(destination, "existing.cache").writeText("new cache")

            assertFalse(moveLegacyAudioCache(legacy, destination))
            assertTrue("legacy track must survive a blocked migration", cachedTrack.isFile)
            assertEquals("offline audio", cachedTrack.readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `legacy cache directory is moved intact when destination is absent`() {
        val root = Files.createTempDirectory("audify-cache-migration").toFile()
        try {
            val legacy = File(root, "cache/audio").apply { mkdirs() }
            File(legacy, "track.cache").writeText("offline audio")
            val destination = File(root, "no-backup/audio")

            assertTrue(moveLegacyAudioCache(legacy, destination))
            assertFalse(legacy.exists())
            assertEquals("offline audio", File(destination, "track.cache").readText())
        } finally {
            root.deleteRecursively()
        }
    }
}
