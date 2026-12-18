package com.nexfile.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.StorageAnalyzer

/** Home screen storage widget. Shows used and free space and opens NexFile on tap. */
class NexWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
    }

    override fun onEnabled(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, NexWidgetProvider::class.java))
        for (id in ids) updateWidget(context, manager, id)
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            try {
                val summary = StorageAnalyzer.summary()
                val percent = if (summary.total > 0) ((summary.used * 100) / summary.total).toInt().coerceIn(0, 100) else 0
                val views = RemoteViews(context.packageName, R.layout.widget_storage)
                views.setTextViewText(R.id.widget_used, "${FileRepository.formatSize(summary.used)} used")
                views.setTextViewText(R.id.widget_free, "$percent% · ${FileRepository.formatSize(summary.free)} free")
                views.setProgressBar(R.id.widget_progress, 100, percent, false)
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val pending = PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, pending)
                manager.updateAppWidget(id, views)
            } catch (_: Exception) {
            }
        }

        fun refreshAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, NexWidgetProvider::class.java))
                for (id in ids) updateWidget(context, manager, id)
            } catch (_: Exception) {
            }
        }
    }
}
