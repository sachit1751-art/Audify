package com.music.audify.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.PI

/** App-owned preference exposed to shared player UI without coupling it to Android settings. */
val LocalPixelCatCompanionEnabled = staticCompositionLocalOf { false }

val LocalPixelCatController = staticCompositionLocalOf<PixelCatController?> { null }
val LocalPixelCatBitmap = staticCompositionLocalOf<ImageBitmap?> { null }

/** Shared state for the one logical companion; renderers only read its current pose. */
@Stable
class PixelCatController(
    private val emoteRoll: () -> Int = { kotlin.random.Random.nextInt(100) },
    private val positionRoll: () -> Float = { kotlin.random.Random.nextFloat() },
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    var pose by mutableStateOf(PixelCatPose.IDLE)
        private set

    private var playing = false
    private var playerOpen = false
    private var lastActivityMs = clockMs()
    private var transientPoseUntilMs = 0L
    private var poseAfterTransient = PixelCatPose.IDLE
    private var yawnStartedMs = 0L
    private var lastTailWagMs = clockMs()
    private var nextBlinkMs = clockMs() + nextBlinkDelayMs()
    private var nextProgressWalkMs = Long.MAX_VALUE
    private var progressWalkUntilMs = 0L
    private var petCount = 0

    /** Target position on the seek bar; Compose animates between targets at display rate. */
    var progressPosition by mutableStateOf(0.5f)
        private set

    /** Stop an in-flight walk exactly where the rendered cat currently is. */
    fun freezeProgressPosition(position: Float) {
        progressPosition = position.coerceIn(PROGRESS_POSITION_MIN, PROGRESS_POSITION_MAX)
    }

    fun onActivity() {
        val now = clockMs()
        lastActivityMs = now
        scheduleNextBlink(now)
        stopProgressWalk(now)
        if (pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN) {
            startTransient(PixelCatPose.WAKE, WAKE_DURATION_MS, basePose(), now)
        } else {
            pose = basePose()
            transientPoseUntilMs = 0L
        }
    }

    fun onPlaybackChanged(isPlaying: Boolean) {
        if (playing == isPlaying) return
        playing = isPlaying
        val now = clockMs()
        lastActivityMs = now
        // A long idle period before playback must not trigger an immediate wag
        // the instant the listener presses Play.
        lastTailWagMs = now
        scheduleNextBlink(now)
        transientPoseUntilMs = 0L
        pose = basePose()
    }

    fun onPlayerVisibilityChanged(isOpen: Boolean) {
        if (playerOpen == isOpen) return
        playerOpen = isOpen
        val now = clockMs()
        lastActivityMs = now
        scheduleNextBlink(now)
        progressWalkUntilMs = 0L
        nextProgressWalkMs = if (isOpen) now + FIRST_PROGRESS_WALK_DELAY_MS else Long.MAX_VALUE
        startTransient(
            pose = if (isOpen) PixelCatPose.JUMP_PLAYER else PixelCatPose.HOP,
            durationMs = if (isOpen) PLAYER_ENTER_DURATION_MS else PLAYER_EXIT_DURATION_MS,
            returnPose = basePose(),
            now = now,
        )
    }

    /** Direction is relative to the companion's viewport, not screen coordinates. */
    fun lookAt(horizontalFraction: Float) {
        val now = clockMs()
        lastActivityMs = now
        scheduleNextBlink(now)
        stopProgressWalk(now)
        startTransient(
            pose = if (horizontalFraction.coerceIn(0f, 1f) < 0.5f) {
                PixelCatPose.LOOK_LEFT
            } else {
                PixelCatPose.LOOK_RIGHT
            },
            durationMs = LOOK_DURATION_MS,
            returnPose = basePose(),
            now = now,
        )
    }

    /** Petting is intentionally bound only to the resting navigation-bar sprite. */
    fun onPet() {
        val now = clockMs()
        lastActivityMs = now
        scheduleNextBlink(now)
        stopProgressWalk(now)
        // Every sprite-backed playful emote is reachable by tapping the cat;
        // the sequence avoids making the more expressive poses effectively hidden.
        val emote = PET_EMOTES[petCount % PET_EMOTES.size]
        petCount += 1
        val duration = if (emote == PixelCatPose.MUSIC_DANCE) DANCE_DURATION_MS else PET_EMOTE_DURATION_MS
        startTransient(emote, duration, basePose(), now)
    }

    /** Called at a low frequency by the app host; only state transitions invalidate UI. */
    fun tick() {
        val now = clockMs()
        if (transientPoseUntilMs != 0L && now >= transientPoseUntilMs) {
            transientPoseUntilMs = 0L
            pose = poseAfterTransient
        } else if (transientPoseUntilMs != 0L) {
            return
        }
        if (playerOpen && (playing || now - lastActivityMs < IDLE_BEFORE_YAWN_MS)) {
            if (progressWalkUntilMs != 0L) {
                if (now >= progressWalkUntilMs) {
                    progressWalkUntilMs = 0L
                    pose = basePose()
                    nextProgressWalkMs = now + nextProgressRestMs()
                } else {
                    pose = PixelCatPose.WALKING
                    return
                }
            } else if (now >= nextProgressWalkMs) {
                val next = (PROGRESS_POSITION_MIN + positionRoll().coerceIn(0f, 1f) *
                    (PROGRESS_POSITION_MAX - PROGRESS_POSITION_MIN))
                progressPosition = if (kotlin.math.abs(next - progressPosition) < MIN_PROGRESS_TRAVEL) {
                    if (next >= 0.5f) PROGRESS_POSITION_MIN else PROGRESS_POSITION_MAX
                } else next
                progressWalkUntilMs = now + PROGRESS_WALK_DURATION_MS
                pose = PixelCatPose.WALKING
                return
            }
        }
        if (playing) {
            if (now - lastTailWagMs >= TAIL_WAG_INTERVAL_MS && transientPoseUntilMs == 0L) {
                lastTailWagMs = now
                scheduleNextBlink(now)
                startTransient(PixelCatPose.TAIL_WAG, TAIL_WAG_DURATION_MS, basePose(), now)
            } else if (now >= nextBlinkMs) {
                scheduleNextBlink(now)
                startTransient(PixelCatPose.BLINK, BLINK_DURATION_MS, basePose(), now)
            }
            return
        }
        if (now - lastActivityMs < IDLE_BEFORE_YAWN_MS) {
            if (now >= nextBlinkMs) {
                scheduleNextBlink(now)
                startTransient(PixelCatPose.BLINK, BLINK_DURATION_MS, basePose(), now)
            }
            return
        }
        when (pose) {
            PixelCatPose.SLEEP -> Unit
            PixelCatPose.YAWN -> if (now - yawnStartedMs >= YAWN_DURATION_MS) {
                pose = PixelCatPose.SLEEP
            }
            else -> {
                pose = PixelCatPose.YAWN
                yawnStartedMs = now
                transientPoseUntilMs = 0L
            }
        }
    }

    private companion object {
        const val IDLE_BEFORE_YAWN_MS = 30_000L
        const val YAWN_DURATION_MS = 1_400L
        const val WAKE_DURATION_MS = 850L
        const val LOOK_DURATION_MS = 700L
        const val TAIL_WAG_INTERVAL_MS = 42_000L
        const val TAIL_WAG_DURATION_MS = 900L
        const val PLAYER_ENTER_DURATION_MS = 650L
        const val PLAYER_EXIT_DURATION_MS = 550L
        const val PET_EMOTE_DURATION_MS = 1_200L
        const val DANCE_DURATION_MS = 5_200L
        const val FIRST_PROGRESS_WALK_DELAY_MS = 2_800L
        const val PROGRESS_WALK_DURATION_MS = 2_600L
        const val PROGRESS_REST_MIN_MS = 8_000L
        const val PROGRESS_REST_VARIANCE_MS = 7_000L
        const val PROGRESS_POSITION_MIN = 0.12f
        const val PROGRESS_POSITION_MAX = 0.88f
        const val MIN_PROGRESS_TRAVEL = 0.22f
        const val BLINK_DURATION_MS = 180L
        const val BLINK_BASE_INTERVAL_MS = 5_000L
        const val BLINK_INTERVAL_VARIANCE_MS = 4_000L
        val PET_EMOTES = listOf(
            PixelCatPose.BLEP,
            PixelCatPose.PAW_WAVE,
            PixelCatPose.SURPRISED,
            PixelCatPose.BREAD_MODE,
            PixelCatPose.STRETCH,
            PixelCatPose.IMPATIENT,
            PixelCatPose.SLEEPY,
            PixelCatPose.MUSIC_DANCE,
        )
    }

    private fun nextProgressRestMs(): Long =
        PROGRESS_REST_MIN_MS + (positionRoll().coerceIn(0f, 1f) * PROGRESS_REST_VARIANCE_MS).toLong()

    private fun stopProgressWalk(now: Long) {
        progressWalkUntilMs = 0L
        if (playerOpen) nextProgressWalkMs = now + PROGRESS_REST_MIN_MS
    }

    private fun startTransient(
        pose: PixelCatPose,
        durationMs: Long,
        returnPose: PixelCatPose,
        now: Long,
    ) {
        this.pose = pose
        poseAfterTransient = returnPose
        transientPoseUntilMs = now + durationMs
    }

    private fun scheduleNextBlink(now: Long) {
        nextBlinkMs = now + nextBlinkDelayMs()
    }

    private fun nextBlinkDelayMs(): Long =
        BLINK_BASE_INTERVAL_MS + (emoteRoll().coerceIn(0, 99) * BLINK_INTERVAL_VARIANCE_MS / 100)

    private fun basePose(): PixelCatPose = when {
        playerOpen -> PixelCatPose.SIT_PROGRESS
        playing -> PixelCatPose.LISTEN
        else -> PixelCatPose.IDLE
    }

}

/** Named poses in the first companion sprite sheet, in row-major order. */
enum class PixelCatPose(val column: Int, val row: Int) {
    IDLE(0, 0),
    BLINK(1, 0),
    LOOK_LEFT(2, 0),
    LOOK_RIGHT(3, 0),
    BREAD_MODE(0, 1),
    SURPRISED(1, 1),
    LISTEN(2, 1),
    PAW_WAVE(3, 1),
    STRETCH(0, 2),
    YAWN(1, 2),
    SLEEP(2, 2),
    IMPATIENT(3, 2),
    SLEEPY(0, 3),
    ALERT(1, 3),
    MUSIC_DANCE(2, 3),
    BLEP(3, 3),
    // Semantic poses use distinct existing atlas frames plus motion effects.
    TAIL_WAG(2, 3),
    WAKE(0, 3),
    JUMP_PLAYER(0, 2),
    SIT_PROGRESS(0, 1),
    HOP(1, 3),
    WALKING(0, 0),
}

/**
 * Draws exactly one 32px source cell from the 4x4 sprite sheet. BitmapPainter's
 * source rectangle avoids oversized child layouts and keeps the other frames
 * out of both drawing and hit testing. Nearest-neighbour sampling preserves
 * crisp pixel edges at the small on-screen sizes.
 */
@Composable
fun PixelCatSprite(
    pose: PixelCatPose = PixelCatPose.IDLE,
    size: Dp = 34.dp,
    modifier: Modifier = Modifier,
    pettable: Boolean = false,
) {
    val activeController = LocalPixelCatController.current
    val visiblePose = activeController?.pose ?: pose
    val catBitmap = LocalPixelCatBitmap.current
    val framePainter = remember(catBitmap, visiblePose) {
        catBitmap?.let {
            BitmapPainter(
                image = it,
                srcOffset = IntOffset(visiblePose.column * SPRITE_FRAME_PX, visiblePose.row * SPRITE_FRAME_PX),
                srcSize = IntSize(SPRITE_FRAME_PX, SPRITE_FRAME_PX),
                filterQuality = FilterQuality.None,
            )
        }
    }
    val jumpOffset by animateFloatAsState(
        targetValue = when (visiblePose) {
            PixelCatPose.JUMP_PLAYER -> -7f
            PixelCatPose.HOP -> -3f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 180),
        label = "pixelCatJumpOffset",
    )
    val jumpScale by animateFloatAsState(
        targetValue = when (visiblePose) {
            PixelCatPose.JUMP_PLAYER -> 1.10f
            PixelCatPose.HOP -> 1.05f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 180),
        label = "pixelCatJumpScale",
    )
    val danceRotation = remember { Animatable(0f) }
    val walkCycle = remember { Animatable(0f) }
    LaunchedEffect(visiblePose) {
        danceRotation.snapTo(0f)
        walkCycle.snapTo(0f)
        when (visiblePose) {
            PixelCatPose.MUSIC_DANCE, PixelCatPose.TAIL_WAG -> {
                // A complete dance lasts for the controller's full 5.2s emote.
                repeat(if (visiblePose == PixelCatPose.MUSIC_DANCE) 10 else 2) {
                    danceRotation.animateTo(9f, tween(260))
                    danceRotation.animateTo(-9f, tween(260))
                }
                danceRotation.animateTo(0f, tween(120))
            }
            PixelCatPose.WALKING -> walkCycle.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2_600, easing = androidx.compose.animation.core.LinearEasing),
            )
            else -> Unit
        }
    }
    Box(
        modifier = modifier
            .offset(y = jumpOffset.dp)
            .size(size)
            .clipToBounds()
            .graphicsLayer {
                // Eight small alternating steps make the sideways travel read
                // as a walk, rather than a sprite sliding across the seek bar.
                val stride = sin(walkCycle.value * 16f * PI.toFloat())
                val danceAmount = abs(danceRotation.value) / 9f
                translationY = -((abs(stride) * 3.5f) + danceAmount * 2f).dp.toPx()
                rotationZ = danceRotation.value + stride * 4.5f
                scaleX = jumpScale * (1f + abs(stride) * 0.025f + danceAmount * 0.035f)
                scaleY = jumpScale * (1f - abs(stride) * 0.035f - danceAmount * 0.025f)
            }
            .then(
                if (pettable && activeController != null) {
                    Modifier.clickable { activeController.onPet() }
                } else {
                    Modifier
                },
            ),
    ) {
        if (framePainter != null) {
            Image(
                painter = framePainter,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private const val SPRITE_FRAME_PX = 32
