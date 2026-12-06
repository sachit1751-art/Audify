// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.spotify.SpotifyBrowseCards
import com.music.audify.data.spotify.SpotifyCard
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SpotifyBrowseCardsTest {
    @Test
    fun parsesPublicGenresAndMoods() {
        val root = Json.parseToJsonElement(
            """
            {"browseStart":{"sections":{"items":[{"sectionItems":{"items":[
              {"uri":"spotify:page:genre:pop","content":{"data":{"data":{"cardRepresentation":{
                "title":{"transformedLabel":"Pop"},"artwork":{"sources":[{"url":"https://img.test/pop.jpg","width":640}]}
              }}}}},
              {"uri":"spotify:page:mood:focus","content":{"data":{"cardRepresentation":{
                "title":{"text":"Focus"}
              }}}}
            ]}}]}}}
            """.trimIndent(),
        ).jsonObject

        val cards = SpotifyBrowseCards.parse(root)

        assertEquals(listOf("Pop", "Focus"), cards.map { it.title })
        assertEquals(listOf(SpotifyCard.Kind.CATEGORY, SpotifyCard.Kind.CATEGORY), cards.map { it.kind })
        assertEquals("https://img.test/pop.jpg", cards.first().imageUrl)
    }

    @Test
    fun parsesPublicNewReleaseAlbums() {
        val root = Json.parseToJsonElement(
            """
            {"whatsNewFeedItems":{"items":[{"content":{"data":{
              "uri":"spotify:album:1234567890123456789012","name":"Fresh Album",
              "artists":{"items":[{"profile":{"name":"Artist"}}]},
              "coverArt":{"sources":[{"url":"https://img.test/album.jpg","width":640}]}
            }}}]}}
            """.trimIndent(),
        ).jsonObject

        val cards = SpotifyBrowseCards.parseWhatsNew(root)

        assertEquals(1, cards.size)
        assertEquals(SpotifyCard.Kind.ALBUM, cards.single().kind)
        assertEquals("Artist", cards.single().subtitle)
        assertEquals("https://img.test/album.jpg", cards.single().imageUrl)
    }
}
