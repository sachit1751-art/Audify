package com.music.audify

import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.music.audify.AppIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherIconTest {
    @Test
    fun everyIconVariantHasARealLauncherAliasAndSelectionSurvivesAReadback() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.packageManager

        try {
            AppIcon.entries.forEach { option ->
                val component = ComponentName(context.packageName, "${context.packageName}.${option.alias}")
                val activity = manager.getActivityInfo(component, 0)
                assertEquals("${option.name} must have a launcher icon", option.iconRes, activity.icon)
                assertNotNull("${option.name} must have a visible settings preview", context.getDrawable(option.previewRes))
                AppIcon.apply(context, option)
                assertEquals("${option.name} selection must be readable", option, AppIcon.current(context))
                assertEquals(
                    "${option.name} must be the only enabled launcher alias",
                    1,
                    AppIcon.entries.count {
                        manager.getComponentEnabledSetting(
                            ComponentName(context.packageName, "${context.packageName}.${it.alias}"),
                        ) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    },
                )
            }
        } finally {
            AppIcon.apply(context, AppIcon.Default)
        }
    }

    @Test
    fun launcherRepairRestoresOneEntryWhenAliasesAreDisabledOrDuplicated() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.packageManager
        val components = AppIcon.entries.map {
            ComponentName(context, "${context.packageName}.${it.alias}")
        }

        try {
            components.forEach {
                manager.setComponentEnabledSetting(
                    it,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            AppIcon.repairLauncher(context)
            assertEquals(AppIcon.Default, AppIcon.current(context))

            val selected = AppIcon.entries[1]
            AppIcon.apply(context, selected)
            manager.setComponentEnabledSetting(
                ComponentName(context.packageName, "${context.packageName}.${AppIcon.entries.last().alias}"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            AppIcon.repairLauncher(context)

            AppIcon.repairLauncher(context)
            assertEquals(
                1,
                components.count {
                    manager.getComponentEnabledSetting(it) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                },
            )
            assertEquals(selected, AppIcon.current(context))
        } finally {
            AppIcon.apply(context, AppIcon.Default)
        }
    }

}
