package com.music.audify.ui.gamification

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun GamificationOnboardingDialog(
    profile: GamificationProfile?,
    initialStep: Int,
    isUnlocked: Boolean,
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
    reduceMotion: Boolean,
) {
    var step by remember(initialStep) { mutableStateOf(initialStep.coerceIn(0, 3)) }
    BackHandler(onBack = { if (step > 0) step-- else onDismiss() })
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.8f)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp)
                    .verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconMark(Icons.Rounded.GraphicEq)
                        Text("Audify", color = colors.onSurface, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(4) { index ->
                            BoxDot(active = index <= step)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = onComplete, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip") }
                }
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (reduceMotion) fadeIn() togetherWith fadeOut()
                        else (fadeIn(spring(stiffness = 420f)) + scaleIn(initialScale = 0.97f, animationSpec = spring(stiffness = 420f))) togetherWith
                            (fadeOut(spring(stiffness = 520f)) + scaleOut(targetScale = 0.985f, animationSpec = spring(stiffness = 520f)))
                    },
                    label = "listenerHubOnboardingStep",
                ) { page ->
                    OnboardingPage(page, profile)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step > 0) {
                        TextButton(onClick = { step-- }, modifier = Modifier.heightIn(min = 52.dp)) { Text("Back") }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { if (step == 3) onComplete() else step++ }, modifier = Modifier.heightIn(min = 52.dp)) {
                        Text(if (step == 3) if (isUnlocked) "Open Listener Hub" else "Back to listening" else "Continue  →")
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPage(step: Int, profile: GamificationProfile?) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (step) {
            0 -> {
                OnboardingIllustration(Icons.Rounded.MusicNote)
                Text("Every song leaves a mark.", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("From 2 AM albums to morning commutes, your listening has a story. Keep track of the moments that stuck with you.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            1 -> {
                OnboardingIllustration(Icons.Rounded.EmojiEvents)
                profile?.let {
                    DataPreview("Level ${it.level}", "${it.xp} XP earned from your listening history", it.xpIntoLevel.toFloat() / it.xpForNextLevel)
                }
                Text("Just press play. Watch it grow.", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("No chores, no timers. Full albums, random rabbit holes, and quiet mornings all count toward your next level.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            2 -> {
                OnboardingIllustration(Icons.Rounded.TaskAlt)
                profile?.dailyQuests?.firstOrNull()?.let { quest ->
                    DataPreview(quest.title, "${quest.progress.coerceAtMost(quest.target)} / ${quest.target} ${quest.unit} · based on your listening today", quest.fraction)
                }
                profile?.let { nextGamificationAchievement(it.achievements) }?.let { achievement ->
                    DataPreview(achievement.title, "${achievement.progress.coerceAtMost(achievement.target)} / ${achievement.target} ${achievement.unit} · your next badge", achievement.fraction)
                }
                Text("Little sparks, real milestones.", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Follow a daily quest or stumble into a badge while digging for new tracks. No rush — your pace is always yours.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            else -> {
                OnboardingIllustration(Icons.Rounded.LocalFireDepartment)
                profile?.let {
                    DataPreview("${it.snapshot.currentStreakDays}-day current streak", "Your longest recorded streak is ${it.snapshot.longestStreakDays} days.", null)
                }
                Text("Your own quiet rhythm.", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("See your streaks add up and look back on the soundtrack you’ve built — with zero guilt if you miss a day.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun OnboardingIllustration(icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().height(172.dp),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainerHigh,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(54.dp))
            Spacer(Modifier.height(10.dp))
            Text("YOUR LISTENING, YOUR STORY", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DataPreview(title: String, subtitle: String, progress: Float?) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            progress?.let {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { it.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = colors.primary,
                    trackColor = colors.outlineVariant,
                )
            }
        }
    }
}

@Composable
private fun IconMark(icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(9.dp), color = colors.surfaceContainerHigh, modifier = Modifier.size(30.dp)) {
        androidx.compose.material3.Icon(icon, null, tint = colors.onSurface, modifier = Modifier.padding(6.dp))
    }
}

@Composable
private fun BoxDot(active: Boolean) {
    val colors = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Box(
        Modifier.size(if (active) 8.dp else 6.dp).clip(CircleShape)
            .background(if (active) colors.onSurface else colors.outlineVariant),
    )
}
