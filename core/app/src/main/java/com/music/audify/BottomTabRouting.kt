// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

/** Search replaces Explore in the second navigation slot when enabled. */
internal fun searchBarIndex(showSearchTab: Boolean): Int = if (showSearchTab) 1 else -1

/** Listen Together keeps its slot after Home, Explore/Search, and Library. */
internal fun togetherBarIndex(showListenTogetherTab: Boolean): Int = if (showListenTogetherTab) 3 else -1

/** Settings follows the three primary tabs and optional Listen Together tab. */
internal fun settingsBarIndex(showListenTogetherTab: Boolean): Int = 3 + (if (showListenTogetherTab) 1 else 0)

/** The bar slot that reads as selected while a destination is on screen. */
internal fun selectedBarIndexFor(
    selectedTab: Int,
    route: com.music.audify.ui.navigation.AppRoute?,
    showListenTogetherTab: Boolean,
    settingsOnStack: Boolean,
    showSearchTab: Boolean = false,
): Int = when {
    showListenTogetherTab && route == com.music.audify.ui.navigation.AppRoute.ListenTogether ->
        togetherBarIndex(showListenTogetherTab)
    settingsOnStack -> settingsBarIndex(showListenTogetherTab)
    // Search can also be opened from in-page actions while its dedicated tab
    // is disabled. In that case keep the Explore slot selected rather than
    // clamping TAB_SEARCH (3) to Library (2).
    selectedTab == TAB_SEARCH -> if (showSearchTab) searchBarIndex(true) else 1
    selectedTab == TAB_EXPLORE && showSearchTab -> searchBarIndex(true)
    else -> selectedTab.coerceAtMost(TAB_LIBRARY)
}
