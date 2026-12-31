package com.music.audify.ui.gamification

import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.music.audify.ui.components.LocalPixelCatController
import com.music.audify.ui.components.PixelCatPose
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
    OVERVIEW("Overview"), QUESTS("Quests"), ACHIEVEMENTS("Achievements"), STREAKS("Streaks"), ABOUT("About"),
}

private data class MilestoneSnackbarEvent(val id: Long, val message: String)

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
    var milestoneEvent by remember { mutableStateOf<MilestoneSnackbarEvent?>(null) }
    var milestoneEventId by remember { mutableLongStateOf(0L) }
    var lastProcessedProfile by remember { mutableStateOf<GamificationProfile?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val pixelCatController = LocalPixelCatController.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val currentPixelCatController by rememberUpdatedState(pixelCatController)
    val currentReduceMotion by rememberUpdatedState(reduceMotion)

    LaunchedEffect(lifecycle, retryKey) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    val nextSnapshot = ListeningStats.gamificationSnapshot()
                    if (snapshot != nextSnapshot) snapshot = nextSnapshot
                    if (loadFailed) loadFailed = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (!loadFailed) loadFailed = true
                }
                delay(30_000L)
            }
        }
    }

    LaunchedEffect(snapshot, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val currentSnapshot = snapshot ?: return@repeatOnLifecycle
            val currentProfile = buildGamificationProfile(currentSnapshot)
            val previousProfile = lastProcessedProfile
            // Advance the baseline before dispatching effects so lifecycle restarts cannot replay it.
            lastProcessedProfile = currentProfile
            if (previousProfile != null) {
                val feedback = buildGamificationMilestoneFeedback(previousProfile, currentProfile)
                if (feedback != null) {
                    if (!currentReduceMotion) {
                        val reaction = when (feedback.kind) {
                            GamificationMilestoneKind.LEVEL_UP -> Triple(
                                PixelCatPose.MUSIC_DANCE,
                                "Level ${currentProfile.level}! That's a new milestone!",
                                3_000L,
                            )
                            GamificationMilestoneKind.ACHIEVEMENT -> Triple(
                                PixelCatPose.PAW_WAVE,
                                feedback.message.substringBefore(" · ") + "!",
                                3_000L,
                            )
                            GamificationMilestoneKind.QUEST -> Triple(
                                PixelCatPose.ALERT,
                                feedback.message.substringBefore(" · ") + "!",
                                2_600L,
                            )
                        }
                        currentPixelCatController?.react(
                            nextPose = reaction.first,
                            message = reaction.second,
                            durationMs = reaction.third,
                            priority = 80,
                        )
                    }
                    milestoneEventId += 1L
                    milestoneEvent = MilestoneSnackbarEvent(milestoneEventId, feedback.message)
                }
            }
        }
    }

    LaunchedEffect(milestoneEvent?.id, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val event = milestoneEvent ?: return@repeatOnLifecycle
            snackbarHostState.showSnackbar(event.message)
            if (milestoneEvent?.id == event.id) milestoneEvent = null
        }
    }

    val profile = snapshot?.let(::buildGamificationProfile)
    val screenColors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.fillMaxSize().drawBehind {
            drawRect(screenColors.background)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(screenColors.primary.copy(alpha = 0.13f), androidx.compose.ui.graphics.Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.04f),
                    radius = size.width * 0.9f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(screenColors.tertiary.copy(alpha = 0.07f), androidx.compose.ui.graphics.Color.Transparent),
                    center = Offset(size.width * 0.02f, size.height * 0.72f),
                    radius = size.width * 0.75f,
                ),
            )
        },
    ) {
      Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
              .padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
      ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Listener Hub", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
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

        val listeningDays = listenerHubListeningDays(profile.snapshot)
        if (listeningDays < LISTENER_HUB_UNLOCK_DAYS) {
            EmptyListenerState(listeningDays = listeningDays, onBack = onBack)
            return@Column
        }

        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(28.dp),
            color = screenColors.surface.copy(alpha = 0.94f),
            border = androidx.compose.foundation.BorderStroke(1.dp, screenColors.outlineVariant.copy(alpha = 0.42f)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp)
                    .then(if (reduceMotion) Modifier else Modifier.animateContentSize()),
            ) {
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
                        GamificationSection.OVERVIEW -> OverviewSection(
                            profile,
                            onOpenQuests = { section = GamificationSection.QUESTS },
                            onOpenAchievements = { section = GamificationSection.ACHIEVEMENTS },
                        )
                        GamificationSection.QUESTS -> QuestsSection(profile, reduceMotion)
                        GamificationSection.ACHIEVEMENTS -> AchievementsSection(profile, reduceMotion, onSelect = { selectedAchievement = it })
                        GamificationSection.STREAKS -> StreaksSection(profile, reduceMotion)
                        GamificationSection.ABOUT -> AboutSection()
                    }
                }
            }
        }
      }
      SnackbarHost(
          hostState = snackbarHostState,
          modifier = Modifier.align(Alignment.BottomCenter)
              .padding(start = 16.dp, end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 12.dp),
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
private fun EmptyListenerState(listeningDays: Int, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val remainingDays = LISTENER_HUB_UNLOCK_DAYS - listeningDays
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.primary, modifier = Modifier.size(42.dp))
                Text(
                    "Your listening journey starts here",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 18.dp),
                )
                Text(
                    if (listeningDays == 0) "Listen with Audify on three different days to unlock your Listener Hub. Your stats, quests and achievements will take shape as you listen."
                    else "You're on your way. Listen on ${remainingDays} more ${if (remainingDays == 1) "day" else "days"} to unlock your stats, quests and achievements.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
                Text(
                    "$listeningDays / $LISTENER_HUB_UNLOCK_DAYS listening days",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 24.dp),
                )
                LinearProgressIndicator(
                    progress = { listeningDays.toFloat() / LISTENER_HUB_UNLOCK_DAYS },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp),
                    color = colors.primary,
                    trackColor = colors.outlineVariant,
                )
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    (1..LISTENER_HUB_UNLOCK_DAYS).forEach { day ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (day <= listeningDays) "✓" else "○",
                                color = if (day <= listeningDays) colors.primary else colors.onSurfaceVariant,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Listening day $day",
                                color = if (day <= listeningDays) colors.onSurface else colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (day <= listeningDays) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                }
                TextButton(onClick = onBack, modifier = Modifier.padding(top = 18.dp)) {
                    Text("Start listening")
                }
            }
        }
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
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp).then(if (reduceMotion) Modifier else Modifier.animateContentSize())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Level ${profile.level}", color = colors.onSurface, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("${profile.xp} lifetime XP", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.primaryContainer,
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.End) {
                        Text("Next level", color = colors.onPrimaryContainer, style = MaterialTheme.typography.labelMedium)
                        Text("${profile.level + 1}", color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(9.dp),
                color = colors.primary,
                trackColor = colors.outlineVariant,
            )
            Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${profile.xpIntoLevel} / ${profile.xpForNextLevel} XP", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Text("${profile.xpForNextLevel - profile.xpIntoLevel} XP to go", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile.identity, color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(profile.identityDescription, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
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
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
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
private fun OverviewSection(
    profile: GamificationProfile,
    onOpenQuests: () -> Unit,
    onOpenAchievements: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val nextMilestone = profile.achievements.filterNot { it.unlocked }.minByOrNull { it.fraction }
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Your listening", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OverviewStatsCard(profile)
        nextMilestone?.let { milestone ->
            Column(
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenAchievements).padding(vertical = 14.dp),
            ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Next milestone", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Explore achievements", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    Text(milestone.title, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                    LinearProgressIndicator(progress = { milestone.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 11.dp).height(5.dp), color = colors.primary, trackColor = colors.outlineVariant)
                    Text("${milestone.progress.coerceAtMost(milestone.target)} / ${milestone.target} ${milestone.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenQuests).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
                    Icon(Icons.Rounded.TaskAlt, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                    Text("  Quests", color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${profile.completedQuests} completed", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "View quests", tint = colors.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp).size(18.dp))
        }
    }
}

@Composable
private fun OverviewStatsCard(profile: GamificationProfile) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "Listened" to formatHours(profile.snapshot.totalListenedMs),
                "Plays" to profile.snapshot.qualifiedPlays.toString(),
                "Tracks" to profile.snapshot.distinctTracks.toString(),
            ).forEach { (label, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            listOf(
                "Artists" to profile.snapshot.distinctArtists.toString(),
                "Albums" to profile.snapshot.distinctAlbums.toString(),
            ).forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(15.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
        }
    }
}

@Composable
private fun QuestsSection(profile: GamificationProfile, reduceMotion: Boolean) {
    val zone = ZoneId.systemDefault()
    val now = ZonedDateTime.now(zone)
    val nextDailyReset = now.toLocalDate().plusDays(1).atStartOfDay(zone)
    val nextWeeklyReset = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay(zone)
    val resetFormatter = remember { DateTimeFormatter.ofPattern("EEE, h:mm a", Locale.getDefault()) }
    val dailyCompleted = profile.dailyQuests.count(GamificationQuest::completed)
    val weeklyCompleted = profile.weeklyQuests.count(GamificationQuest::completed)
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Daily quests · $dailyCompleted/${profile.dailyQuests.size} complete", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Text("Resets ${nextDailyReset.format(resetFormatter)} · local time", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        profile.dailyQuests.sortedBy { it.completed }.forEach { QuestCard(it, "Daily goal reached", reduceMotion) }
        Text("Weekly quests · $weeklyCompleted/${profile.weeklyQuests.size} complete", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
        Text("Resets ${nextWeeklyReset.format(resetFormatter)} · local time", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        profile.weeklyQuests.sortedBy { it.completed }.forEach { QuestCard(it, "Weekly goal reached", reduceMotion) }
    }
}

@Composable
private fun QuestCard(quest: GamificationQuest, completedMessage: String, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val animatedProgress by animateFloatAsState(
        targetValue = quest.fraction,
        animationSpec = tween(
            durationMillis = MotionTokens.duration(reduceMotion, MotionTokens.STANDARD_MS),
            easing = MotionTokens.STANDARD_EASING,
        ),
        label = "questProgress_${quest.id}",
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = if (quest.completed) colors.surfaceContainer else colors.surfaceContainerLow),
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier.fillMaxWidth()
            .then(if (reduceMotion) Modifier else Modifier.animateContentSize())
            .semantics {
            stateDescription = if (quest.completed) "Completed" else "${quest.target - quest.progress.coerceAtMost(quest.target)} ${quest.unit} remaining"
        },
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(quest.title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                }
                if (quest.completed) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.TaskAlt, contentDescription = null, tint = colors.primary, modifier = Modifier.size(17.dp))
                        Text("Done", color = colors.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("In progress", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().padding(top = 13.dp).height(5.dp).semantics { progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(quest.fraction, 0f..1f) },
                color = colors.primary,
                trackColor = colors.outlineVariant,
            )
            Text("${quest.progress.coerceAtMost(quest.target)} / ${quest.target} ${quest.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 7.dp))
            Text(
                if (quest.completed) completedMessage else "${quest.target - quest.progress.coerceAtMost(quest.target)} ${quest.unit} to go",
                color = if (quest.completed) colors.primary else colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (quest.completed) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.padding(top = 5.dp),
            )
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
        LinearProgressIndicator(
            progress = { if (profile.achievements.isEmpty()) 0f else profile.unlockedAchievements.toFloat() / profile.achievements.size },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = colors.primary,
            trackColor = colors.outlineVariant,
        )
        val unlocked = profile.achievements.filter(GamificationAchievement::unlocked)
        val inProgress = profile.achievements.filterNot(GamificationAchievement::unlocked)
        if (unlocked.isNotEmpty()) {
            Text("Unlocked", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            AchievementGrid(unlocked, singleColumn, reduceMotion, onSelect)
        }
        if (inProgress.isNotEmpty()) {
            Text("Still within reach", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            AchievementGrid(inProgress, singleColumn, reduceMotion, onSelect)
        }
    }
}

@Composable
private fun AchievementGrid(
    achievements: List<GamificationAchievement>,
    singleColumn: Boolean,
    reduceMotion: Boolean,
    onSelect: (GamificationAchievement) -> Unit,
) {
    if (singleColumn) {
        achievements.forEach { AchievementCard(it, reduceMotion, Modifier.fillMaxWidth(), onSelect) }
    } else {
        achievements.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { achievement -> AchievementCard(achievement, reduceMotion, Modifier.weight(1f), onSelect) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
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
    val animatedProgress by animateFloatAsState(
        targetValue = achievement.fraction,
        animationSpec = tween(
            durationMillis = MotionTokens.duration(reduceMotion, MotionTokens.STANDARD_MS),
            easing = MotionTokens.STANDARD_EASING,
        ),
        label = "achievementProgress_${achievement.id}",
    )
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
            .then(if (reduceMotion) Modifier else Modifier.animateContentSize()),
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Surface(shape = CircleShape, color = if (achievement.unlocked) colors.primaryContainer else colors.surfaceContainerHigh, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = if (achievement.unlocked) colors.onPrimaryContainer else colors.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            }
            Text(achievement.title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            LinearProgressIndicator(progress = { animatedProgress }, modifier = Modifier.fillMaxWidth().height(5.dp), color = colors.primary, trackColor = colors.outlineVariant)
            Text(if (achievement.unlocked) "Unlocked" else "${achievement.progress.coerceAtMost(achievement.target)}/${achievement.target} ${achievement.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StreaksSection(profile: GamificationProfile, reduceMotion: Boolean) {
    val today = LocalDate.now()
    val weekStart = today.with(DayOfWeek.MONDAY)
    val colors = MaterialTheme.colorScheme
    val activeDaysThisWeek = (0L..6L).count { offset ->
        val date = weekStart.plusDays(offset)
        date <= today && (profile.snapshot.dailyListenedMs[date] ?: 0L) > 0L
    }
    val listenedToday = (profile.snapshot.dailyListenedMs[today] ?: 0L) > 0L
    val daysToSeven = (7 - profile.snapshot.currentStreakDays.coerceAtLeast(0)).coerceIn(0, 7)
    val streakProgress by animateFloatAsState(
        targetValue = profile.snapshot.currentStreakDays.coerceIn(0, 7) / 7f,
        animationSpec = tween(
            durationMillis = MotionTokens.duration(reduceMotion, MotionTokens.STANDARD_MS),
            easing = MotionTokens.STANDARD_EASING,
        ),
        label = "streakMilestoneProgress",
    )
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Streaks", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("CURRENT STREAK", "${profile.snapshot.currentStreakDays} days", Modifier.weight(1f))
            StatCard("BEST STREAK", "${profile.snapshot.longestStreakDays} days", Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("This week", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("$activeDaysThisWeek / 7 days", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    (0L..6L).forEach { offset ->
                        val date = weekStart.plusDays(offset)
                        val active = date <= today && (profile.snapshot.dailyListenedMs[date] ?: 0L) > 0L
                        val isToday = date == today
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
                                modifier = Modifier.size(32.dp).semantics {
                                    contentDescription = "${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}: ${if (active) "listening recorded" else if (date > today) "upcoming" else "no listening recorded"}${if (isToday) ", today" else ""}"
                                },
                            ) {
                                if (active) Icon(Icons.Rounded.TaskAlt, null, tint = colors.onPrimaryContainer, modifier = Modifier.padding(7.dp))
                            }
                            Text(
                                date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                color = if (isToday) colors.primary else colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        Text(
            when {
                listenedToday -> "You've listened today. Your current streak is up to date."
                profile.snapshot.currentStreakDays > 0 -> "No listening is recorded today yet. A session today keeps the streak active."
                else -> "Start a new streak with a listening session today."
            },
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        if (daysToSeven > 0) {
            Text("$daysToSeven ${if (daysToSeven == 1) "day" else "days"} to a 7-day streak", color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(
                progress = { streakProgress },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = colors.primary,
                trackColor = colors.outlineVariant,
            )
        } else {
            Text("7-day streak reached", color = colors.primary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AboutSection() {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("About Listener Hub", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        AboutGroup("Overview", "Your listening totals, qualified plays, tracks, artists, listener identity and next achievement milestone. Progress is calculated from listening history stored on this device.")
        AboutGroup("XP and levels", "You earn 1 XP for each listening minute. Listening between 12:00 AM and 4:59 AM earns double XP. XP is lifetime progress; the level bar shows progress toward the next level.")
        AboutGroup("Quests", "Daily and weekly goals are tracked automatically from eligible listening on this device. No manual check-ins are required. Completed goals remain visible until their next reset. Reset times use your device's local time.")
        AboutGroup("Achievements", "Achievements unlock when their listening milestones are reached. Open an achievement to see its requirement and current progress. The progress indicator summarizes how much of the collection you have unlocked.")
        AboutGroup("Streaks", "A streak counts consecutive calendar days with recorded listening. The weekly row shows which days have listening totals, while future days are not counted as missed. Older records without saved daily totals cannot extend a streak.")
        AboutGroup("What gets counted", "Listener Hub uses listening recorded on this device. Private listening is not counted. Your progress is based on the listening history Audify has available locally.")
    }
}

@Composable
private fun AboutGroup(title: String, explanation: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(explanation, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun formatHours(ms: Long): String {
    val minutes = ms.coerceAtLeast(0L) / 60_000L
    val hours = minutes / 60L
    val remainder = minutes % 60L
    return if (hours > 0L) "${hours}h ${remainder}m" else "${minutes}m"
}
