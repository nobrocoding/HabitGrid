package com.example.domain

import com.example.data.local.HabitEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskRepeatType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object TaskRecurrence {
    private val previewDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    /**
     * Computes the next due date strictly after [baseDate] according to [task]'s repeat rule.
     * Respects [TaskEntity.repeatEndEpochDay] and [TaskEntity.repeatMaxOccurrences].
     *
     * Note on `MONTHLY`: gracefully clamps 29th–31st to the target month's last day (e.g., Jan 31 -> Feb 28/29).
     */
    fun computeNextDueDate(
        task: TaskEntity,
        today: LocalDate = LocalDate.now()
    ): LocalDate? {
        val type = task.parsedRepeatType()
        if (type == TaskRepeatType.NONE) return null

        val nextCount = task.repeatOccurrenceCount + 1
        task.repeatMaxOccurrences?.let { maxOcc ->
            if (maxOcc >= 1 && nextCount >= maxOcc) return null
        }

        val originalDue = task.dueLocalDate() ?: today
        val effectiveBase = if (originalDue.isBefore(today)) today else originalDue

        val candidate = when (type) {
            TaskRepeatType.NONE -> return null
            TaskRepeatType.DAILY -> effectiveBase.plusDays(1)
            TaskRepeatType.WEEKDAYS -> {
                var cursor = effectiveBase.plusDays(1)
                while (cursor.dayOfWeek == DayOfWeek.SATURDAY || cursor.dayOfWeek == DayOfWeek.SUNDAY) {
                    cursor = cursor.plusDays(1)
                }
                cursor
            }
            TaskRepeatType.WEEKLY -> {
                val mask = task.repeatDaysMask and HabitEntity.ALL_DAYS_MASK
                if (mask == 0) {
                    effectiveBase.plusWeeks(1)
                } else {
                    var found: LocalDate? = null
                    for (offset in 1L..7L) {
                        val d = effectiveBase.plusDays(offset)
                        if (HabitEntity.isDaySelected(mask, d.dayOfWeek)) {
                            found = d
                            break
                        }
                    }
                    found ?: effectiveBase.plusWeeks(1)
                }
            }
            TaskRepeatType.MONTHLY -> {
                val desiredDay = originalDue.dayOfMonth
                var targetYm = YearMonth.from(effectiveBase).plusMonths(1)
                var date = targetYm.atDay(minOf(desiredDay, targetYm.lengthOfMonth()))
                while (!date.isAfter(effectiveBase)) {
                    targetYm = targetYm.plusMonths(1)
                    date = targetYm.atDay(minOf(desiredDay, targetYm.lengthOfMonth()))
                }
                date
            }
            TaskRepeatType.EVERY_N_DAYS -> {
                val interval = task.repeatInterval.coerceIn(2, 90).toLong()
                effectiveBase.plusDays(interval)
            }
        }

        task.repeatEndEpochDay?.let { endEpoch ->
            if (candidate.toEpochDay() > endEpoch) return null
        }

        return candidate
    }

    /**
     * Builds the uncompleted next occurrence for a repeating task that was just completed.
     * Returns null when the series has reached its end date or max occurrence cap.
     */
    fun buildNextOccurrence(
        completedTask: TaskEntity,
        seriesId: Long,
        today: LocalDate = LocalDate.now()
    ): TaskEntity? {
        val nextDue = computeNextDueDate(completedTask, today) ?: return null
        return TaskEntity(
            id = 0L,
            listId = completedTask.listId,
            title = completedTask.title,
            notes = completedTask.notes,
            dueEpochDay = nextDue.toEpochDay(),
            dueMinutes = completedTask.dueMinutes,
            isPriority = completedTask.isPriority,
            isCompleted = false,
            completedAtMillis = null,
            externalTaskId = null,
            externalListId = completedTask.externalListId,
            updatedAtMillis = System.currentTimeMillis(),
            isDeleted = false,
            isHidden = completedTask.isHidden,
            reminderStyleOverride = completedTask.reminderStyleOverride,
            colorArgb = completedTask.colorArgb,
            repeatType = completedTask.repeatType,
            repeatInterval = completedTask.repeatInterval.coerceIn(1, 90),
            repeatDaysMask = completedTask.repeatDaysMask,
            repeatEndEpochDay = completedTask.repeatEndEpochDay,
            repeatMaxOccurrences = completedTask.repeatMaxOccurrences,
            repeatOccurrenceCount = completedTask.repeatOccurrenceCount + 1,
            repeatSeriesId = seriesId,
            subtasksJson = com.example.data.local.encodeTaskSubtasks(
                completedTask.parsedSubtasks().map { it.copy(isCompleted = false) }
            )
        )
    }

    /**
     * Generates up to [count] upcoming preview dates for the repeat rule editor caption.
     */
    fun previewNextDates(
        task: TaskEntity,
        today: LocalDate = LocalDate.now(),
        count: Int = 3
    ): List<LocalDate> {
        if (!task.isRepeating || count <= 0) return emptyList()
        val dates = mutableListOf<LocalDate>()
        var current = task
        repeat(count) {
            val next = computeNextDueDate(current, today) ?: return dates
            dates.add(next)
            current = current.copy(
                dueEpochDay = next.toEpochDay(),
                repeatOccurrenceCount = current.repeatOccurrenceCount + 1
            )
        }
        return dates
    }

    fun formatNextDatesCaption(
        task: TaskEntity,
        today: LocalDate = LocalDate.now(),
        count: Int = 3
    ): String? {
        val nextDates = previewNextDates(task, today, count)
        if (nextDates.isEmpty()) return null
        return "Next: " + nextDates.joinToString(", ") { it.format(previewDateFormatter) }
    }
}
