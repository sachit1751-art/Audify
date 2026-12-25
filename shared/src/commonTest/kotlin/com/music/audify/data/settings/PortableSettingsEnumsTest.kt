package com.music.audify.data.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class PortableSettingsEnumsTest {
    @Test
    fun `persisted enum names and order remain stable`() {
        assertEquals(
            listOf("LOW", "MEDIUM", "HIGH", "LOSSLESS"),
            AudioQuality.entries.map { it.name },
        )
        assertEquals(
            listOf("MAIN", "LYRICS", "QUEUE"),
            LastPlayerScreen.entries.map { it.name },
        )
        assertEquals(
            listOf("DEFAULT", "TITLE_ASC", "TITLE_DESC"),
            LibrarySort.entries.map { it.name },
        )
        assertEquals(listOf("LIST", "GRID"), LibraryViewType.entries.map { it.name })
    }

    @Test
    fun `audio quality metadata remains unchanged`() {
        assertEquals(64, AudioQuality.LOW.maxKbps)
        assertEquals(Int.MAX_VALUE, AudioQuality.MEDIUM.maxKbps)
        assertEquals(Int.MAX_VALUE, AudioQuality.HIGH.maxKbps)
        assertEquals(Int.MAX_VALUE, AudioQuality.LOSSLESS.maxKbps)
        assertEquals("Low", AudioQuality.LOW.label)
        assertEquals("Lossless", AudioQuality.LOSSLESS.label)
        assertEquals("29 MB/hr", AudioQuality.LOW.hourly)
        assertEquals("300+ MB/hr", AudioQuality.LOSSLESS.hourly)
    }
}
