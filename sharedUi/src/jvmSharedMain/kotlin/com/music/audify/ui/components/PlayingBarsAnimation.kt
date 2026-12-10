package com.music.audify.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.flow.first

/** One shared frame clock for the visible playback-state indicators. */
internal object PlayingBarsAnimationFrame {
    val levels = mutableLongStateOf(0L)
    val subscribers = mutableIntStateOf(0)

    fun subscribe() {
        subscribers.intValue++
    }

    fun unsubscribe() {
        subscribers.intValue = (subscribers.intValue - 1).coerceAtLeast(0)
    }
}

/** A small looping playback animation, independent of the audio signal. */
@Composable
fun PlayingBarsAnimationHost(enabled: Boolean) {
    LaunchedEffect(enabled) {
        if (!enabled) {
            PlayingBarsAnimationFrame.levels.longValue = 0L
            return@LaunchedEffect
        }

        var lastFrameNanos = 0L
        var phase = 0f
        while (true) {
            if (PlayingBarsAnimationFrame.subscribers.intValue == 0) {
                snapshotFlow { PlayingBarsAnimationFrame.subscribers.intValue }
                    .first { it > 0 }
                lastFrameNanos = 0L
            }

            withFrameNanos { frameNanos ->
                if (PlayingBarsAnimationFrame.subscribers.intValue == 0) return@withFrameNanos
                val deltaNanos = if (lastFrameNanos == 0L) {
                    FRAME_NANOS
                } else {
                    (frameNanos - lastFrameNanos).coerceIn(1L, MAX_FRAME_DELTA_NANOS)
                }
                lastFrameNanos = frameNanos
                phase += deltaNanos / NANOS_PER_SECOND * CYCLE_SPEED

                // Three offset cycles create the restrained, familiar player
                // indicator used by music apps. Values remain deterministic.
                val packed = packBars(
                    0.10f + abs(sin(phase * 1.00f + 0.20f)) * 0.90f,
                    0.10f + abs(sin(phase * 0.82f + 2.05f)) * 0.90f,
                    0.10f + abs(sin(phase * 1.13f + 4.10f)) * 0.90f,
                )
                if (packed != PlayingBarsAnimationFrame.levels.longValue) {
                    PlayingBarsAnimationFrame.levels.longValue = packed
                }
            }
        }
    }
}

private fun packBars(first: Float, second: Float, third: Float): Long {
    fun encode(value: Float) = (value.coerceIn(0f, 1f) * LEVEL_MAX).roundToInt().toLong()
    return encode(first) or (encode(second) shl 16) or (encode(third) shl 32)
}

private const val LEVEL_MAX = 65_535f
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val CYCLE_SPEED = 3.8f
private const val FRAME_NANOS = 16_666_667L
private const val MAX_FRAME_DELTA_NANOS = 100_000_000L
