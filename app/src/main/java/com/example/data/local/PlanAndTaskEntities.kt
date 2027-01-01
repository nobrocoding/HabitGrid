package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val taskTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

fun formatTaskMinutes(minutesFromMidnight: Int): String {
    val clamped = minutesFromMidnight.coerceIn(0, 23 * 60 + 59)
    return LocalTime.of(clamped / 60, clamped % 60).format(taskTimeFormatter)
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
    val isDeleted: Boolean = false,
    /** When true, excluded from main Tasks views, search, and backups show it as hidden. */
    val isHidden: Boolean = false,
    /** Per-item reminder override: DEFAULT, NOTIFICATION, ALARM, or MUTED. */
    val reminderStyleOverride: String = "DEFAULT",
    /** Optional per-task accent color (ARGB). Null uses active theme default. */
    val colorArgb: Long? = null
) {
    fun dueLocalDate(): LocalDate? = dueEpochDay?.let { LocalDate.ofEpochDay(it) }

    fun formattedDueTime(): String? = dueMinutes?.let { formatTaskMinutes(it) }
}
