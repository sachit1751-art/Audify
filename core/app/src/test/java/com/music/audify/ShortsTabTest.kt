// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import androidx.compose.ui.unit.dp
import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.Song
import com.music.audify.ui.navigation.AppRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Shorts tab is optional: "Show Shorts tab" decides whether the bottom bar
 * draws its slot, whether a tap on that slot opens the page, and whether the
 * page route reads as the selected tab. Same functions the bar uses.
 */
class ShortsTabTest {

    @Test
    fun theShortsSlotFollowsTheOptionalTogetherTab() {
        assertEquals(4, shortsBarIndex(showListenTogetherTab = true, showShortsTab = true))
        assertEquals(3, shortsBarIndex(showListenTogetherTab = false, showShortsTab = true))
    }

    @Test
    fun hidingTheSettingLeavesNoShortsSlot() {
        assertEquals(-1, shortsBarIndex(showListenTogetherTab = true, showShortsTab = false))
        assertEquals(-1, shortsBarIndex(showListenTogetherTab = false, showShortsTab = false))
    }

    @Test
    fun settingsKeepsRoomForEveryOptionalTab() {
        assertEquals(5, settingsBarIndex(showListenTogetherTab = true, showShortsTab = true))
        assertEquals(4, settingsBarIndex(showListenTogetherTab = true, showShortsTab = false))
        assertEquals(4, settingsBarIndex(showListenTogetherTab = false, showShortsTab = true))
        assertEquals(3, settingsBarIndex(showListenTogetherTab = false, showShortsTab = false))
    }

    @Test
    fun theShortsRouteReadsAsTheSelectedTabOnlyWhenShown() {
        assertEquals(
            4,
            selectedBarIndexFor(
                selectedTab = 0,
                route = AppRoute.Shorts,
                showListenTogetherTab = true,
                showShortsTab = true,
                settingsOnStack = false,
            ),
        )
        // Setting off: the route is not a tab, so Home stays selected.
        assertEquals(
            0,
            selectedBarIndexFor(
                selectedTab = 0,
                route = AppRoute.Shorts,
                showListenTogetherTab = true,
                showShortsTab = false,
                settingsOnStack = false,
            ),
        )
    }

    @Test
    fun aTapOpensShortsOnlyWhileTheSettingIsOn() {
        assertTrue(isShortsBarTap(4, showListenTogetherTab = true, showShortsTab = true))
        assertTrue(isShortsBarTap(3, showListenTogetherTab = false, showShortsTab = true))
        assertFalse(isShortsBarTap(4, showListenTogetherTab = true, showShortsTab = false))
        assertFalse(isShortsBarTap(3, showListenTogetherTab = false, showShortsTab = false))
    }

    @Test
    fun anEmptyHomeFeedLeavesShortsWithNoTracks() {
        assertTrue(shortsSongs(emptyList()).isEmpty())
        assertTrue(shortsSongs(listOf(HomeShelf("Recents", emptyList()))).isEmpty())
    }

    @Test
    fun shortsPlaysEveryPlayableHomeCardOnce() {
        val shelves = listOf(
            HomeShelf("Quick picks", listOf(item("a"), item("b"))),
            HomeShelf("Recents", listOf(item("b"), item(null, browseId = "MPREb_album"))),
        )

        assertEquals(listOf("a", "b"), shortsSongs(shelves).map { it.videoId })
    }

    @Test
    fun aFlowOpensOnTheSongThatIsAlreadyPlaying() {
        val songs = songs("a", "b", "c")

        // Opening the flow must not swap the playing song for the feed's first track.
        assertEquals(2, shortsStartPage(songs, playingVideoId = "c"))
        assertEquals(1, shortsStartPage(songs, playingVideoId = "b", initialPage = 2))
    }

    @Test
    fun aFlowOpensOnTheAskedPageWhenNothingMatches() {
        val songs = songs("a", "b")

        assertEquals(0, shortsStartPage(songs, playingVideoId = null))
        assertEquals(0, shortsStartPage(songs, playingVideoId = "missing"))
        assertEquals(1, shortsStartPage(songs, playingVideoId = "missing", initialPage = 9))
        assertEquals(0, shortsStartPage(emptyList(), playingVideoId = "a"))
    }

    @Test
    fun aSongThePlayerMovesToPullsThePage() {
        val songs = songs("a", "b", "c")

        assertEquals(1, shortsFollowPage(songs, "b", currentPage = 0, scrollInProgress = false))
        // Already there, nothing to move.
        assertEquals(-1, shortsFollowPage(songs, "b", currentPage = 1, scrollInProgress = false))
        // No song, or one the feed does not hold, leaves the page alone.
        assertEquals(-1, shortsFollowPage(songs, null, currentPage = 0, scrollInProgress = false))
        assertEquals(-1, shortsFollowPage(songs, "missing", currentPage = 0, scrollInProgress = false))
        // Do not yank the pager while the user is swiping it.
        assertEquals(-1, shortsFollowPage(songs, "b", currentPage = 0, scrollInProgress = true))
    }

    @Test
    fun aSettledPageNeverRestartsTheSongThatPlays() {
        val songs = songs("a", "b")

        assertEquals(1, shortsPageToPlay(songs, page = 1, playingVideoId = "a"))
        // Same song: a feed rebuild must not start it again.
        assertEquals(-1, shortsPageToPlay(songs, page = 0, playingVideoId = "a"))
        assertEquals(-1, shortsPageToPlay(songs, page = 5, playingVideoId = "a"))
    }

    @Test
    fun theFlowControlsLiftOverTheDockAndTheNavigationBar() {
        // The dock is taller than the bar: its height wins.
        assertEquals(180.dp, shortsBottomInset(bottomBarClearance = 180.dp, navBarsInset = 24.dp))
        // No dock (no player, no glass bar): the system bar still counts.
        assertEquals(24.dp, shortsBottomInset(bottomBarClearance = 0.dp, navBarsInset = 24.dp))
    }

    private fun songs(vararg ids: String): List<Song> = ids.map { id ->
        Song(
            videoId = id,
            title = "Title $id",
            artist = "Artist",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
    }

    private fun item(videoId: String?, browseId: String? = null): ShelfItem = ShelfItem(
        title = "Title ${videoId ?: browseId}",
        subtitle = "Artist",
        thumbnailUrl = null,
        videoId = videoId,
        browseId = browseId,
    )
}
