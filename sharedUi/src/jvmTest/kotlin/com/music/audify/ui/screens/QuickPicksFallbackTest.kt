package com.music.audify.ui.screens

import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Home falls back to a locally built Quick picks row when the provider sends
 * none. The row has to be playable, bounded, and first in the draw order.
 */
class QuickPicksFallbackTest {

    @Test
    fun aFeedWithoutQuickPicksGetsALocalRow() {
        val feed = listOf(
            HomeShelf("Albums", emptyList()),
            HomeShelf("Recents", emptyList()),
        )

        val picks = buildLocalQuickPicks(
            playbackHistory = listOf(song("history")),
            mostPlayed = listOf(song("played")),
            favorites = listOf(song("liked")),
            downloaded = listOf(song("downloaded")),
            deviceMusic = listOf(song("device")),
        )

        assertTrue(feed.none { isQuickPicksShelfTitle(it.title) })
        assertEquals(5, picks.size)
        assertEquals(listOf("history", "played", "liked", "downloaded", "device"), picks.map { it.videoId })
    }

    @Test
    fun theLegacyFallbackRowIsFilteredOutOfHome() {
        val picks = buildLocalQuickPicks(
            playbackHistory = listOf(song("history")),
            mostPlayed = emptyList(),
            favorites = emptyList(),
            downloaded = emptyList(),
            deviceMusic = emptyList(),
        )
        val feed = withLocalQuickPicks(
            listOf(HomeShelf("Albums", emptyList()), HomeShelf("Recents", emptyList())),
            picks,
        )

        val ordered = homeFeedShelves(feed, dropEditorial = false)

        assertEquals(listOf("Albums", "Recents"), ordered.map { it.title })
        assertTrue(ordered.none { it.title == "Quick picks" })
    }

    @Test
    fun theFallbackIsCappedAtTenTracks() {
        val many = (0 until 25).map { song("track-$it") }

        val picks = buildLocalQuickPicks(
            playbackHistory = emptyList(),
            mostPlayed = many,
            favorites = emptyList(),
            downloaded = emptyList(),
            deviceMusic = emptyList(),
        )

        assertEquals(LOCAL_QUICK_PICKS_LIMIT, picks.size)
        assertEquals(10, picks.size)
    }

    @Test
    fun aDeviceTrackKeepsItsPlayableLocalIdentity() {
        val local = Song(
            videoId = "content://media/external/audio/media/42",
            title = "Local track",
            artist = "Device artist",
            thumbnailUrl = null,
            localUri = "content://media/external/audio/media/42",
            localPath = "/storage/emulated/0/Music/local.mp3",
        )
        val uriOnly = Song(
            videoId = "",
            title = "Uri only",
            artist = "Device artist",
            thumbnailUrl = null,
            localUri = "content://media/external/audio/media/43",
        )

        val picks = buildLocalQuickPicks(
            playbackHistory = emptyList(),
            mostPlayed = emptyList(),
            favorites = emptyList(),
            downloaded = emptyList(),
            deviceMusic = listOf(local, uriOnly),
        )

        assertEquals(2, picks.size)
        assertEquals(local.localUri, picks[0].localUri)
        assertEquals(local.localPath, picks[0].localPath)
        assertEquals(uriOnly.localUri, picks[1].localUri)
        assertEquals(null, picks[1].videoId)
    }

    @Test
    fun aProviderRowIsNeverReplaced() {
        val providerFeed = listOf(
            HomeShelf("Quick picks", listOf(
                com.music.audify.data.model.ShelfItem(
                    title = "Provider pick",
                    subtitle = "Artist",
                    thumbnailUrl = null,
                    videoId = "provider",
                    browseId = null,
                ),
            )),
        )

        val withFallback = withLocalQuickPicks(providerFeed, buildLocalQuickPicks(
            playbackHistory = listOf(song("history")),
            mostPlayed = emptyList(),
            favorites = emptyList(),
            downloaded = emptyList(),
            deviceMusic = emptyList(),
        ))

        assertEquals(providerFeed, withFallback)
        assertEquals(1, withFallback.size)
        assertEquals("provider", withFallback.first().items.first().videoId)
    }

    private fun song(id: String) = Song(
        videoId = id,
        title = "Title $id",
        artist = "Artist",
        thumbnailUrl = null,
    )
}
