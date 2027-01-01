package com.music.audify.ui.gamification

import com.music.audify.data.stats.GamificationListeningSnapshot
import java.time.LocalDate

/** Pure projections over Audify's existing local listening aggregates. */
data class GamificationAchievement(
    val id: String,
    val title: String,
    val description: String,
    val progress: Long,
    val target: Long,
    val unit: String,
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
) {
    val unlockedAchievements: Int get() = achievements.count(GamificationAchievement::unlocked)
    val completedQuests: Int get() = dailyQuests.count(GamificationQuest::completed) + weeklyQuests.count(GamificationQuest::completed)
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
 * XP is intentionally deterministic: one XP per recorded listening minute.
 * Quest rewards are displayed as potential rewards, not added to lifetime XP,
 * until Audify has a durable quest-completion ledger.
 */
fun buildGamificationProfile(snapshot: GamificationListeningSnapshot, today: LocalDate = LocalDate.now()): GamificationProfile {
    val midnightBonusMinutes = snapshot.overnightListeningMs / 60_000L
    val xp = calculateGamificationXp(snapshot)
    val level = (xp / XP_PER_LEVEL + 1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val intoLevel = xp % XP_PER_LEVEL
    val todayMinutes = snapshot.dailyListenedMs[today].orZero() / 60_000L
    val weekStart = today.with(java.time.DayOfWeek.MONDAY)
    val weekMinutes = snapshot.dailyListenedMs
        .filterKeys { it >= weekStart && it <= today }
        .values.sumOf { it.coerceAtLeast(0L) } / 60_000L
    val activeDaysThisWeek = snapshot.dailyListenedMs.count { (date, ms) ->
        date >= weekStart && date <= today && ms > 0L
    }.toLong()
    val midnightMinutes = midnightBonusMinutes

    val achievements = listOf(
        GamificationAchievement("night-owl", "Night Owl", "Listen for 50 hours between midnight and 5 AM.", midnightMinutes, 3_000, "minutes"),
        GamificationAchievement("century", "Century club", "Complete 100 qualified plays.", snapshot.qualifiedPlays, 100, "plays"),
        GamificationAchievement("collector", "Track collector", "Listen to 100 different tracks.", snapshot.distinctTracks.toLong(), 100, "tracks"),
        GamificationAchievement("crate-digger", "Crate digger", "Discover 25 different artists.", snapshot.distinctArtists.toLong(), 25, "artists"),
        GamificationAchievement("week-streak", "7-Day Flame", "Keep a daily listening streak for seven days.", snapshot.longestStreakDays.toLong(), 7, "days"),
        GamificationAchievement("month-streak", "Unstoppable", "Reach a 30-day unbroken listening streak.", snapshot.longestStreakDays.toLong(), 30, "days"),
        GamificationAchievement("first-hour", "First hour", "Accumulate your first hour of listening.", snapshot.totalListeningMinutes, 60, "minutes"),
        GamificationAchievement("deep-listener", "Deep listener", "Accumulate 10 hours of listening.", snapshot.totalListeningMinutes, 600, "minutes"),
        GamificationAchievement("sound-regular", "Sound regular", "Accumulate 100 hours of listening.", snapshot.totalListeningMinutes, 6_000, "minutes"),
        GamificationAchievement("five-hundred", "Five hundred club", "Complete 500 qualified plays.", snapshot.qualifiedPlays, 500, "plays"),
        GamificationAchievement("thousand-plays", "Four digits", "Complete 1,000 qualified plays.", snapshot.qualifiedPlays, 1_000, "plays"),
        GamificationAchievement("album-explorer", "Album explorer", "Listen to 25 different albums.", snapshot.distinctAlbums.toLong(), 25, "albums"),
        GamificationAchievement("album-archive", "Album archive", "Listen to 100 different albums.", snapshot.distinctAlbums.toLong(), 100, "albums"),
        GamificationAchievement("wide-discovery", "Wide discovery", "Discover 100 different artists.", snapshot.distinctArtists.toLong(), 100, "artists"),
        GamificationAchievement("track-library", "Track library", "Listen to 500 different tracks.", snapshot.distinctTracks.toLong(), 500, "tracks"),
        GamificationAchievement("fortnight-flame", "Fortnight flame", "Reach a 14-day unbroken listening streak.", snapshot.longestStreakDays.toLong(), 14, "days"),
        GamificationAchievement("century-streak", "Century streak", "Reach a 100-day unbroken listening streak.", snapshot.longestStreakDays.toLong(), 100, "days"),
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
    )
}

private fun Long?.orZero(): Long = this ?: 0L

private const val XP_PER_LEVEL = 500L
