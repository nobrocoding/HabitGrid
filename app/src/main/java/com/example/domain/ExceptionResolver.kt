package com.example.domain

import com.example.data.local.ExceptionTag
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExceptionResolver {
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val yearDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    /**
     * Returns the most specific (habit-targeted first) and most recently created exception
     * covering [habitId] on [epochDay], or null if none applies.
     */
    fun activeExceptionForHabit(
        habitId: Long,
        epochDay: Long,
        exceptions: List<HabitExceptionEntity>
    ): HabitExceptionEntity? {
        if (exceptions.isEmpty()) return null
        var best: HabitExceptionEntity? = null
        for (ex in exceptions) {
            if (!ex.coversEpochDay(epochDay) || !ex.appliesToHabit(habitId)) continue
            if (best == null) {
                best = ex
            } else {
                val exSpecific = !ex.appliesToAllActive
                val bestSpecific = !best.appliesToAllActive
                if (exSpecific && !bestSpecific) {
                    best = ex
                } else if (exSpecific == bestSpecific && ex.createdAtMillis >= best.createdAtMillis) {
                    best = ex
                }
            }
        }
        return best
    }

    fun activeExceptionForHabit(
        habit: HabitEntity,
        date: LocalDate,
        exceptions: List<HabitExceptionEntity>
    ): HabitExceptionEntity? {
        if (habit.isArchived) return null
        return activeExceptionForHabit(habit.id, date.toEpochDay(), exceptions)
    }

    fun isCoveredByException(
        habit: HabitEntity,
        date: LocalDate,
        exceptions: List<HabitExceptionEntity>
    ): Boolean = activeExceptionForHabit(habit, date, exceptions) != null

    fun findSickTodayException(
        exceptions: List<HabitExceptionEntity>,
        today: LocalDate = LocalDate.now()
    ): HabitExceptionEntity? {
        val todayEpoch = today.toEpochDay()
        return exceptions.firstOrNull { ex ->
            ex.parsedTag() == ExceptionTag.SICK &&
                ex.appliesToAllActive &&
                ex.startEpochDay == todayEpoch &&
                ex.endEpochDay == todayEpoch
        }
    }

    fun isSickToday(
        exceptions: List<HabitExceptionEntity>,
        today: LocalDate = LocalDate.now()
    ): Boolean = findSickTodayException(exceptions, today) != null

    fun buildHabitIdsCsv(ids: Set<Long>): String {
        if (ids.isEmpty()) return ""
        return ids.sorted().joinToString(",")
    }

    fun formatDateRange(startEpochDay: Long, endEpochDay: Long, today: LocalDate = LocalDate.now()): String {
        val start = LocalDate.ofEpochDay(minOf(startEpochDay, endEpochDay))
        val end = LocalDate.ofEpochDay(maxOf(startEpochDay, endEpochDay))
        val startFmt = if (start.year == today.year) shortDateFormatter else yearDateFormatter
        val endFmt = if (end.year == today.year) shortDateFormatter else yearDateFormatter
        return if (start == end) {
            if (start == today) "Today (${start.format(shortDateFormatter)})"
            else start.format(startFmt)
        } else {
            "${start.format(startFmt)} – ${end.format(endFmt)}"
        }
    }

    fun scopeLabel(exception: HabitExceptionEntity, habitNamesById: Map<Long, String>): String {
        if (exception.appliesToAllActive) return "All active habits"
        val ids = exception.targetHabitIds()
        if (ids.isEmpty()) return "No habits selected"
        if (ids.size == 1) {
            val name = habitNamesById[ids.first()]
            return if (!name.isNullOrBlank()) name else "1 habit"
        }
        return "${ids.size} habits"
    }
}
