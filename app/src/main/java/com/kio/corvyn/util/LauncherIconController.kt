package com.kio.corvyn.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.kio.corvyn.data.CorvynSettingsState

/**
 * Switches cleanly between the default Corvyn launcher entry and Calendar disguise.
 * Keeping an active MAIN/LAUNCHER alias guarantees Android 10+ never synthesizes
 * a fallback "Corvyn -> App info" placeholder icon in the app drawer.
 */
object LauncherIconController {

    private const val ALIAS_DEFAULT = "com.kio.corvyn.launcher.default"
    private const val ALIAS_CALENDAR = "com.kio.corvyn.launcher.calendar"

    enum class IconMode {
        CORVYN,
        CALENDAR
    }

    fun syncLauncherIcon(context: Context, state: CorvynSettingsState) {
        val targetMode = if (state.enableDisguise) IconMode.CALENDAR else IconMode.CORVYN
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
