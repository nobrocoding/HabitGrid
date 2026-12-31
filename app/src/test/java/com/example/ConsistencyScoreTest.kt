package com.example

import com.example.data.local.ExceptionTag
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import com.example.domain.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ConsistencyScoreTest {

    // Tuesday, Dec 29, 2026
    private val today = LocalDate.of(2026, 12, 29)

    private fun habit(
        id: Long,
        name: String = "Read",
        scheduleType: ScheduleType = ScheduleType.DAILY,
        scheduledDaysMask: Int = HabitEntity.ALL_DAYS_MASK,
        scheduleTargetCount: Int = 1,
        createdAt: LocalDate = LocalDate.of(2025, 1, 1),
        archived: Boolean = false,
        isPaused: Boolean = false,
        pausedSince: LocalDate? = null,
        pauseUntil: LocalDate? = null
    ) = HabitEntity(
        id = id,
        name = name,
        trackingType = TrackingType.BINARY,
        dailyTarget = 1,
        scheduleType = scheduleType,
        scheduledDaysMask = scheduledDaysMask,
        scheduleTargetCount = scheduleTargetCount,
        createdAtEpochDay = createdAt.toEpochDay(),
        isArchived = archived,
        isPaused = isPaused,
        pausedSinceEpochDay = pausedSince?.toEpochDay(),
        pauseUntilEpochDay = pauseUntil?.toEpochDay()
    )

    @Test
    fun weeklyScoreRespectsWeekStartDayAndDelta() {
        val h = habit(1L, "Meditate")
        // This week (Mon start): Mon Dec 28 & Tue Dec 29 -> 2/2 = 100%
        // Prev week (Mon Dec 21..Sun Dec 27): 3/7 = 43%
        val logs = listOf(
            LocalDate.of(2026, 12, 28),
            LocalDate.of(2026, 12, 29),
            LocalDate.of(2026, 12, 21),
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 12, 25)
        ).map { HabitLogEntity(h.id, it.toEpochDay(), 1) }

        val mondayStats = StatsCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, logs)),
            today = today,
            weekStartDay = DayOfWeek.MONDAY
        )
        assertEquals(2, mondayStats.weeklyTotalCompletions)
        assertEquals(2, mondayStats.weeklyPossibleCompletions)
        assertEquals(100, mondayStats.weeklyScorePercent)
        assertEquals(43, mondayStats.previousWeekScorePercent)
        assertEquals(57, mondayStats.weekOverWeekDeltaPercent)

        // Sunday start: Sun Dec 27 (miss), Mon Dec 28 (hit), Tue Dec 29 (hit) -> 2/3 = 67%
        val sundayStats = StatsCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, logs)),
            today = today,
            weekStartDay = DayOfWeek.SUNDAY
        )
        assertEquals(2, sundayStats.weeklyTotalCompletions)
        assertEquals(3, sundayStats.weeklyPossibleCompletions)
        assertEquals(67, sundayStats.weeklyScorePercent)
    }

    @Test
    fun excludesRestDaysExceptionsPausedVacationAndArchivedHabits() {
        // Specific days: Mon + Tue only (mask bits 0 and 1)
        val monTueMask = (1 shl (DayOfWeek.MONDAY.value - 1)) or (1 shl (DayOfWeek.TUESDAY.value - 1))
        val specific = habit(
            id = 1L,
            name = "Strength",
            scheduleType = ScheduleType.SPECIFIC_DAYS,
            scheduledDaysMask = monTueMask,
            createdAt = LocalDate.of(2026, 12, 1)
        )
        // Daily habit paused Dec 2..Dec 29 (only Dec 1 eligible)
        val paused = habit(
            id = 2L,
            name = "Journal",
            createdAt = LocalDate.of(2026, 12, 1),
            isPaused = true,
            pausedSince = LocalDate.of(2026, 12, 2),
            pauseUntil = LocalDate.of(2026, 12, 29)
        )
        // Archived habit should be completely ignored
        val archived = habit(id = 3L, name = "Old", archived = true)

        // Exception on Dec 28 (Monday) covering Strength
        val holiday = HabitExceptionEntity(
            id = 10L,
            tag = ExceptionTag.HOLIDAY.name,
            startEpochDay = LocalDate.of(2026, 12, 28).toEpochDay(),
            endEpochDay = LocalDate.of(2026, 12, 28).toEpochDay(),
            appliesToAllActive = true
        )

        // Mondays & Tuesdays in Dec 2026: Tue 1, Mon 7, Tue 8, Mon 14, Tue 15, Mon 21, Tue 22, Mon 28 (excluded), Tue 29
        // -> 8 eligible days for Strength, plus 1 eligible day (Dec 1) for Journal = 9 total
        val strengthDays = listOf(1, 7, 8, 14, 15, 21, 22, 29).map {
            HabitLogEntity(specific.id, LocalDate.of(2026, 12, it).toEpochDay(), 1)
        }
        val journalDays = listOf(
            HabitLogEntity(paused.id, LocalDate.of(2026, 12, 1).toEpochDay(), 1)
        )

        val stats = StatsCalculator.compute(
            habitsWithLogs = listOf(
                HabitWithLogs(specific, strengthDays),
                HabitWithLogs(paused, journalDays),
                HabitWithLogs(archived, emptyList())
            ),
            today = today,
            weekStartDay = DayOfWeek.MONDAY,
            exceptions = listOf(holiday)
        )
        assertEquals(9, stats.currentMonthCheckIns)
        assertEquals(9, stats.currentMonthPossibleCompletions)
        assertEquals(100, stats.monthlyScorePercent)
        assertEquals(100, stats.rankedHabits.first { it.habitWithLogs.habit.id == 1L }.monthConsistencyPercent)
        assertEquals(100, stats.rankedHabits.first { it.habitWithLogs.habit.id == 2L }.monthConsistencyPercent)
    }

    @Test
    fun allProtectedDaysReturnsNullInsteadOfZeroOrNaN() {
        val h = habit(1L, "Stretch", createdAt = LocalDate.of(2026, 12, 1))
        val stats = StatsCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, emptyList())),
            today = today,
            weekStartDay = DayOfWeek.MONDAY,
            globalVacationEnabled = true,
            globalVacationSinceEpochDay = LocalDate.of(2026, 12, 1).toEpochDay()
        )
        assertNull(stats.weeklyScorePercent)
        assertNull(stats.monthlyScorePercent)
        assertNull(stats.yearlyScorePercent)
        assertNull(stats.weekOverWeekDeltaPercent)
        assertNull(stats.monthScoreDeltaPercent)
        assertNull(stats.yearOverYearDeltaPercent)
        assertEquals(0, stats.currentMonthPossibleCompletions)
    }

    @Test
    fun yearlyScoreUsesTrueYearToDateAndComputesYoYDelta() {
        // Test on Jan 10, 2026 so numbers are crystal clear
        val jan10 = LocalDate.of(2026, 1, 10)
        val h = habit(1L, "Run", createdAt = LocalDate.of(2025, 1, 1))
        // 2026 YTD (Jan 1..10 = 10 days): 8 completed -> 80%
        val logs2026 = (1..8).map { HabitLogEntity(h.id, LocalDate.of(2026, 1, it).toEpochDay(), 1) }
        // 2025 YTD (Jan 1..10 = 10 days): 5 completed -> 50%
        val logs2025 = (1..5).map { HabitLogEntity(h.id, LocalDate.of(2025, 1, it).toEpochDay(), 1) }

        val stats = StatsCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, logs2025 + logs2026)),
            today = jan10,
            weekStartDay = DayOfWeek.MONDAY
        )
        assertEquals(8, stats.yearlyTotalCompletions)
        assertEquals(10, stats.yearlyPossibleCompletions)
        assertEquals(80, stats.yearlyScorePercent)
        assertEquals(50, stats.previousYearScorePercent)
        assertEquals(30, stats.yearOverYearDeltaPercent)
        assertEquals(80, stats.rankedHabits.first().yearConsistencyPercent)
    }
}
