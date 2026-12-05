package com.kio.corvyn.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.R

class ToggleWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        super.onReceive(context, intent)
        if (intent?.action == ACTION_WIDGET_TOGGLE) {
            val app = CorvynApplication.instance
            if (!app.prefs.current.isProcessing) {
                app.hiderEngine.toggleAsync {
                    refreshAll(context)
                }
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_TOGGLE = "com.kio.corvyn.widget.ACTION_TOGGLE"

        fun refreshAll(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, ToggleWidget::class.java))
            for (id in ids) {
                updateWidget(appCtx, manager, id)
            }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val state = CorvynApplication.instance.prefs.current
            val views = RemoteViews(context.packageName, R.layout.toggle_widget)
            val statusText = when {
                state.isProcessing -> context.getString(R.string.processing)
                state.isHidden -> context.getString(R.string.hidden_status)
                else -> context.getString(R.string.visible_status)
            }
            views.setTextViewText(R.id.widget_status, statusText)

            val toggleIntent = Intent(context, ToggleWidget::class.java).apply {
                action = ACTION_WIDGET_TOGGLE
            }
            val pending = PendingIntent.getBroadcast(
                context,
                widgetId,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
