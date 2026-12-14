// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.model.ArtistRef
import com.music.audify.data.model.Song
import com.music.audify.data.playlist.SmartPlaylistDefinition
import com.music.audify.data.playlist.SmartPlaylistEngine
import com.music.audify.data.playlist.SmartPlaylistListening
import com.music.audify.data.playlist.SmartPlaylistSort
import com.music.audify.data.playlist.mergeSmartPlaylistCandidates
import com.music.audify.data.playlist.mergeSmartPlaylistAdditions
import com.music.audify.data.playlist.rankSmartPlaylistRecommendations
import com.music.audify.data.playlist.rankPersonalizedPlaylist
import com.music.audify.data.playlist.personalizedTasteScore
import com.music.audify.data.playlist.isLegacyAutoSeededMadeForYou
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPlaylistEngineTest {
    private val now = 2_000_000L
    private fun song(id: String, artist: String = "Artist", added: Long? = null) = Song(
        videoId = id, title = id, artist = artist, thumbnailUrl = null,
        localDateAddedSeconds = added,
    )

    @Test fun `artist rule matches lead and credited artists case insensitively`() {
        val guest = song("guest", artist = "Lead").copy(artists = listOf(ArtistRef("Guest Artist")))
        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "Guests", artists = listOf("guest artist")),
            listOf(song("other"), guest), emptySet(), emptySet(), now,
        )
        assertEquals(listOf("guest"), result.map { it.videoId })
    }

    @Test fun `liked rule intersects with other filters`() {
        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "Liked artist", artists = listOf("Artist"), likedOnly = true),
            listOf(song("a"), song("b")), setOf("b"), emptySet(), now,
        )
        assertEquals(listOf("b"), result.map { it.videoId })
    }

    @Test fun `recently added requires real local date metadata`() {
        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "New", addedWithinDays = 7),
            listOf(song("new", added = now - 100), song("old", added = now - 8 * 86_400), song("unknown")),
            emptySet(), emptySet(), now,
        )
        assertEquals(listOf("new"), result.map { it.videoId })
    }

    @Test fun `recent history exclusion and duplicate handling are deterministic`() {
        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "Fresh", excludeRecentHistory = true),
            listOf(song("a"), song("a"), song("b")), emptySet(), setOf("a"), now,
        )
        assertEquals(listOf("b"), result.map { it.videoId })
    }

    @Test fun `paused and empty library produce no results`() {
        val paused = SmartPlaylistDefinition("1", "Paused", likedOnly = true, paused = true)
        assertTrue(SmartPlaylistEngine.evaluate(paused, listOf(song("a")), setOf("a"), emptySet(), now).isEmpty())
        assertTrue(SmartPlaylistEngine.evaluate(paused.copy(paused = false), emptyList(), emptySet(), emptySet(), now).isEmpty())
    }

    @Test fun `validation requires a rule and bounds result size`() {
        assertFalse(SmartPlaylistEngine.validate(SmartPlaylistDefinition("1", "No rules")).isNullOrBlank())
        assertNull(SmartPlaylistEngine.validate(SmartPlaylistDefinition("1", "Valid", likedOnly = true)))
        assertFalse(SmartPlaylistEngine.validate(SmartPlaylistDefinition("1", "Too many", likedOnly = true, maxTracks = 501)).isNullOrBlank())
        assertNull(SmartPlaylistEngine.validate(SmartPlaylistDefinition("for-you", "Made for You", personalized = true)))
    }

    @Test fun `only the exact legacy Made for You default is removed`() {
        val legacy = SmartPlaylistDefinition(
            id = "made-for-you",
            title = "Made for You",
            personalized = true,
            sortBy = SmartPlaylistSort.MOST_PLAYED,
            maxTracks = 60,
        )
        assertTrue(legacy.isLegacyAutoSeededMadeForYou())
        assertFalse(legacy.copy(id = "my-mix").isLegacyAutoSeededMadeForYou())
        assertFalse(legacy.copy(title = "My Mix").isLegacyAutoSeededMadeForYou())
        assertFalse(legacy.copy(includedSongIds = listOf("user-added-track")).isLegacyAutoSeededMadeForYou())
    }

    @Test fun `most played sorting uses aggregate play counts with stable tie breaks`() {
        val library = listOf(song("low"), song("high"), song("tie"))
        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "Most played", sortBy = SmartPlaylistSort.MOST_PLAYED),
            library, emptySet(), emptySet(), now,
            mapOf(
                "low" to SmartPlaylistListening(2, 120_000, now * 1_000),
                "high" to SmartPlaylistListening(8, 300_000, now * 1_000),
                "tie" to SmartPlaylistListening(8, 180_000, now * 1_000),
            ),
        )
        assertEquals(listOf("high", "tie", "low"), result.map { it.videoId })
    }

    @Test fun `recent and not recently played rules use actual last played timestamps`() {
        val library = listOf(song("recent"), song("old"), song("never"))
        val stats = mapOf(
            "recent" to SmartPlaylistListening(3, 90_000, (now - 2 * 86_400) * 1_000),
            "old" to SmartPlaylistListening(7, 240_000, (now - 40 * 86_400) * 1_000),
        )
        val recentlyPlayed = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "Recent", playedWithinDays = 7),
            library, emptySet(), emptySet(), now, stats,
        )
        val notRecentlyPlayed = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("2", "Rediscover", notPlayedWithinDays = 30),
            library, emptySet(), emptySet(), now, stats,
        )
        assertEquals(listOf("recent"), recentlyPlayed.map { it.videoId })
        assertEquals(listOf("old", "never"), notRecentlyPlayed.map { it.videoId })
    }

    @Test fun `minimum plays filters tracks without history and validates bounds`() {
        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "Familiar", minimumPlays = 3),
            listOf(song("a"), song("b")), emptySet(), emptySet(), now,
            mapOf("a" to SmartPlaylistListening(3, 60_000, null), "b" to SmartPlaylistListening(2, 30_000, null)),
        )
        assertEquals(listOf("a"), result.map { it.videoId })
        assertFalse(SmartPlaylistEngine.validate(SmartPlaylistDefinition("2", "Invalid", minimumPlays = 0)).isNullOrBlank())
    }

    @Test fun `recently played sort puts unplayed tracks last`() {
        val result = SmartPlaylistEngine.evaluate(
            SmartPlaylistDefinition("1", "Recently played", sortBy = SmartPlaylistSort.RECENTLY_PLAYED),
            listOf(song("never"), song("older"), song("newer")), emptySet(), emptySet(), now,
            mapOf(
                "older" to SmartPlaylistListening(1, 30_000, (now - 10) * 1_000),
                "newer" to SmartPlaylistListening(1, 30_000, (now - 1) * 1_000),
            ),
        )
        assertEquals(listOf("newer", "older", "never"), result.map { it.videoId })
    }
    @Test fun `explicit smart playlist additions are retained separately and deduplicated`() {
        val added = song("added")
        val generated = song("generated")
        val library = listOf(added, generated)
        val merged = mergeSmartPlaylistAdditions(
            generated = listOf(generated, added),
            library = library,
            includedSongIds = listOf("added", "missing", "added"),
            maxTracks = 2,
        )
        assertEquals(listOf("added", "generated"), merged.map { it.videoId })
    }

    @Test fun `explicit smart playlist additions respect the configured track cap`() {
        val first = song("first")
        val generated = song("generated")
        val merged = mergeSmartPlaylistAdditions(
            generated = listOf(generated),
            library = listOf(first, generated),
            includedSongIds = listOf("first"),
            maxTracks = 1,
        )
        assertEquals(listOf("first"), merged.map { it.videoId })
    }


    @Test fun `recommendations require real artist affinity and exclude existing tracks`() {
        val current = song("current", artist = "Anchor Artist")
        val matching = song("matching", artist = "Anchor Artist")
        val unrelated = song("unrelated", artist = "Different Artist")
        val ranked = rankSmartPlaylistRecommendations(
            currentSongs = listOf(current),
            definitionArtists = emptyList(),
            library = listOf(current, unrelated, matching, matching),
            listening = mapOf(
                "matching" to SmartPlaylistListening(4, 120_000, now * 1_000),
            ),
            limit = 12,
        )
        assertEquals(listOf("matching"), ranked.map { it.videoId })
    }

    @Test fun `recommendations are empty when no artist anchors exist`() {
        val ranked = rankSmartPlaylistRecommendations(
            currentSongs = emptyList(),
            definitionArtists = emptyList(),
            library = listOf(song("popular")),
            listening = mapOf("popular" to SmartPlaylistListening(100, 900_000, now * 1_000)),
        )
        assertTrue(ranked.isEmpty())
    }

    @Test fun `personalized playlist combines familiar anchors with related discovery`() {
        val familiar = song("familiar", artist = "Anchor")
        val related = song("related", artist = "Anchor")
        val unrelated = song("unrelated", artist = "Other")
        val result = rankPersonalizedPlaylist(
            candidates = listOf(unrelated, related, familiar),
            seeds = listOf(familiar),
            listening = mapOf("related" to SmartPlaylistListening(3, 180_000, now * 1_000)),
            likedIds = emptySet(),
            maxTracks = 10,
        )
        assertEquals(listOf("familiar", "related"), result.map { it.videoId })
    }

    @Test fun `personalized playlist uses liked tracks as a positive signal`() {
        val seed = song("seed", artist = "Anchor")
        val liked = song("liked", artist = "Other")
        val unrelated = song("unrelated", artist = "Other")
        val result = rankPersonalizedPlaylist(
            candidates = listOf(unrelated, liked),
            seeds = listOf(seed),
            listening = emptyMap(),
            likedIds = setOf("liked"),
            maxTracks = 10,
        )
        assertEquals(listOf("seed", "liked"), result.map { it.videoId })
    }

    @Test fun `personalized playlist accepts radio discovery beyond the exact seed artist`() {
        val seed = song("seed", artist = "Favourite Artist")
        val discovery = song("discovery", artist = "Related Artist")
        val result = rankPersonalizedPlaylist(
            candidates = listOf(discovery),
            seeds = listOf(seed),
            listening = emptyMap(),
            likedIds = emptySet(),
            radioRecommendations = listOf(discovery),
            maxTracks = 20,
        )
        assertEquals(listOf("seed", "discovery"), result.map { it.videoId })
    }

    @Test fun `AI discovery recommendations are ranked ahead of unrelated library tracks`() {
        val seed = song("seed", artist = "Favourite Artist")
        val aiPick = song("ai-pick", artist = "New Artist")
        val unrelated = song("unrelated", artist = "Other Artist")
        val result = rankPersonalizedPlaylist(
            candidates = listOf(unrelated, aiPick),
            seeds = listOf(seed),
            listening = emptyMap(),
            likedIds = emptySet(),
            aiRecommendations = listOf(aiPick),
            maxTracks = 10,
        )
        assertEquals(listOf("seed", "ai-pick"), result.map { it.videoId })
    }

    @Test fun `personalized discovery balances AI relevance with artist variety`() {
        val seed = song("seed", artist = "Favourite Artist")
        val first = song("first", artist = "Favourite Artist")
        val secondSameArtist = song("second", artist = "Favourite Artist")
        val newArtist = song("new-artist", artist = "New Artist")
        val result = rankPersonalizedPlaylist(
            candidates = listOf(first, secondSameArtist, newArtist),
            seeds = listOf(seed),
            listening = emptyMap(),
            likedIds = emptySet(),
            aiRecommendations = listOf(first, newArtist, secondSameArtist),
            maxTracks = 4,
        )
        assertEquals("seed", result.first().videoId)
        assertEquals("first", result[1].videoId)
        assertEquals("new-artist", result[2].videoId)
    }

    @Test fun `personalized engine accepts pause without generating tracks`() {
        val paused = SmartPlaylistDefinition(
            id = "paused-personalized",
            title = "Paused taste mix",
            personalized = true,
            paused = true,
        )
        assertNull(SmartPlaylistEngine.validate(paused))
        assertTrue(SmartPlaylistEngine.evaluate(paused, listOf(song("seed")), emptySet(), emptySet(), now).isEmpty())
    }

    @Test fun `personalized taste score favours sustained recent listening and likes`() {
        val recentLiked = personalizedTasteScore(
            plays = 8,
            listenedMs = 900_000,
            lastPlayedAtEpochMs = now * 1_000,
            liked = true,
            nowEpochMs = now * 1_000,
        )
        val oldOccasional = personalizedTasteScore(
            plays = 1,
            listenedMs = 20_000,
            lastPlayedAtEpochMs = (now - 40L * 86_400) * 1_000,
            liked = false,
            nowEpochMs = now * 1_000,
        )
        assertTrue(recentLiked > oldOccasional)
    }

    @Test fun `candidate merge includes played and liked streamed tracks without duplicates`() {
        val local = song("local")
        val played = song("played")
        val liked = song("liked")
        val aggregateOnly = song("aggregate")
        val duplicateHistory = played.copy(title = "Older title")
        val result = mergeSmartPlaylistCandidates(
            library = listOf(local, played),
            history = listOf(duplicateHistory),
            favorites = listOf(liked, local),
            listeningTracks = listOf(aggregateOnly, liked),
        )
        assertEquals(listOf("local", "played", "liked", "aggregate"), result.map { it.videoId })
        assertEquals("played", result.first { it.videoId == "played" }.title)
    }
}
