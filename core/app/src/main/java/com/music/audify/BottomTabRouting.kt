// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.Song
import com.music.audify.ui.navigation.AppRoute

/*
 * The bottom bar is Home, Explore, Library, the optional tabs, then Settings.
 * Every index after an optional tab shifts by one for each tab that is on, so
 * the bar, the page it shows and the tab it selects all read the same numbers
 * from these functions instead of each computing the shift on its own.
 */

/** The Listen Together slot, or -1 when the tab is off. */
internal fun togetherBarIndex(showListenTogetherTab: Boolean): Int =
    if (showListenTogetherTab) 3 else -1

/** The Shorts slot, or -1 when "Show Shorts tab" is off. */
internal fun shortsBarIndex(
    showListenTogetherTab: Boolean,
    showShortsTab: Boolean,
): Int = when {
    !showShortsTab -> -1
    showListenTogetherTab -> 4
    else -> 3
}

/** Settings sits after every optional tab. */
internal fun settingsBarIndex(
    showListenTogetherTab: Boolean,
    showShortsTab: Boolean,
): Int = 3 + (if (showListenTogetherTab) 1 else 0) + (if (showShortsTab) 1 else 0)

/** True when a tap on [barIndex] belongs to the Shorts tab. */
internal fun isShortsBarTap(
    barIndex: Int,
    showListenTogetherTab: Boolean,
    showShortsTab: Boolean,
): Boolean = showShortsTab && barIndex == shortsBarIndex(showListenTogetherTab, showShortsTab)

/** The bar slot that reads as selected while [route] is on screen. */
internal fun selectedBarIndexFor(
    selectedTab: Int,
    route: AppRoute?,
    showListenTogetherTab: Boolean,
    showShortsTab: Boolean,
    settingsOnStack: Boolean,
): Int = when {
    showListenTogetherTab && route == AppRoute.ListenTogether ->
        togetherBarIndex(showListenTogetherTab)
    showShortsTab && route == AppRoute.Shorts ->
        shortsBarIndex(showListenTogetherTab, showShortsTab)
    settingsOnStack -> settingsBarIndex(showListenTogetherTab, showShortsTab)
    else -> selectedTab.coerceAtMost(TAB_LIBRARY)
}

/**
 * The tracks the Shorts feed plays, read off the Home feed: every playable card
 * once, in feed order. An empty result is what puts the screen on its empty
 * state rather than on an empty pager.
 */
internal fun shortsSongs(shelves: List<HomeShelf>): List<Song> = shelves
    .flatMap { it.items }
    .mapNotNull { item ->
        val videoId = item.videoId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        Song(
            videoId = videoId,
            title = item.title,
            artist = item.subtitle.orEmpty(),
            thumbnailUrl = item.thumbnailUrl,
            isVideo = item.isVideo,
            localUri = item.localUri,
            localPath = item.localPath,
        )
    }
    .distinctBy { it.videoId }
