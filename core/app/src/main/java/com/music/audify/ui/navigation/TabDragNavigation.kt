package com.music.audify.ui.navigation

import kotlin.math.ceil
import kotlin.math.floor

/** A single adjacent-tab seek step from [fromIndex] toward [toIndex]. */
internal data class TabDragStep(
    val fromIndex: Int,
    val toIndex: Int,
    val fraction: Float,
)

/** Commands are consumed by one coroutine so a new finger sample cannot race an older seek. */
internal sealed interface TabPageDragCommand {
    data class Seek(
        val position: Float,
        val startDestination: AppDestination,
    ) : TabPageDragCommand

    data class Settle(
        val position: Float,
        val targetIndex: Int,
        val velocityTabsPerSecond: Float,
    ) : TabPageDragCommand

    data class Cancel(val destination: AppDestination) : TabPageDragCommand
}

/**
 * Resolves the immediate adjacent tab pair and fraction for [position].
 *
 * Moving right-to-left across position `1.35f` (between `Explore = 1` and `Library = 2`)
 * anchors at `fromIndex = 2` seeking toward `toIndex = 1` with `fraction = 0.65f`, so
 * crossing `1.0f` cleanly hands off to the `1 -> 0` segment without flashing `Library` (`2`).
 */
internal fun resolveAdjacentTabDragStep(
    position: Float,
    previousPosition: Float,
    lastIndex: Int,
): TabDragStep {
    require(lastIndex >= 0)
    val maxPos = lastIndex.toFloat()
    val current = (position.takeIf(Float::isFinite) ?: 0f).coerceIn(0f, maxPos)
    val prev = (previousPosition.takeIf(Float::isFinite) ?: current).coerceIn(0f, maxPos)

    val lower = floor(current).toInt().coerceIn(0, lastIndex)
    val upper = ceil(current).toInt().coerceIn(0, lastIndex)
    if (lower == upper) {
        return TabDragStep(fromIndex = lower, toIndex = lower, fraction = 0f)
    }

    val movingLeft = current < prev || (current == prev && current < floor(current) + 0.5f)
    return if (movingLeft) {
        TabDragStep(
            fromIndex = upper,
            toIndex = lower,
            fraction = (upper - current).coerceIn(0f, 1f),
        )
    } else {
        TabDragStep(
            fromIndex = lower,
            toIndex = upper,
            fraction = (current - lower).coerceIn(0f, 1f),
        )
    }
}

/** Selects the nearest tab, allowing a sufficiently fast swipe to carry one tab further. */
internal fun resolveTabDragTarget(
    position: Float,
    velocityTabsPerSecond: Float,
    lastIndex: Int,
    velocityThreshold: Float = 1.5f,
): Int {
    require(lastIndex >= 0)
    val boundedPosition = (position.takeIf(Float::isFinite) ?: 0f)
        .coerceIn(0f, lastIndex.toFloat())
    val target = when {
        velocityTabsPerSecond > velocityThreshold -> floor(boundedPosition).toInt() + 1
        velocityTabsPerSecond < -velocityThreshold -> ceil(boundedPosition).toInt() - 1
        else -> kotlin.math.round(boundedPosition).toInt()
    }
    return target.coerceIn(0, lastIndex)
}
