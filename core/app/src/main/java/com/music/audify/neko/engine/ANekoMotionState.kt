package com.music.audify.neko.engine

import android.graphics.Point
import android.graphics.PointF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class ANekoBehaviour { Closer, Further, Whimsical }

data class DragUpdate(val positionChanged: Boolean, val animationChanged: Boolean)
class ANekoMotionState(private val onMotionFinished: (MotionDrawable) -> Unit = {}) {
        private var curX = 0f
        private var curY = 0f
        private var targetX = 0f
        private var targetY = 0f
        private var vx = 0f // px/s
        private var vy = 0f // px/s

        private var displayWidth = 1
        private var displayHeight = 1

        private lateinit var params: MotionParams
        var alpha: Int = 0xff

        var behaviour: ANekoBehaviour = ANekoBehaviour.Whimsical
            private set
        private var curBehaviourIdx = 0
        private var lastBehaviourChanged = 0L
        private val random = java.util.Random()

        private var curState: String? = null
        private var movingState = false
        private var stateChanged = false
        private var positionMoved = false
        private var speedFactor = 1.0f
        private var quietMode = false
        private var dragging = false
        private var dragAnimationLocked = false
        private var dragStartRawX = 0f
        private var dragStartRawY = 0f
        private var dragStartX = 0f
        private var dragStartY = 0f
        private val dragDirectionTracker = DragDirectionTracker()

        private val onMotionEnd = object : MotionDrawable.OnMotionEndListener { override fun onMotionEnd(drawable: MotionDrawable) = onMotionFinished(drawable) }

        fun setSpeedFactor(factor: Float) {
            speedFactor = if (factor <= 0f) {
                1.0f
            } else factor
        }

        fun updateState(deltaSeconds: Float = 0.125f) {
            stateChanged = false
            positionMoved = false

            if (quietMode || dragging) return

            val dx = targetX - curX
            val dy = targetY - curY
            val len = hypot(dx, dy)

            if (len <= params.proximityDistance) {
                // Finish exactly on the requested point instead of leaving a
                // small visible gap inside the skin's proximity radius.
                val snapped = curX != targetX || curY != targetY
                curX = targetX
                curY = targetY
                positionMoved = snapped
                vx = 0f
                vy = 0f
                if (movingState) {
                    speedFactor = 1.0f
                    changeState(params.initialState)
                }
                return
            }

            if (!movingState) {
                val nstate = params.awakeState
                if (params.hasState(nstate)) changeState(nstate)
                return
            }

            // Use the real frame duration. The old fixed 125 ms step made the
            // companion visibly jump every eighth of a second on modern screens.
            val interval = deltaSeconds.coerceIn(0.001f, 0.05f)
            val baseAcc = params.acceleration
            val baseMaxV = params.maxVelocity
            val acc = baseAcc * speedFactor
            val maxV = baseMaxV * speedFactor

            // Steer toward the latest target rather than continually adding
            // acceleration in its direction. This removes stale sideways
            // momentum when the user changes direction mid-chase. The square
            // root braking curve gives a smooth, physically bounded arrival.
            val brakingSpeed = sqrt((2f * acc * len).coerceAtLeast(0f))
            val desiredSpeed = min(maxV, brakingSpeed)
            val desiredVx = dx / len * desiredSpeed
            val desiredVy = dy / len * desiredSpeed
            val velocityDeltaX = desiredVx - vx
            val velocityDeltaY = desiredVy - vy
            val velocityDelta = hypot(velocityDeltaX, velocityDeltaY)
            val maxVelocityDelta = acc * interval
            if (velocityDelta > maxVelocityDelta && velocityDelta > 0f) {
                val scale = maxVelocityDelta / velocityDelta
                vx += velocityDeltaX * scale
                vy += velocityDeltaY * scale
            } else {
                vx = desiredVx
                vy = desiredVy
            }

            val stepX = vx * interval
            val stepY = vy * interval
            // Clamp the final frame to the target so a fast frame cannot
            // overshoot and reverse direction on the following frame.
            if (hypot(stepX, stepY) >= len) {
                curX = targetX
                curY = targetY
                vx = 0f
                vy = 0f
            } else {
                curX += stepX
                curY += stepY
            }

            curX = curX.coerceIn(positionMarginX, (displayWidth - positionMarginX).coerceAtLeast(positionMarginX))
            curY = curY.coerceIn(positionMarginY, (effectiveDisplayHeight - positionMarginY).coerceAtLeast(positionMarginY))

            positionMoved = true

            changeToMovingState(vx, vy)
        }

        fun checkWall(): Boolean {
            if (!params.needCheckWall(curState!!)) return false

            val drawable = currentDrawable()
            val dw2 = max(drawable.intrinsicWidth / 2f, positionMarginX)
            val dh2 = max(drawable.intrinsicHeight / 2f, positionMarginY)

            val dir = when {
                curX >= 0 && curX < dw2 -> MotionParams.WallDirection.LEFT
                curX <= displayWidth && curX > displayWidth - dw2 -> MotionParams.WallDirection.RIGHT
                curY >= 0 && curY < dh2 -> MotionParams.WallDirection.UP
                curY <= effectiveDisplayHeight && curY > effectiveDisplayHeight - dh2 -> MotionParams.WallDirection.DOWN
                else -> return false
            }

            val nstate = params.getWallState(dir)
            if (!params.hasState(nstate)) return false
            changeState(nstate)
            return true
        }

        fun updateMovingState(): Boolean {
            if (!params.needCheckMove(curState!!)) return false
            val len = hypot(targetX - curX, targetY - curY)
            if (len <= params.proximityDistance) return false
            changeToMovingState(targetX - curX, targetY - curY)
            return true
        }

        fun setParams(p: MotionParams) {
            val nstate = p.initialState
            require(p.hasState(nstate)) { "Initial State does not exist" }
            params = p
            changeState(nstate)
            movingState = false
        }

        private fun changeState(state: String) {
            if (state == curState) return
            curState = state
            stateChanged = true
            movingState = false
            currentDrawable().setOnMotionEndListener(onMotionEnd)
        }

        fun changeToNextState(): Boolean {
            val next = params.getNextState(curState ?: return false) ?: return false
            changeState(next)
            return true
        }

        /** Plays a named skin motion without changing the pet's current position. */
        fun playMotion(name: String): Boolean {
            if (!params.hasState(name)) return false
            dragging = false
            dragAnimationLocked = false
            vx = 0f
            vy = 0f
            speedFactor = 1.0f
            targetX = curX
            targetY = curY
            movingState = false
            changeState(name)
            return true
        }

        private fun changeToMovingState(dx: Float, dy: Float): Boolean {
            val direction = MotionDirectionResolver.resolve(dx, dy) ?: return false
            return changeToMovingState(direction)
        }

        private fun changeToMovingState(direction: MotionParams.MoveDirection): Boolean {
            val nstate = params.getMoveState(direction)
            if (!params.hasState(nstate)) return false
            val previousState = curState
            changeState(nstate)
            movingState = true
            return previousState != curState
        }

        private fun changeToDraggingState(direction: MotionParams.MoveDirection): Boolean {
            val dragState = when (direction) {
                MotionParams.MoveDirection.LEFT,
                MotionParams.MoveDirection.UP_LEFT,
                MotionParams.MoveDirection.DOWN_LEFT -> "dragLeft"

                MotionParams.MoveDirection.RIGHT,
                MotionParams.MoveDirection.UP_RIGHT,
                MotionParams.MoveDirection.DOWN_RIGHT -> "dragRight"

                MotionParams.MoveDirection.UP,
                MotionParams.MoveDirection.DOWN -> "dragVertical"
            }
            if (params.hasState(dragState)) {
                val previousState = curState
                changeState(dragState)
                movingState = true
                return previousState != curState
            }
            return changeToMovingState(direction)
        }

        var effectiveDisplayHeight: Int = 1
            private set
        private var bottomOffsetPct: Int = 0
        private var positionMarginX = 0f
        private var positionMarginY = 0f

        fun setDisplaySize(
            w: Int,
            h: Int,
            offsetPct: Int = bottomOffsetPct,
            halfSpriteWidth: Float = 0f,
            halfSpriteHeight: Float = halfSpriteWidth,
        ) {
            displayWidth = w
            displayHeight = h
            bottomOffsetPct = offsetPct.coerceIn(0, 50)
            effectiveDisplayHeight = (h * (100 - bottomOffsetPct) / 100).coerceAtLeast(1)
            positionMarginX = halfSpriteWidth.coerceAtLeast(0f)
            positionMarginY = halfSpriteHeight.coerceAtLeast(0f)
        }

        fun setBehaviour(b: ANekoBehaviour) {
            behaviour = b
            lastBehaviourChanged = 0
            curBehaviourIdx = ANekoBehaviour.valueOf(b.toString()).ordinal
        }

        fun setCurrentPosition(x: Float, y: Float) {
            curX = x; curY = y
        }

        fun setQuietMode(enabled: Boolean) {
            quietMode = enabled
            dragAnimationLocked = false
            if (enabled) {
                dragging = false
                stopAtCurrentPosition()
            }
        }

        fun beginDrag(rawX: Float, rawY: Float, snapToPointer: Boolean = false): Boolean {
            if (!quietMode) return false
            dragging = true
            dragAnimationLocked = true
            dragStartRawX = rawX
            dragStartRawY = rawY
            // Background relay coordinates are app-window local. For a cat
            // drag, snap its centre to the pointer so the transparent hitbox
            // does not leave a 40–56 px finger-to-cat offset. The native view
            // listener keeps the legacy relative-drag behaviour.
            dragStartX = if (snapToPointer) rawX else curX
            dragStartY = if (snapToPointer) rawY else curY
            dragDirectionTracker.reset(rawX, rawY)
            vx = 0f
            vy = 0f
            val previousState = curState
            val initialDragState = when {
                params.hasState("dragVertical") -> "dragVertical"
                params.hasState(params.getMoveState(MotionParams.MoveDirection.RIGHT)) ->
                    params.getMoveState(MotionParams.MoveDirection.RIGHT)
                else -> null
            }
            if (initialDragState != null) {
                changeState(initialDragState)
                movingState = true
            }
            return previousState != curState
        }

        fun dragTo(
            rawX: Float,
            rawY: Float,
            activationThreshold: Float,
            directionChangeThreshold: Float,
        ): DragUpdate {
            if (!quietMode || !dragging) return DragUpdate(false, false)

            val nextX = (dragStartX + rawX - dragStartRawX)
                .coerceIn(positionMarginX, (displayWidth - positionMarginX).coerceAtLeast(positionMarginX))
            val nextY = (dragStartY + rawY - dragStartRawY)
                .coerceIn(positionMarginY, (effectiveDisplayHeight - positionMarginY).coerceAtLeast(positionMarginY))
            val positionChanged = nextX != curX || nextY != curY
            curX = nextX
            curY = nextY
            targetX = curX
            targetY = curY
            vx = 0f
            vy = 0f
            positionMoved = positionChanged

            val direction = dragDirectionTracker.update(
                rawX = rawX,
                rawY = rawY,
                activationThreshold = activationThreshold,
                directionChangeThreshold = directionChangeThreshold,
            )
            val animationChanged = direction?.let(::changeToDraggingState) ?: false
            return DragUpdate(positionChanged, animationChanged)
        }

        fun endDrag() {
            if (!dragAnimationLocked) return
            dragging = false
            dragAnimationLocked = false
            stopAtCurrentPosition()
        }

        fun cancelDragWithoutIdle() {
            if (!dragging) return
            dragging = false
            setTargetPositionDirect(curX, curY)
            vx = 0f
            vy = 0f
        }

        fun isDragAnimationLocked(): Boolean = dragAnimationLocked

        /** True when the roaming target has been reached within the skin's proximity radius. */
        fun hasReachedTarget(): Boolean = hypot(targetX - curX, targetY - curY) <= params.proximityDistance

        fun setTargetPosition(x: Float, y: Float) {
            curBehaviourIdx = behaviour.ordinal
            when (ANekoBehaviour.entries[curBehaviourIdx]) {
                ANekoBehaviour.Closer -> setTargetPositionDirect(x, y)
                ANekoBehaviour.Further -> {
                    var dx = displayWidth / 2f - x
                    var dy = effectiveDisplayHeight / 2f - y
                    if (dx == 0f && dy == 0f) {
                        val ang = random.nextFloat() * (PI.toFloat()) * 2
                        dx = cos(ang); dy = sin(ang)
                    }
                    if (dx < 0) {
                        dx = -dx; dy = -dy
                    }
                    val e: PointF = run {
                        val e1: PointF
                        val e2: PointF
                        if (dy > dx * effectiveDisplayHeight / displayWidth || dy < -dx * effectiveDisplayHeight / displayWidth) {
                            val dxdy = dx / dy
                            e1 = android.graphics.PointF((displayWidth - effectiveDisplayHeight * dxdy) / 2f, 0f)
                            e2 = android.graphics.PointF(
                                (displayWidth + effectiveDisplayHeight * dxdy) / 2f,
                                effectiveDisplayHeight.toFloat()
                            )
                        } else {
                            val dydx = dy / dx
                            e1 = android.graphics.PointF(0f, (effectiveDisplayHeight - displayWidth * dydx) / 2f)
                            e2 = android.graphics.PointF(
                                displayWidth.toFloat(),
                                (effectiveDisplayHeight + displayWidth * dydx) / 2f
                            )
                        }
                        val d1 = hypot(e1.x - x, e1.y - y).toDouble()
                        val d2 = hypot(e2.x - x, e2.y - y).toDouble()
                        if (d1 > d2) e1 else e2
                    }
                    val r = 0.9f + random.nextFloat() * 0.1f
                    setTargetPositionDirect(e.x * r + x * (1 - r), e.y * r + y * (1 - r))
                }

                ANekoBehaviour.Whimsical -> {
                    val minWH2 = min(displayWidth, displayHeight) / 2f
                    val r = random.nextFloat() * minWH2 + minWH2
                    val a = random.nextFloat() * 360f
                    var nx = curX + r * cos(Math.toRadians(a.toDouble())).toFloat()
                    var ny = curY + r * sin(Math.toRadians(a.toDouble())).toFloat()

                    if (random.nextFloat() < 0.15f) nx =
                        if (random.nextBoolean()) 0f else displayWidth.toFloat()
                    if (random.nextFloat() < 0.15f) ny =
                        if (random.nextBoolean()) 0f else effectiveDisplayHeight.toFloat()

                    if (random.nextFloat() < 0.15f) {
                        nx = nx.coerceIn(0f, displayWidth.toFloat())
                        ny = ny.coerceIn(0f, effectiveDisplayHeight.toFloat())
                    } else {
                        nx =
                            if (nx < 0) -nx else if (nx >= displayWidth) displayWidth * 2 - nx - 1 else nx
                        ny =
                            if (ny < 0) -ny else if (ny >= effectiveDisplayHeight) effectiveDisplayHeight * 2 - ny - 1 else ny
                    }
                    setTargetPositionDirect(nx, ny)
                }
            }
        }

        fun setTargetPositionDirect(x: Float, y: Float) {
            targetX = x.coerceIn(positionMarginX, (displayWidth - positionMarginX).coerceAtLeast(positionMarginX))
            targetY = y.coerceIn(positionMarginY, (effectiveDisplayHeight - positionMarginY).coerceAtLeast(positionMarginY))
        }

        /** Stop following immediately when the last active touch is released. */
        fun stopFollowingAtCurrentPosition() {
            stopAtCurrentPosition()
        }

        fun forceStop() {
            stopAtCurrentPosition()
        }

        private fun stopAtCurrentPosition() {
            setTargetPositionDirect(curX, curY)
            vx = 0f
            vy = 0f
            movingState = false
            changeState(params.initialState)
        }

        fun isStateChanged(): Boolean = stateChanged
        fun isPositionMoved(): Boolean = positionMoved

        fun currentDrawable(): MotionDrawable {
            return params.getDrawable(curState!!)!!
        }

        fun position(): Point {
            val d = currentDrawable()
            return android.graphics.Point(
                (curX - d.intrinsicWidth / 2f).toInt(),
                (curY - d.intrinsicHeight / 2f).toInt()
            )
        }
}
