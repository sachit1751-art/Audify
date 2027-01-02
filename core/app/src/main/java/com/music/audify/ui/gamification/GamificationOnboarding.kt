package com.music.audify.ui.gamification

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.music.audify.ui.components.AudifyDimensions
import com.music.audify.ui.components.GlassAlertDialog
import com.music.audify.ui.motion.MotionTokens

@Composable
internal fun GamificationOnboardingDialog(
    profile: GamificationProfile?,
    initialStep: Int,
    isUnlocked: Boolean,
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
    reduceMotion: Boolean,
) {
    var step by remember(initialStep) { mutableIntStateOf(initialStep.coerceIn(0, 3)) }
    BackHandler(onBack = { if (step > 0) step-- else onDismiss() })
    val colors = MaterialTheme.colorScheme
    GlassAlertDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        "Listener Hub",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.heightIn(min = AudifyDimensions.minimumTouchTarget),
                ) {
                    Text(if (step == 3) "Done" else "Skip")
                }
            }
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    if (reduceMotion) {
                        fadeIn(spring(stiffness = Spring.StiffnessHigh)) togetherWith
                            fadeOut(spring(stiffness = Spring.StiffnessHigh))
                    } else {
                        val slideSpec = spring<IntOffset>(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                        val fadeSpec = spring<Float>(stiffness = Spring.StiffnessMedium)
                        val enter = slideInHorizontally(slideSpec) { full -> if (forward) full / 4 else -full / 4 } +
                            fadeIn(fadeSpec)
                        val exit = slideOutHorizontally(slideSpec) { full -> if (forward) -full / 5 else full / 5 } +
                            fadeOut(fadeSpec)
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    }
                },
                label = "listenerHubOnboardingStep",
            ) { page ->
                OnboardingPage(page, profile, reduceMotion)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { index ->
                        StepPillDot(active = index == step, completed = index < step, reduceMotion = reduceMotion)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (step > 0) {
                    TextButton(
                        onClick = { step-- },
                        modifier = Modifier.heightIn(min = AudifyDimensions.minimumTouchTarget),
                    ) { Text("Back") }
                }
                Button(
                    onClick = { if (step == 3) onComplete() else step++ },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        when (step) {
                            3 -> if (isUnlocked) "Open hub" else "Back to music"
                            else -> "Next"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPage(step: Int, profile: GamificationProfile?, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OnboardingVisualScene(step = step, profile = profile, reduceMotion = reduceMotion)
        when (step) {
            0 -> {
                Text(
                    "Your music adds up.",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Every full play, late-night album, and new artist you find stays right on this device and quietly shapes your Listener Hub.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                profile?.let {
                    InlineStatPreview(
                        leftLabel = "Recorded",
                        leftValue = "${it.snapshot.totalListeningMinutes} min",
                        rightLabel = "Tracks",
                        rightValue = "${it.snapshot.distinctTracks}",
                    )
                }
            }
            1 -> {
                Text(
                    "Just hit play. Levels follow.",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "You earn 1 XP per listening minute — and sessions between midnight and 5 AM count double as you climb from First Spin to Lifetime Collector.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                profile?.let {
                    DataPreview(
                        title = "Level ${it.level} · ${it.rank.title}",
                        subtitle = "${it.xp} XP earned · ${it.xpForNextLevel - it.xpIntoLevel} XP to Level ${it.level + 1}",
                        progress = it.xpIntoLevel.toFloat() / it.xpForNextLevel.coerceAtLeast(1L),
                        reduceMotion = reduceMotion,
                    )
                }
            }
            2 -> {
                Text(
                    "Small goals, no pressure.",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Daily goals refresh at midnight, and 17 badges track the milestones you're genuinely closest to unlocking.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                profile?.let { nextGamificationAchievement(it.achievements) }?.let { achievement ->
                    DataPreview(
                        title = "Closest badge: ${achievement.title}",
                        subtitle = "${achievement.progress.coerceAtMost(achievement.target)} / ${achievement.target} ${achievement.unit}",
                        progress = achievement.fraction,
                        reduceMotion = reduceMotion,
                    )
                }
            }
            else -> {
                Text(
                    "Keep a rhythm, not a chore.",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Track your listening streaks on a real intensity heatmap, and share a private Listener Pass whenever you feel like showing it off.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                profile?.let {
                    InlineStatPreview(
                        leftLabel = "Current streak",
                        leftValue = "${it.snapshot.currentStreakDays}d",
                        rightLabel = "Best streak",
                        rightValue = "${it.snapshot.longestStreakDays}d",
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingVisualScene(
    step: Int,
    profile: GamificationProfile?,
    reduceMotion: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    var revealed by remember(step, reduceMotion) { mutableStateOf(reduceMotion) }
    LaunchedEffect(step, reduceMotion) { revealed = true }
    val progress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow),
        label = "onboardingSceneReveal_$step",
    )
    val icon: ImageVector = when (step) {
        0 -> Icons.Rounded.MusicNote
        1 -> Icons.Rounded.EmojiEvents
        2 -> Icons.Rounded.TaskAlt
        else -> Icons.Rounded.LocalFireDepartment
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.surfaceContainerHigh, colors.surfaceContainerLow),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val ringColor = colors.onSurface.copy(alpha = 0.14f)
            val accentColor = colors.primary
            when (step) {
                0 -> {
                    // Concentric sound-pulse rings radiating from center.
                    listOf(34.dp.toPx(), 56.dp.toPx(), 78.dp.toPx()).forEachIndexed { idx, radius ->
                        val r = radius * (0.65f + 0.35f * progress)
                        drawCircle(
                            color = if (idx == 0) accentColor.copy(alpha = 0.32f) else ringColor,
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = if (idx == 0) 2.5.dp.toPx() else 1.5.dp.toPx()),
                        )
                    }
                }
                1 -> {
                    // Radial XP gauge arc driven by real level progress when available.
                    val arcSize = 104.dp.toPx()
                    val topLeft = Offset(cx - arcSize / 2f, cy - arcSize / 2f)
                    val targetSweep = (profile?.let {
                        (it.xpIntoLevel.toFloat() / it.xpForNextLevel.coerceAtLeast(1L)).coerceIn(0.18f, 1f)
                    } ?: 0.68f) * 300f * progress
                    drawArc(
                        color = ringColor,
                        startAngle = 120f,
                        sweepAngle = 300f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(arcSize, arcSize),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = 120f,
                        sweepAngle = targetSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(arcSize, arcSize),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                2 -> {
                    // Three clean horizontal milestone tracks rising into place.
                    val barW = size.width * 0.54f
                    val startX = cx - barW / 2f
                    val fractions = listOf(0.88f, 0.62f, 0.40f)
                    fractions.forEachIndexed { idx, f ->
                        val y = cy + (idx - 1) * 24.dp.toPx() - 4.dp.toPx()
                        drawRoundRect(
                            color = ringColor,
                            topLeft = Offset(startX, y),
                            size = Size(barW, 7.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                        drawRoundRect(
                            color = if (idx == 0) accentColor else accentColor.copy(alpha = 0.55f),
                            topLeft = Offset(startX, y),
                            size = Size(barW * f * progress, 7.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                }
                else -> {
                    // Mini 7-day listening rhythm skyline.
                    val barCount = 7
                    val barWidth = 14.dp.toPx()
                    val gap = 10.dp.toPx()
                    val totalW = barCount * barWidth + (barCount - 1) * gap
                    val startX = cx - totalW / 2f
                    val heights = listOf(0.38f, 0.65f, 0.52f, 0.92f, 0.74f, 0.84f, 0.60f)
                    val maxBarH = 74.dp.toPx()
                    val baseY = cy + maxBarH / 2f
                    heights.forEachIndexed { idx, h ->
                        val bh = (maxBarH * h * progress).coerceAtLeast(4.dp.toPx())
                        drawRoundRect(
                            color = if (idx == 3) accentColor else accentColor.copy(alpha = 0.42f + h * 0.35f),
                            topLeft = Offset(startX + idx * (barWidth + gap), baseY - bh),
                            size = Size(barWidth, bh),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                }
            }
        }
        if (step != 2 && step != 3) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

@Composable
private fun InlineStatPreview(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(leftValue, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(leftLabel, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(rightValue, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(rightLabel, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DataPreview(
    title: String,
    subtitle: String,
    progress: Float?,
    reduceMotion: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "onboardingDataPreview",
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            progress?.let {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = colors.primary,
                    trackColor = colors.outlineVariant,
                )
            }
        }
    }
}

@Composable
private fun StepPillDot(active: Boolean, completed: Boolean, reduceMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val width by animateDpAsState(
        targetValue = if (active) 20.dp else 7.dp,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = MotionTokens.SPRING_STIFFNESS),
        label = "onboardingStepDotWidth",
    )
    Box(
        modifier = Modifier
            .height(7.dp)
            .width(width)
            .clip(CircleShape)
            .background(
                when {
                    active -> colors.primary
                    completed -> colors.onSurfaceVariant
                    else -> colors.outlineVariant
                },
            ),
    )
}
