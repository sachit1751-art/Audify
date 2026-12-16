package com.music.audify.ui.onboarding

import android.content.Context
import com.music.audify.data.settings.isFreshPackageInstall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the first-run flow leaves behind, and the one way to see it again.
 *
 * Plain SharedPreferences rather than a setting in [com.music.audify.data.settings.AppSettings],
 * for the reason [com.music.audify.ui.components.SupportDonations] is shaped
 * the same way: this is a fact about a *screen* — has this install been
 * introduced to the app yet — rather than a preference, and it has to be
 * answerable from `onCreate` before anything else has been read.
 *
 * The picks are kept here too, and locally rather than on an account, because
 * the artist step is offered whether or not anybody signs in: a listener who
 * skipped every sign-in still gets a home shelf built from what they chose.
 */
object OnboardingState {

    private const val FILE = "audify_onboarding"
    private const val KEY_COMPLETED = "onboarding_completed"
    private const val KEY_DISCORD_INVITE_SHOWN = "discord_community_invite_shown"
    private const val KEY_PICKS = "onboarding_artists"
    private const val PICK_FIELD = '\u001F'
    private const val PICK_ROW = '\n'

    /** One artist chosen during the flow. */
    data class Pick(
        val name: String,
        val imageUrl: String? = null,
        val browseId: String? = null,
    )

    /** True once the flow has been finished once — or deliberately skipped. */
    fun isCompleted(context: Context): Boolean =
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_COMPLETED, false)
        }
        // Fail closed, like SupportDonations: a preference store that cannot be
        // read is not a reason to make somebody sit through setup again.
            .getOrDefault(true)

    /** Package timestamps distinguish a fresh install from an in-place upgrade. */
    fun isFreshInstall(context: Context): Boolean = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        isFreshPackageInstall(info.firstInstallTime, info.lastUpdateTime)
    }.getOrDefault(false)

    /** Upgrade users see the invite on their first updated launch; new users after setup. */
    fun shouldShowDiscordInvite(context: Context): Boolean {
        val onboarding = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (onboarding.getBoolean(KEY_DISCORD_INVITE_SHOWN, false)) return false
        return !isFreshInstall(context) || isCompleted(context)
    }

    fun markDiscordInviteShown(context: Context) {
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_DISCORD_INVITE_SHOWN, true).apply()
        }
    }

    /**
     * Whether this launch should raise the flow.
     *
     * A new install gets it. An install being *updated* into this version does
     * not — the flow is a first run, and somebody who has been using the app
     * for months does not want to be asked what to call themselves. The
     * developer row is where an existing listener sees it, deliberately.
     *
     * "Has been launched before" is read off the app's own version marker
     * rather than a new one: `AppSettings.consumeVersionUpdate` writes
     * `last_version_code` only when it *differs* from the running build, so the
     * key is absent on a fresh install and present on every upgrade.
     */
    fun shouldShow(context: Context): Boolean {
        val onboarding = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (onboarding.contains(KEY_COMPLETED)) {
            return !onboarding.getBoolean(KEY_COMPLETED, false)
        }
        // Version markers are not reliable evidence of a previous install:
        // older builds only wrote the marker after detecting a version change.
        // Package install/update timestamps distinguish an upgrade from a
        // genuinely fresh install, including when Android restores preferences.
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            isFreshPackageInstall(info.firstInstallTime, info.lastUpdateTime)
        }.getOrDefault(false)
    }

    fun markCompleted(context: Context) {
        com.music.audify.data.settings.AppSettings.setOnboardingComplete()
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_COMPLETED, true).apply()
        }
    }

    /**
     * Forgets the flow has been seen.
     *
     * Only ever called from the developer row; the next composition of the host
     * activity picks it up, because the flag is asked for on every look.
     */
    fun reset(context: Context) {
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_COMPLETED, false).apply()
        }
    }

    /**
     * Raised by the developer row and answered by the host activity.
     *
     * The shape [com.music.audify.playback.PlayerDeepLink] uses, and for the
     * same reason: settings are a Compose tree with no way to reach the activity
     * that owns it, and the activity is the only thing that can show a
     * full-screen flow.
     */
    private val _replay = MutableStateFlow(false)

    val replay: StateFlow<Boolean> = _replay.asStateFlow()

    fun requestReplay() {
        _replay.value = true
    }

    fun replayHandled() {
        _replay.value = false
    }

    fun savePicks(context: Context, picks: List<Pick>) {
        val encoded = picks.joinToString(PICK_ROW.toString()) { pick ->
            listOf(pick.name, pick.imageUrl.orEmpty(), pick.browseId.orEmpty()).joinToString(PICK_FIELD.toString())
        }
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit().putString(KEY_PICKS, encoded).apply()
        }
    }

    fun picks(context: Context): List<Pick> =
        runCatching {
            val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .getString(KEY_PICKS, null) ?: return emptyList()
            raw.split(PICK_ROW).mapNotNull { row ->
                val parts = row.split(PICK_FIELD)
                val name = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Pick(
                    name = name,
                    imageUrl = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
                    browseId = parts.getOrNull(2)?.takeIf { it.isNotBlank() },
                )
            }
        }.getOrDefault(emptyList())
}
