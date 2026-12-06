// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.spotify.SpotifyCard
import com.music.audify.data.spotify.SpotifyHomeFeedParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyHomeFeedParserTest {
    @Test
    fun readsSpotifyHomeShelvesAndCollectionKinds() {
        val root = Json.parseToJsonElement(
            """
            {
              "home": {
                "greeting": {"text": "Good evening"},
                "sectionContainer": {"sections": {"items": [
                  {
                    "data": {"title": {"text": "Made for you"}},
                    "sectionItems": {"items": [
                      {"content": {"data": {
                        "uri": "spotify:playlist:0123456789012345678901",
                        "name": "Daily Mix 1",
                        "ownerV2": {"data": {"name": "Spotify"}},
                        "coverArt": {"sources": [{"url": "https://image.test/mix-small.jpg", "width": 64}]},
                        "images": {"items": [{"sources": [{"url": "https://image.test/mix-hd.jpg", "width": 640}]}]}
                      }}},
                      {"content": {"data": {
                        "uri": "spotify:album:1123456789012345678901",
                        "name": "Album One",
                        "artists": {"items": [{"profile": {"name": "Artist One"}}]}
                      }}},
                      {"content": {"data": {
                        "uri": "spotify:artist:2123456789012345678901",
                        "profile": {"name": "Artist Two"}
                      }}}
                    ]}
                  }
                ]}}
              }
            }
            """.trimIndent(),
        ).jsonObject

        val feed = SpotifyHomeFeedParser.parse(root)

        assertEquals("Good evening", feed.greeting)
        assertEquals(1, feed.shelves.size)
        assertEquals("Made for you", feed.shelves.single().title)
        assertEquals(
            listOf(SpotifyCard.Kind.PLAYLIST, SpotifyCard.Kind.ALBUM, SpotifyCard.Kind.ARTIST),
            feed.shelves.single().cards.map { it.kind },
        )
        assertEquals("Daily Mix 1", feed.shelves.single().cards.first().title)
        assertEquals("Spotify", feed.shelves.single().cards.first().subtitle)
        assertTrue(feed.shelves.single().cards.first().imageUrl!!.endsWith("mix-hd.jpg"))
    }

    @Test
    fun unsupportedAndMalformedCardsAreSkippedWithoutDroppingTheShelf() {
        val root = Json.parseToJsonElement(
            """
            {"home":{"sectionContainer":{"sections":{"items":[
              {"data":{"title":{"text":"Quick picks"}},"sectionItems":{"items":[
                {"content":{"data":{"uri":"spotify:track:3123456789012345678901","name":"Track"}}},
                {"content":{"data":{"uri":"spotify:playlist:4123456789012345678901","name":"Playlist"}}},
                {"content":{"data":{"name":"Missing URI"}}}
              ]}}
            ]}}}}
            """.trimIndent(),
        ).jsonObject

        val feed = SpotifyHomeFeedParser.parse(root)

        assertEquals(1, feed.shelves.size)
        assertEquals(listOf(SpotifyCard.Kind.TRACK, SpotifyCard.Kind.PLAYLIST), feed.shelves.single().cards.map { it.kind })
    }

    @Test
    fun readsGreetingQuickAccessAndNestedFacetChips() {
        val root = Json.parseToJsonElement(
            """
            {"home":{
              "greeting":{"transformedLabel":"Good morning"},
              "homeChips":[
                {"id":"music-chip","label":{"transformedLabel":"Music"},"subChips":[
                  {"id":"following-chip","label":{"transformedLabel":"Following"}}
                ]}
              ],
              "sectionContainer":{"sections":{"items":[
                {"data":{"title":{"text":""}},"sectionItems":{"items":[
                  {"content":{"data":{"uri":"spotify:playlist:tracks","name":"Liked Songs"}}}
                ]}},
                {"data":{"title":{"text":"Made for you"}},"sectionItems":{"items":[
                  {"content":{"data":{"uri":"spotify:playlist:mix1","name":"Daily Mix 1"}}}
                ]}}
              ]}}
            }}
            """.trimIndent(),
        ).jsonObject

        val feed = SpotifyHomeFeedParser.parse(root)

        assertEquals("Good morning", feed.greeting)
        assertEquals("music-chip", feed.chips.single().id)
        assertEquals("Following", feed.chips.single().subChips.single().label)
        assertEquals("Liked Songs", feed.shortcuts.single().title)
        assertEquals("Made for you", feed.shelves.single().title)
    }

    @Test
    fun malformedJsonEntriesAreSkippedWithoutDiscardingValidHomeContent() {
        val root = Json.parseToJsonElement(
            """
            {"home":{
              "homeChips":[17,{"id":"music-chip","label":{"text":"Music"}}],
              "sectionContainer":{"sections":{"items":[
                false,
                {"data":{"title":{"text":"Made for you"}},"sectionItems":{"items":[
                  "unexpected-entry",
                  {"content":{"data":{"uri":"spotify:playlist:5123456789012345678901","name":"Daily Mix"}}}
                ]}}
              ]}}
            }}
            """.trimIndent(),
        ).jsonObject

        val feed = SpotifyHomeFeedParser.parse(root)

        assertEquals(listOf("music-chip"), feed.chips.map { it.id })
        assertEquals(1, feed.shelves.size)
        assertEquals("Made for you", feed.shelves.single().title)
        assertEquals("Daily Mix", feed.shelves.single().cards.single().title)
    }
}
