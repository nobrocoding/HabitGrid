package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScheduleType
import com.example.domain.ExceptionResolver
import com.example.domain.StreakCalculator
import com.example.ui.screens.HabitAlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object HabitReminderScheduler {
    const val CHANNEL_ID = "habit_scheduled_alarms"
    const val EXTRA_HABIT_ID = "extra_alarm_habit_id"
    const val EXTRA_IS_SNOOZE = "extra_alarm_is_snooze"
    private const val REQUEST_BASE = 20_000
    private const val SNOOZE_REQUEST_BASE = 40_000

    fun ensureChannel(context: Context) {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Scheduled Habit Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen timely alarms for scheduled habits."
                setSound(null, null) // Sound is handled dynamically by HabitAlarmActivity based on ringer mode.
                enableVibration(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    /** Pure calculation for unit testing: returns the next scheduled trigger epoch millis. */
    fun computeNextTriggerEpochMillis(
        habit: HabitEntity,
        now: ZonedDateTime = ZonedDateTime.now(),
        skipTodayIfQuotaMet: Boolean = false
    ): Long? {
        val hour = habit.scheduledHour ?: return null
        val minute = habit.scheduledMinute ?: return null
        if (habit.scheduledDaysMask == 0 &&
            (habit.scheduleType == ScheduleType.DAILY || habit.scheduleType == ScheduleType.SPECIFIC_DAYS)
        ) return null

        val targetTime = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        val maxSearchDays = if (habit.scheduleType == ScheduleType.INTERVAL) {
            (habit.scheduleTargetCount.coerceIn(2, 90) + 2).toLong()
        } else 14L
        val startOffset = if (skipTodayIfQuotaMet) 1L else 0L
        for (dayOffset in startOffset..maxSearchDays) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset)
            val scheduled = when (habit.scheduleType) {
                ScheduleType.DAILY -> habit.isScheduledOnDay(candidateDate.dayOfWeek)
                else -> habit.isScheduledOnDate(candidateDate)
            }
            if (!scheduled) continue
            val candidate = ZonedDateTime.of(candidateDate, targetTime, now.zone)
            if (candidate.isAfter(now)) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun syncHabitReminders(
        context: Context,
        habitsWithLogs: List<HabitWithLogs>,
        globalVacationEnabled: Boolean = false,
        weekStartDay: java.time.DayOfWeek = java.time.DayOfWeek.MONDAY,
        globalStyle: AlertDeliveryStyle = AlertDeliveryStyle.ALARM
    ) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()

        for (hwl in habitsWithLogs) {
            val habit = hwl.habit
            val reqCode = REQUEST_BASE + (habit.id.toInt() and 0x7FFF)
            val pi = buildBroadcastPendingIntent(context, habit.id, isSnooze = false, reqCode)

            val isPaused = habit.isCurrentlyPaused(today, globalVacationEnabled)
            val effectiveStyle = resolveEffectiveAlertStyle(globalStyle, habit.reminderStyleOverride)
            val shouldSchedule = !habit.isArchived && !habit.isHidden &&
                effectiveStyle != AlertDeliveryStyle.OFF &&
                !isPaused && habit.reminderEnabled && habit.hasScheduledTime
            if (!shouldSchedule) {
                alarmManager.cancel(pi)
                NotificationManagerCompat.from(context).cancel(reqCode)
                continue
            }

            val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
            val quotaAlreadyMetToday = (habit.scheduleType == ScheduleType.TIMES_PER_WEEK ||
                habit.scheduleType == ScheduleType.TIMES_PER_MONTH) &&
                !StreakCalculator.isDueToday(
                    habit = habit,
                    logsByDay = logsMap,
                    today = today,
                    weekStartDay = weekStartDay,
                    globalVacationEnabled = globalVacationEnabled
                )
            val nextTrigger = computeNextTriggerEpochMillis(habit, now, skipTodayIfQuotaMet = quotaAlreadyMetToday) ?: continue
            scheduleAlarm(alarmManager, nextTrigger, pi)
        }
    }

    fun scheduleSnooze(context: Context, habitId: Long, delayMinutes: Int) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = System.currentTimeMillis() + (delayMinutes.coerceAtLeast(1) * 60_000L)
        val reqCode = SNOOZE_REQUEST_BASE + (habitId.toInt() and 0x7FFF)
        val pi = buildBroadcastPendingIntent(context, habitId, isSnooze = true, reqCode)
        scheduleAlarm(alarmManager, triggerAt, pi)
    }

    fun cancelReminder(context: Context, habitId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val basePi = buildBroadcastPendingIntent(context, habitId, isSnooze = false, REQUEST_BASE + (habitId.toInt() and 0x7FFF))
        val snoozePi = buildBroadcastPendingIntent(context, habitId, isSnooze = true, SNOOZE_REQUEST_BASE + (habitId.toInt() and 0x7FFF))
        alarmManager.cancel(basePi)
        alarmManager.cancel(snoozePi)
        NotificationManagerCompat.from(context).cancel(REQUEST_BASE + (habitId.toInt() and 0x7FFF))
    }

    private fun scheduleAlarm(alarmManager: AlarmManager, triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }
    }

    private fun buildBroadcastPendingIntent(
        context: Context,
        habitId: Long,
        isSnooze: Boolean,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, HabitAlarmReceiver::class.java).apply {
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun canUseFullScreenIntent(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            (context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true)
    }

    fun postFullScreenAlarmNotification(
        context: Context,
        habit: HabitEntity,
        currentStreak: Int,
        useFullScreenAlarm: Boolean = true
    ) {
        ensureChannel(context)
        val alarmIntent = HabitAlarmActivity.createIntent(
            context = context,
            habitId = habit.id,
            habitName = habit.name,
            iconKey = habit.iconKey,
            colorArgb = habit.colorArgb,
            streak = currentStreak,
            scheduledLabel = habit.formattedScheduledTime() ?: "Reminder",
            isPreview = false
        )
        val fullScreenPi = PendingIntent.getActivity(
            context,
            REQUEST_BASE + (habit.id.toInt() and 0x7FFF),
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val attachFullScreen = useFullScreenAlarm && canUseFullScreenIntent(context)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(habit.name)
            .setContentText(
                when {
                    habit.isQuitHabit && currentStreak > 0 -> "Check in on your $currentStreak-day clean streak."
                    habit.isQuitHabit -> "Check in on your clean streak today."
                    currentStreak > 0 -> "Time to keep your $currentStreak-day streak alive!"
                    else -> "Time for your scheduled habit."
                }
            )
            .setCategory(if (attachFullScreen) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (attachFullScreen) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(attachFullScreen)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPi)

        if (attachFullScreen) {
            builder.setFullScreenIntent(fullScreenPi, true)
        }

        val notification = builder.build()

        runCatching {
            if (StreakExpiryNotifications.hasNotificationPermission(context)) {
                NotificationManagerCompat.from(context).notify(
                    REQUEST_BASE + (habit.id.toInt() and 0x7FFF),
                    notification
                )
            }
        }
    }

    fun dismissNotification(context: Context, habitId: Long) {
        if (habitId <= 0L) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(REQUEST_BASE + (habitId.toInt() and 0x7FFF))
        }
    }
}

class HabitAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(HabitReminderScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0L) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getInstance(context).habitDao()
                val hwl = dao.getHabitWithLogs(habitId) ?: return@launch
                val prefs = PreferencesRepository(context).getPreferences()
                val globalStyle = AlertDeliveryStyle.fromName(prefs.habitReminderStyleName)
                val effectiveStyle = resolveEffectiveAlertStyle(globalStyle, hwl.habit.reminderStyleOverride)
                if (hwl.habit.isArchived || hwl.habit.isHidden || effectiveStyle == AlertDeliveryStyle.OFF) {
                    HabitReminderScheduler.cancelReminder(context, habitId)
                    return@launch
                }

                val today = LocalDate.now()
                val exceptionsList = dao.getAllExceptions()
                val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)

                // Re-schedule next eligible alarm automatically (even if today is covered by an exception)
                HabitReminderScheduler.syncHabitReminders(
                    context = context,
                    habitsWithLogs = listOf(hwl),
                    globalVacationEnabled = prefs.vacationModeEnabled,
                    weekStartDay = prefs.weekStartDay.dayOfWeek,
                    globalStyle = globalStyle
                )

                if (hwl.habit.isPausedOn(today, prefs.vacationModeEnabled, prefs.vacationSinceEpochDay) ||
                    ExceptionResolver.isCoveredByException(hwl.habit, today, exceptionsList)
                ) {
                    return@launch
                }
                val isDue = StreakCalculator.isDueToday(
                    habit = hwl.habit,
                    logsByDay = logsMap,
                    today = today,
                    weekStartDay = prefs.weekStartDay.dayOfWeek,
                    globalVacationEnabled = prefs.vacationModeEnabled,
                    globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
                    exceptions = exceptionsList
                )
                if (!isDue) return@launch

                val todayLog = logsMap[today.toEpochDay()]
                val doneToday = if (hwl.habit.isQuitHabit) {
                    StreakCalculator.quitCleanStatusForDay(hwl.habit, todayLog) != com.example.data.local.QuitCleanStatus.UNLOGGED
                } else {
                    StreakCalculator.isSatisfied(hwl.habit, todayLog)
                }
                val streak = StreakCalculator.calculateCurrentStreakFromLogs(
                    habit = hwl.habit,
                    logsByDay = logsMap,
                    today = today,
                    weekStartDay = prefs.weekStartDay.dayOfWeek,
                    globalVacationEnabled = prefs.vacationModeEnabled,
                    globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
                    exceptions = exceptionsList
                )

                if (!doneToday) {
                    val useAlarm = effectiveStyle == AlertDeliveryStyle.ALARM
                    HabitReminderScheduler.postFullScreenAlarmNotification(
                        context = context,
                        habit = hwl.habit,
                        currentStreak = streak,
                        useFullScreenAlarm = useAlarm
                    )
                    // Attempt direct launch only for ALARM style when full-screen intent is permitted
                    if (useAlarm && HabitReminderScheduler.canUseFullScreenIntent(context)) {
                        runCatching {
                            val launch = HabitAlarmActivity.createIntent(
                                context = context,
                                habitId = hwl.habit.id,
                                habitName = hwl.habit.name,
                                iconKey = hwl.habit.iconKey,
                                colorArgb = hwl.habit.colorArgb,
                                streak = streak,
                                scheduledLabel = hwl.habit.formattedScheduledTime() ?: "Now",
                                isPreview = false
                            )
                            context.startActivity(launch)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
