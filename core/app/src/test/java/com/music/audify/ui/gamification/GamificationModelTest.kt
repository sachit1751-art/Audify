package com.music.audify.ui.gamification

import com.music.audify.data.stats.GamificationListeningSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GamificationModelTest {
    @Test
    fun lifetimeXpIncludesDoubleXpForMidnightListening() {
        val snapshot = snapshot(
            totalListenedMs = 120L * 60_000L,
            hourly = List(24) { hour -> if (hour == 1) 60L * 60_000L else 0L },
        )

        val profile = buildGamificationProfile(snapshot, LocalDate.of(2026, 12, 30))

        assertEquals(180L, profile.xp)
        assertEquals(1, profile.level)
        assertEquals(180L, profile.xpIntoLevel)
    }

    @Test
    fun streaksAndAchievementProgressUseRecordedDailyData() {
        val today = LocalDate.of(2026, 12, 30)
        val days = (0L..6L).associate { today.minusDays(it) to 10L * 60_000L }
        val snapshot = snapshot(daily = days, currentStreak = 7, longestStreak = 7)

        val profile = buildGamificationProfile(snapshot, today)

        assertEquals(7, profile.snapshot.currentStreakDays)
        assertEquals(7, profile.snapshot.longestStreakDays)
        assertTrue(profile.achievements.first { it.id == "week-streak" }.unlocked)
        assertEquals(3L, profile.weeklyQuests.last().progress)
    }

    private fun snapshot(
        totalListenedMs: Long = 0L,
        hourly: List<Long> = List(24) { 0L },
        daily: Map<LocalDate, Long> = emptyMap(),
        currentStreak: Int = 0,
        longestStreak: Int = 0,
    ) = GamificationListeningSnapshot(
        totalListenedMs = totalListenedMs,
        qualifiedPlays = 0,
        distinctTracks = 0,
        distinctArtists = 0,
        distinctAlbums = 0,
        dailyListenedMs = daily,
        hourlyListenedMs = hourly,
        dailyDistinctArtists = emptyMap(),
        dailyDistinctAlbums = emptyMap(),
        dailyDistinctTracks = emptyMap(),
        dailyQualifiedPlays = emptyMap(),
        currentStreakDays = currentStreak,
        longestStreakDays = longestStreak,
        firstListeningDate = daily.keys.minOrNull(),
        lastListeningDate = daily.keys.maxOrNull(),
    )
}
