package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val taskSubtaskJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class TaskSubtask(
    val id: String,
    val title: String,
    val isCompleted: Boolean = false
)

fun encodeTaskSubtasks(subtasks: List<TaskSubtask>): String =
    if (subtasks.isEmpty()) "[]" else runCatching {
        taskSubtaskJson.encodeToString(subtasks)
    }.getOrDefault("[]")

fun decodeTaskSubtasks(raw: String?): List<TaskSubtask> {
    if (raw.isNullOrBlank() || raw == "[]") return emptyList()
    return runCatching {
        taskSubtaskJson.decodeFromString<List<TaskSubtask>>(raw)
    }.getOrDefault(emptyList())
}

@Serializable
enum class TaskRepeatType(val label: String, val shortLabel: String) {
    NONE("Does not repeat", ""),
    DAILY("Daily", "Daily"),
    WEEKDAYS("Weekdays (Mon–Fri)", "Weekdays"),
    WEEKLY("Weekly", "Weekly"),
    MONTHLY("Monthly", "Monthly"),
    EVERY_N_DAYS("Every N Days", "Interval");

    companion object {
        fun fromName(name: String?): TaskRepeatType =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: NONE
    }
}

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
    val colorArgb: Long? = null,
    /** Repeat rule: NONE, DAILY, WEEKDAYS, WEEKLY, MONTHLY, or EVERY_N_DAYS. */
    val repeatType: String = TaskRepeatType.NONE.name,
    /** Step size for EVERY_N_DAYS (range 2..90) or default 1. */
    val repeatInterval: Int = 1,
    /** 7-bit mask (bit 0 = MONDAY .. bit 6 = SUNDAY) for WEEKLY multi-day repeat rules. */
    val repeatDaysMask: Int = 0,
    /** Optional inclusive end date (epoch day); null = repeat forever. */
    val repeatEndEpochDay: Long? = null,
    /** Optional maximum number of occurrences in the series; null = unlimited. */
    val repeatMaxOccurrences: Int? = null,
    /** Zero-based occurrence index / count completed in this repeating series. */
    val repeatOccurrenceCount: Int = 0,
    /** Links occurrences generated in the same repeating task series for safe undo. */
    val repeatSeriesId: Long? = null,
    /** JSON-encoded list of follow-up [TaskSubtask] items required to complete this task. */
    val subtasksJson: String = "[]"
) {
    fun dueLocalDate(): LocalDate? = dueEpochDay?.let { LocalDate.ofEpochDay(it) }

    fun formattedDueTime(): String? = dueMinutes?.let { formatTaskMinutes(it) }

    fun parsedRepeatType(): TaskRepeatType = TaskRepeatType.fromName(repeatType)

    fun parsedSubtasks(): List<TaskSubtask> = decodeTaskSubtasks(subtasksJson)

    val hasSubtasks: Boolean
        get() = parsedSubtasks().isNotEmpty()

    val completedSubtaskCount: Int
        get() = parsedSubtasks().count { it.isCompleted }

    val remainingSubtaskCount: Int
        get() = parsedSubtasks().count { !it.isCompleted }

    val allSubtasksCompleted: Boolean
        get() {
            val list = parsedSubtasks()
            return list.isEmpty() || list.all { it.isCompleted }
        }

    val isRepeating: Boolean
        get() = parsedRepeatType() != TaskRepeatType.NONE

    fun repeatBadgeLabel(weekStartDay: DayOfWeek = DayOfWeek.MONDAY): String? {
        return when (parsedRepeatType()) {
            TaskRepeatType.NONE -> null
            TaskRepeatType.DAILY -> "Daily"
            TaskRepeatType.WEEKDAYS -> "Weekdays"
            TaskRepeatType.MONTHLY -> "Monthly"
            TaskRepeatType.EVERY_N_DAYS -> "Every ${repeatInterval.coerceIn(2, 90)}d"
            TaskRepeatType.WEEKLY -> {
                val masked = repeatDaysMask and HabitEntity.ALL_DAYS_MASK
                when {
                    masked == 0 -> "Weekly"
                    masked == HabitEntity.ALL_DAYS_MASK -> "Daily"
                    masked == HabitEntity.WEEKDAYS_MASK -> "Weekdays"
                    masked == HabitEntity.WEEKENDS_MASK -> "Weekends"
                    else -> {
                        val ordered = List(7) { offset -> weekStartDay.plus(offset.toLong()) }
                        val selected = ordered.filter { HabitEntity.isDaySelected(masked, it) }
                        if (selected.isEmpty()) "Weekly"
                        else selected.joinToString("·") { dow ->
                            when (dow) {
                                DayOfWeek.MONDAY -> "M"
                                DayOfWeek.TUESDAY -> "T"
                                DayOfWeek.WEDNESDAY -> "W"
                                DayOfWeek.THURSDAY -> "Th"
                                DayOfWeek.FRIDAY -> "F"
                                DayOfWeek.SATURDAY -> "Sa"
                                DayOfWeek.SUNDAY -> "Su"
                            }
                        }
                    }
                }
            }
        }
    }
}
