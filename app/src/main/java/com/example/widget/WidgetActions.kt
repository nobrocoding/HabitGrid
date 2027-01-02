package com.example.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.example.data.local.TrackingType
import com.example.di.AppContainer
import com.example.domain.StreakCalculator
import com.example.notifications.StreakExpiryNotifications
import java.time.LocalDate

object WidgetActionKeys {
    val HABIT_ID = ActionParameters.Key<Long>("habit_id")
    val TASK_ID = ActionParameters.Key<Long>("task_id")
}

/**
 * 1-tap toggle or increment for a habit directly from any Home Screen Widget.
 * Strictly ignores archived or Private Vault (`isHidden`) habits and refreshes ALL widgets immediately.
 */
class ToggleHabitActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        runCatching {
            val habitId = parameters[WidgetActionKeys.HABIT_ID] ?: return
            performHabitCheckIn(context, habitId, forceIncrement = false)
        }
    }
}

/**
 * Explicit `+` increment action for quantitative/countable habits from Home Screen Widgets.
 */
class IncrementHabitActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        runCatching {
            val habitId = parameters[WidgetActionKeys.HABIT_ID] ?: return
            performHabitCheckIn(context, habitId, forceIncrement = true)
        }
    }
}

/**
 * 1-tap inline task completion toggle directly from Today's Tasks Widget.
 * Strictly ignores deleted or Private Vault (`isHidden`) tasks.
 */
class ToggleTaskActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        runCatching {
            val taskId = parameters[WidgetActionKeys.TASK_ID] ?: return
            val container = AppContainer.get(context)
            val task = container.database.habitDao().getTaskById(taskId)
            if (task == null || task.isDeleted || task.isHidden) {
                WidgetRefreshHelper.refreshAllWidgets(context)
                return
            }
            container.habitRepository.toggleTaskCompleted(taskId)
            WidgetRefreshHelper.refreshAllWidgets(context)
        }
    }
}

internal suspend fun performHabitCheckIn(
    context: Context,
    habitId: Long,
    forceIncrement: Boolean
) {
    runCatching {
        val container = AppContainer.get(context)
        val repo = container.habitRepository
        val habitWithLogs = repo.getHabitWithLogs(habitId) ?: run {
            WidgetRefreshHelper.refreshAllWidgets(context)
            return
        }
        val habit = habitWithLogs.habit
        if (habit.isArchived || habit.isHidden) {
            WidgetRefreshHelper.refreshAllWidgets(context)
            return
        }

        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        if (!forceIncrement && habit.trackingType == TrackingType.BINARY) {
            repo.toggleBinaryDay(habitId, todayEpoch)
        } else if (habit.trackingType == TrackingType.COUNTABLE) {
            repo.incrementDayDecimal(habitId, todayEpoch, delta = habit.effectiveQuickStep())
        } else {
            repo.toggleBinaryDay(habitId, todayEpoch)
        }

        // Sync expiry notification alarm cleanly after widget check-in
        val updated = repo.getHabitWithLogs(habitId)
        val prefs = container.preferencesRepository.getPreferences()
        if (updated != null) {
            val logsMap = StreakCalculator.logEntitiesByEpochDay(updated.logs)
            if (StreakCalculator.isSatisfied(updated.habit, logsMap[todayEpoch])) {
                StreakExpiryNotifications.cancelForHabit(context, habitId)
            } else {
                StreakExpiryNotifications.syncAlarms(
                    context = context,
                    habitsWithLogs = listOf(updated),
                    enabled = prefs.expiryNotificationsEnabled,
                    today = today,
                    weekStartDay = prefs.weekStartDay.dayOfWeek,
                    globalVacationEnabled = prefs.vacationModeEnabled,
                    globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
                    exceptions = repo.getAllExceptions(),
                    leadMinutes = prefs.expiryLeadMinutes,
                    globalStyle = com.example.notifications.AlertDeliveryStyle.fromName(prefs.expiryAlertStyleName)
                )
            }
        }

        WidgetRefreshHelper.refreshAllWidgets(context)
    }
}
