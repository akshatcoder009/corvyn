package com.kio.corvyn.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.kio.corvyn.R
import com.kio.corvyn.ui.MainActivity

/**
 * Minimal 1x1 quick-access widget that opens Corvyn directly in one tap
 * even when Corvyn's launcher icon is hidden.
 */
class StealthOpenWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val openIntent = MainActivity.createStealthEntryIntent(context)
        val pending = PendingIntent.getActivity(
            context,
            305,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.stealth_open_widget)
            views.setOnClickPendingIntent(R.id.stealth_widget_root, pending)
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
