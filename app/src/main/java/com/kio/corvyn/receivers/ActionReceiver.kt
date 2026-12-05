package com.kio.corvyn.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kio.corvyn.CorvynApplication

class ActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = CorvynApplication.instance
        if (app.prefs.current.isProcessing) return

        when (action) {
            ACTION_HIDE -> app.hiderEngine.hideAsync()
            ACTION_UNHIDE -> app.hiderEngine.unhideAsync()
            ACTION_TOGGLE -> app.hiderEngine.toggleAsync()
        }
    }

    companion object {
        const val ACTION_HIDE = "com.kio.corvyn.HIDE"
        const val ACTION_UNHIDE = "com.kio.corvyn.UNHIDE"
        const val ACTION_TOGGLE = "com.kio.corvyn.TOGGLE"
    }
}
