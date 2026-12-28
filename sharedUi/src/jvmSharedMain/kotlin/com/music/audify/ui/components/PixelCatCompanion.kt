package com.music.audify.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** App-owned preference exposed to shared player UI without coupling it to Android settings. */
val LocalPixelCatCompanionEnabled = staticCompositionLocalOf { false }

val LocalPixelCatController = staticCompositionLocalOf<PixelCatController?> { null }
val LocalPixelCatBitmap = staticCompositionLocalOf<ImageBitmap?> { null }

enum class PixelCatPointerAction { DOWN, MOVE, UP, CANCEL }

/** Routes player-page taps to walking targets and press-drag gestures to direct movement. */
object PixelCatTouchRelay {
    private var onTap: ((Float, Float) -> Unit)? = null
    private var onDrag: ((Float, Float) -> Unit)? = null
    private var onPet: (() -> Unit)? = null
    private var onDoublePet: (() -> Unit)? = null
    private var onTouchStarted: (() -> Unit)? = null
    private var onTouchEnded: (() -> Unit)? = null
    @Volatile private var left = 0f
    @Volatile private var top = 0f
    @Volatile private var width = 0f
    @Volatile private var height = 0f
    @Volatile private var progressAnchorX = 0f
    @Volatile private var progressAnchorY = 0f
    @Volatile private var hasProgressAnchor = false
    private var catLeft = Float.NaN
    private var catTop = Float.NaN
    private var catRight = Float.NaN
    private var catBottom = Float.NaN
    private var pointerActive = false
    private var pointerStartedOnCat = false
    private var pointerDraggingCat = false
    private var pointerMoved = false
    private var downX = 0f
    private var downY = 0f
    private var downFractionX = 0f
    private var downFractionY = 0f
    private var lastCatTapAt = 0L
    private var lastCatTapX = 0f
    private var lastCatTapY = 0f

    fun register(
        onTap: (Float, Float) -> Unit,
        onDrag: (Float, Float) -> Unit,
        onPet: () -> Unit,
        onDoublePet: () -> Unit,
        onTouchStarted: () -> Unit,
        onTouchEnded: () -> Unit,
    ) {
        this.onTap = onTap
        this.onDrag = onDrag
        this.onPet = onPet
        this.onDoublePet = onDoublePet
        this.onTouchStarted = onTouchStarted
        this.onTouchEnded = onTouchEnded
    }

    fun unregister(onTap: (Float, Float) -> Unit) {
        if (this.onTap === onTap) {
            this.onTap = null
            onDrag = null
            onPet = null
            onDoublePet = null
            onTouchStarted = null
            onTouchEnded = null
            cancelPointer()
        }
    }

    fun updatePlayerBounds(x: Float, y: Float, width: Float, height: Float) {
        left = x
        top = y
        this.width = width.coerceAtLeast(0f)
        this.height = height.coerceAtLeast(0f)
    }

    fun clearPlayerBounds() {
        width = 0f
        height = 0f
        catLeft = Float.NaN
        catTop = Float.NaN
        catRight = Float.NaN
        catBottom = Float.NaN
    }

    fun normalizedPosition(screenX: Float, screenY: Float): Pair<Float, Float>? {
        val currentWidth = width
        val currentHeight = height
        if (currentWidth <= 0f || currentHeight <= 0f) return null
        return ((screenX - left) / currentWidth).coerceIn(0f, 1f) to
            ((screenY - top) / currentHeight).coerceIn(0f, 1f)
    }

    fun updateProgressAnchor(screenX: Float, screenY: Float) {
        progressAnchorX = screenX
        progressAnchorY = screenY
        hasProgressAnchor = true
    }

    fun normalizedProgressAnchor(): Pair<Float, Float>? =
        if (hasProgressAnchor) normalizedPosition(progressAnchorX, progressAnchorY) else null

    fun updateCatBounds(screenLeft: Float, screenTop: Float, screenRight: Float, screenBottom: Float) {
        catLeft = screenLeft
        catTop = screenTop
        catRight = screenRight
        catBottom = screenBottom
    }

    fun dispatch(
        action: PixelCatPointerAction,
        screenX: Float,
        screenY: Float,
        touchSlopPx: Float,
        interactionBlocked: Boolean = false,
    ) {
        val currentWidth = width
        val currentHeight = height
        when (action) {
            PixelCatPointerAction.DOWN -> {
                if (currentWidth <= 0f || currentHeight <= 0f) return
                val x = screenX - left
                val y = screenY - top
                if (x !in 0f..currentWidth || y !in 0f..currentHeight) return
                val startedOnCat = screenX in catLeft..catRight && screenY in catTop..catBottom
                // Buttons, sliders, text fields and scroll containers own their
                // gestures. Neko only observes the empty player surface or itself.
                if (interactionBlocked && !startedOnCat) return
                pointerActive = true
                pointerStartedOnCat = startedOnCat
                pointerDraggingCat = false
                pointerMoved = false
                downX = screenX
                downY = screenY
                downFractionX = (x / currentWidth).coerceIn(0f, 1f)
                downFractionY = (y / currentHeight).coerceIn(0f, 1f)
                onTouchStarted?.invoke()
            }
            PixelCatPointerAction.MOVE -> {
                if (!pointerActive || currentWidth <= 0f || currentHeight <= 0f) return
                val distance = hypot(screenX - downX, screenY - downY)
                if (distance >= touchSlopPx) pointerMoved = true
                if (pointerStartedOnCat && distance >= touchSlopPx) pointerDraggingCat = true
                if (pointerDraggingCat) {
                    val x = ((screenX - left) / currentWidth).coerceIn(0f, 1f)
                    val y = ((screenY - top) / currentHeight).coerceIn(0f, 1f)
                    onDrag?.invoke(x, y)
                } else if (!interactionBlocked && pointerMoved) {
                    // Follow a finger continuously on the background, not only
                    // after release. If Compose consumes the gesture, it is ignored.
                    val x = ((screenX - left) / currentWidth).coerceIn(0f, 1f)
                    val y = ((screenY - top) / currentHeight).coerceIn(0f, 1f)
                    onDrag?.invoke(x, y)
                }
            }
            PixelCatPointerAction.UP -> {
                if (!pointerActive) return
                if ((!interactionBlocked || pointerStartedOnCat) && !pointerMoved) {
                    if (pointerStartedOnCat) {
                        val now = System.nanoTime() / 1_000_000L
                        val isDoubleTap = lastCatTapAt > 0L &&
                            now - lastCatTapAt <= 350L && hypot(screenX - lastCatTapX, screenY - lastCatTapY) <= 48f
                        if (isDoubleTap) {
                            lastCatTapAt = 0L
                            onDoublePet?.invoke()
                        } else {
                            lastCatTapAt = now
                            lastCatTapX = screenX
                            lastCatTapY = screenY
                            onPet?.invoke()
                        }
                    } else {
                        onTap?.invoke(downFractionX, downFractionY)
                    }
                }
                finishPointer()
            }
            PixelCatPointerAction.CANCEL -> if (pointerActive) finishPointer()
        }
    }

    private fun finishPointer() {
        pointerActive = false
        pointerStartedOnCat = false
        pointerDraggingCat = false
        pointerMoved = false
        onTouchEnded?.invoke()
    }

    private fun cancelPointer() {
        pointerActive = false
        pointerStartedOnCat = false
        pointerDraggingCat = false
        pointerMoved = false
    }
}

internal val PIXEL_CAT_IDLE_CHAT_MESSAGES = listOf(
    "I'm just here for the vibes.",
    "This playlist has excellent taste.",
    "One more song? Pretty please?",
    "I could nap to this beat.",
    "That bass made my whiskers twitch.",
    "Do you think cats can sing?",
    "I'll guard the queue. You relax.",
    "This song deserves a little dance.",
    "Can we play that one again?",
    "Your music taste is paw-some.",
    "Just checking that you're still vibing.",
    "I found my new favourite sound.",
    "Headphones on, world off.",
    "A tiny break? I vote for a stretch.",
    "I promise not to sit on the keyboard.",
    "The next track better be a good one.",
    "Music makes my little paws happy.",
    "I'm secretly the DJ around here.",
    "Remember to drink some water, human.",
    "Everything sounds better with a cat nearby.",
    "I heard that skip. Bold choice.",
    "Queue secured. I shall guard it.",
    "This beat has excellent paw-tential.",
    "Tiny paws, very important DJ duties.",
    "I wonder what the next track will bring.",
    "A good song can fix a quiet room.",
    "I'm listening. Obviously.",
    "Can we keep this one for a while?",
    "Your queue is looking interesting...",
    "I may have a tiny dance planned.",
)

data class PixelCatFrameSequence(
    val frames: List<ImageBitmap>,
    val frameDurationMs: Long = 250L,
    val repeat: Boolean = true,
)

val LocalPixelCatAnimationLoader = staticCompositionLocalOf<(suspend (PixelCatPose) -> PixelCatFrameSequence?)?> { null }

/** Shared state for the one logical companion; renderers only read its current pose. */
@Stable
class PixelCatController(
    private val emoteRoll: () -> Int = { kotlin.random.Random.nextInt(100) },
    @Suppress("unused") private val positionRoll: () -> Float = { kotlin.random.Random.nextFloat() },
    private val chatRoll: () -> Int = { kotlin.random.Random.nextInt(0, 1_000_000) },
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    var pose by mutableStateOf(PixelCatPose.SLEEP)
        private set
    var speechText by mutableStateOf<String?>(null)
        private set

    private var playing = false
    private var playerOpen = false
    private var lastActivityMs = clockMs()
    private var lastPlayerTouchMs = lastActivityMs
    private var playerTouchedSinceOpen = false
    private var playerTouchActive = false
    private var transientPoseUntilMs = 0L
    private var poseAfterTransient = PixelCatPose.IDLE
    private var yawnStartedMs = 0L
    private var nextBlinkMs = clockMs() + nextBlinkDelayMs()
    private var nextIdleMessageMs = clockMs() + nextIdleMessageDelayMs(firstMessage = true)
    private var petCount = 0
    private var doublePetCount = 0
    private var sleepRequested = true
    private var speechUntilMs = 0L
    private var activePriority = 0
    private var pendingPetPose: PixelCatPose? = null
    private var pendingPetAtMs = 0L
    private var waitingForProgressRest = false
    private var playMessageIndex = 0
    private var pauseMessageIndex = 0
    private var trackMessageIndex = 0
    private var queueMessageIndex = 0

    /** True while Neko is walking back to the progress bar to sleep. */
    var isReturningToProgress by mutableStateOf(false)
        private set
    var isWalkingToTouchTarget by mutableStateOf(false)
        private set

    var playerPositionX by mutableStateOf(0.5f)
        private set
    var playerPositionY by mutableStateOf(0.5f)
        private set
    private var progressRestX = 0.5f
    private var progressRestY = 0.5f
    private var playerDraggingCat = false

    fun setNightMode(isNight: Boolean) {
        // Playback and direct interaction, not the clock, own the pet's state.
    }

    /** Priority: direct touch 100, critical feedback 90, celebration 80, playback 60, ambient 40. */
    fun react(
        nextPose: PixelCatPose,
        message: String,
        durationMs: Long = 2_400L,
        priority: Int = 60,
    ) {
        val now = clockMs()
        // Keep the player's speech bubbles and contextual reactions. On the
        // full player, event reactions must not move the sprite or reset its
        // screen-touch nap timer: only direct interaction does that.
        if (playerOpen) {
            speechText = message.take(72)
            speechUntilMs = now + durationMs
            activePriority = priority
            return
        }
        scheduleNextIdleMessage(now)
        if (transientPoseUntilMs > now && priority < activePriority) {
            poseAfterTransient = basePose()
            scheduleNextBlink(transientPoseUntilMs)
            return
        }
        sleepRequested = false
        lastActivityMs = now
        scheduleNextBlink(now + durationMs)
        speechText = message.take(72)
        speechUntilMs = now + durationMs
        activePriority = priority
        startTransient(nextPose, durationMs, basePose(), now)
    }

    fun onTrackChanged(title: String?) {
        if (!playing) return
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }?.take(34)
        val messages = listOf("Ooh, a new track!", "What's this one about?", "Fresh music! My ears are ready.", "New track, new mood!")
        val message = cleanTitle?.let { "What's this one? $it" } ?: messages[trackMessageIndex % messages.size]
        trackMessageIndex++
        react(PixelCatPose.CURIOUS, message, priority = 55)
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
        val messages = listOf("Queue updated. I've got it!", "Ooh, what's coming up?", "Another one for the playlist!")
        react(
            PixelCatPose.ALERT,
            if (playingNext) "Coming up next!" else messages[queueMessageIndex++ % messages.size],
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
        val wasSleeping = sleepRequested || pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN
        sleepRequested = false
        lastActivityMs = now
        if (wasSleeping) scheduleNextIdleMessage(now)
        pendingPetPose = null
        transientPoseUntilMs = 0L
        scheduleNextBlink(now)
        // A page touch still wakes/looks toward the interaction, but it is not
        // a speech event. Ambient chatter is scheduled independently in tick().
        startTransient(sidePose, LOOK_TOUCH_DURATION_MS, basePose(), now, priority = 100)
    }

    /** Record the measured progress-bar centre relative to the full player page. */
    fun setProgressRestPosition(horizontalFraction: Float, verticalFraction: Float) {
        progressRestX = horizontalFraction.coerceIn(PLAYER_POSITION_MIN, PLAYER_POSITION_MAX)
        progressRestY = verticalFraction.coerceIn(PLAYER_POSITION_MIN, PLAYER_POSITION_MAX)
        if (playerOpen && !playerTouchedSinceOpen && !isReturningToProgress) {
            playerPositionX = progressRestX
            playerPositionY = progressRestY
        }
    }

    fun onPlayerTouchStarted() {
        if (!playerOpen) return
        playerTouchActive = true
    }

    /** A tap becomes a destination; the player overlay animates the walk there. */
    fun onPlayerTap(horizontalFraction: Float, verticalFraction: Float) {
        if (!playerOpen) return
        val now = clockMs()
        lastPlayerTouchMs = now
        lastActivityMs = now
        playerTouchedSinceOpen = true
        waitingForProgressRest = false
        isReturningToProgress = false
        isWalkingToTouchTarget = true
        playerDraggingCat = false
        pendingPetPose = null
        playerPositionX = horizontalFraction.coerceIn(PLAYER_POSITION_MIN, PLAYER_POSITION_MAX)
        playerPositionY = verticalFraction.coerceIn(PLAYER_POSITION_MIN, PLAYER_POSITION_MAX)

        val wasSleeping = sleepRequested || pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN
        sleepRequested = false
        scheduleNextBlink(now)
        if (wasSleeping) {
            speechText = "I'm awake!"
            speechUntilMs = now + WAKE_DURATION_MS
            activePriority = 100
        }
        transientPoseUntilMs = 0L
        pose = PixelCatPose.WALKING
    }

    /** Press-and-hold on Neko directly follows the finger instead of walking to a target. */
    fun onPlayerDrag(horizontalFraction: Float, verticalFraction: Float) {
        if (!playerOpen) return
        val now = clockMs()
        lastPlayerTouchMs = now
        lastActivityMs = now
        playerTouchedSinceOpen = true
        playerTouchActive = true
        playerDraggingCat = true
        waitingForProgressRest = false
        isReturningToProgress = false
        isWalkingToTouchTarget = false
        pendingPetPose = null
        val wasSleeping = sleepRequested || pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN
        sleepRequested = false
        playerPositionX = horizontalFraction.coerceIn(PLAYER_POSITION_MIN, PLAYER_POSITION_MAX)
        playerPositionY = verticalFraction.coerceIn(PLAYER_POSITION_MIN, PLAYER_POSITION_MAX)
        transientPoseUntilMs = 0L
        pose = PixelCatPose.WALKING
        if (wasSleeping) {
            speechText = "I'm awake!"
            speechUntilMs = now + WAKE_DURATION_MS
            activePriority = 100
        }
    }

    /** Ends the tap/drag session and starts the 15-second inactivity window. */
    fun onPlayerTouchEnded() {
        if (!playerOpen || !playerTouchActive) return
        playerTouchActive = false
        val now = clockMs()
        lastPlayerTouchMs = now
        lastActivityMs = now
        if (playerDraggingCat) {
            playerDraggingCat = false
            if (!isWalkingToTouchTarget && !isReturningToProgress && transientPoseUntilMs <= now) {
                pose = basePose()
            }
        }
    }

    fun onPlayerWalkArrived() {
        if (!playerOpen || !isWalkingToTouchTarget) return
        isWalkingToTouchTarget = false
        pose = basePose()
    }

    /** Called by the full-player overlay after the idle return walk reaches the bar. */
    fun onProgressRestReached() {
        if (!playerOpen || !waitingForProgressRest || !isReturningToProgress) return
        val now = clockMs()
        waitingForProgressRest = false
        isReturningToProgress = false
        isWalkingToTouchTarget = false
        beginPlayerYawn(now)
    }

    private fun beginPlayerYawn(now: Long) {
        sleepRequested = true
        yawnStartedMs = now
        transientPoseUntilMs = 0L
        pose = PixelCatPose.YAWN
    }

    fun onActivity() {
        val now = clockMs()
        lastActivityMs = now
        scheduleNextIdleMessage(now)
        if (playerOpen) {
            lastPlayerTouchMs = now
            playerTouchedSinceOpen = true
            waitingForProgressRest = false
            isReturningToProgress = false
        }
        scheduleNextBlink(now)
        val wasNapping = sleepRequested || pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN
        sleepRequested = false
        if (wasNapping || pose != PixelCatPose.WAKE) {
            startTransient(PixelCatPose.WAKE, WAKE_DURATION_MS, basePose(), now)
        }
    }

    fun onPlaybackChanged(isPlaying: Boolean) {
        if (playing == isPlaying) return
        playing = isPlaying
        val now = clockMs()
        if (playerOpen) {
            // Keep the bubble responses but leave the cat's position and
            // 15-second no-touch timer entirely under touch control.
            val messages = if (isPlaying) {
                listOf("Let's listen.", "Ooh, music time!", "There it is. The good stuff.")
            } else {
                listOf("Taking a little break.", "Pause break. I'll stay here.", "Saving my dance moves for later.")
            }
            speechText = messages[if (isPlaying) playMessageIndex++ % messages.size else pauseMessageIndex++ % messages.size]
            speechUntilMs = now + 1_900L
            activePriority = 60
            return
        }
        scheduleNextIdleMessage(now)
        lastActivityMs = now
        val wasPlaying = !isPlaying
        scheduleNextBlink(now)
        if (isPlaying) {
            sleepRequested = false
            if (transientPoseUntilMs > now && activePriority > 60) {
                poseAfterTransient = basePose()
                return
            }
            speechText = listOf("Let's listen.", "Ooh, music time!", "There it is. The good stuff.")[playMessageIndex++ % 3]
            speechUntilMs = now + 1_900L
            startTransient(PixelCatPose.LISTEN, 1_900L, basePose(), now, priority = 60)
        } else if (wasPlaying) {
            sleepRequested = true
            speechText = listOf("Taking a little break.", "Pause break. I'll stay here.", "Saving my dance moves for later.")[pauseMessageIndex++ % 3]
            speechUntilMs = now + 1_900L
            startTransient(PixelCatPose.YAWN, YAWN_DURATION_MS, PixelCatPose.SLEEP, now, priority = 60)
        }
    }

    fun onPlayerVisibilityChanged(isOpen: Boolean) {
        if (playerOpen == isOpen) return
        playerOpen = isOpen
        val now = clockMs()
        lastActivityMs = now
        scheduleNextIdleMessage(now)
        if (isOpen) {
            lastPlayerTouchMs = now
            playerTouchedSinceOpen = false
            playerTouchActive = false
            playerDraggingCat = false
            sleepRequested = false
            playerPositionX = progressRestX
            playerPositionY = progressRestY
        }
        waitingForProgressRest = false
        isReturningToProgress = false
        isWalkingToTouchTarget = false
        scheduleNextBlink(now)
        transientPoseUntilMs = 0L
        if (isOpen) {
            startTransient(
                pose = PixelCatPose.JUMP_PLAYER,
                durationMs = PLAYER_ENTER_DURATION_MS,
                returnPose = PixelCatPose.SIT_PROGRESS,
                now = now,
            )
        } else if (playing) {
            startTransient(
                pose = PixelCatPose.HOP,
                durationMs = PLAYER_EXIT_DURATION_MS,
                returnPose = basePose(),
                now = now,
            )
        } else {
            sleepRequested = true
            pose = PixelCatPose.SLEEP
        }
    }

    /** Direction is relative to the companion's viewport, not screen coordinates. */
    fun lookAt(horizontalFraction: Float) {
        val now = clockMs()
        lastActivityMs = now
        if (playerOpen) lastPlayerTouchMs = now
        scheduleNextBlink(now)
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
        if (playerOpen) {
            lastPlayerTouchMs = now
            playerTouchedSinceOpen = true
        }
        waitingForProgressRest = false
        isReturningToProgress = false
        val wasSleeping = sleepRequested || pose == PixelCatPose.SLEEP
        sleepRequested = false
        // A second tap supersedes a delayed wake-up emote from the first tap.
        pendingPetPose = null
        pendingPetAtMs = 0L
        lastActivityMs = now
        scheduleNextBlink(now)
        // Every sprite-backed playful emote is reachable by tapping the cat;
        // the sequence avoids making the more expressive poses effectively hidden.
        val emote = PET_EMOTES[petCount % PET_EMOTES.size]
        petCount += 1
        val duration = PET_EMOTE_DURATION_MS
        if (emote == PixelCatPose.MUSIC_DANCE) scheduleNextBlink(now + duration)
        speechText = PET_DIALOGUES[(petCount - 1) % PET_DIALOGUES.size]
        // Keep the bubble around long enough to read, while refreshing it on
        // every tap so repeated petting always gets a fresh response.
        speechUntilMs = now + 2_400L
        activePriority = 100
        if (wasSleeping) {
            pendingPetPose = emote
            pendingPetAtMs = now + WAKE_DURATION_MS
            startTransient(PixelCatPose.WAKE, WAKE_DURATION_MS, basePose(), now)
        } else {
            startTransient(emote, duration, basePose(), now)
        }
    }

    /** Double-tapping asks the companion to dance, independent of playback state. */
    fun onDoublePet() {
        val now = clockMs()
        if (playerOpen) {
            lastPlayerTouchMs = now
            playerTouchedSinceOpen = true
        }
        waitingForProgressRest = false
        isReturningToProgress = false
        sleepRequested = false
        lastActivityMs = now
        scheduleNextBlink(now + DANCE_DURATION_MS)
        speechText = DANCE_DIALOGUES[doublePetCount++ % DANCE_DIALOGUES.size]
        speechUntilMs = now + DANCE_DURATION_MS
        activePriority = 100
        startTransient(PixelCatPose.MUSIC_DANCE, DANCE_DURATION_MS, basePose(), now)
    }

    /** Long-press toggles a deliberate nap; any later interaction wakes the cat. */
    fun onNapToggle() {
        if (playerOpen) {
            lastPlayerTouchMs = clockMs()
            playerTouchedSinceOpen = true
        }
        if (sleepRequested || pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN) {
            onActivity()
            return
        }
        val now = clockMs()
        speechText = "Goodnight."
        speechUntilMs = now + 1_800L
        activePriority = 100
        sleepRequested = true
        lastActivityMs = now
        scheduleNextBlink(now)
        yawnStartedMs = now
        transientPoseUntilMs = 0L
        pose = PixelCatPose.YAWN
    }

    /** Synchronizes the classic ANeko gesture with the companion's semantic sleep state. */
    fun onNapModeChanged(isSleeping: Boolean) {
        if (playerOpen) {
            lastPlayerTouchMs = clockMs()
            playerTouchedSinceOpen = true
        }
        if (isSleeping) {
            if (sleepRequested && (pose == PixelCatPose.SLEEP || pose == PixelCatPose.YAWN)) return
            val now = clockMs()
            speechText = "Goodnight."
            speechUntilMs = now + 1_800L
            activePriority = 100
            sleepRequested = true
            lastActivityMs = now
            scheduleNextBlink(now)
            yawnStartedMs = now
            transientPoseUntilMs = 0L
            pose = PixelCatPose.YAWN
        } else {
            onActivity()
        }
    }

    /** Advances only state transitions. Frame timing is owned by the active animation sequence. */
    fun tick() {
        val now = clockMs()
        if (speechUntilMs != 0L && now >= speechUntilMs) {
            speechUntilMs = 0L
            speechText = null
            activePriority = 0
        }
        if (pendingPetPose != null && now >= pendingPetAtMs && transientPoseUntilMs <= now) {
            val next = pendingPetPose ?: return
            pendingPetPose = null
            val duration = PET_EMOTE_DURATION_MS
            speechText = "That tickles!"
            speechUntilMs = now + duration
            startTransient(next, duration, basePose(), now, priority = 100)
        }
        if (transientPoseUntilMs != 0L && now >= transientPoseUntilMs) {
            transientPoseUntilMs = 0L
            pose = poseAfterTransient
        } else if (transientPoseUntilMs != 0L) {
            return
        }
        if (sleepRequested) {
            if (playerOpen && waitingForProgressRest) return
            if (pose == PixelCatPose.YAWN && now - yawnStartedMs >= YAWN_DURATION_MS) {
                pose = PixelCatPose.SLEEP
            }
            return
        }
        if (playerOpen) {
            if (playerTouchActive) return
            if (now - lastPlayerTouchMs >= PLAYER_IDLE_BEFORE_NAP_MS) {
                pendingPetPose = null
                transientPoseUntilMs = 0L
                speechText = "Time for a little nap."
                speechUntilMs = now + 1_800L
                activePriority = 40
                sleepRequested = true
                val dx = playerPositionX - progressRestX
                val dy = playerPositionY - progressRestY
                if (dx * dx + dy * dy > PLAYER_REST_TOLERANCE * PLAYER_REST_TOLERANCE) {
                    waitingForProgressRest = true
                    isReturningToProgress = true
                    playerPositionX = progressRestX
                    playerPositionY = progressRestY
                    pose = PixelCatPose.WALKING
                } else {
                    beginPlayerYawn(now)
                }
            }
            return
        }
        if (now >= nextIdleMessageMs) {
            if (speechText == null && transientPoseUntilMs == 0L) {
                val messageIndex = (chatRoll().toLong().mod(PIXEL_CAT_IDLE_CHAT_MESSAGES.size.toLong())).toInt()
                speechText = PIXEL_CAT_IDLE_CHAT_MESSAGES[messageIndex]
                speechUntilMs = now + IDLE_MESSAGE_DURATION_MS
                activePriority = 10
            }
            scheduleNextIdleMessage(now)
        }
        if (playing) {
            if (now >= nextBlinkMs) {
                scheduleNextBlink(now)
                startTransient(PixelCatPose.BLINK, BLINK_DURATION_MS, basePose(), now)
            }
            return
        }
        if (pose == PixelCatPose.SLEEP) return
        if (now - lastActivityMs >= IDLE_BEFORE_YAWN_MS) {
            sleepRequested = true
            yawnStartedMs = now
            pose = PixelCatPose.YAWN
            transientPoseUntilMs = 0L
        }
    }

    private companion object {
        const val IDLE_BEFORE_YAWN_MS = 30_000L
        const val PLAYER_IDLE_BEFORE_NAP_MS = 15_000L
        const val IDLE_MESSAGE_DURATION_MS = 4_200L
        const val YAWN_DURATION_MS = 1_400L
        const val WAKE_DURATION_MS = 850L
        const val LOOK_DURATION_MS = 700L
        const val PLAYER_ENTER_DURATION_MS = 650L
        const val PLAYER_EXIT_DURATION_MS = 550L
        const val PET_EMOTE_DURATION_MS = 1_200L
        const val DANCE_DURATION_MS = 5_200L
        const val PLAYER_POSITION_MIN = 0.07f
        const val PLAYER_POSITION_MAX = 0.93f
        const val PLAYER_REST_TOLERANCE = 0.025f
        const val BLINK_DURATION_MS = 180L
        const val BLINK_BASE_INTERVAL_MS = 5_000L
        const val BLINK_INTERVAL_VARIANCE_MS = 4_000L
        const val LOOK_TOUCH_DURATION_MS = 420L
        val PET_EMOTES = listOf(
            PixelCatPose.BLEP,
            PixelCatPose.PAW_WAVE,
            PixelCatPose.SURPRISED,
        )
        val PET_DIALOGUES = listOf(
            "Hehe! You found my favourite button. 🐾",
            "Human detected. Initiating purr protocol.",
            "One pet? I think you owe me three.",
            "I was totally not napping. Nope.",
            "Boop received. Happiness levels rising!",
            "Is this what being famous feels like?",
            "You tap, I sparkle. Fair deal?",
            "Tiny paws, enormous playlist opinions.",
            "I shall remember this kindness.",
            "Again! My tail wasn't ready.",
            "Your music taste gets a paw of approval.",
            "Breaking news: local cat demands attention.",
            "I could get used to this royal treatment.",
            "Psst... queue one more good song.",
            "That was a premium-grade head pat.",
            "I am 99% fluff and 1% mischief.",
            "A little tap for you, a big day for Neko.",
            "Okay, now we're officially friends. 🐱",
        )
        val DANCE_DIALOGUES = listOf(
            "Dance floor? I thought you'd never ask!",
            "Tiny paws. Massive dance energy.",
            "DJ, give me the bouncy track!",
            "Look at these moves. Meow-sterclass!",
        )
    }

    private fun startTransient(
        pose: PixelCatPose,
        durationMs: Long,
        returnPose: PixelCatPose,
        now: Long,
        priority: Int = activePriority,
    ) {
        this.pose = pose
        poseAfterTransient = returnPose
        transientPoseUntilMs = now + durationMs
        activePriority = priority
    }

    private fun scheduleNextBlink(now: Long) {
        nextBlinkMs = now + nextBlinkDelayMs()
    }

    private fun nextBlinkDelayMs(): Long =
        BLINK_BASE_INTERVAL_MS + (emoteRoll().coerceIn(0, 99) * BLINK_INTERVAL_VARIANCE_MS / 100)

    private fun nextIdleMessageDelayMs(firstMessage: Boolean = false): Long {
        val randomSpan = chatRoll().toLong().mod(20_001L)
        return if (firstMessage) 8_000L + randomSpan / 2L else 15_000L + randomSpan / 2L
    }

    private fun scheduleNextIdleMessage(now: Long) {
        nextIdleMessageMs = now + nextIdleMessageDelayMs()
    }

    private fun basePose(): PixelCatPose = when {
        sleepRequested -> PixelCatPose.SLEEP
        playerOpen -> PixelCatPose.SIT_PROGRESS
        playing -> PixelCatPose.LISTEN
        else -> PixelCatPose.IDLE
    }

    fun onDragStarted() {
        val now = clockMs()
        sleepRequested = false
        pendingPetPose = null
        transientPoseUntilMs = 0L
        lastActivityMs = now
        pose = PixelCatPose.WALKING
    }

    fun onDragMoved() {
        if (pose != PixelCatPose.WALKING) pose = PixelCatPose.WALKING
    }

    fun onDragEnded() {
        lastActivityMs = clockMs()
        transientPoseUntilMs = 0L
        pose = basePose()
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
        modifier = modifier.widthIn(min = 88.dp, max = 224.dp),
        shape = RoundedCornerShape(17.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
        tonalElevation = 5.dp,
        shadowElevation = 5.dp,
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
            ),
            textAlign = TextAlign.Start,
            softWrap = true,
            maxLines = 4,
            overflow = TextOverflow.Clip,
        )
    }
}

/** Full-player companion overlay: free movement over the whole player surface. */
@Composable
fun PixelCatPlayerOverlay(
    controller: PixelCatController,
    movementSpeed: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val tapListener = remember(controller) { { x: Float, y: Float -> controller.onPlayerTap(x, y) } }
    val dragListener = remember(controller) { { x: Float, y: Float -> controller.onPlayerDrag(x, y) } }
    val petListener = remember(controller) { { controller.onPet() } }
    val doublePetListener = remember(controller) { { controller.onDoublePet() } }
    val touchStartedListener = remember(controller) { { controller.onPlayerTouchStarted() } }
    val touchEndedListener = remember(controller) { { controller.onPlayerTouchEnded() } }
    DisposableEffect(controller, tapListener) {
        PixelCatTouchRelay.register(
            onTap = tapListener,
            onDrag = dragListener,
            onPet = petListener,
            onDoublePet = doublePetListener,
            onTouchStarted = touchStartedListener,
            onTouchEnded = touchEndedListener,
        )
        onDispose {
            PixelCatTouchRelay.unregister(tapListener)
            controller.onPlayerTouchEnded()
            PixelCatTouchRelay.clearPlayerBounds()
        }
    }
    LaunchedEffect(controller) {
        while (true) {
            delay(100L)
            controller.tick()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val origin = coordinates.localToScreen(Offset.Zero)
                PixelCatTouchRelay.updatePlayerBounds(
                    origin.x,
                    origin.y,
                    coordinates.size.width.toFloat(),
                    coordinates.size.height.toFloat(),
                )
                PixelCatTouchRelay.normalizedProgressAnchor()?.let { (x, y) ->
                    controller.setProgressRestPosition(x, y)
                }
            },
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.roundToPx() }
        val heightPx = with(density) { maxHeight.roundToPx() }
        val catSizePx = with(density) { 48.dp.roundToPx() }
        // Keep the speech bubble close to Neko, matching the global companion.
        val bubbleGapPx = with(density) { 8.dp.roundToPx() }
        val animatedX = remember(controller) { Animatable(controller.playerPositionX) }
        val animatedY = remember(controller) { Animatable(controller.playerPositionY) }
        var bubbleSize by remember(controller) { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(
            controller.playerPositionX,
            controller.playerPositionY,
            controller.isReturningToProgress,
            controller.isWalkingToTouchTarget,
        movementSpeed,
        ) {
            if (controller.isReturningToProgress || controller.isWalkingToTouchTarget) {
                val distanceFraction = hypot(
                    (controller.playerPositionX - animatedX.value) * widthPx,
                    (controller.playerPositionY - animatedY.value) * heightPx,
                ) / hypot(widthPx.toFloat(), heightPx.toFloat()).coerceAtLeast(1f)
                val duration = (if (controller.isReturningToProgress) {
                    2_200
                } else {
                    (650 + (distanceFraction * 850f).toInt()).coerceIn(650, 1_500)
                } / movementSpeed.coerceIn(0.5f, 2f)).toInt()
                kotlinx.coroutines.coroutineScope {
                    launch {
                        animatedX.animateTo(
                            controller.playerPositionX,
                            tween(duration, easing = FastOutSlowInEasing),
                        )
                    }
                    launch {
                        animatedY.animateTo(
                            controller.playerPositionY,
                            tween(duration, easing = FastOutSlowInEasing),
                        )
                    }
                }
                if (controller.isReturningToProgress) {
                    controller.onProgressRestReached()
                } else {
                    controller.onPlayerWalkArrived()
                }
            } else {
                animatedX.snapTo(controller.playerPositionX)
                animatedY.snapTo(controller.playerPositionY)
            }
        }

        CompositionLocalProvider(LocalPixelCatController provides controller) {
            Box(Modifier.fillMaxSize()) {
                PixelCatSpeechBubble(
                    modifier = Modifier
                        .onSizeChanged { bubbleSize = it }
                        .offset {
                            val centerX = (widthPx * animatedX.value).toInt()
                            val centerY = (heightPx * animatedY.value).toInt()
                            IntOffset(
                                (centerX - bubbleSize.width / 2).coerceIn(0, (widthPx - bubbleSize.width).coerceAtLeast(0)),
                                (centerY - bubbleSize.height - bubbleGapPx).coerceAtLeast(0),
                            )
                        },
                )
                PixelCatSprite(
                    pose = PixelCatPose.SIT_PROGRESS,
                    size = 42.dp,
                    pettable = true,
                    modifier = Modifier
                        .offset {
                            val centerX = (widthPx * animatedX.value).toInt()
                            val centerY = (heightPx * animatedY.value).toInt()
                            IntOffset(
                                (centerX - catSizePx / 2).coerceIn(0, (widthPx - catSizePx).coerceAtLeast(0)),
                                (centerY - catSizePx / 2).coerceIn(0, (heightPx - catSizePx).coerceAtLeast(0)),
                            )
                        }
                        .size(48.dp)
                        .onGloballyPositioned { coordinates ->
                            val topLeft = coordinates.localToScreen(Offset.Zero)
                            val bottomRight = coordinates.localToScreen(
                                Offset(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()),
                            )
                            PixelCatTouchRelay.updateCatBounds(
                                topLeft.x,
                                topLeft.y,
                                bottomRight.x,
                                bottomRight.y,
                            )
                        }
                        // Neko can overlap the seek bar. Consume touches that
                        // begin on the sprite so petting/dragging never scrubs
                        // the track underneath; the Activity relay owns the
                        // actual companion gesture callbacks.
                        .pointerInput(controller) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                                    pointer.consume()
                                    if (!pointer.pressed) break
                                }
                            }
                        },
                )
            }
        }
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
    flipHorizontally: Boolean = false,
) {
    val activeController = LocalPixelCatController.current
    val visiblePose = activeController?.pose ?: pose
    // Every semantic state change gets a short, consistent visual hand-off.
    // The sprite remains present throughout; only alpha and scale are eased.
    val poseAlpha = remember { Animatable(1f) }
    val poseScale = remember { Animatable(1f) }
    LaunchedEffect(visiblePose) {
        poseAlpha.snapTo(0.72f)
        poseScale.snapTo(0.955f)
        kotlinx.coroutines.coroutineScope {
            launch { poseAlpha.animateTo(1f, tween(190, easing = FastOutSlowInEasing)) }
            launch { poseScale.animateTo(1f, tween(230, easing = FastOutSlowInEasing)) }
        }
    }
    val catBitmap = LocalPixelCatBitmap.current
    val animationLoader = LocalPixelCatAnimationLoader.current
    val animation by produceState<PixelCatFrameSequence?>(null, visiblePose, animationLoader) {
        value = animationLoader?.invoke(visiblePose)
    }
    var frameIndex by remember(visiblePose, animation) { mutableIntStateOf(0) }
    LaunchedEffect(visiblePose, animation) {
        val sequence = animation ?: return@LaunchedEffect
        while (sequence.frames.size > 1 && (sequence.repeat || frameIndex < sequence.frames.lastIndex)) {
            delay(sequence.frameDurationMs.coerceAtLeast(80L))
            frameIndex = if (sequence.repeat) (frameIndex + 1) % sequence.frames.size
            else (frameIndex + 1).coerceAtMost(sequence.frames.lastIndex)
        }
    }
    val nekoBitmap = animation?.frames?.getOrNull(frameIndex)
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
                } else Modifier
            ),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (framePainter != null) {
            Image(
                painter = framePainter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size).graphicsLayer {
                    alpha = poseAlpha.value
                    scaleX = poseScale.value * if (flipHorizontally) -1f else 1f
                    scaleY = poseScale.value
                },
            )
        }
    }
}

private const val SPRITE_FRAME_PX = 64
