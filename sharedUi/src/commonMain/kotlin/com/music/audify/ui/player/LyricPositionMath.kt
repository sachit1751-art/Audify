package com.music.audify.ui.player

/**
 * Converts the audio playhead into the position used to draw lyrics.
 *
 * A positive offset delays the displayed lyrics; playback speed is bounded to
 * the range supported by the player before it is applied.
 */
internal fun adjustedLyricsPosition(positionMs: Long, offsetMs: Int, speed: Float = 1f): Long =
    (positionMs * speed.coerceIn(0.75f, 1.25f) - offsetMs).toLong().coerceAtLeast(0L)

/** Inverse of [adjustedLyricsPosition], used when seeking to a lyric timestamp. */
fun adjustedLyricsSeekTarget(lineTimeMs: Long, offsetMs: Int, speed: Float = 1f): Long =
    ((lineTimeMs + offsetMs.toLong()) / speed.coerceIn(0.75f, 1.25f)).toLong().coerceAtLeast(0L)
