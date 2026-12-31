// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.stats

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.music.audify.data.model.Song

class BackupIoTest {
    private val backupJson = Json { encodeDefaults = true }

    @Test
    fun legacyBackupWithoutSmartPlaylistRulesStillDecodes() {
        val legacy = """{"app":"audify","version":2,"versionName":"1.9.4"}"""

        val decoded = Json.Default.decodeFromString(Backup.BackupFile.serializer(), legacy)

        assertEquals("", decoded.smartPlaylists)
        assertEquals(null, decoded.gamification)
    }

    @Test
    fun restoreRejectsDuplicateListeningMonthsBeforeChangingAnyData() {
        val bucket = StoredBucket(month = "2026-12")
        val backup = Backup.BackupFile(listening = listOf(bucket, bucket))
        val encoded = backupJson.encodeToString(Backup.BackupFile.serializer(), backup)

        assertThrows(IllegalArgumentException::class.java) {
            Backup.decodeAndValidate(encoded)
        }
    }

    @Test
    fun restoreRejectsSongsWithoutStableIds() {
        val backup = Backup.BackupFile(
            favorites = listOf(Backup.BackupSong(videoId = " ", title = "Track", artist = "Artist")),
        )
        val encoded = backupJson.encodeToString(Backup.BackupFile.serializer(), backup)

        assertThrows(IllegalArgumentException::class.java) {
            Backup.decodeAndValidate(encoded)
        }
    }

    @Test
    fun restoreRejectsNonFinitePreferenceNumbers() {
        val backup = Backup.BackupFile(
            settings = mapOf("audio_gain" to Backup.PrefValue(type = "float", value = "NaN")),
        )
        val encoded = backupJson.encodeToString(Backup.BackupFile.serializer(), backup)

        assertThrows(IllegalArgumentException::class.java) {
            Backup.decodeAndValidate(encoded)
        }
    }

    @Test
    fun gamificationProgressIsIncludedInVersionFourBackupAndValidated() {
        val backup = Backup.BackupFile(
            version = 4,
            listening = listOf(StoredBucket(month = "2026-12")),
            gamification = Backup.GamificationBackup(
                xp = 725L,
                level = 2,
                totalListeningMinutes = 725L,
                qualifiedPlays = 42L,
                distinctTracks = 18,
                distinctArtists = 7,
                distinctAlbums = 5,
                currentStreakDays = 3,
                longestStreakDays = 9,
                firstListeningDate = "2026-12-01",
                lastListeningDate = "2026-12-31",
            ),
        )
        val encoded = backupJson.encodeToString(Backup.BackupFile.serializer(), backup)
        val decoded = Backup.decodeAndValidate(encoded)

        assertEquals(725L, decoded.gamification?.xp)
        assertEquals(2, decoded.gamification?.level)
        assertEquals(9, decoded.gamification?.longestStreakDays)
        assertTrue(encoded.contains("\"gamification\""))
    }

    @Test
    fun restoreRejectsInvalidGamificationProgress() {
        val backup = Backup.BackupFile(
            version = 4,
            gamification = Backup.GamificationBackup(xp = -1L),
        )
        val encoded = backupJson.encodeToString(Backup.BackupFile.serializer(), backup)

        assertThrows(IllegalArgumentException::class.java) {
            Backup.decodeAndValidate(encoded)
        }
    }

    @Test
    fun backupSongRoundTripsLocalPlaybackIdentity() {
        val original = Song(
            videoId = "content://media/external/audio/media/42",
            title = "Local track",
            artist = "Local artist",
            thumbnailUrl = null,
            localUri = "content://media/external/audio/media/42",
            localPath = "/storage/emulated/0/Music/local.flac",
            localDateAddedSeconds = 123L,
            localDateModifiedSeconds = 456L,
            trackNumber = 7,
        )

        val restored = Backup.BackupSong.from(original).toSong()

        assertEquals(original.localUri, restored.localUri)
        assertEquals(original.localPath, restored.localPath)
        assertEquals(original.localDateAddedSeconds, restored.localDateAddedSeconds)
        assertEquals(original.localDateModifiedSeconds, restored.localDateModifiedSeconds)
        assertEquals(original.trackNumber, restored.trackNumber)
    }

    @Test
    fun boundedReaderAcceptsTheExactLimit() {
        val bytes = ByteArray(128) { it.toByte() }

        assertArrayEquals(bytes, Backup.readBoundedBackup(ByteArrayInputStream(bytes), 128).toByteArray())
    }

    @Test
    fun boundedReaderRejectsOversizedInputBeforeReturningIt() {
        val bytes = ByteArray(129) { it.toByte() }

        assertThrows(IllegalArgumentException::class.java) {
            Backup.readBoundedBackup(ByteArrayInputStream(bytes), 128)
        }
    }

    @Test
    fun exportSizeValidationMatchesTheRestoreLimit() {
        Backup.validateBackupSize(128, 128)

        assertThrows(IllegalArgumentException::class.java) {
            Backup.validateBackupSize(129, 128)
        }
    }

    @Test
    fun atomicSnapshotLeavesOnlyTheCompleteFinalFile() {
        val directory = Files.createTempDirectory("audify-backup-atomic-test").toFile()
        val bytes = ByteArray(4096) { (it % 251).toByte() }
        try {
            val target = Backup.writeBackupAtomically(directory, "snapshot.json", bytes)

            assertTrue(target.isFile)
            assertArrayEquals(bytes, target.readBytes())
            assertFalse(directory.resolve("snapshot.json.tmp").exists())
            assertEquals(listOf("snapshot.json"), directory.list()?.toList())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rollbackCompletesEveryStepEvenWhenTheImportJobIsCancelled() = runBlocking {
        val parent = Job()
        val scope = CoroutineScope(Dispatchers.Unconfined + parent)
        val completed = mutableListOf<String>()
        var failures: List<Throwable> = emptyList()

        scope.launch {
            failures = Backup.runBackupRollback(
                {
                    completed += "favorites"
                    parent.cancel()
                    throw IllegalStateException("first rollback store failed")
                },
                { completed += "playlists" },
                { completed += "settings" },
            )
        }.join()

        assertEquals(listOf("favorites", "playlists", "settings"), completed)
        assertEquals(1, failures.size)
        assertEquals("first rollback store failed", failures.single().message)
    }
}
