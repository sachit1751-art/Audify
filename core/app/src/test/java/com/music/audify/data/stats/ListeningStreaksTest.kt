package com.music.audify.data.stats

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ListeningStreaksTest {
    @Test
    fun currentStreakIncludesTodayOrYesterdayAndIgnoresFutureRecords() {
        val today = LocalDate.of(2027, 1, 1)
        val activeDays = setOf(
            today.minusDays(2),
            today.minusDays(1),
            today,
            today.plusDays(1),
            today.plusDays(2),
        )

        val streaks = calculateListeningStreaks(activeDays, today)

        assertEquals(3, streaks.currentDays)
        assertEquals(3, streaks.longestDays)
    }

    @Test
    fun yesterdayKeepsCurrentStreakButAnOlderLastSessionDoesNot() {
        val today = LocalDate.of(2027, 1, 1)

        assertEquals(
            ListeningStreaks(currentDays = 2, longestDays = 2),
            calculateListeningStreaks(setOf(today.minusDays(1), today.minusDays(2)), today),
        )
        assertEquals(
            ListeningStreaks(currentDays = 0, longestDays = 2),
            calculateListeningStreaks(setOf(today.minusDays(3), today.minusDays(2)), today),
        )
    }
}
