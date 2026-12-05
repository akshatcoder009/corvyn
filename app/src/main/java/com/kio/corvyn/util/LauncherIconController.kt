package com.kio.corvyn.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.kio.corvyn.data.CorvynSettingsState

/**
 * Controls launcher icon visibility and Calendar disguise using the exact
 * mutually-exclusive activity-alias pattern from Amarok:
 * - CORVYN:   .launcher.default = ENABLED,  .launcher.calendar = DISABLED
 * - CALENDAR: .launcher.default = DISABLED, .launcher.calendar = ENABLED
 * - HIDDEN:   .launcher.default = DISABLED, .launcher.calendar = DISABLED
 */
object LauncherIconController {

    private const val ALIAS_DEFAULT = "com.kio.corvyn.launcher.default"
    private const val ALIAS_CALENDAR = "com.kio.corvyn.launcher.calendar"

    enum class IconMode {
        CORVYN,
        CALENDAR,
        HIDDEN
    }

    fun syncLauncherIcon(context: Context, state: CorvynSettingsState) {
        val targetMode = when {
            state.hideLauncherIcon -> IconMode.HIDDEN
            state.enableDisguise -> IconMode.CALENDAR
            else -> IconMode.CORVYN
        }
        applyMode(context, targetMode)
    }

    fun applyMode(context: Context, mode: IconMode) {
        val pm = context.packageManager
        val pkg = context.packageName
        val defaultComp = ComponentName(pkg, ALIAS_DEFAULT)
        val calendarComp = ComponentName(pkg, ALIAS_CALENDAR)

        val (defaultState, calendarState) = when (mode) {
            IconMode.CORVYN -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED to PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            IconMode.CALENDAR -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED to PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            IconMode.HIDDEN -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED to PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }

        runCatching {
            if (pm.getComponentEnabledSetting(defaultComp) != defaultState) {
                pm.setComponentEnabledSetting(defaultComp, defaultState, PackageManager.DONT_KILL_APP)
            }
            if (pm.getComponentEnabledSetting(calendarComp) != calendarState) {
                pm.setComponentEnabledSetting(calendarComp, calendarState, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
