package com.kio.corvyn.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.ui.MainActivity

/**
 * Dedicated Quick Settings Tile that opens Corvyn in 1 tap — adapts its label
 * cleanly when Calendar Disguise is active so Quick Settings never exposes the vault.
 */
class OpenCorvynQSTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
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
        val disguiseActive = state.enableDisguise && !(state.disableSecurityWhenUnhidden && !state.isHidden)

        tile.state = Tile.STATE_INACTIVE
        tile.label = if (disguiseActive) "Calendar" else "Open Corvyn"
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
