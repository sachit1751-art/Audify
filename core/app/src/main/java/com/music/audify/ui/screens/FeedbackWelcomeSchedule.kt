package com.music.audify.ui.screens

/** Eight-day cadence retained for the schedule policy test; no welcome UI is mounted by this helper. */
private const val FEEDBACK_WELCOME_INTERVAL_MS = 8L * 24L * 60L * 60L * 1000L

internal fun isFeedbackWelcomeDue(nowMillis: Long, lastDismissedAtMillis: Long): Boolean =
    lastDismissedAtMillis <= 0L || nowMillis - lastDismissedAtMillis >= FEEDBACK_WELCOME_INTERVAL_MS
