package com.music.audify.ui.screens

import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.Song

/** Echo always draws Quick picks, so a local row holds at most ten tracks. */
const val LOCAL_QUICK_PICKS_LIMIT = 10

/**
 * The Quick picks row Home falls back to when the provider sends none.
 *
 * Sources are tried in this order — what the listener played last, what they
 * play most, their likes, their downloads, then the music on the device — and
 * each card keeps its own playable identity, so a local file plays from this
 * row instead of being looked up online. [limit] keeps the row the size of the
 * provider's own (see [LOCAL_QUICK_PICKS_LIMIT]).
 */
fun buildLocalQuickPicks(
    playbackHistory: List<Song>,
    mostPlayed: List<Song>,
    favorites: List<Song>,
    downloaded: List<Song>,
    deviceMusic: List<Song>,
    limit: Int = LOCAL_QUICK_PICKS_LIMIT,
): List<ShelfItem> = (playbackHistory + mostPlayed + favorites + downloaded + deviceMusic)
    .filter { it.videoId.isNotBlank() || it.localUri != null || it.localPath != null }
    .distinctBy { it.videoId.ifBlank { it.localUri ?: it.localPath ?: it.title } }
    .take(limit.coerceAtLeast(0))
    .map { song ->
        ShelfItem(
            title = song.title,
            subtitle = song.artist,
            thumbnailUrl = song.thumbnailUrl,
            videoId = song.videoId.ifBlank { null },
            browseId = null,
            isVideo = song.isVideo,
            localUri = song.localUri,
            localPath = song.localPath,
        )
    }

/**
 * [shelves] with [fallbackItems] as their Quick picks row when it has none.
 *
 * A provider row is never replaced: the fallback only fills the gap. The row is
 * added at the front so Home draws it first even before its own ordering runs.
 */
fun withLocalQuickPicks(
    shelves: List<HomeShelf>,
    fallbackItems: List<ShelfItem>,
): List<HomeShelf> = if (
    fallbackItems.isEmpty() || shelves.any { isQuickPicksShelfTitle(it.title) }
) {
    shelves
} else {
    listOf(HomeShelf(title = "Quick picks", items = fallbackItems)) + shelves
}
