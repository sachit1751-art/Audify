// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.playlist

import com.music.audify.data.model.Song
import com.music.audify.data.stats.ListeningTrackSnapshot
import java.util.Locale
import kotlin.math.ln

/** Rank the Home Speed Dial from actual taste signals instead of fixed source order. */
internal fun rankSpeedDialTracks(
    favorites: List<Song>,
    history: List<Song>,
    listening: List<ListeningTrackSnapshot>,
    nowEpochMs: Long = System.currentTimeMillis(),
    limit: Int = 72,
): List<Song> {
    if (limit <= 0) return emptyList()
    val stats = listening.associateBy { it.videoId }
    val favoriteIds = favorites.mapTo(mutableSetOf()) { it.videoId }
    val historyOrder = history.mapIndexed { index, song -> song.videoId to index }.toMap()
    val candidates = (favorites + history + listening.map { it.song })
        .asSequence()
        .filter { it.videoId.isNotBlank() }
        .distinctBy { it.videoId }
        .map { song ->
            val snapshot = stats[song.videoId]
            val recencyDays = snapshot?.lastPlayedAtEpochMs?.let { timestamp ->
                ((nowEpochMs - timestamp).coerceAtLeast(0L) / 86_400_000.0)
            }
            val recency = recencyDays?.let { 5.0 / (1.0 + it / 3.0) } ?: 0.0
            val playStrength = snapshot?.let { ln(1.0 + it.plays.coerceAtLeast(0)) * 2.2 } ?: 0.0
            val timeStrength = snapshot?.let { ln(1.0 + it.listenedMs.coerceAtLeast(0L) / 60_000.0) * 1.8 } ?: 0.0
            val favoriteBonus = if (song.videoId in favoriteIds) 7.0 else 0.0
            val historyPositionBonus = historyOrder[song.videoId]?.let { (3.0 - it * 0.12).coerceAtLeast(0.0) } ?: 0.0
            song to (favoriteBonus + historyPositionBonus + recency + playStrength + timeStrength)
        }
        .sortedByDescending { it.second }
        .take(MAX_CANDIDATES)
        .toList()

    val remaining = candidates.toMutableList()
    val artistCounts = mutableMapOf<String, Int>()
    val selected = ArrayList<Song>(limit)
    while (remaining.isNotEmpty() && selected.size < limit) {
        val bestIndex = remaining.indices.maxWithOrNull(
            compareBy<Int> { index ->
                val (song, score) = remaining[index]
                val artists = song.artist.split(Regex("\\s+(?:,|&|feat\\.?|ft\\.?)\\s+", RegexOption.IGNORE_CASE))
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter(String::isNotBlank)
                    .distinct()
                score - artists.sumOf { (artistCounts[it] ?: 0) * 2.4 }
            }.thenBy { remaining[it].first.videoId },
        ) ?: break
        val song = remaining.removeAt(bestIndex).first
        selected += song
        song.artist.split(Regex("\\s+(?:,|&|feat\\.?|ft\\.?)\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter(String::isNotBlank)
            .distinct()
            .forEach { artist -> artistCounts[artist] = (artistCounts[artist] ?: 0) + 1 }
    }
    return selected
}

private const val MAX_CANDIDATES = 180
