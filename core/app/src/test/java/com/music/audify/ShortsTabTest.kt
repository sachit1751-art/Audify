// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.ShelfItem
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

    private fun item(videoId: String?, browseId: String? = null): ShelfItem = ShelfItem(
        title = "Title ${videoId ?: browseId}",
        subtitle = "Artist",
        thumbnailUrl = null,
        videoId = videoId,
        browseId = browseId,
    )
}
