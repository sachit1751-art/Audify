// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

/** Search occupies the fourth slot when explicitly enabled. */
internal fun searchBarIndex(showSearchTab: Boolean): Int = if (showSearchTab) 3 else -1

/** Listen Together follows Search when Search is enabled. */
internal fun togetherBarIndex(showListenTogetherTab: Boolean, showSearchTab: Boolean = false): Int =
    if (showListenTogetherTab) 3 + (if (showSearchTab) 1 else 0) else -1

/** Settings sits after the optional Search and Listen Together tabs. */
internal fun settingsBarIndex(showListenTogetherTab: Boolean, showSearchTab: Boolean = false): Int =
    3 + (if (showSearchTab) 1 else 0) + (if (showListenTogetherTab) 1 else 0)

/** The bar slot that reads as selected while a destination is on screen. */
internal fun selectedBarIndexFor(
    selectedTab: Int,
    route: com.music.audify.ui.navigation.AppRoute?,
    showListenTogetherTab: Boolean,
    settingsOnStack: Boolean,
    showSearchTab: Boolean = false,
): Int = when {
    showListenTogetherTab && route == com.music.audify.ui.navigation.AppRoute.ListenTogether ->
        togetherBarIndex(showListenTogetherTab, showSearchTab)
    settingsOnStack -> settingsBarIndex(showListenTogetherTab, showSearchTab)
    selectedTab == TAB_SEARCH && showSearchTab -> searchBarIndex(true)
    else -> selectedTab.coerceAtMost(TAB_LIBRARY)
}
