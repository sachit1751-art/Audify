package com.music.audify.ui.gamification

import com.music.audify.data.stats.GamificationListeningSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GamificationModelTest {
    @Test
    fun listenerHubUnlockCountsThreeDistinctRecordedListeningDays() {
        val today = LocalDate.of(2026, 12, 31)
        val twoDays = snapshot(
            daily = mapOf(today to 5L, today.minusDays(2) to 8L, today.minusDays(1) to 0L, today.plusDays(1) to 99L),
        )
        val threeDays = snapshot(
            daily = mapOf(today to 5L, today.minusDays(2) to 8L, today.minusDays(5) to 3L),
        )

        assertEquals(2, listenerHubListeningDays(twoDays, today))
        assertEquals(3, listenerHubListeningDays(threeDays, today))
        assertEquals(3, LISTENER_HUB_UNLOCK_DAYS)
    }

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
    fun lifetimeXpKeepsPartialMinutesAcrossNormalAndOvernightListening() {
        val profile = buildGamificationProfile(
            snapshot(
                totalListenedMs = 119_000L,
                hourly = List(24) { hour -> if (hour == 1) 59_000L else 0L },
            ),
            LocalDate.of(2026, 12, 30),
        )

        // 119 seconds listened + 59 seconds of overnight bonus = 178 weighted seconds.
        // Flooring only once yields 2 XP; flooring the two buckets separately loses one.
        assertEquals(2L, profile.xp)
    }

    @Test
    fun levelProgressRollsOverAtEveryFiveHundredXpBoundary() {
        val today = LocalDate.of(2026, 12, 30)
        val levelOne = buildGamificationProfile(snapshot(totalListenedMs = 499L * 60_000L), today)
        val levelTwo = buildGamificationProfile(snapshot(totalListenedMs = 500L * 60_000L), today)
        val levelThree = buildGamificationProfile(snapshot(totalListenedMs = 1_000L * 60_000L), today)

        assertEquals(1, levelOne.level)
        assertEquals(499L, levelOne.xpIntoLevel)
        assertEquals(2, levelTwo.level)
        assertEquals(0L, levelTwo.xpIntoLevel)
        assertEquals(3, levelThree.level)
    }

    @Test
    fun nextMilestoneSelectsTheClosestUnfinishedAchievement() {
        val achievements = listOf(
            GamificationAchievement("long", "Long goal", "", 1, 1_000, "minutes"),
            GamificationAchievement("near", "Nearly there", "", 55, 60, "minutes"),
            GamificationAchievement("done", "Completed", "", 60, 60, "minutes"),
        )

        assertEquals("near", nextGamificationAchievement(achievements)?.id)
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
        assertEquals(3L, profile.weeklyQuests.first { it.id == "weekly-days" }.progress)
    }

    @Test
    fun expandedAchievementCollectionUsesOnlyRecordedLifetimeMilestones() {
        val profile = buildGamificationProfile(
            snapshot(
                totalListenedMs = 30L * 60_000L,
                qualifiedPlays = 500,
                tracks = 120,
                artists = 30,
                albums = 25,
                longestStreak = 14,
            ),
            LocalDate.of(2026, 12, 30),
        )

        assertEquals(17, profile.achievements.size)
        assertTrue(profile.achievements.first { it.id == "first-hour" }.unlocked.not())
        assertTrue(profile.achievements.first { it.id == "five-hundred" }.unlocked)
        assertTrue(profile.achievements.first { it.id == "album-explorer" }.unlocked)
        assertTrue(profile.achievements.first { it.id == "fortnight-flame" }.unlocked)
        assertTrue(profile.achievements.first { it.id == "century-streak" }.unlocked.not())
    }

    @Test
    fun expandedQuestsUseDailyAndWeeklyRecordedAggregates() {
        val today = LocalDate.of(2026, 12, 30)
        val profile = buildGamificationProfile(
            snapshot(
                daily = mapOf(today to 45L * 60_000L, today.minusDays(1) to 20L * 60_000L),
                dailyArtists = mapOf(today to 3, today.minusDays(1) to 2),
                dailyAlbums = mapOf(today to 2, today.minusDays(1) to 1),
                dailyTracks = mapOf(today to 5),
                dailyPlays = mapOf(today to 3L),
            ),
            today,
        )

        assertEquals(5, profile.dailyQuests.size)
        assertEquals(4, profile.weeklyQuests.size)
        assertTrue(profile.dailyQuests.first { it.id == "daily-albums" }.completed)
        assertTrue(profile.dailyQuests.first { it.id == "daily-plays" }.completed)
        assertEquals(5L, profile.weeklyQuests.first { it.id == "weekly-artists" }.progress)
        assertEquals(3L, profile.weeklyQuests.first { it.id == "weekly-albums" }.progress)
    }

    @Test
    fun dateAdvanceMovesDailyAndWeeklyQuestWindowsWithoutNewListening() {
        val sunday = LocalDate.of(2026, 12, 27)
        val listening = snapshot(
            daily = mapOf(sunday to 60L * 60_000L),
            dailyArtists = mapOf(sunday to 3),
            dailyAlbums = mapOf(sunday to 2),
            dailyTracks = mapOf(sunday to 5),
            dailyPlays = mapOf(sunday to 3L),
        )

        val sundayProfile = buildGamificationProfile(listening, sunday)
        val mondayProfile = buildGamificationProfile(listening, sunday.plusDays(1))

        assertTrue(sundayProfile.dailyQuests.all(GamificationQuest::completed))
        assertTrue(mondayProfile.dailyQuests.none(GamificationQuest::completed))
        assertEquals(0L, mondayProfile.weeklyQuests.first { it.id == "weekly-days" }.progress)
        assertEquals(0L, mondayProfile.weeklyQuests.first { it.id == "weekly-artists" }.progress)
    }

    @Test
    fun milestoneFeedbackReportsOnlyNewProgressTransitions() {
        val baseline = buildGamificationProfile(snapshot(totalListenedMs = 60L * 60_000L), LocalDate.of(2026, 12, 30))
        val updated = baseline.copy(
            level = baseline.level + 1,
            achievements = baseline.achievements.map { achievement ->
                if (achievement.id == "century") achievement.copy(progress = achievement.target) else achievement
            },
            dailyQuests = baseline.dailyQuests.map { quest ->
                if (quest.id == "daily-minutes") quest.copy(progress = quest.target) else quest
            },
        )

        val feedback = buildGamificationMilestoneFeedback(baseline, updated)

        assertEquals(
            "Level ${updated.level} reached · Achievement unlocked: Century club · Quest completed: Listen for 30 mins",
            feedback?.message,
        )
        assertEquals(GamificationMilestoneKind.LEVEL_UP, feedback?.kind)
    }

    @Test
    fun milestoneFeedbackIsAbsentWhenNothingNewWasCompleted() {
        val profile = buildGamificationProfile(snapshot(totalListenedMs = 60L * 60_000L), LocalDate.of(2026, 12, 30))

        assertEquals(null, buildGamificationMilestoneFeedback(profile, profile))
    }

    @Test
    fun achievementAndQuestFeedbackAreClassifiedByTheHighestPriorityTransition() {
        val baseline = buildGamificationProfile(snapshot(totalListenedMs = 60L * 60_000L), LocalDate.of(2026, 12, 30))
        val achievementUnlocked = baseline.copy(
            achievements = baseline.achievements.map { achievement ->
                if (achievement.id == "century") achievement.copy(progress = achievement.target) else achievement
            },
        )
        val questCompleted = baseline.copy(
            dailyQuests = baseline.dailyQuests.map { quest ->
                if (quest.id == "daily-minutes") quest.copy(progress = quest.target) else quest
            },
        )

        assertEquals(
            GamificationMilestoneKind.ACHIEVEMENT,
            buildGamificationMilestoneFeedback(baseline, achievementUnlocked)?.kind,
        )
        assertEquals(
            GamificationMilestoneKind.QUEST,
            buildGamificationMilestoneFeedback(baseline, questCompleted)?.kind,
        )
        assertEquals(null, buildGamificationMilestoneFeedback(achievementUnlocked, achievementUnlocked))
    }

    @Test
    fun listenerRankTiersMapLevelsAndExposeNextRankMilestone() {
        assertEquals("First Spin", listenerRankForLevel(0).title)
        assertEquals("Regular", listenerRankForLevel(1).nextRankTitle)
        assertEquals(3, listenerRankForLevel(2).nextRankLevel)
        assertEquals("Regular", listenerRankForLevel(3).title)
        assertEquals("Crate Digger", listenerRankForLevel(6).title)
        assertEquals("Deep Cut", listenerRankForLevel(10).title)
        assertEquals("Audiophile", listenerRankForLevel(15).title)
        assertEquals("Sound Archivist", listenerRankForLevel(25).title)
        val top = listenerRankForLevel(40)
        assertEquals("Lifetime Collector", top.title)
        assertEquals(null, top.nextRankTitle)
        assertEquals(null, top.nextRankLevel)
    }

    @Test
    fun xpBreakdownPreservesTotalWithOvernightBonus() {
        val snap = snapshot(
            totalListenedMs = 120L * 60_000L,
            hourly = List(24) { hour -> if (hour == 2) 45L * 60_000L else 0L },
        )

        val breakdown = calculateXpBreakdown(snap)

        assertEquals(120L, breakdown.baseMinutesXp)
        assertEquals(45L, breakdown.overnightBonusXp)
        assertEquals(165L, breakdown.totalXp)
        assertEquals(breakdown.baseMinutesXp + breakdown.overnightBonusXp, breakdown.totalXp)
    }

    @Test
    fun achievementsClosestToUnlockFiltersDoneAndSortsByFractionThenRemaining() {
        val items = listOf(
            GamificationAchievement("done", "Done", "", 10, 10, "plays", GamificationAchievementCategory.PLAYS),
            GamificationAchievement("far", "Far", "", 1, 100, "plays", GamificationAchievementCategory.PLAYS),
            GamificationAchievement("tied-large", "Tied large", "", 50, 100, "plays", GamificationAchievementCategory.PLAYS),
            GamificationAchievement("tied-small", "Tied small", "", 5, 10, "plays", GamificationAchievementCategory.PLAYS),
            GamificationAchievement("near", "Near", "", 9, 10, "plays", GamificationAchievementCategory.PLAYS),
        )

        assertEquals(listOf("near", "tied-small", "tied-large", "far"), achievementsClosestToUnlock(items).map { it.id })
    }

    @Test
    fun allProfileAchievementsAreAssignedValidCategories() {
        val profile = buildGamificationProfile(snapshot(), LocalDate.of(2026, 12, 30))
        val categories = profile.achievements.map { it.category }.toSet()

        assertTrue(categories.containsAll(GamificationAchievementCategory.entries))
    }

    private fun snapshot(
        totalListenedMs: Long = 0L,
        hourly: List<Long> = List(24) { 0L },
        daily: Map<LocalDate, Long> = emptyMap(),
        qualifiedPlays: Long = 0L,
        tracks: Int = 0,
        artists: Int = 0,
        albums: Int = 0,
        dailyArtists: Map<LocalDate, Int> = emptyMap(),
        dailyAlbums: Map<LocalDate, Int> = emptyMap(),
        dailyTracks: Map<LocalDate, Int> = emptyMap(),
        dailyPlays: Map<LocalDate, Long> = emptyMap(),
        currentStreak: Int = 0,
        longestStreak: Int = 0,
    ) = GamificationListeningSnapshot(
        totalListenedMs = totalListenedMs,
        qualifiedPlays = qualifiedPlays,
        distinctTracks = tracks,
        distinctArtists = artists,
        distinctAlbums = albums,
        dailyListenedMs = daily,
        hourlyListenedMs = hourly,
        dailyDistinctArtists = dailyArtists,
        dailyDistinctAlbums = dailyAlbums,
        dailyDistinctTracks = dailyTracks,
        dailyQualifiedPlays = dailyPlays,
        currentStreakDays = currentStreak,
        longestStreakDays = longestStreak,
        firstListeningDate = daily.keys.minOrNull(),
        lastListeningDate = daily.keys.maxOrNull(),
    )
}
