package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.PreferencesRepository
import com.example.domain.ExceptionResolver
import com.example.domain.StreakCalculator
import com.example.ui.screens.HabitAlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object StreakExpiryNotifications {
    const val CHANNEL_ID = "streak_expiry_warnings"
    const val PREVIEW_CHANNEL_ID = "habitgrid_alert_previews"
    const val EXTRA_HABIT_ID = "extra_habit_id"
    const val EXTRA_HABIT_NAME = "extra_habit_name"

    const val PREVIEW_EXPIRY_NOTIFICATION_ID = 90_001
    const val PREVIEW_HABIT_NOTIFICATION_ID = 90_002
    const val PREVIEW_TASK_NOTIFICATION_ID = 90_003

    enum class PreviewPostResult {
        POSTED,
        PERMISSION_DENIED,
        APP_NOTIFICATIONS_DISABLED,
        CHANNEL_DISABLED,
        FAILED
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun areAppNotificationsEnabled(context: Context): Boolean =
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(false)

    fun isPreviewChannelBlocked(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val channel = manager.getNotificationChannel(PREVIEW_CHANNEL_ID) ?: return false
        return channel.importance == NotificationManager.IMPORTANCE_NONE
    }

    fun isPreviewChannelHeadsUp(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return true
        val channel = manager.getNotificationChannel(PREVIEW_CHANNEL_ID) ?: return true
        return channel.importance >= NotificationManager.IMPORTANCE_HIGH
    }

    fun ensureChannel(context: Context) {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Streak Expiry Warnings",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts before a habit's daily streak expires."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun ensurePreviewChannel(context: Context) {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(PREVIEW_CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                PREVIEW_CHANNEL_ID,
                "Alert Previews",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Safe live previews triggered from Settings."
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                enableVibration(true)
                enableLights(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Posts a safe preview notification with a dedicated positive ID and clear [PREVIEW] label.
     * Never links to or modifies any real habit, streak, or task.
     */
    fun postPreviewNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean = postPreviewNotificationDetailed(context, notificationId, title, body) == PreviewPostResult.POSTED

    fun postPreviewNotificationDetailed(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): PreviewPostResult {
        if (!hasNotificationPermission(context)) return PreviewPostResult.PERMISSION_DENIED
        if (!areAppNotificationsEnabled(context)) return PreviewPostResult.APP_NOTIFICATIONS_DISABLED
        ensurePreviewChannel(context)
        if (isPreviewChannelBlocked(context)) return PreviewPostResult.CHANNEL_DISABLED

        val safeId = notificationId.coerceAtLeast(90_000)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            safeId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, PREVIEW_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_habitgrid)
            .setContentTitle("[PREVIEW] $title")
            .setContentText(body)
            .setSubText("Preview")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentIntent)
            .build()

        return runCatching {
            val nm = NotificationManagerCompat.from(context)
            // Cancel any previous preview with the same ID so Android pops a fresh heads-up alert every time
            nm.cancel(safeId)
            nm.notify(safeId, notification)
            PreviewPostResult.POSTED
        }.getOrDefault(PreviewPostResult.FAILED)
    }

    /**
     * Schedules a single 1-hour-before-midnight warning per active habit that currently has
     * an active streak and is still incomplete today. Automatically cancels completed/archived habits.
     */
    fun syncAlarms(
        context: Context,
        habitsWithLogs: List<HabitWithLogs>,
        enabled: Boolean,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList(),
        leadMinutes: Int = ExpiryLeadTime.HOUR_1.minutes,
        globalStyle: AlertDeliveryStyle = AlertDeliveryStyle.NOTIFICATION
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val todayEpoch = today.toEpochDay()
        val safeLeadMinutes = leadMinutes.coerceIn(15, 180)
        val warningTime = today.plusDays(1)
            .atStartOfDay()
            .minusMinutes(safeLeadMinutes.toLong())
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val nowMillis = System.currentTimeMillis()
        val notificationManager = NotificationManagerCompat.from(context)

        for (hwl in habitsWithLogs) {
            val habit = hwl.habit
            val requestCode = (habit.id.toInt() and 0x7FFFFFFF) + 1000
            val pendingIntent = buildPendingIntent(context, habit.id, habit.name, requestCode)

            val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
            val isPaused = habit.isPausedOn(today, globalVacationEnabled, globalVacationSinceEpochDay)
            val isException = ExceptionResolver.isCoveredByException(habit, today, exceptions)
            val isDue = StreakCalculator.isDueToday(
                habit = habit,
                logsByDay = logsMap,
                today = today,
                weekStartDay = weekStartDay,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                exceptions = exceptions
            )
            val isDoneToday = StreakCalculator.isSatisfied(habit, logsMap[todayEpoch])
            val activeStreak = StreakCalculator.calculateCurrentStreakFromLogs(
                habit = habit,
                logsByDay = logsMap,
                today = today,
                weekStartDay = weekStartDay,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                exceptions = exceptions
            )

            val effectiveStyle = resolveEffectiveAlertStyle(globalStyle, habit.reminderStyleOverride)
            val isDoneOrCheckedIn = if (habit.isQuitHabit) {
                StreakCalculator.quitCleanStatusForDay(habit, logsMap[today.toEpochDay()]) != com.example.data.local.QuitCleanStatus.UNLOGGED
            } else {
                isDoneToday
            }
            val shouldSchedule = enabled &&
                !habit.isArchived &&
                !habit.isHidden &&
                effectiveStyle != AlertDeliveryStyle.OFF &&
                !isPaused &&
                !isException &&
                isDue &&
                !isDoneOrCheckedIn &&
                activeStreak > 0 &&
                hasNotificationPermission(context)

            if (!shouldSchedule) {
                runCatching {
                    alarmManager.cancel(pendingIntent)
                    notificationManager.cancel(requestCode)
                }
            } else if (warningTime > nowMillis) {
                runCatching {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        warningTime,
                        pendingIntent
                    )
                }
            }
        }
    }

    fun cancelForHabit(context: Context, habitId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val requestCode = (habitId.toInt() and 0x7FFFFFFF) + 1000
        val pendingIntent = buildPendingIntent(context, habitId, "", requestCode)
        alarmManager.cancel(pendingIntent)
        NotificationManagerCompat.from(context).cancel(requestCode)
    }

    fun cancelAll(context: Context, habitIds: List<Long>) {
        habitIds.forEach { cancelForHabit(context, it) }
    }

    private fun buildPendingIntent(
        context: Context,
        habitId: Long,
        habitName: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, StreakExpiryReceiver::class.java).apply {
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_HABIT_NAME, habitName)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun postWarningNotification(
        context: Context,
        habitId: Long,
        habitName: String,
        isQuitHabit: Boolean = false,
        leadMinutes: Int = ExpiryLeadTime.HOUR_1.minutes,
        alertStyle: AlertDeliveryStyle = AlertDeliveryStyle.NOTIFICATION,
        iconKey: String = "local_fire_department",
        colorArgb: Long = 0xFF2E7D52L,
        streak: Int = 0
    ) {
        if (alertStyle == AlertDeliveryStyle.OFF) return
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val leadLabel = when (leadMinutes) {
            60 -> "1 hour"
            120 -> "2 hours"
            else -> "${leadMinutes.coerceIn(15, 180)} min"
        }

        val useAlarm = alertStyle == AlertDeliveryStyle.ALARM
        val attachFullScreen = useAlarm && HabitReminderScheduler.canUseFullScreenIntent(context)
        val alarmIntent = if (useAlarm) {
            HabitAlarmActivity.createIntent(
                context = context,
                habitId = habitId,
                habitName = habitName,
                iconKey = iconKey,
                colorArgb = colorArgb,
                streak = streak,
                scheduledLabel = "$leadLabel left",
                isPreview = false
            )
        } else null

        val openIntent = alarmIntent ?: Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habitId)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            (habitId.toInt() and 0x7FFFFFFF) + 5000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isQuitHabit) "Check in: $habitName" else "$leadLabel left for $habitName"
        val message = if (isQuitHabit) {
            "$leadLabel left today — check in on your clean streak for $habitName."
        } else {
            "Hey, your streak is about to expire! If you don't complete $habitName in the next $leadLabel, you'll lose your habit and the streak will get destroyed."
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setCategory(if (attachFullScreen) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (attachFullScreen) NotificationCompat.PRIORITY_MAX else if (useAlarm) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(attachFullScreen)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        if (attachFullScreen) {
            builder.setFullScreenIntent(contentIntent, true)
        }

        val notification = builder.build()

        val notificationId = (habitId.toInt() and 0x7FFFFFFF) + 1000
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}

class StreakExpiryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(StreakExpiryNotifications.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0L) return
        val fallbackName = intent.getStringExtra(StreakExpiryNotifications.EXTRA_HABIT_NAME).orEmpty()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context).getPreferences()
                if (!prefs.expiryNotificationsEnabled) return@launch

                val dao = AppDatabase.getInstance(context).habitDao()
                val hwl = dao.getHabitWithLogs(habitId) ?: return@launch
                val globalStyle = AlertDeliveryStyle.fromName(prefs.expiryAlertStyleName)
                val effectiveStyle = resolveEffectiveAlertStyle(globalStyle, hwl.habit.reminderStyleOverride)
                if (hwl.habit.isArchived || hwl.habit.isHidden || effectiveStyle == AlertDeliveryStyle.OFF) {
                    StreakExpiryNotifications.cancelForHabit(context, habitId)
                    return@launch
                }

                val today = LocalDateTime.now().toLocalDate()
                val exceptionsList = dao.getAllExceptions()
                if (prefs.vacationModeEnabled ||
                    hwl.habit.isPausedOn(today, prefs.vacationModeEnabled, prefs.vacationSinceEpochDay) ||
                    ExceptionResolver.isCoveredByException(hwl.habit, today, exceptionsList)
                ) {
                    return@launch
                }
                val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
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
                if (!doneToday && streak > 0) {
                    val habitName = hwl.habit.name.ifBlank { fallbackName }
                    StreakExpiryNotifications.postWarningNotification(
                        context = context,
                        habitId = habitId,
                        habitName = habitName,
                        isQuitHabit = hwl.habit.isQuitHabit,
                        leadMinutes = prefs.expiryLeadMinutes,
                        alertStyle = effectiveStyle,
                        iconKey = hwl.habit.iconKey,
                        colorArgb = hwl.habit.colorArgb,
                        streak = streak
                    )
                    if (effectiveStyle == AlertDeliveryStyle.ALARM && HabitReminderScheduler.canUseFullScreenIntent(context)) {
                        val leadLabel = when (prefs.expiryLeadMinutes) {
                            60 -> "1 hour"
                            120 -> "2 hours"
                            else -> "${prefs.expiryLeadMinutes.coerceIn(15, 180)} min"
                        }
                        runCatching {
                            val launch = HabitAlarmActivity.createIntent(
                                context = context,
                                habitId = habitId,
                                habitName = habitName,
                                iconKey = hwl.habit.iconKey,
                                colorArgb = hwl.habit.colorArgb,
                                streak = streak,
                                scheduledLabel = "$leadLabel left",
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
