package com.music.audify.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role

/** App-owned preference exposed to shared player UI without coupling it to Android settings. */
val LocalPixelCatCompanionEnabled = staticCompositionLocalOf { false }

val LocalPixelCatController = staticCompositionLocalOf<PixelCatController?> { null }
val LocalPixelCatBitmap = staticCompositionLocalOf<ImageBitmap?> { null }
val LocalPixelCatBitmaps = staticCompositionLocalOf<Map<String, List<ImageBitmap>>> { emptyMap() }

/** Shared state for the one logical companion; renderers only read its current pose. */
@Stable
class PixelCatController(
    private val emoteRoll: () -> Int = { kotlin.random.Random.nextInt(100) },
    private val positionRoll: () -> Float = { kotlin.random.Random.nextFloat() },
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    var pose by mutableStateOf(PixelCatPose.IDLE)
        private set
    var speechText by mutableStateOf<String?>(null)
        private set
    var assetVariant by mutableStateOf(0)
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
    private var napRequested = false
    private var speechUntilMs = 0L
    private var activePriority = 0
    private var nextRareEventMs = clockMs() + FIRST_RARE_EVENT_DELAY_MS
    private var nightMode = false
    private var pendingPetPose: PixelCatPose? = null
    private var pendingPetAtMs = 0L

    fun setNightMode(isNight: Boolean) {
        nightMode = isNight
        if (isNight && !playing && !playerOpen && pose != PixelCatPose.SLEEP) {
            react(PixelCatPose.MIDNIGHT, "The stars are out. Shhh…", 2_800L, priority = 35)
        }
    }

    /** Priority: direct touch 100, critical feedback 90, celebration 80, playback 60, ambient 40. */
    fun react(
        nextPose: PixelCatPose,
        message: String,
        durationMs: Long = 2_400L,
        priority: Int = 60,
    ) {
        val now = clockMs()
        if (transientPoseUntilMs > now && priority < activePriority) {
            poseAfterTransient = basePose()
            scheduleNextBlink(transientPoseUntilMs)
            return
        }
        napRequested = false
        lastActivityMs = now
        scheduleNextBlink(now + durationMs)
        stopProgressWalk(now)
        speechText = message.take(72)
        speechUntilMs = now + durationMs
        activePriority = priority
        startTransient(nextPose, durationMs, basePose(), now)
    }

    fun onTrackChanged(title: String?) {
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }?.take(34)
        react(PixelCatPose.CURIOUS, cleanTitle?.let { "What's this one? $it" } ?: "A new track!", priority = 55)
    }

    fun onFavouriteToggled(favourite: Boolean) {
        react(
            if (favourite) PixelCatPose.SURPRISED else PixelCatPose.IDLE,
            if (favourite) "Added to your favourites!" else "Removed from favourites.",
            durationMs = 2_200L,
            priority = 80,
        )
    }

    fun onQueueUpdated(playingNext: Boolean = false) {
        react(
            PixelCatPose.ALERT,
            if (playingNext) "Coming up next!" else "Added to your queue!",
            priority = 65,
        )
    }

    fun onPlaybackError() {
        react(PixelCatPose.SURPRISED, "That didn't work. Try another track?", 3_000L, priority = 95)
    }

    fun onPlaylistCreated(name: String?) {
        val label = name?.trim()?.take(28)?.takeIf { it.isNotEmpty() }
        react(PixelCatPose.PAW_WAVE, label?.let { "Your playlist '$it' is ready!" } ?: "Playlist created!", priority = 80)
    }

    fun onScreenChanged(screen: String) {
        val message = when (screen.lowercase()) {
            "home" -> "Back home!"
            "explore" -> "Let's find something new."
            "search" -> "Who are we looking for?"
            "library" -> "Your music, right here."
            else -> return
        }
        react(PixelCatPose.CURIOUS, message, durationMs = 1_800L, priority = 40)
    }

    fun onTouchAt(horizontalFraction: Float) {
        val now = clockMs()
        val sidePose = if (horizontalFraction < 0.5f) PixelCatPose.LOOK_LEFT else PixelCatPose.LOOK_RIGHT
        val emote = PET_EMOTES[petCount % PET_EMOTES.size]
        petCount += 1
        pendingPetPose = emote
        pendingPetAtMs = now + LOOK_TOUCH_DURATION_MS
        react(sidePose, "Boop!", LOOK_TOUCH_DURATION_MS, priority = 100)
    }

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
        val wasNapping = napRequested || pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN
        napRequested = false
        if (wasNapping) {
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
        napRequested = false
        // A long idle period before playback must not trigger an immediate wag
        // the instant the listener presses Play.
        lastTailWagMs = now
        scheduleNextBlink(now)
        react(
            if (isPlaying) PixelCatPose.LISTEN else PixelCatPose.IDLE,
            if (isPlaying) "Let's listen." else "Taking a little break.",
            durationMs = 1_900L,
            priority = 60,
        )
    }

    fun onPlayerVisibilityChanged(isOpen: Boolean) {
        if (playerOpen == isOpen) return
        playerOpen = isOpen
        napRequested = false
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
        napRequested = false
        lastActivityMs = now
        scheduleNextBlink(now)
        stopProgressWalk(now)
        // Every sprite-backed playful emote is reachable by tapping the cat;
        // the sequence avoids making the more expressive poses effectively hidden.
        val emote = PET_EMOTES[petCount % PET_EMOTES.size]
        petCount += 1
        val duration = if (emote == PixelCatPose.MUSIC_DANCE) DANCE_DURATION_MS else PET_EMOTE_DURATION_MS
        if (emote == PixelCatPose.MUSIC_DANCE) scheduleNextBlink(now + duration)
        speechText = listOf("Hehe!", "That tickles!", "Hey!", "More pets?")[petCount % 4]
        speechUntilMs = now + duration
        activePriority = 100
        startTransient(emote, duration, basePose(), now)
    }

    /** Double-tapping asks the companion to dance, independent of playback state. */
    fun onDoublePet() {
        val now = clockMs()
        napRequested = false
        lastActivityMs = now
        scheduleNextBlink(now + DANCE_DURATION_MS)
        stopProgressWalk(now)
        speechText = "Dance break!"
        speechUntilMs = now + DANCE_DURATION_MS
        activePriority = 100
        startTransient(PixelCatPose.MUSIC_DANCE, DANCE_DURATION_MS, basePose(), now)
    }

    /** Long-press toggles a deliberate nap; any later interaction wakes the cat. */
    fun onNapToggle() {
        if (napRequested || pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN) {
            onActivity()
            return
        }
        val now = clockMs()
        speechText = "Goodnight."
        speechUntilMs = now + 1_800L
        activePriority = 100
        napRequested = true
        lastActivityMs = now
        scheduleNextBlink(now)
        stopProgressWalk(now)
        yawnStartedMs = now
        transientPoseUntilMs = 0L
        pose = PixelCatPose.YAWN
    }

    /** Called at a low frequency by the app host; only state transitions invalidate UI. */
    fun tick() {
        val now = clockMs()
        if (speechUntilMs != 0L && now >= speechUntilMs) {
            speechUntilMs = 0L
            speechText = null
            activePriority = 0
        }
        if (pendingPetPose != null && now >= pendingPetAtMs && transientPoseUntilMs <= now) {
            val next = pendingPetPose!!
            pendingPetPose = null
            val duration = if (next == PixelCatPose.MUSIC_DANCE) DANCE_DURATION_MS else PET_EMOTE_DURATION_MS
            speechText = listOf("Hehe!", "That tickles!", "Hey!", "More pets?")[petCount % 4]
            speechUntilMs = now + duration
            startTransient(next, duration, basePose(), now, priority = 100)
        }
        if (transientPoseUntilMs != 0L && now >= transientPoseUntilMs) {
            transientPoseUntilMs = 0L
            pose = poseAfterTransient
        } else if (transientPoseUntilMs != 0L) {
            return
        }
        if (napRequested) {
            if (pose == PixelCatPose.YAWN && now - yawnStartedMs >= YAWN_DURATION_MS) {
                pose = PixelCatPose.SLEEP
            }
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
        if (pose != PixelCatPose.SLEEP && now >= nextRareEventMs && transientPoseUntilMs == 0L &&
            now - lastActivityMs >= IDLE_BEFORE_YAWN_MS
        ) {
            nextRareEventMs = now + RARE_EVENT_INTERVAL_MS
            when (emoteRoll().coerceIn(0, 99)) {
                in 0..1 -> react(PixelCatPose.ZOOMIES, "ZOOMIES!!", 2_200L, priority = 30)
                in 2..4 -> react(PixelCatPose.LOVE, "♡ You make Neko happy ♡", 2_400L, priority = 30)
                5 -> react(PixelCatPose.MAIN_CHARACTER, "Main character moment.", 2_600L, priority = 30)
                else -> Unit
            }
            if (transientPoseUntilMs > now) return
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
        const val LOOK_TOUCH_DURATION_MS = 420L
        const val FIRST_RARE_EVENT_DELAY_MS = 75_000L
        const val RARE_EVENT_INTERVAL_MS = 90_000L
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
        priority: Int = activePriority,
    ) {
        this.pose = pose
        assetVariant = emoteRoll().coerceAtLeast(0)
        poseAfterTransient = returnPose
        transientPoseUntilMs = now + durationMs
        activePriority = priority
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

/** Discrete companion poses. Atlas coordinates remain as a fallback for older hosts. */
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
    CURIOUS(2, 0),
    LOOK_TOUCH(2, 0),
    ZOOMIES(1, 3),
    LOVE(3, 1),
    MIDNIGHT(2, 2),
    MAIN_CHARACTER(0, 2),
}

private val PixelCatPose.assetGroup: String
    get() = when (this) {
        PixelCatPose.IDLE, PixelCatPose.BLINK, PixelCatPose.LOOK_LEFT, PixelCatPose.LOOK_RIGHT,
        PixelCatPose.SIT_PROGRESS, PixelCatPose.CURIOUS, PixelCatPose.LOOK_TOUCH -> "idle"
        PixelCatPose.SURPRISED, PixelCatPose.IMPATIENT, PixelCatPose.SLEEPY, PixelCatPose.LOVE,
        PixelCatPose.MIDNIGHT, PixelCatPose.MAIN_CHARACTER -> "emotions"
        PixelCatPose.BREAD_MODE, PixelCatPose.PAW_WAVE, PixelCatPose.STRETCH, PixelCatPose.YAWN,
        PixelCatPose.SLEEP, PixelCatPose.WAKE, PixelCatPose.HOP, PixelCatPose.ZOOMIES,
        PixelCatPose.BLEP -> "interactions"
        PixelCatPose.LISTEN, PixelCatPose.MUSIC_DANCE, PixelCatPose.TAIL_WAG -> "music"
        PixelCatPose.ALERT, PixelCatPose.JUMP_PLAYER, PixelCatPose.WALKING -> "app"
    }

@Composable
fun PixelCatSpeechBubble(
    modifier: Modifier = Modifier,
) {
    val message = LocalPixelCatController.current?.speechText ?: return
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp,
        shadowElevation = 3.dp,
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
        )
    }
}

/**
 * Draws a single Neko pose. The character changes between supplied still poses
 * rather than synthesizing continuous head turns or frame-by-frame motion.
 * Pettable instances retain a 48dp hit target while keeping the visible sprite
 * optically sized.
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
    val nekoAssets = LocalPixelCatBitmaps.current[visiblePose.assetGroup].orEmpty()
    val nekoBitmap = nekoAssets.getOrNull((activeController?.assetVariant ?: 0) % nekoAssets.size.coerceAtLeast(1))
    val framePainter = remember(catBitmap, nekoBitmap, visiblePose) {
        when {
            nekoBitmap != null -> BitmapPainter(
                image = nekoBitmap,
                filterQuality = FilterQuality.Medium,
            )
            catBitmap != null -> BitmapPainter(
                image = catBitmap,
                srcOffset = androidx.compose.ui.unit.IntOffset(
                    visiblePose.column * SPRITE_FRAME_PX,
                    visiblePose.row * SPRITE_FRAME_PX,
                ),
                srcSize = androidx.compose.ui.unit.IntSize(SPRITE_FRAME_PX, SPRITE_FRAME_PX),
                filterQuality = FilterQuality.None,
            )
            else -> null
        }
    }
    Box(
        modifier = modifier
            .then(if (pettable) Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp) else Modifier.size(size))
            .then(
                if (pettable && activeController != null) {
                    Modifier
                        .semantics {
                            onClick(label = "Pet Neko") {
                                activeController.onPet()
                                true
                            }
                            onLongClick(label = "Put Neko to sleep or wake it") {
                                activeController.onNapToggle()
                                true
                            }
                            role = Role.Button
                        }
                        .pointerInput(activeController) {
                            detectTapGestures(
                                onTap = { offset ->
                                    activeController.onTouchAt((offset.x / this.size.width).coerceIn(0f, 1f))
                                },
                                onDoubleTap = { activeController.onDoublePet() },
                                onLongPress = { activeController.onNapToggle() },
                            )
                        }
                } else Modifier
            ),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (framePainter != null) {
            Image(
                painter = framePainter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size),
            )
        }
    }
}

private const val SPRITE_FRAME_PX = 64
