package com.music.audify.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.music.audify.ui.AppUi
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/** One shared draw snapshot and one frame clock for every visible now-playing mark. */
internal object PlayingBarsAnimationFrame {
    val lowBands = mutableLongStateOf(0L)
    val highBands = mutableLongStateOf(0L)
    val subscribers = mutableIntStateOf(0)

    fun subscribe() {
        subscribers.intValue++
    }

    fun unsubscribe() {
        subscribers.intValue = (subscribers.intValue - 1).coerceAtLeast(0)
    }
}

/**
 * Mounted once by the Android app root. A single vsync loop drives all visible
 * icons, rather than starting one animation coroutine per row. It requests no
 * display frames while there are no visible indicators or while levels settle.
 */
@Composable
fun PlayingBarsAnimationHost(enabled: Boolean) {
    val audioLevels = AppUi.host.audioVisualizerLevels

    LaunchedEffect(enabled) {
        if (!enabled) {
            AppUi.host.setAudioVisualizerVisible(false)
            return@LaunchedEffect
        }
        try {
            snapshotFlow { PlayingBarsAnimationFrame.subscribers.intValue > 0 }
                .collect(AppUi.host::setAudioVisualizerVisible)
        } finally {
            AppUi.host.setAudioVisualizerVisible(false)
        }
    }

    LaunchedEffect(audioLevels, enabled) {
        if (!enabled) return@LaunchedEffect

        val values = FloatArray(BAND_COUNT) { band ->
            val packed = if (band < 4) PlayingBarsAnimationFrame.lowBands.longValue
            else PlayingBarsAnimationFrame.highBands.longValue
            val slot = if (band < 4) band else band - 4
            ((packed ushr (slot * 16)) and LEVEL_MASK).toFloat() / LEVEL_MAX
        }
        var target = audioLevels.value
        var lastFrameNanos = 0L

        while (true) {
            if (PlayingBarsAnimationFrame.subscribers.intValue == 0) {
                snapshotFlow { PlayingBarsAnimationFrame.subscribers.intValue }
                    .first { it > 0 }
                target = audioLevels.value
                lastFrameNanos = 0L
            }

            val currentLow = packLow(values)
            val currentHigh = packHigh(values)
            if (currentLow == target.lowBands && currentHigh == target.highBands) {
                // StateFlow is conflated: skip intermediate stale spectra and
                // resume from the freshest PCM frame when the signal changes.
                target = audioLevels.first { it != target }
                lastFrameNanos = 0L
                continue
            }

            withFrameNanos { frameNanos ->
                if (PlayingBarsAnimationFrame.subscribers.intValue == 0) return@withFrameNanos

                val deltaNanos = if (lastFrameNanos == 0L) {
                    DEFAULT_FRAME_NANOS
                } else {
                    (frameNanos - lastFrameNanos).coerceIn(1L, MAX_FRAME_DELTA_NANOS)
                }
                lastFrameNanos = frameNanos
                target = audioLevels.value

                // Use a quick attack and a deliberately slower release. Peaks
                // follow transients; bars then settle instead of jittering at
                // every FFT update. Time-based coefficients keep this stable
                // across 30, 60 and 90 Hz displays.
                for (band in 0 until BAND_COUNT) {
                    val packed = if (band < 4) target.lowBands else target.highBands
                    val slot = if (band < 4) band else band - 4
                    val desired = ((packed ushr (slot * 16)) and LEVEL_MASK).toFloat() / LEVEL_MAX
                    val responseTime = if (desired > values[band]) ATTACK_TIME_NANOS else RELEASE_TIME_NANOS
                    val alpha = (1f - exp(-deltaNanos / responseTime)).coerceIn(0f, 1f)
                    val next = values[band] + (desired - values[band]) * alpha
                    values[band] = if (abs(desired - next) < MIN_LEVEL_DELTA) desired else next
                }

                val low = packLow(values)
                val high = packHigh(values)
                if (low != PlayingBarsAnimationFrame.lowBands.longValue) {
                    PlayingBarsAnimationFrame.lowBands.longValue = low
                }
                if (high != PlayingBarsAnimationFrame.highBands.longValue) {
                    PlayingBarsAnimationFrame.highBands.longValue = high
                }
            }
        }
    }
}

private fun packLow(levels: FloatArray): Long {
    var packed = 0L
    for (band in 0 until 4) {
        val value = (levels[band] * LEVEL_MAX).roundToInt().coerceIn(0, LEVEL_MASK.toInt())
        packed = packed or (value.toLong() shl (band * 16))
    }
    return packed
}

private fun packHigh(levels: FloatArray): Long {
    var packed = 0L
    for (band in 4 until BAND_COUNT) {
        val value = (levels[band] * LEVEL_MAX).roundToInt().coerceIn(0, LEVEL_MASK.toInt())
        packed = packed or (value.toLong() shl ((band - 4) * 16))
    }
    return packed
}

private const val BAND_COUNT = 7
private const val LEVEL_MAX = 65_535f
private const val LEVEL_MASK = 0xffffL
private const val ATTACK_TIME_NANOS = 32_000_000f
private const val RELEASE_TIME_NANOS = 145_000_000f
private const val MIN_LEVEL_DELTA = 1f / 65_535f
private const val DEFAULT_FRAME_NANOS = 16_666_667L
private const val MAX_FRAME_DELTA_NANOS = 100_000_000L
