package com.music.audify.ui.screens

import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.HomeShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickPicksLayoutTest {
    @Test
    fun quickPicksLeadTheDefaultHomeShelfOrder() {
        val ordered = homeFeedShelves(
            listOf(
                HomeShelf(title = "Albums", items = emptyList()),
                HomeShelf(title = "Recents", items = emptyList()),
                HomeShelf(title = "Quick picks", items = emptyList()),
            ),
            dropEditorial = false,
        )

        assertEquals("Quick picks", ordered.first().title)
    }

    @Test
    fun translatedSpeedDialShelfIsKeptAndTreatedAsQuickPicks() {
        assertTrue(isQuickPicksShelfTitle("Speed dial"))
        assertTrue(isQuickPicksShelfTitle("Quick picks"))
        val ordered = homeFeedShelves(
            listOf(
                HomeShelf(title = "Albums", items = emptyList()),
                HomeShelf(title = "Speed dial", items = emptyList()),
            ),
            dropEditorial = false,
        )

        assertEquals("Speed dial", ordered.first().title)
        assertEquals(1, ordered.count { it.title.equals("Speed dial", ignoreCase = true) })
    }

    @Test
    fun providerQuickPicksAndLocalSpeedDialRemainSeparate() {
        val ordered = homeFeedShelves(
            listOf(
                HomeShelf(title = "My speed dial", items = emptyList()),
                HomeShelf(title = "Albums", items = emptyList()),
                HomeShelf(title = "Speed dial", items = emptyList()),
            ),
            dropEditorial = false,
        )

        assertTrue(ordered.any { it.title == "Speed dial" })
        assertTrue(ordered.none { it.title == "My speed dial" })
        assertEquals("Speed dial", ordered.first().title)
    }

    @Test
    fun quickPicksKeepThreeTracksPerHorizontalColumnAndPreserveOrder() {
        (0..10).forEach { count ->
            val tracks = (0 until count).map { index -> track("track-$index") }
            val columns = quickPicksColumns(tracks)

            assertEquals(count, columns.sumOf { it.size })
            assertTrue(columns.all { it.size in 1..3 })
            assertEquals(tracks, columns.flatten())
            assertEquals((count + 2) / 3, columns.size)
        }
    }

    @Test
    fun fullColumnsAlwaysContainExactlyThreeTracks() {
        val columns = quickPicksColumns((0 until 8).map { track("track-$it") })

        assertEquals(listOf(3, 3, 2), columns.map { it.size })
    }

    private fun track(id: String) = ShelfItem(
        title = id,
        subtitle = "Artist",
        thumbnailUrl = "https://example.invalid/$id.jpg",
        videoId = id,
        browseId = null,
    )
}
