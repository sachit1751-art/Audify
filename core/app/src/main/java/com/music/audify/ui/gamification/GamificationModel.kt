package com.music.audify.ui.gamification

import com.music.audify.data.stats.GamificationListeningSnapshot
import java.time.DayOfWeek
import java.time.LocalDate

enum class GamificationAchievementCategory(val label: String) {
    TIME("Listening time"),
    PLAYS("Plays"),
    DISCOVERY("Discovery"),
    STREAKS("Streaks"),
    NIGHT("Late night"),
}

data class ListenerRank(
    val title: String,
    val minLevel: Int,
    val nextRankTitle: String?,
    val nextRankLevel: Int?,
)

data class GamificationXpBreakdown(
    val baseMinutesXp: Long,
    val overnightBonusXp: Long,
    val totalXp: Long,
)

/** Pure projections over Audify's existing local listening aggregates. */
data class GamificationAchievement(
    val id: String,
    val title: String,
    val description: String,
    val progress: Long,
    val target: Long,
    val unit: String,
    val category: GamificationAchievementCategory = GamificationAchievementCategory.TIME,
) {
    val unlocked: Boolean get() = progress >= target
    val fraction: Float get() = (progress.toDouble() / target.coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f)
}

data class GamificationQuest(
    val id: String,
    val title: String,
    val description: String,
    val progress: Long,
    val target: Long,
    val unit: String,
) {
    val completed: Boolean get() = progress >= target
    val fraction: Float get() = (progress.toDouble() / target.coerceAtLeast(1L)).toFloat().coerceIn(0f, 1f)
}

data class GamificationProfile(
    val xp: Long,
    val level: Int,
    val xpIntoLevel: Long,
    val xpForNextLevel: Long,
    val achievements: List<GamificationAchievement>,
    val dailyQuests: List<GamificationQuest>,
    val weeklyQuests: List<GamificationQuest>,
    val identity: String,
    val identityDescription: String,
    val snapshot: GamificationListeningSnapshot,
    val rank: ListenerRank = listenerRankForLevel(level),
    val xpBreakdown: GamificationXpBreakdown = calculateXpBreakdown(snapshot),
) {
    val unlockedAchievements: Int get() = achievements.count(GamificationAchievement::unlocked)
    val completedQuests: Int get() = dailyQuests.count(GamificationQuest::completed) + weeklyQuests.count(GamificationQuest::completed)
}

/** Deterministic rank tiers derived purely from the listener's current level. */
fun listenerRankForLevel(level: Int): ListenerRank {
    val safeLevel = level.coerceAtLeast(1)
    return when (safeLevel) {
        in 1..2 -> ListenerRank("First Spin", 1, "Regular", 3)
        in 3..5 -> ListenerRank("Regular", 3, "Crate Digger", 6)
        in 6..9 -> ListenerRank("Crate Digger", 6, "Deep Cut", 10)
        in 10..14 -> ListenerRank("Deep Cut", 10, "Audiophile", 15)
        in 15..24 -> ListenerRank("Audiophile", 15, "Sound Archivist", 25)
        in 25..39 -> ListenerRank("Sound Archivist", 25, "Lifetime Collector", 40)
        else -> ListenerRank("Lifetime Collector", 40, null, null)
    }
}

/** Splits total lifetime XP into base listening minutes and the overnight 2x bonus portion. */
fun calculateXpBreakdown(snapshot: GamificationListeningSnapshot): GamificationXpBreakdown {
    val totalXp = calculateGamificationXp(snapshot)
    val baseXp = snapshot.totalListeningMinutes.coerceIn(0L, totalXp)
    val overnightBonus = (totalXp - baseXp).coerceAtLeast(0L)
    return GamificationXpBreakdown(
        baseMinutesXp = baseXp,
        overnightBonusXp = overnightBonus,
        totalXp = totalXp,
    )
}

/** Number of distinct calendar days with recorded listening, regardless of streak continuity. */
fun listenerHubListeningDays(
    snapshot: GamificationListeningSnapshot,
    today: LocalDate = LocalDate.now(),
): Int = snapshot.dailyListenedMs.count { (date, listenedMs) -> date <= today && listenedMs > 0L }

/** XP is calculated from weighted milliseconds so partial minutes are not discarded twice. */
fun calculateGamificationXp(snapshot: GamificationListeningSnapshot): Long {
    return snapshot.lifetimeXp
}

/** The next milestone is the unfinished achievement closest to completion. */
fun nextGamificationAchievement(achievements: List<GamificationAchievement>): GamificationAchievement? =
    achievements.asSequence()
        .filterNot(GamificationAchievement::unlocked)
        .maxByOrNull(GamificationAchievement::fraction)

/** Orders unfinished achievements closest-to-unlock first, breaking ties by smaller remaining target. */
fun achievementsClosestToUnlock(achievements: List<GamificationAchievement>): List<GamificationAchievement> =
    achievements.filterNot(GamificationAchievement::unlocked)
        .sortedWith(
            compareByDescending<GamificationAchievement> { it.fraction }
                .thenBy { (it.target - it.progress).coerceAtLeast(0L) }
                .thenBy { it.title },
        )

const val LISTENER_HUB_UNLOCK_DAYS = 3

enum class GamificationMilestoneKind { LEVEL_UP, ACHIEVEMENT, QUEST }

data class GamificationMilestoneFeedback(
    val message: String,
    val kind: GamificationMilestoneKind,
)

/** Reports only progress transitions observed during the current Listener Hub session. */
fun buildGamificationMilestoneFeedback(
    previous: GamificationProfile,
    current: GamificationProfile,
): GamificationMilestoneFeedback? {
    val messages = buildList {
        if (current.level > previous.level) add("Level ${current.level} reached")

        val previouslyUnlocked = previous.achievements.asSequence()
            .filter(GamificationAchievement::unlocked)
            .map(GamificationAchievement::id)
            .toSet()
        val newlyUnlocked = current.achievements.filter {
            it.unlocked && it.id !in previouslyUnlocked
        }
        when (newlyUnlocked.size) {
            1 -> add("Achievement unlocked: ${newlyUnlocked.single().title}")
            in 2..Int.MAX_VALUE -> add("${newlyUnlocked.size} achievements unlocked")
        }

        val previouslyCompleted = (previous.dailyQuests + previous.weeklyQuests)
            .asSequence().filter(GamificationQuest::completed).map(GamificationQuest::id).toSet()
        val newlyCompleted = (current.dailyQuests + current.weeklyQuests).filter {
            it.completed && it.id !in previouslyCompleted
        }
        when (newlyCompleted.size) {
            1 -> add("Quest completed: ${newlyCompleted.single().title}")
            in 2..Int.MAX_VALUE -> add("${newlyCompleted.size} quests completed")
        }
    }
    if (messages.isEmpty()) return null
    val kind = when {
        current.level > previous.level -> GamificationMilestoneKind.LEVEL_UP
        current.achievements.any { achievement ->
            achievement.unlocked && previous.achievements.none { it.id == achievement.id && it.unlocked }
        } -> GamificationMilestoneKind.ACHIEVEMENT
        else -> GamificationMilestoneKind.QUEST
    }
    return GamificationMilestoneFeedback(messages.joinToString(" · "), kind)
}

/**
 * XP is intentionally deterministic: one XP per recorded listening minute,
 * with listening between midnight and 4:59 AM counted twice.
 * Quest rewards are displayed as progress goals, not added to lifetime XP,
 * until Audify has a durable quest-completion ledger.
 */
fun buildGamificationProfile(snapshot: GamificationListeningSnapshot, today: LocalDate = LocalDate.now()): GamificationProfile {
    val midnightBonusMinutes = snapshot.overnightListeningMs / 60_000L
    val xp = calculateGamificationXp(snapshot)
    val level = (xp / XP_PER_LEVEL + 1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val intoLevel = xp % XP_PER_LEVEL
    val todayMinutes = snapshot.dailyListenedMs[today].orZero() / 60_000L
    val weekStart = today.with(DayOfWeek.MONDAY)
    val weekMinutes = snapshot.dailyListenedMs
        .filterKeys { it >= weekStart && it <= today }
        .values.sumOf { it.coerceAtLeast(0L) } / 60_000L
    val activeDaysThisWeek = snapshot.dailyListenedMs.count { (date, ms) ->
        date >= weekStart && date <= today && ms > 0L
    }.toLong()
    val midnightMinutes = midnightBonusMinutes

    val achievements = listOf(
        GamificationAchievement("night-owl", "Night Owl", "Listen for 50 hours between midnight and 5 AM.", midnightMinutes, 3_000, "minutes", GamificationAchievementCategory.NIGHT),
        GamificationAchievement("century", "Century club", "Complete 100 qualified plays.", snapshot.qualifiedPlays, 100, "plays", GamificationAchievementCategory.PLAYS),
        GamificationAchievement("collector", "Track collector", "Listen to 100 different tracks.", snapshot.distinctTracks.toLong(), 100, "tracks", GamificationAchievementCategory.DISCOVERY),
        GamificationAchievement("crate-digger", "Crate digger", "Discover 25 different artists.", snapshot.distinctArtists.toLong(), 25, "artists", GamificationAchievementCategory.DISCOVERY),
        GamificationAchievement("week-streak", "7-Day Flame", "Keep a daily listening streak for seven days.", snapshot.longestStreakDays.toLong(), 7, "days", GamificationAchievementCategory.STREAKS),
        GamificationAchievement("month-streak", "Unstoppable", "Reach a 30-day unbroken listening streak.", snapshot.longestStreakDays.toLong(), 30, "days", GamificationAchievementCategory.STREAKS),
        GamificationAchievement("first-hour", "First hour", "Accumulate your first hour of listening.", snapshot.totalListeningMinutes, 60, "minutes", GamificationAchievementCategory.TIME),
        GamificationAchievement("deep-listener", "Deep listener", "Accumulate 10 hours of listening.", snapshot.totalListeningMinutes, 600, "minutes", GamificationAchievementCategory.TIME),
        GamificationAchievement("sound-regular", "Sound regular", "Accumulate 100 hours of listening.", snapshot.totalListeningMinutes, 6_000, "minutes", GamificationAchievementCategory.TIME),
        GamificationAchievement("five-hundred", "Five hundred club", "Complete 500 qualified plays.", snapshot.qualifiedPlays, 500, "plays", GamificationAchievementCategory.PLAYS),
        GamificationAchievement("thousand-plays", "Four digits", "Complete 1,000 qualified plays.", snapshot.qualifiedPlays, 1_000, "plays", GamificationAchievementCategory.PLAYS),
        GamificationAchievement("album-explorer", "Album explorer", "Listen to 25 different albums.", snapshot.distinctAlbums.toLong(), 25, "albums", GamificationAchievementCategory.DISCOVERY),
        GamificationAchievement("album-archive", "Album archive", "Listen to 100 different albums.", snapshot.distinctAlbums.toLong(), 100, "albums", GamificationAchievementCategory.DISCOVERY),
        GamificationAchievement("wide-discovery", "Wide discovery", "Discover 100 different artists.", snapshot.distinctArtists.toLong(), 100, "artists", GamificationAchievementCategory.DISCOVERY),
        GamificationAchievement("track-library", "Track library", "Listen to 500 different tracks.", snapshot.distinctTracks.toLong(), 500, "tracks", GamificationAchievementCategory.DISCOVERY),
        GamificationAchievement("fortnight-flame", "Fortnight flame", "Reach a 14-day unbroken listening streak.", snapshot.longestStreakDays.toLong(), 14, "days", GamificationAchievementCategory.STREAKS),
        GamificationAchievement("century-streak", "Century streak", "Reach a 100-day unbroken listening streak.", snapshot.longestStreakDays.toLong(), 100, "days", GamificationAchievementCategory.STREAKS),
    )
    val daily = listOf(
        GamificationQuest("daily-minutes", "Listen for 30 mins", "Spend 30 minutes listening today.", todayMinutes, 30, "min"),
        GamificationQuest("daily-artists", "Listen to 3 artists", "Listen to three different artists today.", (snapshot.dailyDistinctArtists[today] ?: 0).toLong(), 3, "artists"),
        GamificationQuest("daily-tracks", "Listen to 5 tracks", "Listen to five different tracks today.", (snapshot.dailyDistinctTracks[today] ?: 0).toLong(), 5, "tracks"),
        GamificationQuest("daily-albums", "Album sampler", "Explore two different albums today.", (snapshot.dailyDistinctAlbums[today] ?: 0).toLong(), 2, "albums"),
        GamificationQuest("daily-plays", "Three complete plays", "Complete three qualified plays today.", (snapshot.dailyQualifiedPlays[today] ?: 0L), 3, "plays"),
    )
    val weekly = listOf(
        GamificationQuest("weekly-minutes", "A week in sound", "Listen for 180 minutes this week.", weekMinutes, 180, "min"),
        GamificationQuest("weekly-days", "Keep the rhythm", "Listen on three different days this week.", activeDaysThisWeek, 3, "days"),
        GamificationQuest("weekly-artists", "Artist explorer", "Listen across 10 artist-days this week.", snapshot.dailyDistinctArtists.filterKeys { it >= weekStart && it <= today }.values.sum().toLong(), 10, "artist-days"),
        GamificationQuest("weekly-albums", "Album explorer", "Listen across five album-days this week.", snapshot.dailyDistinctAlbums.filterKeys { it >= weekStart && it <= today }.values.sum().toLong(), 5, "album-days"),
    )

    val peakHour = snapshot.hourlyListenedMs.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0L }?.index
    val (identity, identityDescription) = when (peakHour ?: -1) {
        in 22..23, in 0..4 -> "Night listener" to "Your listening history peaks late at night."
        in 5..10 -> "Early listener" to "Your listening history starts early in the day."
        in 11..16 -> "Daytime listener" to "Your listening history is strongest during the day."
        in 17..21 -> "Evening listener" to "Your listening history peaks in the evening."
        else -> "Listener in progress" to "Your listening identity will emerge as more listening is recorded."
    }

    return GamificationProfile(
        xp = xp,
        level = level,
        xpIntoLevel = intoLevel,
        xpForNextLevel = XP_PER_LEVEL,
        achievements = achievements,
        dailyQuests = daily,
        weeklyQuests = weekly,
        identity = identity,
        identityDescription = identityDescription,
        snapshot = snapshot,
        rank = listenerRankForLevel(level),
        xpBreakdown = calculateXpBreakdown(snapshot),
    )
}

private fun Long?.orZero(): Long = this ?: 0L

private const val XP_PER_LEVEL = 500L
