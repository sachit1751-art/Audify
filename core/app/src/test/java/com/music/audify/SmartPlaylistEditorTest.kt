// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.model.Song
import com.music.audify.data.playlist.SmartPlaylistDefinition
import com.music.audify.data.playlist.SmartPlaylistEngine
import com.music.audify.data.playlist.SmartPlaylistPreset
import com.music.audify.data.playlist.SmartPlaylistSort
import com.music.audify.data.playlist.matchesPreset
import com.music.audify.data.playlist.ruleLabels
import com.music.audify.data.playlist.rulesSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The editor's presets are the one-tap path most users take, so each one must
 * write a valid rule set on its own and stop being marked as soon as the user
 * changes a rule by hand.
 */
class SmartPlaylistEditorTest {

    private fun draft() = SmartPlaylistDefinition(id = "draft", title = "Draft")

    @Test
    fun everyPresetWritesAValidRuleSet() {
        SmartPlaylistPreset.entries.forEach { preset ->
            val applied = preset.applyTo(draft())

            assertNull("${preset.label} should be valid", SmartPlaylistEngine.validate(applied))
            assertTrue("${preset.label} should stay selected", applied.matchesPreset(preset))
        }
    }

    @Test
    fun aPresetReplacesTheRulesBeforeIt() {
        val previous = draft().copy(likedOnly = true, addedWithinDays = 7, excludeRecentHistory = true)

        val applied = SmartPlaylistPreset.RECENT.applyTo(previous)

        assertFalse(applied.likedOnly)
        assertNull(applied.addedWithinDays)
        assertFalse(applied.excludeRecentHistory)
        assertEquals(30, applied.playedWithinDays)
        assertEquals(SmartPlaylistSort.RECENTLY_PLAYED, applied.sortBy)
    }

    @Test
    fun editingARuleClearsThePresetSelection() {
        val applied = SmartPlaylistPreset.LIKED.applyTo(draft())

        assertTrue(applied.matchesPreset(SmartPlaylistPreset.LIKED))
        assertFalse(applied.copy(addedWithinDays = 30).matchesPreset(SmartPlaylistPreset.LIKED))
    }

    @Test
    fun aPresetBuildsTheTracksTheUserAskedFor() {
        val now = 1_000_000L
        fun song(id: String, added: Long?) = Song(
            videoId = id,
            title = id,
            artist = "Artist",
            thumbnailUrl = null,
            localDateAddedSeconds = added,
        )
        val library = listOf(song("new", now - 86_400), song("old", now - 90L * 86_400))

        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistPreset.NEW.applyTo(draft()),
            library,
            emptySet(),
            emptySet(),
            now,
        )

        assertEquals(listOf("new"), result.map { it.videoId })
    }

    @Test
    fun theSheetDescribesEveryRuleThatIsInForce() {
        val definition = draft().copy(
            likedOnly = true,
            addedWithinDays = 30,
            minimumPlays = 3,
            sortBy = SmartPlaylistSort.RECENTLY_ADDED,
            maxTracks = 100,
        )

        assertEquals(
            listOf("Liked tracks", "Added in the last 30d", "At least 3 plays", "Order: Recently added"),
            definition.ruleLabels(),
        )
        assertEquals("Liked tracks \u00B7 Added in the last 30d", definition.rulesSummary())
        assertEquals("Based on your library", draft().rulesSummary())
    }
}
