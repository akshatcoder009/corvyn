package com.kio.corvyn.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.R
import com.kio.corvyn.ui.MainActivity

/**
 * Dedicated Quick Settings Tile that opens Corvyn in 1 tap — adapts both its label
 * and icon cleanly when Calendar Disguise is active, and always enforces the entry gate.
 */
class OpenCorvynQSTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        // Re-arm immediately before starting MainActivity so even an existing task opens on Calendar/Lock
        CorvynApplication.instance.securityManager.clearSuppressBackgroundLock()
        CorvynApplication.instance.securityManager.lockAndDisguise()

        val intent = MainActivity.createStealthEntryIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    203,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = CorvynApplication.instance.prefs.current
        val disguiseActive = state.enableDisguise

        tile.state = Tile.STATE_INACTIVE
        tile.label = if (disguiseActive) getString(R.string.app_name_calendar) else getString(R.string.open_corvyn)
        tile.icon = Icon.createWithResource(
            this,
            if (disguiseActive) R.drawable.ic_qs_calendar else R.drawable.ic_qs_tile
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (disguiseActive) "Open" else "Tap to open"
        }
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, OpenCorvynQSTileService::class.java)
                )
            }
        }
    }
}
