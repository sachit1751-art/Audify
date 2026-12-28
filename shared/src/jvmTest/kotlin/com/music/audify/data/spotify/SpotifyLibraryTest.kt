// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.spotify

import com.music.audify.data.model.BrowseItem
import com.music.audify.data.model.BrowseType
import com.music.audify.data.model.SearchResult
import com.music.audify.data.model.Song
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpotifyLibraryTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun playlistsIncludeFolderLeaves() {
        val root = json.parseToJsonElement(
            """
            {"data":{"me":{"libraryV3":{"totalCount":1,"items":[
              {"item":{"__typename":"PlaylistResponseWrapper","_uri":"spotify:playlist:abc","data":{
                "__typename":"Playlist","name":"Road","ownerV2":{"data":{"name":"Amit"}},
                "images":{"items":[{"sources":[{"url":"https://i.scdn.co/x"}]}]}
              }}}
            ]}}}}
            """.trimIndent(),
        ).jsonObject
        val (items, total) = parsePlaylistPage(root)
        assertEquals(1, total)
        assertEquals("abc", items.single().id)
        assertEquals("Road", items.single().name)
        assertEquals("Amit", items.single().owner)
        assertEquals("https://i.scdn.co/x", items.single().imageUrl)
    }

    @Test
    fun tracksReadTitleArtistAndDuration() {
        val root = json.parseToJsonElement(
            """
            {"data":{"playlistV2":{"content":{"totalCount":1,"items":[
              {"itemV2":{"data":{
                "name":"Song","uri":"spotify:track:t1",
                "artists":{"items":[{"uri":"spotify:artist:a","profile":{"name":"Artist"}}]},
                "albumOfTrack":{"name":"Album","coverArt":{"sources":[{"url":"https://img"}]}},
                "duration":{"totalMilliseconds":180000}
              }}}
            ]}}}}
            """.trimIndent(),
        ).jsonObject
        val track = parseTrackPage(root).first.single()
        assertEquals("t1", track.id)
        assertEquals("Song", track.title)
        assertEquals("Artist", track.artist)
        assertEquals("Album", track.album)
        assertEquals(180000, track.durationMs)
        assertEquals("https://img", track.imageUrl)
    }

    @Test
    fun oversizedFinalPageCannotExceedThePlaylistTotal() {
        val page = List(80) { index ->
            SpotifyTrack("track-$index", "Song $index", "Artist", null, 0, null)
        }

        assertEquals(40, SpotifyLibrary.takeWithinPlaylistTotal(page, offset = 100, total = 140).size)
        assertEquals(0, SpotifyLibrary.takeWithinPlaylistTotal(page, offset = 140, total = 140).size)
    }

    @Test
    fun limitedPlaylistReadsStopPagingAfterEnoughRowsForHome() {
        assertEquals(
            false,
            SpotifyLibrary.shouldFetchAnotherPlaylistPage(
                collectedCount = 29,
                rawCount = 50,
                nextOffset = 50,
                total = 500,
                limit = 30,
            ),
        )
        assertEquals(
            true,
            SpotifyLibrary.shouldFetchAnotherPlaylistPage(
                collectedCount = 10,
                rawCount = 50,
                nextOffset = 50,
                total = 500,
                limit = 30,
            ),
        )
        assertEquals(
            true,
            SpotifyLibrary.shouldFetchAnotherPlaylistPage(
                collectedCount = 50,
                rawCount = 50,
                nextOffset = 50,
                total = 500,
                limit = null,
            ),
        )
        assertEquals(
            false,
            SpotifyLibrary.shouldFetchAnotherPlaylistPage(
                collectedCount = 10,
                rawCount = 0,
                nextOffset = 50,
                total = 500,
                limit = 30,
            ),
        )
    }

    @Test
    fun playlistIdsComeFromLinksAndUris() {
        val id = "37i9dQZF1DXcBWIGoYBM5M"
        assertEquals(id, SpotifyImporter.extractPlaylistId("https://open.spotify.com/playlist/$id"))
        assertEquals(id, SpotifyImporter.extractPlaylistId("  https://open.spotify.com/playlist/$id?si=abc123  "))
        assertEquals(id, SpotifyImporter.extractPlaylistId("https://open.spotify.com/intl-id/playlist/$id"))
        assertEquals(id, SpotifyImporter.extractPlaylistId("spotify:playlist:$id"))
        assertNull(SpotifyImporter.extractPlaylistId("https://open.spotify.com/album/$id"))
        assertNull(SpotifyImporter.extractPlaylistId("https://notspotify.com/playlist/$id"))
        assertNull(SpotifyImporter.extractPlaylistId("ftp://open.spotify.com/playlist/$id"))
        assertNull(SpotifyImporter.extractPlaylistId("https://open.spotify.com/playlist/short"))
        assertNull(SpotifyImporter.extractPlaylistId(""))
    }

    @Test
    fun spotifyMatchingIncludesPromotedTopTrackAndOrdinaryTrackRows() {
        val promoted = Song("promoted", "Counting Stars", "OneRepublic", null)
        val ordinary = Song("ordinary", "Blinding Lights", "The Weeknd", null)
        val browse = BrowseItem(
            browseId = "MPREb_album",
            title = "Album",
            subtitle = "Artist",
            thumbnailUrl = null,
            type = BrowseType.ALBUM,
        )

        assertEquals(
            listOf(promoted, ordinary),
            SpotifyImporter.matchCandidates(
                listOf(
                    SearchResult.TopTrack(promoted),
                    SearchResult.Browse(browse),
                    SearchResult.Track(ordinary),
                ),
            ),
        )
        assertEquals(
            listOf(promoted),
            SpotifyImporter.matchCandidates(
                emptyList(),
                listOf(SearchResult.TopTrack(promoted), SearchResult.Browse(browse)),
            ),
        )
    }
}
