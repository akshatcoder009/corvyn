package com.kio.corvyn.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kio.corvyn.ui.MainActivity

class DialerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        context.startActivity(MainActivity.createStealthEntryIntent(context))
    }
}
