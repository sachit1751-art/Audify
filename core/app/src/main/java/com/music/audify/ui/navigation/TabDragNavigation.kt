package com.music.audify.ui.navigation

import kotlin.math.ceil
import kotlin.math.floor

/** The adjacent page and fraction represented by a finger's absolute tab position. */
internal data class TabDragSegment(
    val targetIndex: Int,
    val fraction: Float,
    val exactIndex: Int? = null,
)

/** Commands are consumed by one coroutine so a new finger sample cannot race an older seek. */
internal sealed interface TabPageDragCommand {
    data class Seek(
        val position: Float,
        val startIndex: Int,
        val startDestination: AppDestination,
    ) : TabPageDragCommand

    data class Settle(
        val position: Float,
        val startIndex: Int,
        val startDestination: AppDestination,
        val targetIndex: Int,
        val velocityTabsPerSecond: Float,
    ) : TabPageDragCommand

    data class Cancel(val destination: AppDestination) : TabPageDragCommand
}

/**
 * Converts a fractional tab position into a seekable transition segment.
 * [startIndex] determines which side is the outgoing page when moving either way.
 */
internal fun resolveTabDragSegment(
    position: Float,
    startIndex: Int,
    lastIndex: Int,
): TabDragSegment {
    require(lastIndex >= 0)
    val boundedPosition = (position.takeIf(Float::isFinite) ?: startIndex.toFloat())
        .coerceIn(0f, lastIndex.toFloat())
    val lowerIndex = floor(boundedPosition).toInt()
    val upperIndex = ceil(boundedPosition).toInt()
    if (lowerIndex == upperIndex) {
        return TabDragSegment(
            targetIndex = lowerIndex,
            fraction = 0f,
            exactIndex = lowerIndex,
        )
    }

    val targetIndex = if (startIndex <= lowerIndex) upperIndex else lowerIndex
    val fraction = if (targetIndex == upperIndex) {
        boundedPosition - lowerIndex
    } else {
        upperIndex - boundedPosition
    }
    return TabDragSegment(targetIndex, fraction.coerceIn(0f, 1f))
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
