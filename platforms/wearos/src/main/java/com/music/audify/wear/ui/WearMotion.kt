// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.wear.ui

/** Motion contract for Wear OS, tuned for small surfaces and rotary interaction. */
internal object WearMotion {
    const val PRESS_FEEDBACK_MS = 105
    const val VOLUME_FEEDBACK_MS = 120
    const val VOLUME_REVEAL_MS = 400
    const val ARTWORK_CROSSFADE_MS = 210
    const val BUFFERING_PULSE_MS = 1_100

    fun duration(animationsEnabled: Boolean, normalMillis: Int): Int =
        if (animationsEnabled) normalMillis.coerceAtLeast(0) else 0
}
