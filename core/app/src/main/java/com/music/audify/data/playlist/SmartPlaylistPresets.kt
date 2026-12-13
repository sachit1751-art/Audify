// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.playlist

/**
 * The one-tap starting points the Smart Playlist editor offers.
 *
 * A preset writes a whole set of rules at once, so the editor can show what
 * the playlist will do before the user fine-tunes it. Applying one clears
 * every other filter first: two presets never stack into a mix nobody asked
 * for.
 */
enum class SmartPlaylistPreset(
    val label: String,
    val hint: String,
    /** Filled into an empty name field, so a one-tap preset is one tap. */
    val defaultTitle: String,
) {
    LIKED("Liked", "Tracks you liked", "Liked tracks"),
    RECENT("Recent", "Heard in 30 days", "Recently played"),
    REDISCOVER("Rediscover", "Not played in 30 days", "On repeat later"),
    NEW("New", "Added in 30 days", "New additions"),
    TOP("Top", "Your most played", "Most played"),
    DAILY_MIX("Daily Mix", "Personalized from your listening", "Daily Mix"),
    ;

    /** [definition] with this preset's rules in place and other filters cleared. */
    fun applyTo(definition: SmartPlaylistDefinition): SmartPlaylistDefinition =
        definition.withoutFilters().let { clean ->
            when (this) {
                LIKED -> clean.copy(likedOnly = true, sortBy = SmartPlaylistSort.MOST_PLAYED)
                RECENT -> clean.copy(playedWithinDays = 30, sortBy = SmartPlaylistSort.RECENTLY_PLAYED)
                REDISCOVER -> clean.copy(notPlayedWithinDays = 30, sortBy = SmartPlaylistSort.MOST_PLAYED)
                NEW -> clean.copy(addedWithinDays = 30, sortBy = SmartPlaylistSort.RECENTLY_ADDED)
                TOP -> clean.copy(sortBy = SmartPlaylistSort.MOST_PLAYED)
                DAILY_MIX -> clean.copy(personalized = true, sortBy = SmartPlaylistSort.MOST_PLAYED, maxTracks = 60)
            }
        }
}

/** Every filter a preset owns, cleared. Identity fields and size are kept. */
fun SmartPlaylistDefinition.withoutFilters(): SmartPlaylistDefinition = copy(
    likedOnly = false,
    addedWithinDays = null,
    excludeRecentHistory = false,
    playedWithinDays = null,
    notPlayedWithinDays = null,
    minimumPlays = null,
    sortBy = SmartPlaylistSort.LIBRARY_ORDER,
    personalized = false,
)

/** True when [definition] carries exactly the rules [preset] would write. */
fun SmartPlaylistDefinition.matchesPreset(preset: SmartPlaylistPreset): Boolean =
    filterSignature() == preset.applyTo(withoutFilters()).filterSignature()

private fun SmartPlaylistDefinition.filterSignature(): List<Any?> = listOf(
    likedOnly,
    addedWithinDays,
    excludeRecentHistory,
    playedWithinDays,
    notPlayedWithinDays,
    minimumPlays,
    sortBy,
    personalized,
)

/**
 * Every rule in force, in the order the editor shows them. Full sentences are
 * for the playlist page; the list and the sheet take the short forms.
 */
fun SmartPlaylistDefinition.ruleLabels(): List<String> = buildList {
    if (likedOnly) add("Liked tracks")
    addedWithinDays?.let { add("Added in the last ${it}d") }
    playedWithinDays?.let { add("Played in the last ${it}d") }
    notPlayedWithinDays?.let { add("Not played in the last ${it}d") }
    minimumPlays?.let { add("At least $it plays") }
    if (excludeRecentHistory) add("Hides recent tracks")
    add("Order: ${sortBy.label()}")
}

/** One line for a playlist row: the first two rules, or the size alone. */
fun SmartPlaylistDefinition.rulesSummary(): String =
    ruleLabels().filterNot { it.startsWith("Order:") }.take(2).joinToString(" \u00B7 ")
        .ifBlank { "Based on your library" }

/** The order names the editor shows. */
fun SmartPlaylistSort.label(): String = when (this) {
    SmartPlaylistSort.LIBRARY_ORDER -> "Library order"
    SmartPlaylistSort.MOST_PLAYED -> "Most played"
    SmartPlaylistSort.RECENTLY_PLAYED -> "Recently played"
    SmartPlaylistSort.RECENTLY_ADDED -> "Recently added"
    SmartPlaylistSort.TITLE -> "Title"
}
