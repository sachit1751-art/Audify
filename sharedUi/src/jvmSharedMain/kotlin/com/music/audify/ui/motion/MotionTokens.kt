// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.ui.motion

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing

/** Shared motion values for the Android/JVM Compose surfaces. Keep replacements behavior-neutral. */
object MotionTokens {
    // Semantic tiers shared by navigation and screen-level motion.
    const val INSTANT_MS = 0
    const val QUICK_MS = 120
    const val STANDARD_MS = 200
    const val NAVIGATION_MS = 280
    const val EXPRESSIVE_MS = 380
    const val BLUR_TEXT_REVEAL_MS = 300

    const val SEARCH_RECOGNITION_FADE_IN_MS = 320
    const val SEARCH_RECOGNITION_EXIT_MS = 260
    const val SEARCH_TAB_ENTER_MS = 110
    const val SEARCH_TAB_EXIT_MS = 90

    // Download indicator choreography; preserve its established pacing.
    const val DOWNLOAD_PROGRESS_MS = 300
    const val DOWNLOAD_TINT_MS = 220
    const val DOWNLOAD_SLOT_ENTER_MS = 260
    const val DOWNLOAD_ICON_ENTER_MS = 160
    const val DOWNLOAD_SLOT_EXIT_MS = 220
    const val DOWNLOAD_ICON_EXIT_MS = 120

    // Song action menu choreography.
    const val MENU_CHEVRON_MS = 260
    const val MENU_EXPAND_ENTER_MS = 300
    const val MENU_EXPAND_EXIT_MS = 260
    const val MENU_FADE_IN_MS = 180
    const val MENU_FADE_OUT_MS = 140
    const val MENU_CONTENT_MS = 340

    /** Resolve a motion duration from the app accessibility preference. */
    fun duration(
        reduceMotion: Boolean,
        normalMillis: Int,
        reducedMillis: Int = INSTANT_MS,
    ): Int =
        if (reduceMotion) reducedMillis.coerceAtLeast(INSTANT_MS) else normalMillis.coerceAtLeast(INSTANT_MS)

    const val CONTROL_STATE_MS = 160
    const val PRESS_FEEDBACK_MS = 105
    const val ICON_STATE_MS = 150
    const val TOGGLE_STATE_MS = 180
    const val SMALL_POPUP_MS = 170
    const val SELECTION_INDICATOR_MS = 210
    const val ARTWORK_CROSSFADE_MS = 210
    const val QUEUE_REORDER_MS = 200
    const val PRESS_SCALE = 0.96f

    const val SHORT_FADE_MS = 180
    const val CONTENT_TRANSITION_MS = 220
    const val SHEET_ENTER_MS = 260
    const val NAVIGATION_TRANSITION_MS = NAVIGATION_MS
    const val NAVIGATION_FADE_MS = 180
    const val CATEGORY_TRANSITION_MS = 340
    const val CATEGORY_EXIT_MS = 220
    const val CATEGORY_FADE_MS = 190
    const val NAVIGATION_TINT_MS = CONTROL_STATE_MS

    val STANDARD_EASING: Easing = FastOutSlowInEasing
    val LINEAR_EASING: Easing = LinearEasing
}
