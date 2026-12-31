package com.example.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class HeatmapWeek(
    val weekIndex: Int,
    val startEpochDay: Long,
    val monthLabel: String?
)

data class HeatmapGridData(
    val weeks: List<HeatmapWeek>,
    val todayEpochDay: Long,
    val firstEpochDay: Long,
    val weekStartDay: DayOfWeek = DayOfWeek.MONDAY
) {
    fun epochDayAt(weekIndex: Int, dayOfWeekIndex: Int): Long {
        return weeks[weekIndex].startEpochDay + dayOfWeekIndex.toLong()
    }
}

object HeatmapGridBuilder {

    fun weekdaySequence(weekStartDay: DayOfWeek): List<DayOfWeek> =
        List(7) { offset -> weekStartDay.plus(offset.toLong()) }

    fun orderedWeekdayInitials(
        weekStartDay: DayOfWeek,
        locale: Locale = Locale.getDefault()
    ): List<String> = weekdaySequence(weekStartDay).map {
        it.getDisplayName(TextStyle.NARROW, locale)
    }

    /**
     * Builds a grid of [weekCount] columns aligned to [weekStartDay] ending with the week containing [today].
     */
    fun build(
        weekCount: Int,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        locale: Locale = Locale.getDefault()
    ): HeatmapGridData {
        val safeWeeks = weekCount.coerceAtLeast(1)
        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(weekStartDay))
        val firstWeekStart = currentWeekStart.minusWeeks((safeWeeks - 1).toLong())

        var lastMonthValue = -1
        val weeks = List(safeWeeks) { index ->
            val start = firstWeekStart.plusWeeks(index.toLong())
            val month = start.month
            val showLabel = month.value != lastMonthValue && (index > 0 || start.dayOfMonth <= 14)
            val label = if (showLabel) {
                lastMonthValue = month.value
                month.getDisplayName(TextStyle.SHORT, locale)
            } else {
                null
            }
            HeatmapWeek(
                weekIndex = index,
                startEpochDay = start.toEpochDay(),
                monthLabel = label
            )
        }

        return HeatmapGridData(
            weeks = weeks,
            todayEpochDay = today.toEpochDay(),
            firstEpochDay = firstWeekStart.toEpochDay(),
            weekStartDay = weekStartDay
        )
    }
}
