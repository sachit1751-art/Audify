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
    private var backgroundGestureStarted = false
    private var napMode = false
    private val globalTouchListener: (Int, Float, Float) -> Unit = ::onGlobalTouch

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            state.updateState()
            if (state.isStateChanged()) showCurrentState()
            if (state.isPositionMoved()) updatePosition()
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
        detach()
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
            setOnClickListener { this@ANekoSkinRuntime.onPet() }
            setOnLongClickListener { true }
            layoutParams = FrameLayout.LayoutParams(SPRITE_VIEW_SIZE_PX, SPRITE_VIEW_SIZE_PX).apply {
                gravity = Gravity.TOP or Gravity.START
            }
        }
        sprite = image
        container.addView(image)
        image.setOnTouchListener(PetTouchListener(image))

        container.post { initializePosition() }
    }

    fun detach() {
        running = false
        initialized = false
        napMode = false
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
    }

    private fun initializePosition() {
        val container = host ?: return
        if (initialized || container.width <= 0 || container.height <= 0) return
        initialized = true
        val half = SPRITE_VIEW_SIZE_PX / 2f
        val halfY = SPRITE_VIEW_SIZE_PX / 2f
        val maxX = (viewportWidth - half).coerceAtLeast(half)
        val maxY = (viewportHeight - halfY).coerceAtLeast(halfY)
        state.setDisplaySize(viewportWidth, viewportHeight, halfSpriteWidth = half, halfSpriteHeight = halfY)
        state.setCurrentPosition(randomBetween(half, maxX), randomBetween(halfY, maxY))
        state.setTargetPositionDirect(randomBetween(half, maxX), randomBetween(halfY, maxY))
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
        val x = (position.x + drawable.intrinsicWidth / 2f - imageWidth / 2f).toInt().coerceIn(0, maxX)
        val y = (position.y + drawable.intrinsicHeight / 2f - imageHeight / 2f).toInt().coerceIn(0, maxY)
        spriteLeft = x
        spriteTop = y
        image.translationX = 0f
        image.translationY = 0f
        onPositionChanged(x, y)
    }

    private fun onGlobalTouch(action: Int, rawX: Float, rawY: Float) {
        val container = host ?: return
        val rootLocation = IntArray(2)
        container.rootView.getLocationOnScreen(rootLocation)
        val x = rawX - rootLocation[0]
        val y = rawY - rootLocation[1]
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                globalTouchStartedOnCat = x >= spriteLeft && x <= spriteLeft + SPRITE_VIEW_SIZE_PX &&
                    y >= spriteTop && y <= spriteTop + SPRITE_VIEW_SIZE_PX
                if (!globalTouchStartedOnCat) {
                    backgroundGestureStarted = false
                    lastPointerX = x
                    lastPointerY = y
                    followOffsetX = if (x < viewportWidth / 2f) 1f else -1f
                    followOffsetY = if (y < state.effectiveDisplayHeight / 2f) 1f else -1f
                }
            }
            MotionEvent.ACTION_MOVE -> if (!globalTouchStartedOnCat) {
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
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                globalTouchStartedOnCat = false
                backgroundGestureStarted = false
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
        state.setSpeedFactor(1.35f)
        state.setTargetPositionDirect(
            (x + followOffsetX * (SPRITE_VIEW_SIZE_PX + FOLLOW_TOUCH_GAP_PX)),
            (y + followOffsetY * (SPRITE_VIEW_SIZE_PX + FOLLOW_TOUCH_GAP_PX)),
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
        private const val FRAME_INTERVAL_MS = 125L
        private const val FOLLOW_TOUCH_GAP_PX = 16f
        // ANeko's own AnimationService defaults to an 80-pixel ImageView, not 80dp.
        private const val SPRITE_VIEW_SIZE_PX = 80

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
            runtime = ANekoSkinRuntime(motionState)
            return runtime
        }
    }
}
