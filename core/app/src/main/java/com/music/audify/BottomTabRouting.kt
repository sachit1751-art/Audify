// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

/** The Listen Together slot, or -1 when the tab is off. */
internal fun togetherBarIndex(showListenTogetherTab: Boolean): Int =
    if (showListenTogetherTab) 3 else -1

/** Settings sits after the optional Listen Together tab. */
internal fun settingsBarIndex(showListenTogetherTab: Boolean): Int =
    3 + (if (showListenTogetherTab) 1 else 0)

/** The bar slot that reads as selected while [route] is on screen. */
internal fun selectedBarIndexFor(
    selectedTab: Int,
    route: com.music.audify.ui.navigation.AppRoute?,
    showListenTogetherTab: Boolean,
    settingsOnStack: Boolean,
): Int = when {
    showListenTogetherTab && route == com.music.audify.ui.navigation.AppRoute.ListenTogether ->
        togetherBarIndex(showListenTogetherTab)
    settingsOnStack -> settingsBarIndex(showListenTogetherTab)
    else -> selectedTab.coerceAtMost(TAB_LIBRARY)
}
