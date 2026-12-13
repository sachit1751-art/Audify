package com.music.audify

import com.music.audify.data.model.Song
import com.music.audify.data.playlist.rankSpeedDialTracks
import com.music.audify.data.stats.ListeningTrackSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedDialRankingTest {
    private val now = 1_800_000_000_000L

    private fun song(id: String, artist: String = "Artist") =
        Song(videoId = id, title = id, artist = artist, thumbnailUrl = "https://example.test/$id.jpg")

    @Test fun `speed dial ranks strong recent listening and favourites`() {
        val liked = song("liked")
        val recent = song("recent", "New Artist")
        val stale = song("stale", "Old Artist")
        val result = rankSpeedDialTracks(
            favorites = listOf(liked),
            history = listOf(stale, recent),
            listening = listOf(
                ListeningTrackSnapshot("recent", recent, 12, 1_200_000, now - 60_000),
                ListeningTrackSnapshot("stale", stale, 2, 120_000, now - 45L * 86_400_000),
            ),
            nowEpochMs = now,
        )
        assertTrue(result.any { it.videoId == "liked" })
        assertTrue(result.indexOfFirst { it.videoId == "recent" } < result.indexOfFirst { it.videoId == "stale" })
    }

    @Test fun `speed dial limits entries and removes duplicate track ids`() {
        val tracks = (0 until 12).map { song("track-$it", "Artist $it") }
        val result = rankSpeedDialTracks(
            favorites = tracks.take(6),
            history = tracks.reversed(),
            listening = emptyList(),
            nowEpochMs = now,
            limit = 8,
        )
        assertEquals(8, result.size)
        assertEquals(8, result.map { it.videoId }.distinct().size)
    }

    @Test fun `default speed dial contains enough tracks for multiple pages`() {
        val tracks = (0 until 100).map { song("track-$it", "Artist $it") }
        val result = rankSpeedDialTracks(
            favorites = emptyList(),
            history = tracks,
            listening = emptyList(),
            nowEpochMs = now,
        )
        assertEquals(72, result.size)
    }
}
