package com.music.audify.ui.gamification

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.darkColorScheme
import android.content.Intent
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import com.music.audify.ui.components.optimizedHazeEffect
import com.music.audify.ui.components.GlassAlertDialog
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.music.audify.R
import com.music.audify.data.settings.AppSettings
import com.music.audify.data.stats.GamificationListeningSnapshot
import com.music.audify.data.stats.ListeningStats
import com.music.audify.ui.components.LocalPixelCatController
import com.music.audify.ui.components.PixelCatPose
import com.music.audify.ui.components.AudifyDimensions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import com.music.audify.ui.motion.MotionTokens

private enum class GamificationSection(val label: String) {
    OVERVIEW("Home"), QUESTS("Quests"), ACHIEVEMENTS("Achievements"), STREAKS("Streaks"), LEVELS("Level & XP"), PASS("Listener Pass"), ABOUT("About"),
}

private data class MilestoneSnackbarEvent(val id: Long, val message: String)

@Composable
fun GamificationScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val monochrome = darkColorScheme(
        primary = Color(0xFFF5F5F5), onPrimary = Color(0xFF111111),
        primaryContainer = Color(0xFFE5E5E5), onPrimaryContainer = Color(0xFF171717),
        secondary = Color(0xFFCACACA), onSecondary = Color(0xFF171717),
        tertiary = Color(0xFFECECEC), onTertiary = Color(0xFF171717),
        background = Color(0xFF101010), onBackground = Color(0xFFF5F5F5),
        surface = Color(0xFF141414), onSurface = Color(0xFFF5F5F5),
        surfaceVariant = Color(0xFF292929), onSurfaceVariant = Color(0xFFBDBDBD),
        surfaceContainerLowest = Color(0xFF0C0C0C), surfaceContainerLow = Color(0xFF191919),
        surfaceContainer = Color(0xFF202020), surfaceContainerHigh = Color(0xFF292929),
        surfaceContainerHighest = Color(0xFF343434), outline = Color(0xFF777777),
        outlineVariant = Color(0xFF484848), inverseSurface = Color(0xFFEAEAEA),
        inverseOnSurface = Color(0xFF202020), inversePrimary = Color(0xFF5E5E5E),
        error = Color(0xFFE0E0E0), onError = Color(0xFF171717),
        errorContainer = Color(0xFF454545), onErrorContainer = Color(0xFFF5F5F5),
    )
    MaterialTheme(colorScheme = monochrome) {
        GamificationScreenContent(contentPadding, onBack, hazeState, modifier)
    }
}

@Composable
private fun GamificationScreenContent(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    var snapshot by remember { mutableStateOf<GamificationListeningSnapshot?>(null) }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    var loadFailed by remember { mutableStateOf(false) }
    var retryKey by remember { mutableStateOf(0) }
    var section by rememberSaveable { mutableStateOf(GamificationSection.OVERVIEW) }
    var selectedAchievement by remember { mutableStateOf<GamificationAchievement?>(null) }
    var milestoneEvent by remember { mutableStateOf<MilestoneSnackbarEvent?>(null) }
    var milestoneEventId by remember { mutableLongStateOf(0L) }
    var lastProcessedProfile by remember { mutableStateOf<GamificationProfile?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showOnboarding by remember { mutableStateOf(false) }
    var onboardingStep by rememberSaveable { mutableStateOf(0) }
    var onboardingDismissedThisSession by rememberSaveable { mutableStateOf(false) }
    val pixelCatController = LocalPixelCatController.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val currentPixelCatController by rememberUpdatedState(pixelCatController)
    val currentReduceMotion by rememberUpdatedState(reduceMotion)
    val onboardingDismissed by rememberUpdatedState(onboardingDismissedThisSession)

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (!onboardingDismissed && GamificationOnboardingState.shouldShowIntro(context)) showOnboarding = true
        }
    }

    // Date-based quests and streak labels must advance even when listening data is unchanged.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val zone = ZoneId.systemDefault()
                currentDate = LocalDate.now(zone)
                val nextMidnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone)
                val untilMidnight = nextMidnight.toInstant().toEpochMilli() - System.currentTimeMillis() + 250L
                delay(minOf(untilMidnight.coerceAtLeast(1L), 60_000L))
                currentDate = LocalDate.now(zone)
            }
        }
    }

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

    val profile = snapshot?.let { buildGamificationProfile(it, currentDate) }
    val screenColors = MaterialTheme.colorScheme
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val backdropModifier = if (reduceDynamicBlur) {
        Modifier.background(screenColors.background.copy(alpha = 0.82f))
    } else {
        Modifier.optimizedHazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = screenColors.background,
                tints = listOf(HazeTint(screenColors.background.copy(alpha = 0.76f))),
                blurRadius = 22.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(screenColors.background.copy(alpha = 0.84f)),
            ),
        )
    }
    Box(modifier = modifier.fillMaxSize().then(backdropModifier)) {
      Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
              .padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
      ) {
        Column(Modifier.fillMaxWidth().widthIn(max = 760.dp).align(Alignment.CenterHorizontally).padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text("YOUR LISTENING SPACE", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Text("Listener Hub", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Text(stringResource(R.string.listener_hub_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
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

        if (loadFailed) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Couldn't refresh listening history. Showing saved totals.",
                    modifier = Modifier.weight(1f),
                    color = screenColors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { retryKey++ }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Retry")
                }
            }
        }
        val listeningDays = listenerHubListeningDays(profile.snapshot, currentDate)
        if (listeningDays < LISTENER_HUB_UNLOCK_DAYS) {
            EmptyListenerState(
                listeningDays = listeningDays,
                reduceMotion = reduceMotion,
                onBack = onBack,
                onStart = { onboardingStep = 0; showOnboarding = true },
            )
            return@Column
        }

        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).align(Alignment.CenterHorizontally)
                .padding(top = 8.dp, bottom = 24.dp)
                .then(if (reduceMotion) Modifier else Modifier.animateContentSize()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StaggeredEntrance(index = 0, reduceMotion = reduceMotion) {
                SectionPicker(selected = section, onSelect = { section = it })
            }
            AnimatedContent(
                targetState = section,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                            slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / 40 }) togetherWith
                            fadeOut(spring(stiffness = Spring.StiffnessMedium))
                    }
                },
                label = "listenerHubSection",
            ) { activeSection ->
                when (activeSection) {
                    GamificationSection.OVERVIEW -> OverviewSection(
                        profile,
                        reduceMotion,
                        onOpenQuests = { section = GamificationSection.QUESTS },
                        onOpenAchievements = { section = GamificationSection.ACHIEVEMENTS },
                        onOpenStreaks = { section = GamificationSection.STREAKS },
                        onOpenLevels = { section = GamificationSection.LEVELS },
                        onOpenPass = { section = GamificationSection.PASS },
                    )
                    GamificationSection.QUESTS -> QuestsSection(profile, reduceMotion)
                    GamificationSection.ACHIEVEMENTS -> AchievementsSection(profile, reduceMotion, onSelect = { selectedAchievement = it })
                    GamificationSection.STREAKS -> StreaksSection(profile, reduceMotion, currentDate)
                    GamificationSection.LEVELS -> LevelProgressionSection(profile, reduceMotion)
                    GamificationSection.PASS -> ListenerPassSection(profile) {
                        val shareText = buildString {
                            appendLine("My Audify Listener Pass")
                            appendLine("Level ${profile.level} · ${profile.xp} XP")
                            appendLine(profile.identity)
                            appendLine("${formatHours(profile.snapshot.totalListenedMs)} listened")
                            appendLine("${profile.snapshot.currentStreakDays}-day current streak · ${profile.unlockedAchievements}/${profile.achievements.size} badges")
                            append("Made with Audify")
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }, "Share Listener Pass"))
                        }
                    }
                    GamificationSection.ABOUT -> AboutSection(onReplayIntro = { onboardingStep = 0; showOnboarding = true })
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
        GlassAlertDialog(onDismiss = { selectedAchievement = null }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    if (achievement.unlocked) "ACHIEVEMENT UNLOCKED" else "ACHIEVEMENT PROGRESS",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(achievement.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
                Text(achievement.description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                AnimatedHubProgress(achievement.fraction, reduceMotion, Modifier.fillMaxWidth().height(6.dp))
                Text(
                    "${achievement.progress.coerceAtMost(achievement.target)} / ${achievement.target} ${achievement.unit}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            TextButton(
                onClick = { selectedAchievement = null },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Done", fontWeight = FontWeight.SemiBold) }
        }
    }
    if (showOnboarding) {
        GamificationOnboardingDialog(
            profile = profile,
            initialStep = onboardingStep,
            isUnlocked = profile?.let { listenerHubListeningDays(it.snapshot, currentDate) >= LISTENER_HUB_UNLOCK_DAYS } == true,
            reduceMotion = reduceMotion,
            onDismiss = { onboardingDismissedThisSession = true; showOnboarding = false },
            onComplete = {
                GamificationOnboardingState.markIntroCompleted(context)
                showOnboarding = false
                if (profile != null && listenerHubListeningDays(profile.snapshot, currentDate) < LISTENER_HUB_UNLOCK_DAYS) onBack()
            },
        )
    }
}

@Composable
private fun EmptyListenerState(listeningDays: Int, reduceMotion: Boolean, onBack: () -> Unit, onStart: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val remainingDays = LISTENER_HUB_UNLOCK_DAYS - listeningDays
    Column(
        modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 520.dp)
            .padding(horizontal = 18.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(22.dp), colors.surfaceContainerLow),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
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
                AnimatedHubProgress(listeningDays.toFloat() / LISTENER_HUB_UNLOCK_DAYS, reduceMotion, Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp))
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
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = 18.dp).heightIn(min = 52.dp)) {
                    Text("Show me how it works")
                }
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back to listening") }
            }
        }
    }
}

@Composable
private fun LevelCard(profile: GamificationProfile, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val targetProgress = profile.xpIntoLevel.toFloat() / profile.xpForNextLevel.coerceAtLeast(1L).toFloat()
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
    ) {
      Column(Modifier.fillMaxWidth().then(Modifier.listenerHubSurface(RoundedCornerShape(24.dp), colors.surfaceContainerLow)).padding(horizontal = 18.dp, vertical = 18.dp).then(if (reduceMotion) Modifier else Modifier.animateContentSize())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(stringResource(R.string.listener_hub_level, profile.level), color = colors.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    Text("${profile.xp} XP", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Lifetime listening experience", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Surface(shape = RoundedCornerShape(12.dp), color = colors.primaryContainer) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.listener_hub_next), color = colors.onPrimaryContainer.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                        Text("${profile.level + 1}", color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(13.dp))
            AnimatedHubProgress(targetProgress, reduceMotion, Modifier.fillMaxWidth().height(7.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${profile.xpIntoLevel} / ${profile.xpForNextLevel} XP", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text("${profile.xpForNextLevel - profile.xpIntoLevel} XP to go", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(shape = CircleShape, color = colors.primary.copy(alpha = 0.12f), modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.primary, modifier = Modifier.padding(8.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(profile.identity, color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(profile.identityDescription, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
      }
    }
}

@Composable
private fun SectionPicker(selected: GamificationSection, onSelect: (GamificationSection) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().then(Modifier.listenerHubSurface(RoundedCornerShape(20.dp), MaterialTheme.colorScheme.surfaceContainerLow)).horizontalScroll(rememberScrollState()).padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GamificationSection.entries.forEach { item ->
                val isSelected = selected == item
                val sectionIcon = when (item) {
                    GamificationSection.OVERVIEW -> Icons.Rounded.Home
                    GamificationSection.QUESTS -> Icons.Rounded.TaskAlt
                    GamificationSection.ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
                    GamificationSection.STREAKS -> Icons.Rounded.LocalFireDepartment
                    GamificationSection.LEVELS -> Icons.AutoMirrored.Rounded.TrendingUp
                    GamificationSection.PASS -> Icons.Rounded.GraphicEq
                    GamificationSection.ABOUT -> Icons.Rounded.Info
                }
                Surface(
                    modifier = Modifier
                        .heightIn(min = AudifyDimensions.minimumTouchTarget)
                        .clickable(role = Role.Button, onClick = { onSelect(item) })
                        .semantics {
                            this.selected = isSelected
                            stateDescription = if (isSelected) "Selected" else "Not selected"
                        },
                    shape = RoundedCornerShape(13.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(sectionIcon, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text(item.label, style = MaterialTheme.typography.labelLarge, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewSection(
    profile: GamificationProfile,
    reduceMotion: Boolean,
    onOpenQuests: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenStreaks: () -> Unit,
    onOpenLevels: () -> Unit,
    onOpenPass: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val nextMilestone = nextGamificationAchievement(profile.achievements)
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StaggeredEntrance(1, reduceMotion) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Your listening", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OverviewStatsCard(profile, reduceMotion)
            }
        }
        StaggeredEntrance(2, reduceMotion) { LevelCard(profile, reduceMotion) }
        nextMilestone?.let { milestone ->
            StaggeredEntrance(3, reduceMotion) { Surface(
                modifier = Modifier.fillMaxWidth()
                    .listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)
                    .clickable(role = Role.Button, onClick = onOpenAchievements),
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.listener_hub_up_next), color = colors.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("Achievements", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Explore achievements", tint = colors.onSurfaceVariant, modifier = Modifier.padding(start = 5.dp).size(17.dp))
                    }
                    Text(milestone.title, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    AnimatedHubProgress(milestone.fraction, reduceMotion, Modifier.fillMaxWidth().height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${milestone.progress.coerceAtMost(milestone.target)} / ${milestone.target} ${milestone.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        Text("${(milestone.fraction * 100).toInt()}%", color = colors.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            } }
        }
        StaggeredEntrance(4, reduceMotion) { Surface(
            modifier = Modifier.fillMaxWidth()
                .listenerHubSurface(RoundedCornerShape(18.dp), colors.surfaceContainerLow)
                .clickable(role = Role.Button, onClick = onOpenQuests),
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.TaskAlt, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                Text("Quests", color = colors.onSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                Spacer(Modifier.weight(1f))
                Text("${profile.completedQuests} completed", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "View quests", tint = colors.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp).size(18.dp))
            }
        } }
        StaggeredEntrance(5, reduceMotion) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Explore your hub", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HubLinkRow("Daily quests", "${profile.dailyQuests.count(GamificationQuest::completed)} of ${profile.dailyQuests.size} completed", onOpenQuests)
                HubLinkRow("Weekly quests", "${profile.weeklyQuests.count(GamificationQuest::completed)} of ${profile.weeklyQuests.size} completed", onOpenQuests)
                HubLinkRow("Achievements", "${profile.unlockedAchievements} of ${profile.achievements.size} unlocked", onOpenAchievements)
                HubLinkRow("Level & XP progression", "Level ${profile.level} · ${profile.xpForNextLevel - profile.xpIntoLevel} XP to next level", onOpenLevels)
                HubLinkRow("Listening streaks", "${profile.snapshot.currentStreakDays}-day current · ${profile.snapshot.longestStreakDays}-day best", onOpenStreaks)
                HubLinkRow("Listener Pass", "A shareable snapshot of your real listening stats", onOpenPass)
            }
        }
    }
}

@Composable
private fun HubLinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth()
            .listenerHubSurface(RoundedCornerShape(18.dp), colors.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open $title", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun OverviewStatsCard(profile: GamificationProfile, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val totalMinutes = (profile.snapshot.totalListenedMs.coerceAtLeast(0L) / 60_000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val animatedMinutes by androidx.compose.animation.core.animateIntAsState(
        targetValue = totalMinutes,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 1050),
        label = "listenerHubListeningCountUp",
    )
    Surface(
        modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(24.dp), colors.surfaceContainer),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("TOTAL TIME WITH MUSIC", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text(formatHours(animatedMinutes.toLong() * 60_000L), color = colors.onSurface, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("Listening recorded on this device", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
        Text("LISTENING SNAPSHOT", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.05.sp)
        val secondaryStats = listOf(
            "Qualified plays" to profile.snapshot.qualifiedPlays.toString(),
            "Unique tracks" to profile.snapshot.distinctTracks.toString(),
            "Artists" to profile.snapshot.distinctArtists.toString(),
            "Albums" to profile.snapshot.distinctAlbums.toString(),
        )
        secondaryStats.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                pair.forEachIndexed { columnIndex, (label, value) ->
                    val index = rowIndex * 2 + columnIndex
                    val numericValue = value.toLongOrNull()?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt() ?: 0
                    val animatedValue by androidx.compose.animation.core.animateIntAsState(
                        targetValue = numericValue,
                        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 850, delayMillis = 180 + index * 95),
                        label = "listenerHubStat$index",
                    )
                    Surface(Modifier.weight(1f), shape = RoundedCornerShape(16.dp), color = if (index % 2 == 0) colors.surfaceContainerHigh else colors.surfaceContainerLow) {
                        Column(Modifier.padding(horizontal = 13.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(animatedValue.toString(), color = colors.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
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
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        QuestGroup(
            title = "Daily quests",
            completed = dailyCompleted,
            total = profile.dailyQuests.size,
            reset = "Resets ${nextDailyReset.format(resetFormatter)} · local time",
            quests = profile.dailyQuests,
            reduceMotion = reduceMotion,
        )
        QuestGroup(
            title = "Weekly quests",
            completed = weeklyCompleted,
            total = profile.weeklyQuests.size,
            reset = "Resets ${nextWeeklyReset.format(resetFormatter)} · local time",
            quests = profile.weeklyQuests,
            reduceMotion = reduceMotion,
        )
    }
}

@Composable
private fun QuestGroup(
    title: String,
    completed: Int,
    total: Int,
    reset: String,
    quests: List<GamificationQuest>,
    reduceMotion: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("$completed / $total", color = colors.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            Text(reset, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp, bottom = 5.dp))
            quests.sortedBy { it.completed }.forEachIndexed { index, quest ->
                if (index > 0) androidx.compose.material3.HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colors.outlineVariant.copy(alpha = 0.55f),
                )
                QuestRow(quest, reduceMotion)
            }
        }
    }
}

@Composable
private fun QuestRow(quest: GamificationQuest, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().semantics {
            stateDescription = if (quest.completed) "Completed" else "${quest.target - quest.progress.coerceAtMost(quest.target)} ${quest.unit} remaining"
        },
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(quest.title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                Text(quest.description, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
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
        AnimatedHubProgress(quest.fraction, reduceMotion, Modifier.fillMaxWidth().height(6.dp).semantics { progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(quest.fraction, 0f..1f) })
        Text(
            "${quest.progress.coerceAtMost(quest.target)} / ${quest.target} ${quest.unit}",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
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
        AnimatedHubProgress(if (profile.achievements.isEmpty()) 0f else profile.unlockedAchievements.toFloat() / profile.achievements.size, reduceMotion, Modifier.fillMaxWidth().height(6.dp))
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
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) MotionTokens.PRESS_SCALE else 1f,
        animationSpec = if (reduceMotion) snap() else spring(stiffness = 650f),
        label = "achievementPress",
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.heightIn(min = 164.dp)
            .listenerHubSurface(RoundedCornerShape(18.dp), if (achievement.unlocked) colors.surfaceContainer else colors.surfaceContainerLow)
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
            AnimatedHubProgress(achievement.fraction, reduceMotion, Modifier.fillMaxWidth().height(5.dp))
            Text(if (achievement.unlocked) "Unlocked" else "${achievement.progress.coerceAtMost(achievement.target)}/${achievement.target} ${achievement.unit}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LevelProgressionSection(profile: GamificationProfile, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val progress = profile.xpIntoLevel.toFloat() / profile.xpForNextLevel.coerceAtLeast(1L)
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("LEVEL ${profile.level}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("${profile.xp} XP", color = colors.onSurface, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Your listening, adding up over time.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                AnimatedHubProgress(progress, reduceMotion, Modifier.fillMaxWidth().height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${profile.xpIntoLevel} / ${profile.xpForNextLevel} XP", color = colors.onSurface, style = MaterialTheme.typography.labelMedium)
                    Text("${profile.xpForNextLevel - profile.xpIntoLevel} XP to Level ${profile.level + 1}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("How your XP is counted", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HubMetricRow("Recorded listening", formatHours(profile.snapshot.totalListenedMs))
                HubMetricRow("Overnight listening", formatHours(profile.snapshot.overnightListeningMs))
                HubMetricRow("Current listener identity", profile.identity)
                Text("XP is calculated from listening recorded on this device: one XP per listening minute, with minutes from midnight through 4:59 AM counted twice. Quest rewards are not added to lifetime XP.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ListenerPassSection(profile: GamificationProfile, onShare: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val hourly = profile.snapshot.hourlyListenedMs
    val peak = hourly.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(24.dp), colors.surfaceContainerLow),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AUDIFY · LISTENER PASS", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text(profile.identity, color = colors.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(profile.identityDescription, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Surface(shape = CircleShape, color = colors.surfaceContainerHigh, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = colors.onSurface, modifier = Modifier.padding(13.dp))
                    }
                }
                androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant)
                Text("Your listening clock", color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    hourly.forEachIndexed { hour, value ->
                        val barHeight = (value.toFloat() / peak * 68f).coerceAtLeast(if (value > 0L) 4f else 2f)
                        androidx.compose.foundation.layout.Box(
                            Modifier.weight(1f).height(barHeight.dp).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(if (hour in 0..4) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.65f)),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("12 AM", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Text("6 AM", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Text("12 PM", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Text("6 PM", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Text("11 PM", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HubMetric("${profile.snapshot.currentStreakDays}", "Day streak")
                    HubMetric("${profile.xp}", "Total XP")
                    HubMetric("${profile.unlockedAchievements}/${profile.achievements.size}", "Badges")
                }
                Text("Built from listening history on this device. No public ranking or social profile is inferred.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(onClick = onShare, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Share Listener Pass") }
    }
}

@Composable
private fun HubMetricRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(value, color = colors.onSurface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HubMetric(value: String, label: String) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun StreaksSection(profile: GamificationProfile, reduceMotion: Boolean, today: LocalDate) {
    val weekStart = today.with(DayOfWeek.MONDAY)
    val colors = MaterialTheme.colorScheme
    val configuration = LocalConfiguration.current
    val compactMetrics = configuration.screenWidthDp < 360 || configuration.fontScale >= 1.3f
    val activeDaysThisWeek = (0L..6L).count { offset ->
        val date = weekStart.plusDays(offset)
        date <= today && (profile.snapshot.dailyListenedMs[date] ?: 0L) > 0L
    }
    val listenedToday = (profile.snapshot.dailyListenedMs[today] ?: 0L) > 0L
    val daysToSeven = (7 - profile.snapshot.currentStreakDays.coerceAtLeast(0)).coerceIn(0, 7)
    val streakProgress = profile.snapshot.currentStreakDays.coerceIn(0, 7) / 7f
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Streaks", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Surface(
            modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow),
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
        ) {
            if (compactMetrics) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                    StreakMetric(stringResource(R.string.listener_hub_current_streak), profile.snapshot.currentStreakDays)
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 12.dp), color = colors.outlineVariant)
                    StreakMetric(stringResource(R.string.listener_hub_personal_best), profile.snapshot.longestStreakDays)
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        StreakMetric(stringResource(R.string.listener_hub_current_streak), profile.snapshot.currentStreakDays)
                    }
                    androidx.compose.material3.VerticalDivider(modifier = Modifier.height(54.dp), color = colors.outlineVariant)
                    Column(Modifier.weight(1f).padding(start = 18.dp)) {
                        StreakMetric(stringResource(R.string.listener_hub_personal_best), profile.snapshot.longestStreakDays)
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.Transparent), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp)) {
                val locale = LocalLocale.current.platformLocale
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
                                    contentDescription = "${date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)}: ${if (active) "listening recorded" else if (date > today) "upcoming" else "no listening recorded"}${if (isToday) ", today" else ""}"
                                },
                            ) {
                                if (active) Icon(Icons.Rounded.TaskAlt, null, tint = colors.onPrimaryContainer, modifier = Modifier.padding(7.dp))
                            }
                            Text(
                                date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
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
        MonthlyListeningCalendar(profile.snapshot.dailyListenedMs, today)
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
            AnimatedHubProgress(streakProgress, reduceMotion, Modifier.fillMaxWidth().height(6.dp))
        } else {
            Text("7-day streak reached", color = colors.primary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MonthlyListeningCalendar(dailyListening: Map<LocalDate, Long>, today: LocalDate) {
    var displayedMonth by remember(today.year, today.monthValue) { mutableStateOf(YearMonth.from(today)) }
    val colors = MaterialTheme.colorScheme
    val firstDay = displayedMonth.atDay(1)
    val leadingEmptyDays = firstDay.dayOfWeek.value - 1
    val dayCells = buildList<LocalDate?> {
        repeat(leadingEmptyDays) { add(null) }
        (1..displayedMonth.lengthOfMonth()).forEach { add(displayedMonth.atDay(it)) }
    }.chunked(7)
    Surface(shape = RoundedCornerShape(20.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Listening activity", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("‹") }
                Text(displayedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())), color = colors.onSurface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                TextButton(
                    onClick = { displayedMonth = displayedMonth.plusMonths(1).coerceAtMost(YearMonth.from(today)) },
                    enabled = displayedMonth < YearMonth.from(today),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) { Text("›") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                    Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            dayCells.forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(7) { index ->
                        val date = week.getOrNull(index)
                        if (date == null) {
                            Spacer(Modifier.weight(1f).height(38.dp))
                        } else {
                            val active = date <= today && (dailyListening[date] ?: 0L) > 0L
                            val isToday = date == today
                            Surface(
                                modifier = Modifier.weight(1f).height(38.dp).semantics {
                                    contentDescription = "${date.dayOfMonth}: ${if (active) "listening recorded" else if (date > today) "upcoming" else "no listening recorded"}${if (isToday) ", today" else ""}"
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    active -> colors.primaryContainer
                                    isToday -> colors.surfaceContainerHighest
                                    else -> colors.surfaceContainerHigh
                                },
                                border = if (isToday) androidx.compose.foundation.BorderStroke(1.dp, colors.onSurface) else null,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(date.dayOfMonth.toString(), color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = if (isToday || active) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(Modifier.size(9.dp), shape = CircleShape, color = colors.primaryContainer) {}
                    Text("Listening recorded", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(Modifier.size(9.dp), shape = CircleShape, color = colors.surfaceContainerHigh) {}
                    Text("No record", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun StreakMetric(label: String, days: Int) {
    val colors = MaterialTheme.colorScheme
    Column {
        Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
        Text("$days", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp))
        Text("days in a row", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AboutSection(onReplayIntro: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("About Listener Hub", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        AboutGroup(Icons.Rounded.MusicNote, "Your listening", "Your totals, qualified plays, library discoveries and listener identity come from listening history stored on this device.")
        AboutGroup(Icons.AutoMirrored.Rounded.TrendingUp, "XP and levels", stringResource(R.string.listener_hub_xp_explanation))
        AboutGroup(Icons.Rounded.TaskAlt, "Quests and achievements", "Daily and weekly goals update automatically from eligible listening. No check-ins are needed. Quests reset on your device's local schedule; achievements unlock when their listening milestones are reached.")
        AboutGroup(Icons.Rounded.LocalFireDepartment, "Streaks", "A streak counts consecutive calendar days with recorded listening. Future days are not treated as missed. Older records without saved daily totals cannot extend a streak.")
        AboutGroup(Icons.Rounded.Info, "Your data", "Listener Hub uses listening history available locally on this device. Private listening is excluded. Your progress is personal to this Audify library; it is not a public ranking.")
        TextButton(onClick = onReplayIntro, modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp)) {
            Text("Replay introduction")
        }
    }
}

@Composable
private fun AboutGroup(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, explanation: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(17.dp), colors.surfaceContainerLow).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(shape = RoundedCornerShape(10.dp), color = colors.surfaceContainerHigh, modifier = Modifier.size(34.dp)) {
            Icon(icon, contentDescription = null, tint = colors.onSurface, modifier = Modifier.padding(8.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(explanation, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Modifier.listenerHubSurface(shape: RoundedCornerShape, fallback: Color): Modifier {
    return clip(shape).background(fallback, shape)
}

@Composable
private fun StaggeredEntrance(
    index: Int,
    reduceMotion: Boolean,
    content: @Composable () -> Unit,
) {
    var visible by remember(index) { mutableStateOf(reduceMotion) }
    LaunchedEffect(index, reduceMotion) {
        if (reduceMotion) {
            visible = true
        } else {
            visible = false
            delay(index.coerceAtLeast(0) * 85L)
            visible = true
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(360)) + slideInVertically(tween(420)) { it / 12 },
        exit = ExitTransition.None,
    ) { content() }
}

@Composable
private fun AnimatedHubProgress(
    fraction: Float,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val target = fraction.coerceIn(0f, 1f)
    val animated = remember { Animatable(0f) }
    LaunchedEffect(target, reduceMotion) {
        if (reduceMotion) {
            animated.snapTo(target)
        } else {
            animated.snapTo(0f)
            delay(110L)
            animated.animateTo(
                target,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }
    LinearProgressIndicator(
        progress = { animated.value },
        modifier = modifier,
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
    )
}

private fun formatHours(ms: Long): String {
    val minutes = ms.coerceAtLeast(0L) / 60_000L
    val hours = minutes / 60L
    val remainder = minutes % 60L
    return if (hours > 0L) "${hours}h ${remainder}m" else "${minutes}m"
}
