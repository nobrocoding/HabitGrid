package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val planTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

@Entity(tableName = "plan_blocks")
data class PlanBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val epochDay: Long,
    /** Minutes since local midnight (0..1439). E.g. 540 = 9:00 AM. */
    val startMinutes: Int,
    /** Duration in minutes (15..720). */
    val durationMinutes: Int = 30,
    val colorArgb: Long = 0xFF3B82F6L,
    val iconKey: String = "schedule",
    val isCompleted: Boolean = false,
    val isWindDown: Boolean = false,
    val sourceHabitId: Long? = null,
    val sourceTaskId: Long? = null,
    val externalCalendarId: String? = null,
    val externalEventId: String? = null,
    val isReadOnly: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val endMinutes: Int
        get() = (startMinutes + durationMinutes.coerceAtLeast(15)).coerceAtMost(24 * 60)

    val isExternalCalendarEvent: Boolean
        get() = !externalEventId.isNullOrBlank()

    fun formattedStart(): String = formatMinutes(startMinutes)
    fun formattedEnd(): String = formatMinutes(endMinutes)
    fun formattedRange(): String = "${formattedStart()} – ${formattedEnd()}"

    fun formattedDuration(): String {
        val d = durationMinutes.coerceAtLeast(1)
        val h = d / 60
        val m = d % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "$m min"
        }
    }

    companion object {
        fun formatMinutes(minutesFromMidnight: Int): String {
            val clamped = minutesFromMidnight.coerceIn(0, 23 * 60 + 59)
            return LocalTime.of(clamped / 60, clamped % 60).format(planTimeFormatter)
        }
    }
}

@Entity(tableName = "task_lists")
data class TaskListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorArgb: Long = 0xFF2E7D52L,
    val externalListId: String? = null,
    val isDefault: Boolean = false,
    val isSyncEnabled: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val listId: Long = 1L,
    val title: String,
    val notes: String = "",
    /** Null means "Anytime" (unscheduled backlog). */
    val dueEpochDay: Long? = null,
    /** Optional due time as minutes since midnight (0..1439). */
    val dueMinutes: Int? = null,
    val isPriority: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val externalTaskId: String? = null,
    val externalListId: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    /** Soft-delete tombstone for conflict-free two-way sync merging. */
    val isDeleted: Boolean = false
) {
    fun dueLocalDate(): LocalDate? = dueEpochDay?.let { LocalDate.ofEpochDay(it) }

    fun formattedDueTime(): String? = dueMinutes?.let { PlanBlockEntity.formatMinutes(it) }
}
