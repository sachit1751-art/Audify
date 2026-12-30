package com.music.audify.ui.gamification

import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.music.audify.data.settings.AppSettings
import com.music.audify.data.stats.GamificationListeningSnapshot
import com.music.audify.data.stats.ListeningStats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import com.music.audify.ui.motion.MotionTokens

private enum class GamificationSection(val label: String) {
    OVERVIEW("Overview"), QUESTS("Quests"), ACHIEVEMENTS("Achievements"), STREAKS("Streaks"),
}

@Composable
fun GamificationScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var snapshot by remember { mutableStateOf<GamificationListeningSnapshot?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var retryKey by remember { mutableStateOf(0) }
    var section by rememberSaveable { mutableStateOf(GamificationSection.OVERVIEW) }
    var selectedAchievement by remember { mutableStateOf<GamificationAchievement?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()

    LaunchedEffect(lifecycle, retryKey) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    snapshot = ListeningStats.gamificationSnapshot()
                    loadFailed = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    loadFailed = true
                }
                delay(30_000L)
            }
        }
    }

    val profile = snapshot?.let(::buildGamificationProfile)
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Listener Hub", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Your listening progress, milestones and challenges.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
        }
        if (profile == null) {
            Column(Modifier.fillMaxWidth().padding(top = 72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (loadFailed) {
                    Text("Your listening history couldn't be loaded.", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = { retryKey++ }, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Try again")
                    }
                } else {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text("Reading your listening history…", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            return@Column
        }

        if (profile.snapshot.totalListenedMs <= 0L) {
            EmptyListenerState(onBack)
            return@Column
        }

        LevelCard(profile, reduceMotion)
        SectionPicker(selected = section, onSelect = { section = it })
        AnimatedContent(
            targetState = section,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(tween(MotionTokens.SHORT_FADE_MS, easing = MotionTokens.STANDARD_EASING)) +
                        slideInVertically(tween(MotionTokens.CONTENT_TRANSITION_MS, easing = MotionTokens.STANDARD_EASING)) { it / 40 }) togetherWith
                        fadeOut(tween(MotionTokens.SHORT_FADE_MS, easing = MotionTokens.STANDARD_EASING))
                }
            },
            label = "listenerHubSection",
        ) { activeSection ->
            when (activeSection) {
                GamificationSection.OVERVIEW -> OverviewSection(profile, onOpenAchievements = { section = GamificationSection.ACHIEVEMENTS })
                GamificationSection.QUESTS -> QuestsSection(profile)
                GamificationSection.ACHIEVEMENTS -> AchievementsSection(profile, reduceMotion, onSelect = { selectedAchievement = it })
                GamificationSection.STREAKS -> StreaksSection(profile)
            }
        }
        Text(
            "All progress is calculated from listening recorded on this device. Private listening is not counted.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
        )
    }
    selectedAchievement?.let { achievement ->
        AlertDialog(
            onDismissRequest = { selectedAchievement = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(if (achievement.unlocked) "Achievement unlocked" else "Achievement details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(achievement.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text(achievement.description)
                    LinearProgressIndicator(progress = { achievement.fraction }, modifier = Modifier.fillMaxWidth().height(6.dp), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                    Text("${achievement.progress.coerceAtMost(achievement.target)} / ${achievement.target} ${achievement.unit}")
                }
            },
            confirmButton = { TextButton(onClick = { selectedAchievement = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun EmptyListenerState(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text("Meet Neko, your listening companion", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
        Text("Earn XP, unlock achievements, and build streaks naturally by listening to music. Your progress starts with your first recorded session.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        Text("LEVEL 1  ·  0 XP  ·  0 DAY STREAK", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp))
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 12.dp)) { Text("Back to Home") }
    }
}

@Composable
private fun LevelCard(profile: GamificationProfile, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val targetProgress = profile.xpIntoLevel.toFloat() / profile.xpForNextLevel.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(
            durationMillis = MotionTokens.duration(reduceMotion, MotionTokens.STANDARD_MS),
            easing = MotionTokens.STANDARD_EASING,
        ),
        label = "listenerHubLevelProgress",
    )
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Level ${profile.level}", color = colors.onSurface, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("${profile.xp} lifetime XP", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Level ${profile.level + 1}", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("next milestone", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            Text("1 XP per listening minute · double XP from 12:00–4:59 AM", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(7.dp),
                color = colors.primary,
                trackColor = colors.outlineVariant,
            )
            Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${profile.xpIntoLevel} / ${profile.xpForNextLevel} XP", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Text("${profile.xpForNextLevel - profile.xpIntoLevel} XP remaining", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SectionPicker(selected: GamificationSection, onSelect: (GamificationSection) -> Unit) {
    PrimaryScrollableTabRow(
        selectedTabIndex = GamificationSection.entries.indexOf(selected),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
        edgePadding = 18.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        GamificationSection.entries.forEach { item ->
            Tab(
                selected = selected == item,
                onClick = { onSelect(item) },
                text = { Text(item.label, style = MaterialTheme.typography.labelLarge, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun OverviewSection(profile: GamificationProfile, onOpenAchievements: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val nextMilestone = profile.achievements.filterNot { it.unlocked }.minByOrNull { it.fraction }
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Your listening", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Since you started using Audify · this device", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("LISTENED", formatHours(profile.snapshot.totalListenedMs), Modifier.weight(1f), "Total recorded listening time")
            StatCard("QUALIFIED PLAYS", profile.snapshot.qualifiedPlays.toString(), Modifier.weight(1f), "Plays that met Audify's tracking rule")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("TRACKS", profile.snapshot.distinctTracks.toString(), Modifier.weight(1f), "Different tracks recorded")
            StatCard("ARTISTS", profile.snapshot.distinctArtists.toString(), Modifier.weight(1f), "Different artists recorded")
        }
        nextMilestone?.let { milestone ->
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenAchievements),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Next milestone", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Explore achievements", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    Text(milestone.title, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                    Text(milestone.description, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
                    LinearProgressIndicator(progress = { milestone.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 11.dp).height(5.dp), color = colors.primary, trackColor = colors.outlineVariant)
                    Text("${milestone.progress.coerceAtMost(milestone.target)} / ${milestone.target} ${milestone.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenAchievements)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                    Text("  Achievements", color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${profile.unlockedAchievements}/${profile.achievements.size}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "View achievements", tint = colors.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp).size(18.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text("${profile.unlockedAchievements} unlocked from your listening history", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.primary, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile.identity, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(profile.identityDescription, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (profile.snapshot.distinctAlbums >= 3) {
            Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Album discovery unlocked", color = colors.onSurface, fontWeight = FontWeight.Bold)
                        Text("Three different albums are in your listening history.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Album discovery", color = colors.onSurface, fontWeight = FontWeight.Bold)
                        Text("Explore ${3 - profile.snapshot.distinctAlbums} more albums to unlock.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier, description: String? = null) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(15.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
            description?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp)) }
        }
    }
}

@Composable
private fun QuestsSection(profile: GamificationProfile) {
    val zone = ZoneId.systemDefault()
    val now = ZonedDateTime.now(zone)
    val nextDailyReset = now.toLocalDate().plusDays(1).atStartOfDay(zone)
    val nextWeeklyReset = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay(zone)
    val resetFormatter = remember { DateTimeFormatter.ofPattern("EEE, h:mm a", Locale.getDefault()) }
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Daily quests", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Resets ${nextDailyReset.format(resetFormatter)} · local time", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        profile.dailyQuests.forEach { QuestCard(it, "Daily goal reached") }
        Text("Weekly quests", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
        Text("Resets ${nextWeeklyReset.format(resetFormatter)} · local time", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        profile.weeklyQuests.forEach { QuestCard(it, "Weekly goal reached") }
    }
}

@Composable
private fun QuestCard(quest: GamificationQuest, completedMessage: String) {
    val colors = MaterialTheme.colorScheme
    Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow), shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(quest.title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                    Text(quest.description, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
                }
                Text(if (quest.completed) "Completed" else "In progress", color = if (quest.completed) colors.primary else colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = { quest.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 13.dp).height(5.dp), color = colors.primary, trackColor = colors.outlineVariant)
            Text("${quest.progress.coerceAtMost(quest.target)} / ${quest.target} ${quest.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 7.dp))
            if (quest.completed) Text(completedMessage, color = colors.primary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
        }
    }
}

@Composable
private fun AchievementsSection(profile: GamificationProfile, reduceMotion: Boolean, onSelect: (GamificationAchievement) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val configuration = LocalConfiguration.current
    val singleColumn = configuration.fontScale >= 1.3f || configuration.screenWidthDp < 380
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Achievements", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${profile.unlockedAchievements} of ${profile.achievements.size} unlocked", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (singleColumn) {
            profile.achievements.forEach { AchievementCard(it, reduceMotion, Modifier.fillMaxWidth(), onSelect) }
        } else {
            profile.achievements.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { achievement -> AchievementCard(achievement, reduceMotion, Modifier.weight(1f), onSelect) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(
    achievement: GamificationAchievement,
    reduceMotion: Boolean,
    modifier: Modifier,
    onSelect: (GamificationAchievement) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember(achievement.id) { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) MotionTokens.PRESS_SCALE else 1f,
        animationSpec = if (reduceMotion) snap() else spring(stiffness = 650f),
        label = "achievementPress",
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = if (achievement.unlocked) colors.surfaceContainer else colors.surfaceContainerLow),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.heightIn(min = 164.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button) { onSelect(achievement) }
            .animateContentSize(),
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Surface(shape = CircleShape, color = if (achievement.unlocked) colors.primaryContainer else colors.surfaceContainerHigh, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = if (achievement.unlocked) colors.onPrimaryContainer else colors.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            }
            Text(achievement.title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            Text(achievement.description, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, lineHeight = MaterialTheme.typography.bodySmall.lineHeight)
            Spacer(Modifier.weight(1f))
            LinearProgressIndicator(progress = { achievement.fraction }, modifier = Modifier.fillMaxWidth().height(5.dp), color = colors.primary, trackColor = colors.outlineVariant)
            Text(if (achievement.unlocked) "Unlocked" else "${achievement.progress.coerceAtMost(achievement.target)}/${achievement.target} ${achievement.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StreaksSection(profile: GamificationProfile) {
    val today = LocalDate.now()
    val weekStart = today.with(DayOfWeek.MONDAY)
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Streaks", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("CURRENT STREAK", "${profile.snapshot.currentStreakDays} days", Modifier.weight(1f))
            StatCard("BEST STREAK", "${profile.snapshot.longestStreakDays} days", Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("This week", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    (0L..6L).forEach { offset ->
                        val date = weekStart.plusDays(offset)
                        val active = (profile.snapshot.dailyListenedMs[date] ?: 0L) > 0L
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(shape = CircleShape, color = if (active) colors.primaryContainer else colors.surfaceContainerHigh, modifier = Modifier.size(32.dp)) {
                                if (active) Icon(Icons.Rounded.TaskAlt, null, tint = colors.onPrimaryContainer, modifier = Modifier.padding(7.dp))
                            }
                            Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
        Text("Listening days are reconstructed from Audify's saved daily totals. Older records without daily totals cannot extend a streak.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatHours(ms: Long): String {
    val minutes = ms.coerceAtLeast(0L) / 60_000L
    val hours = minutes / 60L
    val remainder = minutes % 60L
    return if (hours > 0L) "${hours}h ${remainder}m" else "${minutes}m"
}
