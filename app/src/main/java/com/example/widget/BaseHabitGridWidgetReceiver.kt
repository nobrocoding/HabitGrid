package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Shared receiver base class ensuring per-widget DataStore cleanup and accurate
 * midnight rollover scheduling across all 6 HabitGrid widget types.
 */
abstract class BaseHabitGridWidgetReceiver : GlanceAppWidgetReceiver() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetMidnightScheduler.scheduleNextMidnight(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetMidnightScheduler.scheduleNextMidnight(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pending = goAsync()
        val prefs = PreferencesRepository(context)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    appWidgetIds.forEach { widgetId ->
                        prefs.removeWidgetHabitId(widgetId)
                    }
                    if (!WidgetRefreshHelper.hasAnyPlacedWidgets(context)) {
                        WidgetMidnightScheduler.cancel(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!WidgetRefreshHelper.hasAnyPlacedWidgets(context)) {
            WidgetMidnightScheduler.cancel(context)
        }
    }
}
