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
    var lastProcessedDate by remember { mutableStateOf<LocalDate?>(null) }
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

    LaunchedEffect(snapshot, currentDate, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val currentSnapshot = snapshot ?: return@repeatOnLifecycle
            val currentProfile = buildGamificationProfile(currentSnapshot, currentDate)
            val previousProfile = lastProcessedProfile
            val previousDate = lastProcessedDate
            // Advance the baseline before dispatching effects so lifecycle restarts cannot replay it.
            lastProcessedProfile = currentProfile
            lastProcessedDate = currentDate
            if (previousProfile != null && previousDate == currentDate) {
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
        Column(Modifier.fillMaxWidth().widthIn(max = 760.dp).align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 16.dp)) {
            Text("Listener Hub", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.listener_hub_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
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
                    .padding(horizontal = 24.dp, vertical = 8.dp),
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                        val forward = targetState.ordinal >= initialState.ordinal
                        val slideSpec = spring<androidx.compose.ui.unit.IntOffset>(
                            dampingRatio = 0.88f,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                        val fadeSpec = spring<Float>(stiffness = Spring.StiffnessMedium)
                        (fadeIn(fadeSpec) +
                            androidx.compose.animation.slideInHorizontally(slideSpec) { full -> if (forward) full / 12 else -full / 12 }) togetherWith
                            (fadeOut(fadeSpec) +
                                androidx.compose.animation.slideOutHorizontally(slideSpec) { full -> if (forward) -full / 16 else full / 16 }) using
                            androidx.compose.animation.SizeTransform(clip = false)
                    }
                },
                label = "listenerHubSection",
            ) { activeSection ->
                when (activeSection) {
                    GamificationSection.OVERVIEW -> OverviewSection(
                        profile = profile,
                        today = currentDate,
                        reduceMotion = reduceMotion,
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
                    GamificationSection.PASS -> ListenerPassSection(profile, reduceMotion) {
                        val shareText = buildString {
                            appendLine("My Audify Listener Pass")
                            appendLine("Level ${profile.level} · ${profile.rank.title} · ${profile.xp} XP")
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
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${achievement.category.label} · ${if (achievement.unlocked) "Unlocked" else "In progress"}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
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
            .padding(horizontal = 16.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(22.dp), colors.surfaceContainerLow),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.primary, modifier = Modifier.size(42.dp))
                Text(
                    "Your listening journey starts here",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Text(
                    if (listeningDays == 0) "Listen with Audify on three different days to unlock your Listener Hub. Your stats, quests and achievements will take shape as you listen."
                    else "You're on your way. Listen on ${remainingDays} more ${if (remainingDays == 1) "day" else "days"} to unlock your stats, quests and achievements.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "$listeningDays / $LISTENER_HUB_UNLOCK_DAYS listening days",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 24.dp),
                )
                AnimatedHubProgress(listeningDays.toFloat() / LISTENER_HUB_UNLOCK_DAYS, reduceMotion, Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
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
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp)) {
                    Text("Show me how it works")
                }
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back to listening") }
            }
        }
    }
}

@Composable
private fun SectionPicker(selected: GamificationSection, onSelect: (GamificationSection) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().then(Modifier.listenerHubSurface(RoundedCornerShape(20.dp), MaterialTheme.colorScheme.surfaceContainerLow)).horizontalScroll(rememberScrollState()).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
    today: LocalDate,
    reduceMotion: Boolean,
    onOpenQuests: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenStreaks: () -> Unit,
    onOpenLevels: () -> Unit,
    onOpenPass: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val listenedToday = (profile.snapshot.dailyListenedMs[today] ?: 0L) > 0L
    val currentStreak = profile.snapshot.currentStreakDays.coerceAtLeast(0)
    val currentHour = remember(today) { ZonedDateTime.now(ZoneId.systemDefault()).hour }
    val greeting = remember(currentHour) {
        when (currentHour) {
            in 0..4 -> "Late night session"
            in 5..11 -> "Morning listen"
            in 12..16 -> "Afternoon spin"
            in 17..21 -> "Evening session"
            else -> "Night wind-down"
        }
    }
    val overnightBonusActive = currentHour in 0..4
    val dailyIncomplete = remember(profile.dailyQuests) {
        profile.dailyQuests
            .filterNot(GamificationQuest::completed)
            .sortedByDescending(GamificationQuest::fraction)
    }
    val nextMilestone = nextGamificationAchievement(profile.achievements)
    val statusLine = remember(listenedToday, currentStreak, dailyIncomplete.size, overnightBonusActive) {
        when {
            overnightBonusActive && !listenedToday ->
                "After midnight — every minute you play right now earns 2× XP."
            currentStreak > 0 && !listenedToday ->
                "Your $currentStreak-day streak is waiting — put anything on today to keep it alive."
            dailyIncomplete.isEmpty() ->
                "You cleared today's list. Just enjoy whatever plays next."
            listenedToday && dailyIncomplete.size == 1 ->
                "One goal left today. You're basically there."
            listenedToday ->
                "Good start today — ${dailyIncomplete.size} daily ${if (dailyIncomplete.size == 1) "goal" else "goals"} still open."
            else ->
                "Quiet day so far. Put on something you love and watch this fill in."
        }
    }
    val totalMinutes = (profile.snapshot.totalListenedMs.coerceAtLeast(0L) / 60_000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val animatedMinutes by androidx.compose.animation.core.animateIntAsState(
        targetValue = totalMinutes,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 520),
        label = "listenerHubListeningCountUp",
    )
    val levelProgress = profile.xpIntoLevel.toFloat() / profile.xpForNextLevel.coerceAtLeast(1L).toFloat()

    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        // 1. Open hero: human status + core time/rank + inline stats strip (no stacked nested cards)
        StaggeredEntrance(0, reduceMotion) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        greeting,
                        color = colors.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        statusLine,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            formatHours(animatedMinutes.toLong() * 60_000L),
                            color = colors.onSurface,
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "total listening · ${profile.identity}",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onOpenLevels)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "Lv ${profile.level}",
                            color = colors.onSurface,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            profile.rank.title,
                            color = colors.primary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onOpenLevels),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AnimatedHubProgress(levelProgress, reduceMotion, Modifier.fillMaxWidth().height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${profile.xp} XP total" + if (overnightBonusActive) " · 2× active" else "",
                            color = if (overnightBonusActive) colors.primary else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (overnightBonusActive) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Text(
                            "${profile.xpForNextLevel - profile.xpIntoLevel} XP to Level ${profile.level + 1}",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    InlineHubStat(profile.snapshot.qualifiedPlays.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(), "", "plays", reduceMotion, Modifier.weight(1f))
                    InlineHubStat(profile.snapshot.distinctTracks, "", "tracks", reduceMotion, Modifier.weight(1f))
                    InlineHubStat(profile.snapshot.distinctArtists, "", "artists", reduceMotion, Modifier.weight(1f))
                    InlineHubStat(currentStreak, "d", "streak", reduceMotion, Modifier.weight(1f))
                }
            }
        }

        // 2. Actionable focus: what to do next today
        StaggeredEntrance(1, reduceMotion) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (dailyIncomplete.isEmpty()) "Today is done" else "Next up today",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenQuests, modifier = Modifier.heightIn(min = AudifyDimensions.minimumTouchTarget)) {
                        Text("All quests")
                    }
                }
                if (dailyIncomplete.isEmpty()) {
                    Text(
                        "Every daily goal is checked off. Peek at your weekly quests whenever you feel like it.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth()
                            .listenerHubSurface(RoundedCornerShape(18.dp), colors.surfaceContainerLow)
                            .clickable(role = Role.Button, onClick = onOpenQuests),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            dailyIncomplete.take(3).forEachIndexed { index, quest ->
                                if (index > 0) {
                                    androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
                                }
                                val remaining = (quest.target - quest.progress.coerceAtMost(quest.target)).coerceAtLeast(0L)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            quest.title,
                                            color = colors.onSurface,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            formatRemaining(remaining, quest.unit),
                                            color = colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    AnimatedHubProgress(quest.fraction, reduceMotion, Modifier.fillMaxWidth().height(5.dp))
                                }
                            }
                        }
                    }
                }
                nextMilestone?.let { milestone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClick = onOpenAchievements)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Closest badge: ${milestone.title}",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${milestone.progress.coerceAtMost(milestone.target)} / ${milestone.target} ${milestone.unit} · ${(milestone.fraction * 100).toInt()}% there",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "View achievements", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 3. Compact 2x2 quick jump (no duplicate 6-row link list)
        StaggeredEntrance(2, reduceMotion) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Jump to",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickJumpTile(
                        icon = Icons.Rounded.TaskAlt,
                        title = "Quests",
                        meta = "${profile.dailyQuests.count(GamificationQuest::completed)}/${profile.dailyQuests.size} today",
                        reduceMotion = reduceMotion,
                        onClick = onOpenQuests,
                        modifier = Modifier.weight(1f),
                    )
                    QuickJumpTile(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "Badges",
                        meta = "${profile.unlockedAchievements}/${profile.achievements.size} unlocked",
                        reduceMotion = reduceMotion,
                        onClick = onOpenAchievements,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickJumpTile(
                        icon = Icons.Rounded.LocalFireDepartment,
                        title = "Streaks",
                        meta = if (currentStreak > 0) "$currentStreak-day run" else "Best: ${profile.snapshot.longestStreakDays}d",
                        reduceMotion = reduceMotion,
                        onClick = onOpenStreaks,
                        modifier = Modifier.weight(1f),
                    )
                    QuickJumpTile(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Listener Pass",
                        meta = "Share your card",
                        reduceMotion = reduceMotion,
                        onClick = onOpenPass,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineHubStat(
    targetValue: Int,
    suffix: String,
    label: String,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val animated by androidx.compose.animation.core.animateIntAsState(
        targetValue = targetValue.coerceAtLeast(0),
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 480),
        label = "inlineHubStat_$label",
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$animated$suffix", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun QuickJumpTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    meta: String,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember(title) { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) MotionTokens.PRESS_SCALE else 1f,
        animationSpec = if (reduceMotion) snap() else spring(stiffness = 650f),
        label = "quickJumpPress_$title",
    )
    Surface(
        modifier = modifier
            .heightIn(min = 76.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .listenerHubSurface(RoundedCornerShape(16.dp), colors.surfaceContainerLow)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(meta, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun QuestsSection(profile: GamificationProfile, reduceMotion: Boolean) {
    val zone = ZoneId.systemDefault()
    val now = ZonedDateTime.now(zone)
    val nextDailyReset = now.toLocalDate().plusDays(1).atStartOfDay(zone)
    val nextWeeklyReset = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay(zone)
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val dayFormatter = remember { DateTimeFormatter.ofPattern("EEE", Locale.getDefault()) }
    val dailyCompleted = profile.dailyQuests.count(GamificationQuest::completed)
    val weeklyCompleted = profile.weeklyQuests.count(GamificationQuest::completed)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        QuestGroup(
            title = "Today's goals",
            completed = dailyCompleted,
            total = profile.dailyQuests.size,
            reset = if (dailyCompleted == profile.dailyQuests.size) {
                "All done — fresh set at ${nextDailyReset.format(timeFormatter)}"
            } else {
                "Resets tonight at ${nextDailyReset.format(timeFormatter)}"
            },
            quests = profile.dailyQuests,
            reduceMotion = reduceMotion,
        )
        QuestGroup(
            title = "This week",
            completed = weeklyCompleted,
            total = profile.weeklyQuests.size,
            reset = if (weeklyCompleted == profile.weeklyQuests.size) {
                "Week cleared — refreshes ${nextWeeklyReset.format(dayFormatter)} morning"
            } else {
                "Resets ${nextWeeklyReset.format(dayFormatter)} at ${nextWeeklyReset.format(timeFormatter)}"
            },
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
    val groupFraction = if (total == 0) 0f else completed.toFloat() / total.toFloat()
    Surface(
        modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("$completed of $total", color = if (completed == total && total > 0) colors.primary else colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
            Text(reset, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
            AnimatedHubProgress(groupFraction, reduceMotion, Modifier.fillMaxWidth().padding(bottom = 14.dp).height(5.dp))
            quests.sortedBy { it.completed }.forEachIndexed { index, quest ->
                if (index > 0) androidx.compose.material3.HorizontalDivider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = colors.outlineVariant.copy(alpha = 0.45f),
                )
                QuestRow(quest, reduceMotion)
            }
        }
    }
}

@Composable
private fun QuestRow(quest: GamificationQuest, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val remaining = (quest.target - quest.progress.coerceAtMost(quest.target)).coerceAtLeast(0L)
    Column(
        modifier = Modifier.fillMaxWidth().semantics {
            stateDescription = if (quest.completed) "Completed" else formatRemaining(remaining, quest.unit)
        },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(quest.title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                Text(quest.description, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            if (quest.completed) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.TaskAlt, contentDescription = null, tint = colors.primary, modifier = Modifier.size(17.dp))
                    Text("Done", color = colors.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(formatRemaining(remaining, quest.unit), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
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
    var selectedCategory by rememberSaveable { mutableStateOf<GamificationAchievementCategory?>(null) }
    val filtered = remember(profile.achievements, selectedCategory) {
        if (selectedCategory == null) profile.achievements
        else profile.achievements.filter { it.category == selectedCategory }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Achievements", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${profile.unlockedAchievements} of ${profile.achievements.size} unlocked", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        AnimatedHubProgress(if (profile.achievements.isEmpty()) 0f else profile.unlockedAchievements.toFloat() / profile.achievements.size, reduceMotion, Modifier.fillMaxWidth().height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val options: List<GamificationAchievementCategory?> = listOf(null) + GamificationAchievementCategory.entries
            options.forEach { category ->
                val isSelected = selectedCategory == category
                val label = category?.label ?: "All"
                Surface(
                    modifier = Modifier
                        .heightIn(min = AudifyDimensions.minimumTouchTarget)
                        .clickable(role = Role.Button, onClick = { selectedCategory = category })
                        .semantics {
                            selected = isSelected
                            stateDescription = if (isSelected) "Selected" else "Not selected"
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                    contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                ) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
        val unlocked = filtered.filter(GamificationAchievement::unlocked)
        val inProgress = achievementsClosestToUnlock(filtered)
        if (unlocked.isNotEmpty()) {
            Text("Unlocked", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            AchievementGrid(unlocked, singleColumn, reduceMotion, onSelect)
        }
        if (inProgress.isNotEmpty()) {
            Text("Still within reach", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    val allRanks = remember {
        listOf(1, 3, 6, 10, 15, 25, 40).map(::listenerRankForLevel)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Level ${profile.level} · ${profile.rank.title}",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("${profile.xp} XP", color = colors.onSurface, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(
                    profile.rank.nextRankTitle?.let { nextTitle ->
                        "${(profile.rank.nextRankLevel ?: profile.level) - profile.level} ${(if (((profile.rank.nextRankLevel ?: profile.level) - profile.level) == 1) "level" else "levels")} until $nextTitle."
                    } ?: "You've reached the top rank.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                AnimatedHubProgress(progress, reduceMotion, Modifier.fillMaxWidth().height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${profile.xpIntoLevel} / ${profile.xpForNextLevel} XP", color = colors.onSurface, style = MaterialTheme.typography.labelMedium)
                    Text("${profile.xpForNextLevel - profile.xpIntoLevel} XP to Level ${profile.level + 1}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Rank ladder", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                allRanks.forEach { rank ->
                    val isCurrent = rank.title == profile.rank.title
                    val isReached = profile.level >= rank.minLevel
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCurrent) 10.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCurrent -> colors.primary
                                        isReached -> colors.onSurfaceVariant
                                        else -> colors.outlineVariant
                                    },
                                ),
                        )
                        Text(
                            rank.title,
                            color = when {
                                isCurrent -> colors.onSurface
                                isReached -> colors.onSurfaceVariant
                                else -> colors.onSurfaceVariant.copy(alpha = 0.55f)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (isCurrent) "Current · Lv ${rank.minLevel}+" else "Lv ${rank.minLevel}+",
                            color = if (isCurrent) colors.primary else colors.onSurfaceVariant.copy(alpha = if (isReached) 0.85f else 0.55f),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("How your XP adds up", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HubMetricRow("Recorded listening", formatHours(profile.snapshot.totalListenedMs))
                HubMetricRow("Base listening XP", "${profile.xpBreakdown.baseMinutesXp} XP")
                HubMetricRow("Late-night bonus (12–5 AM)", "+${profile.xpBreakdown.overnightBonusXp} XP")
                HubMetricRow("Listening style", profile.identity)
                Text("Every recorded minute earns 1 XP, and late-night listening (midnight to 4:59 AM) counts twice. Quest goals are just for tracking — they don't add bonus XP.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ListenerPassSection(profile: GamificationProfile, reduceMotion: Boolean, onShare: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val hourly = profile.snapshot.hourlyListenedMs
    val peakEntry = hourly.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0L }
    val peak = peakEntry?.value?.coerceAtLeast(1L) ?: 1L
    val peakHour = peakEntry?.index
    var revealClock by remember(reduceMotion) { mutableStateOf(reduceMotion) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            revealClock = true
        } else {
            delay(80L)
            revealClock = true
        }
    }
    val clockProgress by animateFloatAsState(
        targetValue = if (revealClock) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "listenerPassClockReveal",
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(24.dp), colors.surfaceContainerLow),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Audify · Listener Pass", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                        Text(profile.identity, color = colors.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Level ${profile.level} · ${profile.rank.title}", color = colors.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp))
                        Text(profile.identityDescription, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    }
                    Surface(shape = CircleShape, color = colors.surfaceContainerHigh, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = colors.onSurface, modifier = Modifier.padding(16.dp))
                    }
                }
                androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Your listening clock", color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    peakHour?.let { hour ->
                        Text("Peak around ${formatHourLabel(hour)}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    hourly.forEachIndexed { hour, value ->
                        val targetHeight = (value.toFloat() / peak * 68f).coerceAtLeast(if (value > 0L) 4f else 2f)
                        val animatedHeight = (targetHeight * clockProgress).coerceAtLeast(2f)
                        val barColor = when {
                            hour == peakHour -> colors.primary
                            hour in 0..4 && value > 0L -> colors.onSurface.copy(alpha = 0.85f)
                            value > 0L -> colors.onSurfaceVariant.copy(alpha = 0.6f)
                            else -> colors.outlineVariant.copy(alpha = 0.4f)
                        }
                        Box(
                            Modifier.weight(1f).height(animatedHeight.dp).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(barColor),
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
                Text("All from listening on this device — private unless you choose to share it.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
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
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Streaks", color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Surface(
            modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow),
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
        ) {
            if (compactMetrics) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                    StreakMetric(stringResource(R.string.listener_hub_current_streak), profile.snapshot.currentStreakDays)
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 16.dp), color = colors.outlineVariant)
                    StreakMetric(stringResource(R.string.listener_hub_personal_best), profile.snapshot.longestStreakDays)
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        StreakMetric(stringResource(R.string.listener_hub_current_streak), profile.snapshot.currentStreakDays)
                    }
                    androidx.compose.material3.VerticalDivider(modifier = Modifier.height(54.dp), color = colors.outlineVariant)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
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
                                if (active) Icon(Icons.Rounded.TaskAlt, null, tint = colors.onPrimaryContainer, modifier = Modifier.padding(8.dp))
                            }
                            Text(
                                date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                                color = if (isToday) colors.primary else colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        MonthlyListeningCalendar(profile.snapshot.dailyListenedMs, today)
        Text(
            when {
                listenedToday -> "You're in for today. Your streak is safe."
                profile.snapshot.currentStreakDays > 0 -> "Put anything on today to keep your ${profile.snapshot.currentStreakDays}-day streak alive."
                else -> "Every streak starts with one session."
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
    val monthPeakMs = remember(dailyListening, displayedMonth) {
        (1..displayedMonth.lengthOfMonth())
            .maxOfOrNull { day -> dailyListening[displayedMonth.atDay(day)] ?: 0L }
            ?.coerceAtLeast(1L) ?: 1L
    }
    val dayCells = buildList<LocalDate?> {
        repeat(leadingEmptyDays) { add(null) }
        (1..displayedMonth.lengthOfMonth()).forEach { add(displayedMonth.atDay(it)) }
    }.chunked(7)
    Surface(shape = RoundedCornerShape(20.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(20.dp), colors.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Listening activity", color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                    modifier = Modifier.widthIn(min = AudifyDimensions.minimumTouchTarget)
                        .heightIn(min = AudifyDimensions.minimumTouchTarget)
                        .semantics { contentDescription = "Previous month" },
                ) { Text("‹") }
                Text(displayedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())), color = colors.onSurface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                TextButton(
                    onClick = { displayedMonth = displayedMonth.plusMonths(1).coerceAtMost(YearMonth.from(today)) },
                    enabled = displayedMonth < YearMonth.from(today),
                    modifier = Modifier.widthIn(min = AudifyDimensions.minimumTouchTarget)
                        .heightIn(min = AudifyDimensions.minimumTouchTarget)
                        .semantics { contentDescription = "Next month" },
                ) { Text("›") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                    Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            dayCells.forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(7) { index ->
                        val date = week.getOrNull(index)
                        if (date == null) {
                            Spacer(Modifier.weight(1f).height(38.dp))
                        } else {
                            val listenedMs = if (date <= today) dailyListening[date] ?: 0L else 0L
                            val active = listenedMs > 0L
                            val intensity = if (active) (listenedMs.toFloat() / monthPeakMs).coerceIn(0f, 1f) else 0f
                            val isToday = date == today
                            Surface(
                                modifier = Modifier.weight(1f).height(38.dp).semantics {
                                    contentDescription = if (active) {
                                        "${date.dayOfMonth}: ${formatHours(listenedMs)} listened${if (isToday) ", today" else ""}"
                                    } else {
                                        "${date.dayOfMonth}: ${if (date > today) "upcoming" else "no listening recorded"}${if (isToday) ", today" else ""}"
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    intensity >= 0.66f -> colors.primaryContainer
                                    intensity >= 0.33f -> colors.primaryContainer.copy(alpha = 0.65f)
                                    active -> colors.primaryContainer.copy(alpha = 0.38f)
                                    isToday -> colors.surfaceContainerHighest
                                    else -> colors.surfaceContainerHigh
                                },
                                border = if (isToday) androidx.compose.foundation.BorderStroke(1.dp, colors.onSurface) else null,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        date.dayOfMonth.toString(),
                                        color = if (intensity >= 0.5f) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isToday || active) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Less", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Surface(Modifier.size(9.dp), shape = CircleShape, color = colors.surfaceContainerHigh) {}
                Surface(Modifier.size(9.dp), shape = CircleShape, color = colors.primaryContainer.copy(alpha = 0.38f)) {}
                Surface(Modifier.size(9.dp), shape = CircleShape, color = colors.primaryContainer.copy(alpha = 0.65f)) {}
                Surface(Modifier.size(9.dp), shape = CircleShape, color = colors.primaryContainer) {}
                Text("More", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun StreakMetric(label: String, days: Int) {
    val colors = MaterialTheme.colorScheme
    Column {
        Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
        Text("$days", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Text("days in a row", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AboutSection(onReplayIntro: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Modifier.fillMaxWidth().listenerHubSurface(RoundedCornerShape(17.dp), colors.surfaceContainerLow).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(shape = RoundedCornerShape(10.dp), color = colors.surfaceContainerHigh, modifier = Modifier.size(34.dp)) {
            Icon(icon, contentDescription = null, tint = colors.onSurface, modifier = Modifier.padding(8.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            delay(index.coerceAtLeast(0) * 40L)
            visible = true
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 16 },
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
    var hasAnimatedOnce by remember { mutableStateOf(false) }
    LaunchedEffect(target, reduceMotion) {
        if (reduceMotion) {
            animated.snapTo(target)
        } else {
            if (!hasAnimatedOnce) {
                delay(110L)
            }
            animated.animateTo(
                target,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
            )
        }
        hasAnimatedOnce = true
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

private fun formatRemaining(amount: Long, unit: String): String {
    val safe = amount.coerceAtLeast(0L)
    val label = when {
        safe == 1L && unit == "artists" -> "artist"
        safe == 1L && unit == "tracks" -> "track"
        safe == 1L && unit == "albums" -> "album"
        safe == 1L && unit == "plays" -> "play"
        safe == 1L && unit == "days" -> "day"
        safe == 1L && unit == "minutes" -> "minute"
        safe == 1L && unit == "artist-days" -> "artist-day"
        safe == 1L && unit == "album-days" -> "album-day"
        else -> unit
    }
    return "$safe $label left"
}

private fun formatHourLabel(hour: Int): String {
    val normalized = ((hour % 24) + 24) % 24
    return when (normalized) {
        0 -> "12 AM"
        in 1..11 -> "$normalized AM"
        12 -> "12 PM"
        else -> "${normalized - 12} PM"
    }
}
