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
import com.example.data.local.TaskEntity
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

    fun syncTaskReminder(context: Context, task: TaskEntity) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = buildPendingIntent(context, task.id)
        val isMuted = task.reminderStyleOverride.equals("MUTED", ignoreCase = true)
        val dueDate = task.dueLocalDate()
        val dueMinutes = task.dueMinutes
        val shouldSchedule = !task.isDeleted && !task.isCompleted && !task.isHidden &&
            !isMuted && dueDate != null && dueMinutes != null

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

    fun syncAllTasks(context: Context, tasks: List<TaskEntity>) {
        tasks.forEach { syncTaskReminder(context, it) }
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

    fun postTaskNotification(context: Context, task: TaskEntity) {
        if (!StreakExpiryNotifications.hasNotificationPermission(context)) return
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            requestCodeFor(task.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val subtitle = buildString {
            task.formattedDueTime()?.let { append(it) }
            task.repeatBadgeLabel()?.let { badge ->
                if (isNotEmpty()) append(" · ")
                append("Repeats $badge")
            }
        }.ifBlank { "Scheduled task due now." }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(task.title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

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
                if (task.isDeleted || task.isCompleted || task.isHidden) return@launch
                if (task.reminderStyleOverride.equals("MUTED", ignoreCase = true)) return@launch
                TaskReminderScheduler.postTaskNotification(context, task)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
