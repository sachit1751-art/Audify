package com.music.audify

import com.music.audify.ui.navigation.AppRoute
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomTabRoutingTest {
    @Test
    fun searchReplacesExploreWithoutAddingANavigationSlot() {
        assertEquals(1, searchBarIndex(showSearchTab = true))
        assertEquals(-1, searchBarIndex(showSearchTab = false))
        assertEquals(1, selectedBarIndexFor(TAB_SEARCH, null, false, false, true))
        assertEquals(1, selectedBarIndexFor(TAB_SEARCH, null, false, false, false))
        assertEquals(1, selectedBarIndexFor(TAB_EXPLORE, null, false, false, true))
        assertEquals(2, selectedBarIndexFor(TAB_LIBRARY, null, false, false, true))
    }

    @Test
    fun optionalTabsKeepTogetherAndSettingsIndicesStable() {
        assertEquals(-1, togetherBarIndex(showListenTogetherTab = false))
        assertEquals(3, togetherBarIndex(showListenTogetherTab = true))
        assertEquals(3, settingsBarIndex(showListenTogetherTab = false))
        assertEquals(4, settingsBarIndex(showListenTogetherTab = true))
        assertEquals(
            3,
            selectedBarIndexFor(0, AppRoute.ListenTogether, true, false, true),
        )
        assertEquals(4, selectedBarIndexFor(0, null, true, true, true))
    }
}
