package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll

data class PlacedWidgetInfo(
    val appWidgetId: Int,
    val kind: WidgetKind
)

/**
 * Central coordinator for refreshing, querying, and configuring all Material 3 Expressive
 * HabitGrid Home Screen Widgets safely inside `runCatching`.
 */
object WidgetRefreshHelper {

    private val receiverMap: Map<WidgetKind, Class<*>> = mapOf(
        WidgetKind.HABIT_FOCUS to HabitWidgetReceiver::class.java,
        WidgetKind.TODAY_PROGRESS to TodayProgressWidgetReceiver::class.java,
        WidgetKind.CONTRIBUTION_HEATMAP to ContributionHeatmapWidgetReceiver::class.java,
        WidgetKind.TODAY_HABITS_STACK to TodayHabitsStackWidgetReceiver::class.java,
        WidgetKind.TODAY_TASKS_STACK to TodayTasksStackWidgetReceiver::class.java,
        WidgetKind.SINGLE_HABIT_GITHUB_HEATMAP to SingleHabitGithubHeatmapWidgetReceiver::class.java
    )

    fun widgetFor(kind: WidgetKind): GlanceAppWidget = when (kind) {
        WidgetKind.HABIT_FOCUS -> HabitFocusWidget()
        WidgetKind.TODAY_PROGRESS -> TodayProgressWidget()
        WidgetKind.CONTRIBUTION_HEATMAP -> ContributionHeatmapWidget()
        WidgetKind.TODAY_HABITS_STACK -> TodayHabitsStackWidget()
        WidgetKind.TODAY_TASKS_STACK -> TodayTasksStackWidget()
        WidgetKind.SINGLE_HABIT_GITHUB_HEATMAP -> SingleHabitGithubHeatmapWidget()
    }

    fun widgetKindFor(context: Context, appWidgetId: Int): WidgetKind {
        return runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val providerClass = manager?.getAppWidgetInfo(appWidgetId)?.provider?.className
            receiverMap.entries.firstOrNull { (_, cls) -> cls.name == providerClass }?.key
                ?: WidgetKind.HABIT_FOCUS
        }.getOrDefault(WidgetKind.HABIT_FOCUS)
    }

    fun allPlacedWidgets(context: Context): List<PlacedWidgetInfo> {
        return runCatching {
            val manager = AppWidgetManager.getInstance(context) ?: return@runCatching emptyList()
            receiverMap.flatMap { (kind, cls) ->
                manager.getAppWidgetIds(ComponentName(context, cls))
                    .map { id -> PlacedWidgetInfo(appWidgetId = id, kind = kind) }
            }
        }.getOrDefault(emptyList())
    }

    fun hasAnyPlacedWidgets(context: Context): Boolean = allPlacedWidgets(context).isNotEmpty()

    suspend fun updateWidgetById(context: Context, appWidgetId: Int) {
        runCatching {
            val kind = widgetKindFor(context, appWidgetId)
            val manager = GlanceAppWidgetManager(context)
            val glanceId = manager.getGlanceIdBy(appWidgetId)
            widgetFor(kind).update(context, glanceId)
            WidgetMidnightScheduler.scheduleNextMidnight(context)
        }
    }

    suspend fun refreshAllWidgets(context: Context) {
        runCatching { HabitFocusWidget().updateAll(context) }
        runCatching { TodayProgressWidget().updateAll(context) }
        runCatching { ContributionHeatmapWidget().updateAll(context) }
        runCatching { TodayHabitsStackWidget().updateAll(context) }
        runCatching { TodayTasksStackWidget().updateAll(context) }
        runCatching { SingleHabitGithubHeatmapWidget().updateAll(context) }
        runCatching {
            if (hasAnyPlacedWidgets(context)) {
                WidgetMidnightScheduler.scheduleNextMidnight(context)
            }
        }
    }
}
