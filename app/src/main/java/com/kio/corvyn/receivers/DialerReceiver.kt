package com.kio.corvyn.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kio.corvyn.ui.MainActivity

class DialerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(launch)
    }
}
