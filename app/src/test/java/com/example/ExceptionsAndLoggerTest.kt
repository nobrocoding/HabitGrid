package com.example

import com.example.data.local.DailyHistoryLogger
import com.example.data.local.ExceptionTag
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import com.example.domain.ExceptionResolver
import com.example.domain.HeatmapTileState
import com.example.domain.StatsCalculator
import com.example.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class ExceptionsAndLoggerTest {

    private fun habit(
        id: Long = 1L,
        name: String = "Read 20 Pages",
        trackingType: TrackingType = TrackingType.COUNTABLE,
        dailyTarget: Int = 20,
        unit: String = "pages",
        scheduleType: ScheduleType = ScheduleType.DAILY,
        scheduledDaysMask: Int = HabitEntity.ALL_DAYS_MASK,
        createdAt: LocalDate = LocalDate.of(2026, 12, 1)
    ) = HabitEntity(
        id = id,
        name = name,
        trackingType = trackingType,
        dailyTarget = dailyTarget,
        unit = unit,
        scheduleType = scheduleType,
        scheduledDaysMask = scheduledDaysMask,
        createdAtEpochDay = createdAt.toEpochDay()
    )

    @Test
    fun exceptionResolver_respectsScopeAndInclusiveDateRange() {
        val h1 = habit(id = 1L, name = "Run")
        val h2 = habit(id = 2L, name = "Journal")
        val start = LocalDate.of(2026, 12, 20)
        val end = LocalDate.of(2026, 12, 22)

        val ex = HabitExceptionEntity(
            id = 10L,
            tag = ExceptionTag.SAFARI.name,
            startEpochDay = start.toEpochDay(),
            endEpochDay = end.toEpochDay(),
            appliesToAllActive = false,
            habitIdsCsv = "1"
        )

        assertNotNull(ExceptionResolver.activeExceptionForHabit(h1, start, listOf(ex)))
        assertNotNull(ExceptionResolver.activeExceptionForHabit(h1, end, listOf(ex)))
        assertNull(ExceptionResolver.activeExceptionForHabit(h1, start.minusDays(1), listOf(ex)))
        assertNull(ExceptionResolver.activeExceptionForHabit(h1, end.plusDays(1), listOf(ex)))
        assertNull(ExceptionResolver.activeExceptionForHabit(h2, start, listOf(ex)))
    }

    @Test
    fun exceptionResolver_detectsSickTodayOnly() {
        val today = LocalDate.of(2026, 12, 29)
        val sick = HabitExceptionEntity(
            id = 1L,
            tag = ExceptionTag.SICK.name,
            startEpochDay = today.toEpochDay(),
            endEpochDay = today.toEpochDay(),
            appliesToAllActive = true
        )
        assertTrue(ExceptionResolver.isSickToday(listOf(sick), today))
        assertFalse(ExceptionResolver.isSickToday(listOf(sick), today.plusDays(1)))
    }

    @Test
    fun streakCalculator_exceptionFreezesStreakWithoutBreakingOrExpiring() {
        val today = LocalDate.of(2026, 12, 29)
        val h = habit(id = 1L, name = "Workout", trackingType = TrackingType.BINARY, dailyTarget = 1, unit = "")

        // Completed Dec 24, 25, 26; Safari exception Dec 27, 28, 29
        val logs = listOf(24, 25, 26).map { day ->
            HabitLogEntity(
                habitId = h.id,
                epochDay = LocalDate.of(2026, 12, day).toEpochDay(),
                count = 1
            )
        }
        val logsMap = StreakCalculator.logEntitiesByEpochDay(logs)
        val safari = HabitExceptionEntity(
            id = 2L,
            tag = ExceptionTag.SAFARI.name,
            startEpochDay = LocalDate.of(2026, 12, 27).toEpochDay(),
            endEpochDay = today.toEpochDay(),
            appliesToAllActive = true
        )

        // Without exception: streak is 0 and expired
        assertEquals(0, StreakCalculator.calculateCurrentStreakFromLogs(h, logsMap, today))
        assertNotNull(StreakCalculator.detectExpiredStreak(h, logsMap, today))

        // With exception: streak stays frozen at 3, not due today, never expired
        assertEquals(3, StreakCalculator.calculateCurrentStreakFromLogs(h, logsMap, today, exceptions = listOf(safari)))
        assertNull(StreakCalculator.detectExpiredStreak(h, logsMap, today, exceptions = listOf(safari)))
        assertFalse(StreakCalculator.isDueToday(h, logsMap, today, exceptions = listOf(safari)))
        assertEquals(
            HeatmapTileState.EXCEPTION,
            StreakCalculator.tileStateForDate(h, today, null, today, exceptions = listOf(safari))
        )
    }

    @Test
    fun statsCalculator_excludesExceptionDaysFromDenominator() {
        val today = LocalDate.of(2026, 12, 29) // Tuesday
        val monday = today.minusDays(1)
        val h = habit(id = 1L, name = "Read", trackingType = TrackingType.BINARY, dailyTarget = 1, unit = "")

        // Completed Monday, Sick on Tuesday (today)
        val logs = listOf(HabitLogEntity(h.id, monday.toEpochDay(), 1))
        val sick = HabitExceptionEntity(
            id = 3L,
            tag = ExceptionTag.SICK.name,
            startEpochDay = today.toEpochDay(),
            endEpochDay = today.toEpochDay(),
            appliesToAllActive = true
        )

        val stats = StatsCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, logs)),
            today = today,
            weekStartDay = DayOfWeek.MONDAY,
            exceptions = listOf(sick)
        )
        assertEquals(1, stats.weeklyPossibleCompletions)
        assertEquals(1, stats.weeklyTotalCompletions)
        assertEquals(100, stats.weeklyConsistencyPercent)
    }

    @Test
    fun dailyHistoryLogger_formatsAllStatusesAndCompletionTime() {
        val zone = ZoneId.of("UTC")
        val date = LocalDate.of(2026, 12, 28) // Monday
        val completedMillis = LocalDateTime.of(2026, 12, 28, 20, 42)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val h = habit(id = 1L, name = "Read 20 Pages", trackingType = TrackingType.COUNTABLE, dailyTarget = 20, unit = "pages")
        val completedLog = HabitLogEntity(h.id, date.toEpochDay(), 21, isRevived = false, completedAtEpochMillis = completedMillis)
        assertEquals(
            "2026-12-28 | Mon | Read 20 Pages | completed | 21/20 pages | 08:42 PM",
            DailyHistoryLogger.formatDailyLine(date, h, completedLog, emptyList(), zone)
        )

        assertEquals(
            "2026-12-28 | Mon | Read 20 Pages | missed | 0/20 pages | -",
            DailyHistoryLogger.formatDailyLine(date, h, null, emptyList(), zone)
        )

        val revivedLog = HabitLogEntity(h.id, date.toEpochDay(), 1, isRevived = true)
        assertEquals(
            "2026-12-28 | Mon | Read 20 Pages | revived | 1/20 pages | -",
            DailyHistoryLogger.formatDailyLine(date, h, revivedLog, emptyList(), zone)
        )

        val holiday = HabitExceptionEntity(
            id = 5L,
            tag = ExceptionTag.CUSTOM.name,
            customLabel = "Family Event",
            startEpochDay = date.toEpochDay(),
            endEpochDay = date.toEpochDay(),
            appliesToAllActive = true
        )
        assertEquals(
            "2026-12-28 | Mon | Read 20 Pages | exception:family_event | 0/20 pages | -",
            DailyHistoryLogger.formatDailyLine(date, h, null, listOf(holiday), zone)
        )

        // Rest day on non-scheduled weekday (only Tuesday bit set)
        val tuesdayOnly = habit(
            id = 2L,
            name = "Swim",
            trackingType = TrackingType.BINARY,
            dailyTarget = 1,
            unit = "",
            scheduleType = ScheduleType.SPECIFIC_DAYS,
            scheduledDaysMask = 1 shl (DayOfWeek.TUESDAY.value - 1)
        )
        assertEquals(
            "2026-12-28 | Mon | Swim | rest | 0/1 | -",
            DailyHistoryLogger.formatDailyLine(date, tuesdayOnly, null, emptyList(), zone)
        )
    }
}
