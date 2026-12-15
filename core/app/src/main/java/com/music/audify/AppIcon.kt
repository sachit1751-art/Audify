package com.music.audify

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The home-screen icon choices. Each is an `<activity-alias>` in the manifest
 * carrying the launcher intent filter; exactly one is enabled at a time.
 *
 * Settings previews each adaptive launcher resource at a larger tile size, so
 * the user sees the actual installed icon variant. The first two keep yesterday's
 * alias names so a choice made before the update stays enabled.
 */
enum class AppIcon(
    val alias: String,
    val iconRes: Int,
    val labelRes: Int,
    val previewRes: Int? = null,
    val manifestEnabled: Boolean = false,
) {
    Default("LauncherDefault", R.mipmap.ic_launcher_audify_retro, R.string.app_icon_default, manifestEnabled = true),
    LiquidGlass("LauncherGlassLight", R.mipmap.ic_liquid_glass, R.string.app_icon_liquid_glass),
    Frequency("LauncherFrequency", R.mipmap.ic_launcher_frequency, R.string.app_icon_frequency),
    Festival("LauncherFestival", R.mipmap.ic_launcher_festival, R.string.app_icon_festival),
    Winter("LauncherWinter", R.mipmap.ic_launcher_winter, R.string.app_icon_winter),
    Previous("LauncherPrevious", R.mipmap.ic_launcher_previous, R.string.app_icon_previous),
    AudifyRetro("LauncherAudifyRetro", R.mipmap.ic_launcher_audify_retro, R.string.app_icon_audify_retro),
    AudioPoster("LauncherAudioPoster", R.mipmap.ic_launcher_audio_poster, R.string.app_icon_audio_poster),
    Christmas("LauncherChristmas", R.mipmap.ic_launcher_christmas, R.string.app_icon_christmas),
    GlassStudio("LauncherGlassStudio", R.mipmap.ic_launcher_glass_studio, R.string.app_icon_glass_studio),
    LiquidGold("LauncherLiquidGold", R.mipmap.ic_launcher_liquid_gold, R.string.app_icon_liquid_gold),
    PrismCube("LauncherPrismCube", R.mipmap.ic_launcher_prism_cube, R.string.app_icon_prism_cube),
    QuartzLime("LauncherQuartzLime", R.mipmap.ic_launcher_quartz_lime, R.string.app_icon_quartz_lime),
    RetroMolded("LauncherRetroMolded", R.mipmap.ic_launcher_retro_molded, R.string.app_icon_retro_molded),
    TactileToys("LauncherTactileToys", R.mipmap.ic_launcher_tactile_toys, R.string.app_icon_tactile_toys),
    VaporBlur("LauncherVaporBlur", R.mipmap.ic_launcher_vapor_blur, R.string.app_icon_vapor_blur);

    private fun component(context: Context) =
        ComponentName(context.packageName, "${context.packageName}.$alias")

    companion object {
        private const val KEY_REPAIRED_VERSION = "launcher_repaired_version"

        /**
         * Icons that were removed leave no alias to enable. If one of them was
         * the pick and Default had been switched off, no launcher entry would be
         * left on the home screen: bring Default back.
         */
        /** Reconcile launcher aliases once per installed app version at startup. */
        fun repairLauncherOnAppUpdate(context: Context) {
            val repairPrefs = context.getSharedPreferences("audify_app_icon", Context.MODE_PRIVATE)
            if (repairPrefs.getInt(KEY_REPAIRED_VERSION, -1) == BuildConfig.VERSION_CODE) return
            repairLauncher(context)
            repairPrefs.edit().putInt(KEY_REPAIRED_VERSION, BuildConfig.VERSION_CODE).apply()
        }

        /** Explicit repair always checks the current PackageManager state. */
        fun repairLauncher(context: Context) {
            val pm = context.packageManager
            val enabled = entries.filter { icon ->
                runCatching {
                    isLauncherComponentEnabled(
                        overrideState = pm.getComponentEnabledSetting(icon.component(context)),
                        manifestEnabled = icon.manifestEnabled,
                    )
                }.getOrDefault(false)
            }
            if (enabled.size != 1) apply(context, enabled.firstOrNull() ?: Default)
        }

        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            // ActivityInfo.enabled reflects the manifest declaration, not the
            // runtime override made by setComponentEnabledSetting(). Every
            // alias therefore looked enabled when queried through getActivityInfo.
            // Read the package manager's component override instead.
            val explicitlyEnabled = entries.filter { icon ->
                runCatching {
                    pm.getComponentEnabledSetting(icon.component(context)) ==
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                }.getOrDefault(false)
            }
            return explicitlyEnabled.firstOrNull()
                ?: entries.firstOrNull { icon ->
                    runCatching { pm.getActivityInfo(icon.component(context), 0).enabled }
                        .getOrDefault(false)
                }
                ?: Default
        }

        /** Enables [icon] before disabling the rest so there is never a moment with no launcher entry. */
        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                icon.component(context),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            entries.filter { it != icon }.forEach {
                pm.setComponentEnabledSetting(
                    it.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}


/** PackageManager's ActivityInfo.enabled reflects the manifest, not runtime alias overrides. */
internal fun isLauncherComponentEnabled(overrideState: Int, manifestEnabled: Boolean): Boolean =
    when (overrideState) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> manifestEnabled
        else -> manifestEnabled
    }
