package com.kio.corvyn.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.data.CorvynPrefs
import java.util.concurrent.TimeUnit

class AutoHideWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val app = applicationContext as? CorvynApplication ?: return Result.success()
        val settings = app.prefs.current
        if (settings.enableAutoHide && !settings.isHidden) {
            app.hiderEngine.hideAsync()
        }
        return Result.success()
    }
}

object AutoHideScheduler {
    private const val WORK_NAME = "com.kio.corvyn.AUTO_HIDE_WORK"
    private var receiverRegistered = false

    fun registerScreenReceiver(context: Context, prefs: CorvynPrefs) {
        if (receiverRegistered) return
        receiverRegistered = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val state = prefs.current
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        CorvynApplication.instance.securityManager.onScreenOff()
                        if (state.enableAutoHide && !state.isHidden) {
                            scheduleAutoHide(ctx, state.autoHideDelayMinutes)
                        }
                    }
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                        cancelPendingAutoHide(ctx)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        context.applicationContext.registerReceiver(receiver, filter)
    }

    fun scheduleAutoHide(context: Context, delayMinutes: Int) {
        if (delayMinutes <= 0) {
            CorvynApplication.instance.hiderEngine.hideAsync()
            return
        }
        val request = OneTimeWorkRequestBuilder<AutoHideWorker>()
            .setInitialDelay(delayMinutes.toLong(), TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelPendingAutoHide(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
