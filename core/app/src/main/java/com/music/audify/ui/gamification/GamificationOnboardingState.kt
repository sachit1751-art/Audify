package com.music.audify.ui.gamification

import android.content.Context

/** Install-local introduction state, independent of Audify's first-run setup. */
object GamificationOnboardingState {
    private const val PREFERENCES = "audify_listener_hub"
    private const val KEY_INTRO_COMPLETED = "intro_completed_v1"

    fun shouldShowIntro(context: Context): Boolean = runCatching {
        !context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(KEY_INTRO_COMPLETED, false)
    }.getOrDefault(false)

    fun markIntroCompleted(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_INTRO_COMPLETED, true).apply()
        }
    }
}
