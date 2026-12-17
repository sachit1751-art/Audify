package com.music.audify.neko.engine

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ImageView
import android.os.Handler
import android.os.Looper
import java.io.File
import kotlin.math.hypot
import kotlin.random.Random

/** Observes activity touches without consuming them, so app controls remain clickable. */
object ANekoTouchRelay {
    @Volatile private var listener: ((Int, Float, Float) -> Unit)? = null
    @Volatile private var interactionBlocked = false

    fun register(callback: (Int, Float, Float) -> Unit) { listener = callback }
    fun setInteractionBlocked(blocked: Boolean) { interactionBlocked = blocked }
    fun unregister(callback: (Int, Float, Float) -> Unit) {
        if (listener === callback) listener = null
    }
    fun dispatch(event: MotionEvent) {
        listener?.invoke(event.actionMasked, event.rawX, event.rawY)
    }
    fun isInteractionBlocked(): Boolean = interactionBlocked
}

/** Hosts ANeko's original XML-driven motion engine inside Audify's app window. */
class ANekoSkinRuntime private constructor(
    private val state: ANekoMotionState,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var host: FrameLayout? = null
    private var sprite: ImageView? = null
    private var running = false
    private var initialized = false
    private var onPet: () -> Unit = {}
    private var onDoublePet: () -> Unit = {}
    private var onLongPress: (Boolean) -> Unit = {}
    private var onBackgroundTouch: (Float) -> Unit = {}
    private var onPositionChanged: (Int, Int) -> Unit = { _, _ -> }
    private var onDragStarted: () -> Unit = {}
    private var onDragMoved: () -> Unit = {}
    private var onDragEnded: () -> Unit = {}
    private var viewportWidth = 1
    private var viewportHeight = 1
    private var spriteLeft = 0
    private var spriteTop = 0
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var followOffsetX = 1f
    private var followOffsetY = 1f
    private var globalTouchStartedOnCat = false
    private var globalTouchCandidateOnCat = false
    private var backgroundGestureStarted = false
    private var globalCatDragged = false
    private var globalCatLongPressed = false
    private var globalCatDownX = 0f
    private var globalCatDownY = 0f
    private var lastGlobalTapAt = 0L
    private var lastGlobalTapX = 0f
    private var lastGlobalTapY = 0f
    private var nextRoamAt = 0L
    private var lastFrameAt = 0L
    private var travellingToRoamTarget = false
    private val globalLongPressRunnable = Runnable {
        if (globalTouchCandidateOnCat && !globalCatDragged && running && !ANekoTouchRelay.isInteractionBlocked()) {
            globalTouchStartedOnCat = true
            globalTouchCandidateOnCat = false
            globalCatLongPressed = true
            napMode = !napMode
            state.setQuietMode(napMode)
            playMotion(if (napMode) "nap" else "awake")
            onLongPress(napMode)
        }
    }
    private var napMode = false
    private val globalTouchListener: (Int, Float, Float) -> Unit = ::onGlobalTouch

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            val now = android.os.SystemClock.uptimeMillis()
            val elapsed = if (lastFrameAt == 0L) FRAME_INTERVAL_MS else now - lastFrameAt
            lastFrameAt = now
            state.updateState(elapsed.coerceIn(1L, MAX_FRAME_DELTA_MS).toFloat() / 1000f)
            if (state.isStateChanged()) showCurrentState()
            if (state.isPositionMoved()) updatePosition()
            if (running && !napMode && !globalTouchStartedOnCat && !backgroundGestureStarted) {
                if (travellingToRoamTarget && state.hasReachedTarget()) {
                    travellingToRoamTarget = false
                    // A short, variable idle pause feels deliberate without
                    // making Neko appear stuck after reaching a destination.
                    nextRoamAt = now + Random.nextLong(1_000L, 2_501L)
                } else if (!travellingToRoamTarget && now >= nextRoamAt) {
                    state.setTargetPosition(
                        Random.nextFloat() * viewportWidth,
                        Random.nextFloat() * state.effectiveDisplayHeight,
                    )
                    state.setSpeedFactor(1.2f)
                    travellingToRoamTarget = true
                }
            }
            handler.postDelayed(this, FRAME_INTERVAL_MS)
        }
    }
    private val hostLayoutListener = View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
        if (!initialized && view.width > 0 && view.height > 0) initializePosition()
    }

    fun attach(
        container: FrameLayout,
        onPet: () -> Unit,
        onDoublePet: () -> Unit,
        onLongPress: (Boolean) -> Unit,
        onBackgroundTouch: (Float) -> Unit,
        onPositionChanged: (Int, Int) -> Unit,
        onDragStarted: () -> Unit,
        onDragMoved: () -> Unit,
        onDragEnded: () -> Unit,
        displayWidth: Int,
        displayHeight: Int,
    ) {
        synchronized(ATTACH_LOCK) {
            attachedRuntime?.takeIf { it !== this }?.detach()
            attachedRuntime = this
        }
        detach()
        synchronized(ATTACH_LOCK) { attachedRuntime = this }
        this.host = container
        this.onPet = onPet
        this.onDoublePet = onDoublePet
        this.onLongPress = onLongPress
        this.onBackgroundTouch = onBackgroundTouch
        this.onPositionChanged = onPositionChanged
        this.onDragStarted = onDragStarted
        this.onDragMoved = onDragMoved
        this.onDragEnded = onDragEnded
        viewportWidth = displayWidth.coerceAtLeast(SPRITE_VIEW_SIZE_PX)
        viewportHeight = displayHeight.coerceAtLeast(SPRITE_VIEW_SIZE_PX)
        ANekoTouchRelay.register(globalTouchListener)
        container.clipChildren = false
        container.clipToPadding = false
        container.addOnLayoutChangeListener(hostLayoutListener)

        val image = ImageView(container.context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "ANeko companion. Tap to pet, double-tap to dance, long-press to sleep or wake, or drag to move."
            isClickable = true
            // Keep the visible sprite at its native 80px footprint while giving
            // it a larger, reliable hit target that shields controls beneath it.
            setPadding(TOUCH_TARGET_INSET_PX, TOUCH_TARGET_INSET_PX, TOUCH_TARGET_INSET_PX, TOUCH_TARGET_INSET_PX)
            setOnClickListener { this@ANekoSkinRuntime.onPet() }
            setOnLongClickListener { true }
            layoutParams = FrameLayout.LayoutParams(TOUCH_TARGET_SIZE_PX, TOUCH_TARGET_SIZE_PX).apply {
                gravity = Gravity.TOP or Gravity.START
            }
        }
        sprite = image
        container.addView(image)
        // The Activity-level raw-touch relay owns cat dragging. This listener
        // captures sprite touches so they cannot activate controls underneath.
        image.setOnTouchListener { _, _ -> true }

        container.post { initializePosition() }
    }

    fun detach() {
        running = false
        initialized = false
        napMode = false
        handler.removeCallbacks(globalLongPressRunnable)
        globalTouchStartedOnCat = false
        globalTouchCandidateOnCat = false
        globalCatDragged = false
        ANekoTouchRelay.unregister(globalTouchListener)
        handler.removeCallbacks(tick)
        host?.removeOnLayoutChangeListener(hostLayoutListener)
        sprite?.setOnTouchListener(null)
        (sprite?.drawable as? MotionDrawable)?.stop()
        sprite?.setImageDrawable(null)
        (sprite?.parent as? FrameLayout)?.removeView(sprite)
        sprite = null
        host = null
        state.forceStop()
        synchronized(ATTACH_LOCK) {
            if (attachedRuntime === this) attachedRuntime = null
        }
    }

    private fun initializePosition() {
        val container = host ?: return
        if (initialized || container.width <= 0 || container.height <= 0) return
        initialized = true
        // Motion and raw-touch coordinates must share the app-content bounds;
        // physical display metrics also include system bars on many devices.
        viewportWidth = container.width
        viewportHeight = container.height
        val half = SPRITE_VIEW_SIZE_PX / 2f
        val halfY = SPRITE_VIEW_SIZE_PX / 2f
        val maxX = (viewportWidth - half).coerceAtLeast(half)
        val maxY = (viewportHeight - halfY).coerceAtLeast(halfY)
        state.setDisplaySize(viewportWidth, viewportHeight, halfSpriteWidth = half, halfSpriteHeight = halfY)
        state.setCurrentPosition(randomBetween(half, maxX), randomBetween(halfY, maxY))
        state.setTargetPositionDirect(randomBetween(half, maxX), randomBetween(halfY, maxY))
        nextRoamAt = 0L
        lastFrameAt = 0L
        travellingToRoamTarget = true
        state.setSpeedFactor(1.2f)
        showCurrentState()
        updatePosition()
        running = true
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun showCurrentState() {
        val drawable = state.currentDrawable()
        drawable.alpha = state.alpha
        sprite?.setImageDrawable(drawable)
        drawable.stop()
        drawable.start()
    }

    private fun playMotion(name: String) {
        if (state.playMotion(name)) showCurrentState()
    }

    private fun updatePosition() {
        val container = host ?: return
        val image = sprite ?: return
        val position = state.position()
        val drawable = state.currentDrawable()
        val imageWidth = image.width.takeIf { it > 0 } ?: SPRITE_VIEW_SIZE_PX
        val imageHeight = image.height.takeIf { it > 0 } ?: SPRITE_VIEW_SIZE_PX
        val maxX = (viewportWidth - imageWidth).coerceAtLeast(0)
        val maxY = (viewportHeight - imageHeight).coerceAtLeast(0)
        // MotionState.position() is already the drawable's top-left. The
        // ImageView is larger than the sprite by the transparent touch inset.
        // Subtract only that inset so the visible cat and hit target stay aligned.
        val x = (position.x - TOUCH_TARGET_INSET_PX).coerceIn(0, maxX)
        val y = (position.y - TOUCH_TARGET_INSET_PX).coerceIn(0, maxY)
        spriteLeft = x
        spriteTop = y
        // The sprite is a child of a full-screen FrameLayout. Updating only
        // the cached coordinates left the actual ImageView at (0, 0), which
        // made Neko look pinned to the top-left and made hit-testing disagree
        // with the visible sprite. Keep the view and motion coordinates in
        // the same app-window coordinate space.
        image.translationX = x.toFloat()
        image.translationY = y.toFloat()
        onPositionChanged(x, y)
    }

    private fun onGlobalTouch(action: Int, rawX: Float, rawY: Float) {
        val container = host ?: return
        val hostLocation = IntArray(2)
        container.getLocationOnScreen(hostLocation)
        val x = rawX - hostLocation[0]
        val y = rawY - hostLocation[1]
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                globalTouchCandidateOnCat = x >= spriteLeft && x <= spriteLeft + TOUCH_TARGET_SIZE_PX &&
                    y >= spriteTop && y <= spriteTop + TOUCH_TARGET_SIZE_PX
                globalTouchStartedOnCat = false
                if (globalTouchCandidateOnCat) {
                    globalCatDragged = false
                    globalCatLongPressed = false
                    globalCatDownX = rawX
                    globalCatDownY = rawY
                    handler.removeCallbacks(globalLongPressRunnable)
                    handler.postDelayed(globalLongPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                } else {
                    backgroundGestureStarted = false
                    lastPointerX = x
                    lastPointerY = y
                    val catCenterX = spriteLeft + TOUCH_TARGET_SIZE_PX / 2f
                    val catCenterY = spriteTop + TOUCH_TARGET_SIZE_PX / 2f
                    followOffsetX = if (catCenterX <= x) -1f else 1f
                    followOffsetY = if (catCenterY <= y) -1f else 1f
                    // Wait for the Compose final-pass result before following.
                    // A DOWN on a button, slider or text field must not move Neko.
                }
            }
            MotionEvent.ACTION_MOVE -> if (globalTouchCandidateOnCat && !globalTouchStartedOnCat) {
                if (ANekoTouchRelay.isInteractionBlocked()) {
                    globalTouchCandidateOnCat = false
                    handler.removeCallbacks(globalLongPressRunnable)
                } else if (hypot(rawX - globalCatDownX, rawY - globalCatDownY) >=
                    ViewConfiguration.get(container.context).scaledTouchSlop
                ) {
                    globalTouchStartedOnCat = true
                    globalTouchCandidateOnCat = false
                    globalCatDragged = true
                    handler.removeCallbacks(globalLongPressRunnable)
                    state.setQuietMode(true)
                    if (state.beginDrag(globalCatDownX, globalCatDownY)) showCurrentState()
                    onDragStarted()
                    val touchSlop = ViewConfiguration.get(container.context).scaledTouchSlop.toFloat()
                    val update = state.dragTo(rawX, rawY, (touchSlop / 2f).coerceAtLeast(2f), touchSlop)
                    if (update.animationChanged) showCurrentState()
                    if (update.positionChanged) updatePosition()
                    onDragMoved()
                }
            } else if (globalTouchStartedOnCat) {
                if (!globalCatDragged && hypot(rawX - globalCatDownX, rawY - globalCatDownY) >=
                    ViewConfiguration.get(container.context).scaledTouchSlop
                ) {
                    globalCatDragged = true
                    handler.removeCallbacks(globalLongPressRunnable)
                }
                val touchSlop = ViewConfiguration.get(container.context).scaledTouchSlop.toFloat()
                val update = state.dragTo(rawX, rawY, (touchSlop / 2f).coerceAtLeast(2f), touchSlop)
                if (update.animationChanged) showCurrentState()
                if (update.positionChanged) updatePosition()
                if (globalCatDragged) onDragMoved()
            } else {
                val dx = x - lastPointerX
                val dy = y - lastPointerY
                if (kotlin.math.abs(dx) >= 2f) followOffsetX = if (dx > 0f) -1f else 1f
                if (kotlin.math.abs(dy) >= 2f) followOffsetY = if (dy > 0f) -1f else 1f
                lastPointerX = x
                lastPointerY = y
                // Compose reports consumed pointer gestures (sliders, buttons,
                // text fields, scrolling) after dispatch. Never chase those.
                if (!ANekoTouchRelay.isInteractionBlocked()) {
                    if (!backgroundGestureStarted) {
                        backgroundGestureStarted = true
                        if (napMode) {
                            napMode = false
                            state.setQuietMode(false)
                            playMotion("awake")
                            onLongPress(false)
                        }
                        onBackgroundTouch((x / viewportWidth.toFloat()).coerceIn(0f, 1f))
                    }
                    moveTowardTouch(x, y)
                }
            }
            MotionEvent.ACTION_UP -> {
                if (globalTouchCandidateOnCat && !globalTouchStartedOnCat &&
                    !ANekoTouchRelay.isInteractionBlocked() && !globalCatLongPressed
                ) {
                    val now = android.os.SystemClock.uptimeMillis()
                    val doubleTapSlop = ViewConfiguration.get(container.context).scaledDoubleTapSlop.toFloat()
                    val isDoubleTap = lastGlobalTapAt > 0L &&
                        now - lastGlobalTapAt <= ViewConfiguration.getDoubleTapTimeout() &&
                        hypot(rawX - lastGlobalTapX, rawY - lastGlobalTapY) <= doubleTapSlop
                    playMotion("pet")
                    onPet()
                    if (isDoubleTap) {
                        lastGlobalTapAt = 0L
                        playMotion("dance")
                        onDoublePet()
                    } else {
                        lastGlobalTapAt = now
                        lastGlobalTapX = rawX
                        lastGlobalTapY = rawY
                    }
                }
                if (globalTouchStartedOnCat) {
                    handler.removeCallbacks(globalLongPressRunnable)
                    state.endDrag()
                    state.setQuietMode(false)
                    showCurrentState()
                    updatePosition()
                    if (globalCatDragged) {
                        onDragEnded()
                    } else if (!globalCatLongPressed) {
                        val now = android.os.SystemClock.uptimeMillis()
                        val doubleTapSlop = ViewConfiguration.get(container.context).scaledDoubleTapSlop.toFloat()
                        val isDoubleTap = lastGlobalTapAt > 0L &&
                            now - lastGlobalTapAt <= ViewConfiguration.getDoubleTapTimeout() &&
                            hypot(rawX - lastGlobalTapX, rawY - lastGlobalTapY) <= doubleTapSlop
                        playMotion("pet")
                        onPet()
                        if (isDoubleTap) {
                            lastGlobalTapAt = 0L
                            playMotion("dance")
                            onDoublePet()
                        } else {
                            lastGlobalTapAt = now
                            lastGlobalTapX = rawX
                            lastGlobalTapY = rawY
                        }
                    }
                }
                else if (backgroundGestureStarted) {
                    // Do not continue travelling to a finger location after
                    // the finger has lifted; the next touch becomes the target.
                    state.stopFollowingAtCurrentPosition()
                    travellingToRoamTarget = false
                }
                globalTouchStartedOnCat = false
                globalTouchCandidateOnCat = false
                backgroundGestureStarted = false
                ANekoTouchRelay.setInteractionBlocked(false)
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(globalLongPressRunnable)
                if (globalTouchStartedOnCat) {
                    state.cancelDragWithoutIdle()
                    state.setQuietMode(false)
                    updatePosition()
                    if (globalCatDragged) onDragEnded()
                } else if (backgroundGestureStarted) {
                    state.stopFollowingAtCurrentPosition()
                    travellingToRoamTarget = false
                }
                globalTouchStartedOnCat = false
                globalTouchCandidateOnCat = false
                backgroundGestureStarted = false
                ANekoTouchRelay.setInteractionBlocked(false)
            }
        }
    }

    private fun moveTowardTouch(x: Float, y: Float) {
        if (!running) return
        if (napMode) {
            napMode = false
            state.setQuietMode(false)
            playMotion("awake")
            onLongPress(false)
        }
        state.setSpeedFactor(1.75f)
        state.setTargetPositionDirect(
            (x + followOffsetX * (TOUCH_TARGET_SIZE_PX + FOLLOW_TOUCH_GAP_PX)),
            (y + followOffsetY * (TOUCH_TARGET_SIZE_PX + FOLLOW_TOUCH_GAP_PX)),
        )
    }

    private fun onMotionFinished(drawable: MotionDrawable) {
        if (!running || state.currentDrawable() !== drawable) return
        if (state.isDragAnimationLocked()) {
            showCurrentState()
            return
        }
        if (state.checkWall() || state.updateMovingState() || state.changeToNextState()) {
            showCurrentState()
            updatePosition()
        }
    }

    private inner class PetTouchListener(private val image: ImageView) : View.OnTouchListener {
        private val touchSlop = ViewConfiguration.get(image.context).scaledTouchSlop
        private val activationThreshold = (touchSlop / 2f).coerceAtLeast(2f)
        private val directionChangeThreshold = touchSlop.toFloat()
        private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        private val doubleTapTimeout = ViewConfiguration.getDoubleTapTimeout().toLong()
        private val doubleTapSlop = ViewConfiguration.get(image.context).scaledDoubleTapSlop.toFloat()
        private var downRawX = 0f
        private var downRawY = 0f
        private var lastTapRawX = 0f
        private var lastTapRawY = 0f
        private var lastTapAt = 0L
        private var dragged = false
        private var pointerDown = false
        private var longPressed = false
        private val longPressRunnable = Runnable {
            if (pointerDown && !dragged) {
                longPressed = true
                napMode = !napMode
                state.setQuietMode(napMode)
                playMotion(if (napMode) "nap" else "awake")
                image.performLongClick()
                onLongPress(napMode)
            }
        }

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dragged = false
                    longPressed = false
                    pointerDown = true
                    state.setQuietMode(true)
                    if (state.beginDrag(event.rawX, event.rawY)) showCurrentState()
                    onDragStarted()
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, longPressTimeout)
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (!dragged) {
                        dragged = hypot(event.rawX - downRawX, event.rawY - downRawY) >= touchSlop
                        if (dragged) handler.removeCallbacks(longPressRunnable)
                    }
                    val update = state.dragTo(
                        event.rawX,
                        event.rawY,
                        activationThreshold,
                        directionChangeThreshold,
                    )
                    if (update.animationChanged) showCurrentState()
                    if (update.positionChanged) updatePosition()
                    if (dragged) onDragMoved()
                    return true
                }

                MotionEvent.ACTION_UP -> {
                    pointerDown = false
                    handler.removeCallbacks(longPressRunnable)
                    state.endDrag()
                    showCurrentState()
                    updatePosition()
                    if (dragged) onDragEnded()
                    if (!dragged && !longPressed) {
                        state.setQuietMode(false)
                        if (napMode) onLongPress(false)
                        napMode = false
                        view.performClick()
                        val now = android.os.SystemClock.uptimeMillis()
                        val isDoubleTap = lastTapAt > 0L && now - lastTapAt <= doubleTapTimeout &&
                            hypot(event.rawX - lastTapRawX, event.rawY - lastTapRawY) <= doubleTapSlop
                        playMotion("pet")
                        // performClick above dispatches the single-pet callback exactly once.
                        if (isDoubleTap) {
                            lastTapAt = 0L
                            playMotion("dance")
                            onDoublePet()
                        } else {
                            lastTapAt = now
                            lastTapRawX = event.rawX
                            lastTapRawY = event.rawY
                        }
                    }
                    longPressed = false
                    return true
                }

                MotionEvent.ACTION_CANCEL -> {
                    pointerDown = false
                    handler.removeCallbacks(longPressRunnable)
                    state.cancelDragWithoutIdle()
                    if (!napMode) state.setQuietMode(false)
                    updatePosition()
                    if (dragged) onDragEnded()
                    longPressed = false
                    return true
                }
            }
            return true
        }
    }

    companion object {
        private val ATTACH_LOCK = Any()
        @Volatile private var attachedRuntime: ANekoSkinRuntime? = null
        private const val FRAME_INTERVAL_MS = 16L
        private const val MAX_FRAME_DELTA_MS = 50L
        private const val FOLLOW_TOUCH_GAP_PX = 16f
        // ANeko's own AnimationService defaults to an 80-pixel ImageView, not 80dp.
        private const val SPRITE_VIEW_SIZE_PX = 80
        private const val TOUCH_TARGET_INSET_PX = 16
        private const val TOUCH_TARGET_SIZE_PX = SPRITE_VIEW_SIZE_PX + TOUCH_TARGET_INSET_PX * 2

        private fun randomBetween(min: Float, max: Float): Float =
            if (max <= min) min else Random.nextFloat() * (max - min) + min

        fun create(context: Context): ANekoSkinRuntime {
            val directory = File(context.cacheDir, "aneko-classic").apply { mkdirs() }
            context.assets.list("aneko-classic").orEmpty().forEach { name ->
                val output = File(directory, name)
                // The skin definition changes with app releases; refresh it even when
                // the image frames are already cached from an earlier installation.
                if (name == "skin.xml" || !output.isFile || output.length() == 0L) {
                    context.assets.open("aneko-classic/$name").use { input ->
                        output.outputStream().use(input::copyTo)
                    }
                }
            }
            val params = MotionConfigParser.parseFromFile(
                context,
                File(directory, "skin.xml"),
                directory,
            )
            lateinit var runtime: ANekoSkinRuntime
            lateinit var motionState: ANekoMotionState
            motionState = ANekoMotionState { drawable ->
                if (motionState.currentDrawable() === drawable) runtime.onMotionFinished(drawable)
            }
            motionState.setParams(params)
            // The companion should deliberately approach each roaming target,
            // not use the legacy Whimsical edge-bouncing behaviour.
            motionState.setBehaviour(ANekoBehaviour.Closer)
            runtime = ANekoSkinRuntime(motionState)
            return runtime
        }
    }
}
