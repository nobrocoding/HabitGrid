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
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.TaskEntity
import com.example.ui.screens.HabitAlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object TaskReminderScheduler {
    const val CHANNEL_ID = "task_reminders"
    const val EXTRA_TASK_ID = "extra_task_reminder_id"
    private const val REQUEST_BASE = 60_000

    fun ensureChannel(context: Context) {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Task Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Timely reminders for scheduled and repeating tasks."
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun requestCodeFor(taskId: Long): Int = REQUEST_BASE + (taskId.toInt() and 0x7FFF)

    fun syncTaskReminder(
        context: Context,
        task: TaskEntity,
        globalStyle: AlertDeliveryStyle = AlertDeliveryStyle.NOTIFICATION
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = buildPendingIntent(context, task.id)
        val effectiveStyle = resolveEffectiveAlertStyle(globalStyle, task.reminderStyleOverride)
        val dueDate = task.dueLocalDate()
        val dueMinutes = task.dueMinutes
        val shouldSchedule = !task.isDeleted && !task.isCompleted && !task.isHidden &&
            effectiveStyle != AlertDeliveryStyle.OFF && dueDate != null && dueMinutes != null

        if (!shouldSchedule) {
            runCatching {
                alarmManager.cancel(pi)
                NotificationManagerCompat.from(context).cancel(requestCodeFor(task.id))
            }
            return
        }

        val clampedMins = dueMinutes.coerceIn(0, 23 * 60 + 59)
        val triggerDateTime = ZonedDateTime.of(
            dueDate,
            LocalTime.of(clampedMins / 60, clampedMins % 60),
            ZoneId.systemDefault()
        )
        val triggerMillis = triggerDateTime.toInstant().toEpochMilli()
        if (triggerMillis <= System.currentTimeMillis()) {
            runCatching { alarmManager.cancel(pi) }
            return
        }

        ensureChannel(context)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        }
    }

    fun cancelTaskReminder(context: Context, taskId: Long) {
        if (taskId <= 0L) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = buildPendingIntent(context, taskId)
        runCatching {
            alarmManager.cancel(pi)
            NotificationManagerCompat.from(context).cancel(requestCodeFor(taskId))
        }
    }

    fun syncAllTasks(
        context: Context,
        tasks: List<TaskEntity>,
        globalStyle: AlertDeliveryStyle = AlertDeliveryStyle.NOTIFICATION
    ) {
        tasks.forEach { syncTaskReminder(context, it, globalStyle) }
    }

    private fun buildPendingIntent(context: Context, taskId: Long): PendingIntent {
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun postTaskNotification(
        context: Context,
        task: TaskEntity,
        alertStyle: AlertDeliveryStyle = AlertDeliveryStyle.NOTIFICATION
    ) {
        if (alertStyle == AlertDeliveryStyle.OFF) return
        if (!StreakExpiryNotifications.hasNotificationPermission(context)) return
        ensureChannel(context)
        val subtitle = buildString {
            task.formattedDueTime()?.let { append(it) }
            task.repeatBadgeLabel()?.let { badge ->
                if (isNotEmpty()) append(" · ")
                append("Repeats $badge")
            }
        }.ifBlank { "Scheduled task due now." }

        val useAlarm = alertStyle == AlertDeliveryStyle.ALARM
        val attachFullScreen = useAlarm && HabitReminderScheduler.canUseFullScreenIntent(context)
        val openIntent = if (useAlarm) {
            HabitAlarmActivity.createIntent(
                context = context,
                habitId = 0L,
                habitName = task.title,
                iconKey = "task_alt",
                colorArgb = 0xFF2E7D52L,
                streak = 0,
                scheduledLabel = subtitle,
                isPreview = false
            )
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        }
        val contentPi = PendingIntent.getActivity(
            context,
            requestCodeFor(task.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(task.title)
            .setContentText(subtitle)
            .setPriority(if (attachFullScreen) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (attachFullScreen) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setOngoing(attachFullScreen)
            .setAutoCancel(true)
            .setContentIntent(contentPi)

        if (attachFullScreen) {
            builder.setFullScreenIntent(contentPi, true)
        }

        val notification = builder.build()

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCodeFor(task.id), notification)
        }
    }
}

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(TaskReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getInstance(context).habitDao()
                val task = dao.getTaskById(taskId) ?: return@launch
                if (task.isDeleted || task.isCompleted || task.isHidden) {
                    TaskReminderScheduler.cancelTaskReminder(context, taskId)
                    return@launch
                }
                val prefs = PreferencesRepository(context).getPreferences()
                val effectiveStyle = resolveEffectiveAlertStyle(
                    AlertDeliveryStyle.fromName(prefs.taskReminderStyleName),
                    task.reminderStyleOverride
                )
                if (effectiveStyle == AlertDeliveryStyle.OFF) {
                    TaskReminderScheduler.cancelTaskReminder(context, taskId)
                    return@launch
                }
                TaskReminderScheduler.postTaskNotification(context, task, effectiveStyle)
                if (effectiveStyle == AlertDeliveryStyle.ALARM && HabitReminderScheduler.canUseFullScreenIntent(context)) {
                    val subtitle = buildString {
                        task.formattedDueTime()?.let { append(it) }
                        task.repeatBadgeLabel()?.let { badge ->
                            if (isNotEmpty()) append(" · ")
                            append("Repeats $badge")
                        }
                    }.ifBlank { "Scheduled task due now." }
                    runCatching {
                        val launch = HabitAlarmActivity.createIntent(
                            context = context,
                            habitId = 0L,
                            habitName = task.title,
                            iconKey = "task_alt",
                            colorArgb = 0xFF2E7D52L,
                            streak = 0,
                            scheduledLabel = subtitle,
                            isPreview = false
                        )
                        context.startActivity(launch)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
