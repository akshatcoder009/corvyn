package com.kio.corvyn.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.ui.MainActivity

/**
 * Secret dialer code receiver (*#*#267896#*#* — "corvyn" on T9 keypad).
 * Opens Corvyn when the launcher icon is hidden and always arms the security gate.
 */
class DialerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != null && intent.action != ACTION_SECRET_CODE) return
        runCatching {
            CorvynApplication.instance.securityManager.clearSuppressBackgroundLock()
            CorvynApplication.instance.securityManager.lockAndDisguise()
        }
        context.startActivity(MainActivity.createStealthEntryIntent(context))
    }

    companion object {
        private const val ACTION_SECRET_CODE = "android.provider.Telephony.SECRET_CODE"
    }
}
