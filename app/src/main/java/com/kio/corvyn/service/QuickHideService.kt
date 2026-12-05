package com.kio.corvyn.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.R
import com.kio.corvyn.data.CorvynSettingsState
import com.kio.corvyn.data.FileHiderMode
import com.kio.corvyn.receivers.ActionReceiver
import com.kio.corvyn.ui.MainActivity

/**
 * Lightweight foreground service supporting:
 * 1. Quick Hide persistent notification while Visible (when enabled).
 * 2. Background FolderWatchManager monitoring while Hidden.
 */
class QuickHideService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = CorvynApplication.instance
        val state = app.prefs.current
        val needsQuickHideNotif = !state.isHidden && state.enableQuickHideService
        val needsFolderWatch = state.isHidden &&
            state.autoHideNewFiles &&
            state.fileHiderMode != FileHiderMode.NONE &&
            state.hideFilePaths.isNotEmpty()

        if (!needsQuickHideNotif && !needsFolderWatch) {
            app.folderWatchManager.stopAll()
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(state, needsFolderWatch))
        app.folderWatchManager.syncWatching()
        return START_STICKY
    }

    override fun onDestroy() {
        CorvynApplication.instance.folderWatchManager.stopAll()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Quick Hide notification and automatic folder protection"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: CorvynSettingsState, watchingFolders: Boolean): Notification {
        val openIntent = MainActivity.createStealthEntryIntent(this)
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!state.isHidden && state.enableQuickHideService) {
            val hideIntent = Intent(this, ActionReceiver::class.java).apply {
                action = ActionReceiver.ACTION_HIDE
            }
            val hidePending = PendingIntent.getBroadcast(
                this,
                100,
                hideIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_qs_tile)
                .setContentTitle(getString(R.string.quick_hide_notification_title))
                .setContentText(getString(R.string.quick_hide_notification_content))
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(hidePending)
                .addAction(R.drawable.ic_qs_tile, getString(R.string.hide), hidePending)
                .addAction(0, if (state.enableDisguise) "Calendar" else "Open", openPending)
                .build()
        }

        val subtitle = if (watchingFolders) "Auto-hiding new files" else "Vault service active"
        val title = if (state.enableDisguise) getString(R.string.app_name_calendar) else "Corvyn Vault"
        val icon = if (state.enableDisguise) R.drawable.ic_qs_calendar else R.drawable.ic_qs_tile

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "CORVYN_QUICK_HIDE_CHANNEL"
        private const val NOTIFICATION_ID = 4201

        fun syncWithState(context: Context, state: CorvynSettingsState) {
            val intent = Intent(context, QuickHideService::class.java)
            val needsQuickHideNotif = !state.isHidden && state.enableQuickHideService
            val needsFolderWatch = state.isHidden &&
                state.autoHideNewFiles &&
                state.fileHiderMode != FileHiderMode.NONE &&
                state.hideFilePaths.isNotEmpty()

            if (!needsQuickHideNotif && !needsFolderWatch) {
                context.stopService(intent)
                CorvynApplication.instance.folderWatchManager.stopAll()
                return
            }

            CorvynApplication.instance.folderWatchManager.syncWatching()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
