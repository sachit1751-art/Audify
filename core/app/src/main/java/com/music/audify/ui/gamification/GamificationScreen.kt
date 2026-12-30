package com.music.audify.ui.gamification

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.audify.data.stats.GamificationListeningSnapshot
import com.music.audify.data.stats.ListeningStats
import com.music.audify.ui.components.LocalPixelCatController
import com.music.audify.ui.components.PixelCatPose
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private enum class GamificationSection(val label: String) {
    OVERVIEW("Overview"), QUESTS("Quests"), ACHIEVEMENTS("Achievements"), STREAKS("Streaks"),
}

private val Canvas = Color(0xFF09090B)
private val Panel = Color(0xCC111113)
private val Raised = Color(0xD918181B)
private val Hairline = Color(0xFF27272A)
private val Primary = Color(0xFFFAFAFA)
private val Secondary = Color(0xFFA1A1AA)
private val Muted = Color(0xFF71717A)

@Composable
fun GamificationScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var snapshot by remember { mutableStateOf<GamificationListeningSnapshot?>(null) }
    var section by remember { mutableStateOf(GamificationSection.OVERVIEW) }
    var selectedAchievement by remember { mutableStateOf<GamificationAchievement?>(null) }
    val neko = LocalPixelCatController.current

    LaunchedEffect(Unit) {
        neko?.react(PixelCatPose.CURIOUS, "Let's see what your listening has unlocked.", priority = 45)
        while (true) {
            snapshot = ListeningStats.gamificationSnapshot()
            delay(30_000L)
        }
    }

    val profile = snapshot?.let(::buildGamificationProfile)
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
    ) {
        if (profile == null) {
            Column(Modifier.fillMaxWidth().padding(top = 72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Primary)
                Text("Reading your listening history…", color = Secondary, modifier = Modifier.padding(top = 16.dp))
            }
            return@Column
        }

        if (profile.snapshot.totalListenedMs <= 0L) {
            EmptyListenerState(onBack)
            return@Column
        }

        LevelCard(profile)
        SectionPicker(selected = section, onSelect = { section = it })
        AnimatedContent(
            targetState = section,
            transitionSpec = { (fadeIn(tween(180)) + androidx.compose.animation.slideInVertically(tween(180)) { it / 40 }) togetherWith fadeOut(tween(120)) },
            label = "listenerHubSection",
        ) { activeSection ->
            when (activeSection) {
                GamificationSection.OVERVIEW -> OverviewSection(profile)
                GamificationSection.QUESTS -> QuestsSection(profile)
                GamificationSection.ACHIEVEMENTS -> AchievementsSection(profile, onSelect = { selectedAchievement = it })
                GamificationSection.STREAKS -> StreaksSection(profile)
            }
        }
        Text(
            "All progress is calculated from listening recorded on this device. Private listening is not counted.",
            color = Muted, fontSize = 11.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
        )
    }
    selectedAchievement?.let { achievement ->
        AlertDialog(
            onDismissRequest = { selectedAchievement = null },
            containerColor = Panel,
            titleContentColor = Primary,
            textContentColor = Secondary,
            title = { Text(if (achievement.unlocked) "Achievement unlocked" else "Achievement details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(achievement.title, color = Primary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(achievement.description)
                    LinearProgressIndicator(progress = { achievement.fraction }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Primary, trackColor = Hairline)
                    Text("${achievement.progress.coerceAtMost(achievement.target)} / ${achievement.target} ${achievement.unit}")
                }
            },
            confirmButton = { TextButton(onClick = { selectedAchievement = null }) { Text("Close", color = Primary) } },
        )
    }
}

@Composable
private fun EmptyListenerState(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🐈", fontSize = 54.sp)
        Text("Meet Neko, your listening companion", color = Primary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
        Text("Earn XP, unlock achievements, and build streaks naturally by listening to music. Your progress starts with your first recorded session.", color = Secondary, fontSize = 13.sp, lineHeight = 19.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        Text("LEVEL 1  ·  0 XP  ·  0 DAY STREAK", color = Secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 24.dp))
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 12.dp)) { Text("Back to Home", color = Primary) }
    }
}

@Composable
private fun LevelCard(profile: GamificationProfile) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("LISTENER LEVEL", color = Secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Level ${profile.level}", color = Primary, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${profile.xp} XP", color = Primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("2× XP from 00:00–04:59", color = Secondary, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = profile.xpIntoLevel.toFloat() / profile.xpForNextLevel.toFloat(),
                modifier = Modifier.fillMaxWidth().height(7.dp),
                color = Primary,
                trackColor = Hairline,
            )
            Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${profile.xpIntoLevel} / ${profile.xpForNextLevel} XP", color = Secondary, fontSize = 11.sp)
                Text("${profile.xpForNextLevel - profile.xpIntoLevel} XP to level ${profile.level + 1}", color = Secondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SectionPicker(selected: GamificationSection, onSelect: (GamificationSection) -> Unit) {
    Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        GamificationSection.entries.forEach { item ->
            Surface(
                onClick = { onSelect(item) },
                shape = RoundedCornerShape(50),
                color = if (selected == item) Primary else Raised,
            ) {
                Text(item.label, color = if (selected == item) Canvas else Primary, fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp))
            }
        }
    }
}

@Composable
private fun OverviewSection(profile: GamificationProfile) {
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("LISTENED", formatHours(profile.snapshot.totalListenedMs), Modifier.weight(1f))
            StatCard("QUALIFIED PLAYS", profile.snapshot.qualifiedPlays.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("TRACKS", profile.snapshot.distinctTracks.toString(), Modifier.weight(1f))
            StatCard("ARTISTS", profile.snapshot.distinctArtists.toString(), Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = Primary, modifier = Modifier.size(19.dp))
                    Text("  Achievements", color = Primary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${profile.unlockedAchievements}/${profile.achievements.size}", color = Secondary, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text("${profile.unlockedAchievements} unlocked from your listening history", color = Secondary, fontSize = 12.sp)
            }
        }
        if (profile.snapshot.distinctAlbums >= 3) {
            Card(colors = CardDefaults.cardColors(containerColor = Raised), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📦", fontSize = 25.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Album discovery crate unlocked", color = Primary, fontWeight = FontWeight.Bold)
                        Text("Three different albums are in your listening history.", color = Secondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Raised), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📦", fontSize = 25.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Album discovery crate", color = Primary, fontWeight = FontWeight.Bold)
                        Text("Explore ${3 - profile.snapshot.distinctAlbums} more album(s) to unlock.", color = Secondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(15.dp)) {
            Text(label, color = Secondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
            Text(value, color = Primary, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp), maxLines = 1)
        }
    }
}

@Composable
private fun QuestsSection(profile: GamificationProfile) {
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("DAILY QUESTS", color = Secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        profile.dailyQuests.forEach { QuestCard(it) }
        Text("WEEKLY QUESTS", color = Secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 10.dp))
        profile.weeklyQuests.forEach { QuestCard(it) }
    }
}

@Composable
private fun QuestCard(quest: GamificationQuest) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(quest.title, color = Primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(quest.description, color = Secondary, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                }
                Text(if (quest.completed) "DONE" else "IN PROGRESS", color = if (quest.completed) Primary else Secondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = quest.fraction, modifier = Modifier.fillMaxWidth().padding(top = 13.dp).height(5.dp), color = Primary, trackColor = Hairline)
            Text("${quest.progress.coerceAtMost(quest.target)} / ${quest.target} ${quest.unit}", color = Secondary, fontSize = 10.sp, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

@Composable
private fun AchievementsSection(profile: GamificationProfile, onSelect: (GamificationAchievement) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${profile.unlockedAchievements} UNLOCKED  |  ${profile.achievements.size - profile.unlockedAchievements} TO GO", color = Secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        profile.achievements.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { achievement ->
                    val interaction = remember(achievement.id) { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) .975f else 1f,
                        animationSpec = spring(stiffness = 650f),
                        label = "achievementPress",
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (achievement.unlocked) Raised else Panel),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 164.dp)
                            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                            .clickable(interactionSource = interaction, indication = null) { onSelect(achievement) }
                            .animateContentSize(),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Surface(shape = CircleShape, color = if (achievement.unlocked) Color(0xFF303033) else Hairline, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.EmojiEvents, null, tint = if (achievement.unlocked) Primary else Muted, modifier = Modifier.padding(8.dp))
                            }
                            Text(achievement.title, color = Primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(achievement.description, color = Secondary, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 3, minLines = 3, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.weight(1f))
                            LinearProgressIndicator(progress = achievement.fraction, modifier = Modifier.fillMaxWidth().height(4.dp), color = Primary, trackColor = Hairline)
                            Text(if (achievement.unlocked) "UNLOCKED" else "${achievement.progress.coerceAtMost(achievement.target)}/${achievement.target} ${achievement.unit}", color = Secondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StreaksSection(profile: GamificationProfile) {
    val today = LocalDate.now()
    val weekStart = today.with(DayOfWeek.MONDAY)
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("CURRENT STREAK", "${profile.snapshot.currentStreakDays} days", Modifier.weight(1f))
            StatCard("BEST STREAK", "${profile.snapshot.longestStreakDays} days", Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("THIS WEEK", color = Secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    (0L..6L).forEach { offset ->
                        val date = weekStart.plusDays(offset)
                        val active = (profile.snapshot.dailyListenedMs[date] ?: 0L) > 0L
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(shape = CircleShape, color = if (active) Primary else Hairline, modifier = Modifier.size(30.dp)) {
                                if (active) Icon(Icons.Rounded.TaskAlt, null, tint = Canvas, modifier = Modifier.padding(7.dp))
                            }
                            Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = Secondary, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
        Text("Listening days are reconstructed from Audify's saved daily totals. Older records without daily totals cannot extend a streak.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun IdentitySection(profile: GamificationProfile) {
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.MusicNote, null, tint = Primary, modifier = Modifier.size(38.dp))
                Text("YOUR LISTENER IDENTITY", color = Secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 16.dp))
                Text(profile.identity, color = Primary, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                Text(profile.identityDescription, color = Secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
                Text("Based on ${profile.snapshot.totalListenedMs / 3_600_000L} hours of recorded listening", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 18.dp))
            }
        }
        StatCard("ALBUMS EXPLORED", profile.snapshot.distinctAlbums.toString(), Modifier.fillMaxWidth())
    }
}

private fun formatHours(ms: Long): String {
    val minutes = ms.coerceAtLeast(0L) / 60_000L
    val hours = minutes / 60L
    val remainder = minutes % 60L
    return if (hours > 0L) "${hours}h ${remainder}m" else "${minutes}m"
}
