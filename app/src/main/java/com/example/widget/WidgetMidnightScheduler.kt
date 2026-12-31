package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps all placed HabitGrid home screen widgets accurate across midnight rollovers
 * so the "today" outline advances and empty/future tiles refresh automatically.
 */
object WidgetMidnightScheduler {

    private const val REQUEST_CODE = 9410
    const val ACTION_MIDNIGHT_REFRESH = "com.example.widget.ACTION_MIDNIGHT_REFRESH"

    fun hasPlacedWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        val ids = manager.getAppWidgetIds(ComponentName(context, HabitWidgetReceiver::class.java))
        return ids.isNotEmpty()
    }

    fun scheduleNextMidnight(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildPendingIntent(context)

        // Trigger 2 seconds after local midnight so LocalDate.now() has safely rolled over.
        val triggerAtMillis = LocalDate.now()
            .plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() + 2_000L

        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MidnightWidgetRefreshReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class MidnightWidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val shouldRefresh = action == WidgetMidnightScheduler.ACTION_MIDNIGHT_REFRESH ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        if (!shouldRefresh) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Always run silent midnight plain-text daily history catch-up locally.
                com.example.data.local.DailyHistoryLogger.catchUpFinishedDays(context)

                if (WidgetMidnightScheduler.hasPlacedWidgets(context)) {
                    HabitHeatmapWidget.updateAll(context)
                }
                com.example.tile.HabitQuickTileService.requestRefresh(context)
                WidgetMidnightScheduler.scheduleNextMidnight(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
