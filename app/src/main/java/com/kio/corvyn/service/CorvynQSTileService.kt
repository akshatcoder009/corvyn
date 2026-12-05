package com.kio.corvyn.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.R
import com.kio.corvyn.ui.SecurityAuthForQSActivity

class CorvynQSTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = CorvynApplication.instance
        val state = app.prefs.current
        if (state.isProcessing) return

        if (state.isHidden && app.securityManager.isUnlockRequired()) {
            val intent = Intent(this, SecurityAuthForQSActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    android.app.PendingIntent.getActivity(
                        this,
                        202,
                        intent,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } else {
            app.hiderEngine.toggleAsync {
                refreshTile()
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = CorvynApplication.instance.prefs.current
        val activeWhenVisible = !state.invertTileColor
        val disguiseActive = state.enableDisguise

        tile.state = when {
            state.isProcessing -> Tile.STATE_UNAVAILABLE
            state.isHidden -> if (activeWhenVisible) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            else -> if (activeWhenVisible) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        }
        tile.label = if (disguiseActive) {
            getString(R.string.app_name_calendar)
        } else {
            getString(R.string.app_name)
        }
        tile.icon = Icon.createWithResource(
            this,
            if (disguiseActive) R.drawable.ic_qs_calendar else R.drawable.ic_qs_tile
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                state.isProcessing -> getString(R.string.processing)
                state.isHidden -> getString(R.string.hidden_status)
                else -> getString(R.string.visible_status)
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, CorvynQSTileService::class.java)
                )
            }
        }
    }
}
