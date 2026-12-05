package com.kio.corvyn.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.service.QuickHideService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val app = CorvynApplication.instance
            QuickHideService.syncWithState(context, app.prefs.current)
            if (app.prefs.current.isHidden && app.prefs.current.autoHideNewFiles) {
                app.hiderEngine.hideNewAdditionsAsync()
            }
        }
    }
}
