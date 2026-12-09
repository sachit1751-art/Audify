// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.LocalMediaRepository
import com.music.audify.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMediaFilterTest {

    @Test
    fun rejectsShortAudio() {
        assertFalse(
            LocalMediaRepository.isEligibleLocalMusic(
                durationMs = 29_999,
                displayName = "effect.mp3",
                path = "/storage/emulated/0/Music/effect.mp3",
            ),
        )
    }

    @Test
    fun rejectsWaveAndRecorderFiles() {
        assertFalse(
            LocalMediaRepository.isEligibleLocalMusic(
                durationMs = 180_000,
                displayName = "recording.wav",
                path = "/storage/emulated/0/Recordings/recording.wav",
            ),
        )
        assertFalse(
            LocalMediaRepository.isEligibleLocalMusic(
                durationMs = 180_000,
                displayName = "voice-note.mp3",
                path = "/storage/emulated/0/Voice Recorder/voice-note.mp3",
            ),
        )
    }

    @Test
    fun keepsSupportedMusicFiles() {
        assertTrue(
            LocalMediaRepository.isEligibleLocalMusic(
                durationMs = 50_000,
                displayName = "Song.flac",
                path = "/storage/emulated/0/Music/Artist/Song.flac",
            ),
        )
    }

    @Test
    fun keepsAudioOnlyMp4AndDsd() {
        for (name in listOf("Song.mp4", "Song.dsf", "Song.dff")) {
            assertTrue(
                name,
                LocalMediaRepository.isEligibleLocalMusic(
                    durationMs = 180_000,
                    displayName = name,
                    path = "/storage/emulated/0/Music/$name",
                ),
            )
        }
    }

    @Test
    fun chosenAndDownloadedFolderScannersRecognizeDsdExtensions() {
        assertTrue(LocalMediaRepository.isAudioFileName("Album Track.dsf"))
        assertTrue(LocalMediaRepository.isAudioFileName("Album Track.dff"))
        assertTrue(LocalMediaRepository.isAudioFileName("ALBUM TRACK.DSF"))
    }

    @Test
    fun keepsTracksTheScannerCouldNotTime() {
        // Fragmented-MP4 ALAC scans with duration 0, high-rate DSD with NULL
        // (read back as 0): an unknown length, not a short clip.
        assertTrue(
            LocalMediaRepository.isEligibleLocalMusic(
                durationMs = 0,
                displayName = "Starboy.m4a",
                path = "/storage/emulated/0/Music/Starboy.m4a",
            ),
        )
    }

    @Test
    fun doesNotTreatAnUnavailableMediaStoreQueryAsProofThatFilesAreMissing() {
        assertFalse(
            LocalMediaRepository.canTrustMissingMediaStoreRows(
                queryCompleted = false,
                hasStoragePermission = true,
            ),
        )
        assertFalse(
            LocalMediaRepository.canTrustMissingMediaStoreRows(
                queryCompleted = true,
                hasStoragePermission = false,
            ),
        )
        assertTrue(
            LocalMediaRepository.canTrustMissingMediaStoreRows(
                queryCompleted = true,
                hasStoragePermission = true,
            ),
        )
    }

    @Test
    fun deduplicatesMediaStoreAliasesByPhysicalPathButKeepsSeparateFiles() {
        val first = Song(
            videoId = "content://media/external/audio/media/10",
            title = "Same song",
            artist = "Same artist",
            thumbnailUrl = null,
            localUri = "content://media/external/audio/media/10",
            localPath = "/storage/emulated/0/Music/Same song.flac",
        )
        val alias = first.copy(
            videoId = "content://media/external/audio/media/22",
            localUri = "content://media/external/audio/media/22",
            localPath = "/STORAGE/EMULATED/0/MUSIC/Same song.flac/",
        )
        val separateCopy = first.copy(
            videoId = "content://media/external/audio/media/33",
            localUri = "content://media/external/audio/media/33",
            localPath = "/storage/emulated/0/Downloads/Same song.flac",
        )

        assertEquals(
            listOf(first, separateCopy),
            LocalMediaRepository.deduplicateSongs(listOf(first, alias, separateCopy)),
        )
    }

    @Test
    fun deduplicatesEquivalentUriSpellings() {
        val first = Song(
            videoId = "file:///storage/emulated/0/Music/Track.mp3",
            title = "Track",
            artist = "Artist",
            thumbnailUrl = null,
            localUri = "FILE:///storage/emulated/0/Music/Track.mp3",
        )
        val alias = first.copy(
            videoId = "file:///storage/emulated/0/Music/Track.mp3?",
            localUri = "file:///storage/emulated/0/Music/Track.mp3",
        )
        assertEquals(listOf(first), LocalMediaRepository.deduplicateSongs(listOf(first, alias)))
    }

    @Test
    fun duplicateAliasBridgesAreRememberedSoLaterRowsCannotLeakBackIn() {
        val first = Song(
            videoId = "file-a",
            title = "Track",
            artist = "Artist",
            thumbnailUrl = null,
            localUri = "content://media/external/audio/media/10",
            localPath = "/storage/emulated/0/Music/Track.mp3",
        )
        val bridge = first.copy(
            videoId = "saf-alias",
            localUri = "content://provider/document/track-1",
        )
        val laterAlias = first.copy(
            videoId = "later-alias",
            localUri = "content://provider/document/track-1",
            localPath = null,
        )

        assertEquals(
            listOf(first),
            LocalMediaRepository.deduplicateSongs(listOf(first, bridge, laterAlias)),
        )
    }

    @Test
    fun deduplicatesRepeatedDownloadRecordsByTrackIdButKeepsDifferentTracksWithSameTags() {
        val original = Song(
            videoId = "youtube-track-123",
            title = "Same title",
            artist = "Same artist",
            thumbnailUrl = null,
            localUri = "content://media/external/audio/media/10",
            localPath = "/storage/emulated/0/Music/first-copy.m4a",
        )
        val repeatedDownload = original.copy(
            localUri = "content://media/external/audio/media/22",
            localPath = "/storage/emulated/0/Music/second-copy.m4a",
        )
        val genuinelyDifferentTrack = original.copy(
            videoId = "youtube-track-456",
            localUri = "content://media/external/audio/media/33",
            localPath = "/storage/emulated/0/Music/different-recording.m4a",
        )

        assertEquals(
            listOf(original, genuinelyDifferentTrack),
            LocalMediaRepository.deduplicateSongs(listOf(original, repeatedDownload, genuinelyDifferentTrack)),
        )
    }
}
