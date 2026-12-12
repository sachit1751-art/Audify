package com.music.audify.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.HomeShelf
import com.music.audify.ui.icons.AudifyIcons
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STACK_TARGET_WIDTH_DP = 180f
private const val STACK_MIN_WIDTH_DP = 120f
private const val DICE_SIZE_DP = 48f
private const val DICE_ROLL_MS = 900L
private const val DICE_MIN_MS = 300L
private const val DICE_FACE_COUNT = 6
private const val DICE_ROLL_STEPS = 14

@Composable
fun QuickPickStackShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)? = null,
    currentSong: com.music.audify.data.model.Song? = null,
    isPlaying: Boolean = false,
) {
    val items = shelf.items.take(3)
    if (items.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        return
    }

    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(shelf.title, shelf.subtitle)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            CardStack(
                items = items,
                cardWidth = STACK_TARGET_WIDTH_DP.dp,
                onItemClick = onItemClick,
                onItemLongPress = onItemLongPress ?: {},
            )

            Spacer(Modifier.width(16.dp))

            RandomDiceButton(
                items = items,
                onRandomPlay = onItemClick,
            )
        }
    }
}

@Composable
private fun CardStack(
    items: List<ShelfItem>,
    cardWidth: Dp,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
) {
    if (items.size >= 1) {
        val item0: ShelfItem = items[0]
        CardStackItem(
            item = item0,
            cardWidth = cardWidth,
            onItemClick = { onItemClick(item0) },
            onLongPress = { onItemLongPress(item0) },
        )
    }
    Spacer(Modifier.width(8.dp))
    if (items.size >= 2) {
        val item1: ShelfItem = items[1]
        CardStackItem(
            item = item1,
            cardWidth = cardWidth,
            onItemClick = { onItemClick(item1) },
            onLongPress = { onItemLongPress(item1) },
        )
    }
    Spacer(Modifier.width(8.dp))
    if (items.size >= 3) {
        val item2: ShelfItem = items[2]
        CardStackItem(
            item = item2,
            cardWidth = cardWidth,
            onItemClick = { onItemClick(item2) },
            onLongPress = { onItemLongPress(item2) },
        )
    }
}

@Composable
private fun CardStackItem(
    item: ShelfItem,
    cardWidth: Dp,
    onItemClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onItemClick),
    ) {
        if (item.thumbnailUrl != null) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f)),
                    ),
                )
                .padding(8.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RandomDiceButton(
    items: List<ShelfItem>,
    onRandomPlay: (ShelfItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isRolling by remember { mutableStateOf(false) }
    var rollFace by remember { mutableStateOf(0f) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val rollFaceAnim = remember { Animatable(0f) }
    val rollSpinAnim = remember { Animatable(0f) }

    Box(
        modifier = Modifier
            .size(DICE_SIZE_DP.dp)
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(DICE_SIZE_DP.dp),
            )
            .clickable(
                enabled = !isRolling && items.isNotEmpty(),
                onClick = {
                    if (isRolling || items.isEmpty()) return@clickable
                    scope.launch {
                        isRolling = true
                        selectedIndex = null
                        rollFace = 0f
                        rollFaceAnim.snapTo(0f)
                        val idx = Random.nextInt(items.size)
                        selectedIndex = idx
                        val targetFace = (idx + 1).coerceAtMost(DICE_FACE_COUNT).toFloat()
                        val rollDuration = (DICE_MIN_MS + Random.nextLong(DICE_ROLL_MS - DICE_MIN_MS)).toInt()
                        rollSpinAnim.snapTo(0f)
                        rollSpinAnim.animateTo(
                            targetValue = (rollDuration / 12f).coerceAtLeast(360f),
                            animationSpec = tween(durationMillis = rollDuration, easing = FastOutSlowInEasing),
                        )
                        val faceSteps = DICE_ROLL_STEPS
                        var currentFace = 0f
                        repeat(faceSteps) {
                            currentFace = if (currentFace >= DICE_FACE_COUNT.toFloat()) 1f else (currentFace + 1).coerceAtMost(DICE_FACE_COUNT.toFloat())
                            rollFaceAnim.snapTo(currentFace)
                            delay((rollDuration / faceSteps).toLong().coerceAtLeast(1L))
                        }
                        rollFaceAnim.snapTo(targetFace)
                        rollFace = targetFace
                        isRolling = false
                        onRandomPlay(items[idx])
                    }
                },
            ),
    ) {
        val spinScale by animateFloatAsState(
            targetValue = if (!isRolling) 1f else 0.92f,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "spinScale",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(spinScale)
                .rotate(rollSpinAnim.value)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(DICE_SIZE_DP.dp),
                ),
        ) {
            val faceAlpha by animateFloatAsState(
                targetValue = if (isRolling) 0.2f else 1f,
                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                label = "faceAlpha",
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(faceAlpha),
                contentAlignment = Alignment.Center,
            ) {
                val faceText = if (rollFace >= 1f && rollFace <= DICE_FACE_COUNT.toFloat()) {
                    rollFace.toInt().toString()
                } else {
                    "\uD83C\uDFB2"
                }
                Text(
                    text = faceText,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (!isRolling && selectedIndex != null) {
            val idx = selectedIndex
            if (idx != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(4.dp)
                        .background(
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${idx + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.surface,
                    )
                }
            }
        }
    }
}
