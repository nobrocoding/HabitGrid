package com.example

import com.example.data.local.ExceptionTag
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.ReviveCoinTransactionEntity
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import com.example.domain.WrappedCalculator
import com.example.domain.WrappedMilestones
import com.example.domain.WrappedPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class WrappedCalculatorTest {

    private val today = LocalDate.of(2026, 12, 29)
    private val zone = ZoneId.of("UTC")

    private fun habit(
        id: Long,
        name: String,
        trackingType: TrackingType = TrackingType.BINARY,
        dailyTarget: Int = 1,
        unit: String = "",
        scheduleType: ScheduleType = ScheduleType.DAILY,
        scheduledDaysMask: Int = HabitEntity.ALL_DAYS_MASK,
        createdAt: LocalDate = LocalDate.of(2026, 1, 1),
        archived: Boolean = false
    ) = HabitEntity(
        id = id,
        name = name,
        trackingType = trackingType,
        dailyTarget = dailyTarget,
        unit = unit,
        scheduleType = scheduleType,
        scheduledDaysMask = scheduledDaysMask,
        createdAtEpochDay = createdAt.toEpochDay(),
        isArchived = archived
    )

    @Test
    fun milestoneDetectionMatchesMajorTargets() {
        assertNull(WrappedMilestones.highestReached(29))
        assertEquals(30, WrappedMilestones.highestReached(30))
        assertEquals(30, WrappedMilestones.highestReached(59))
        assertEquals(60, WrappedMilestones.highestReached(60))
        assertEquals(90, WrappedMilestones.highestReached(95))
        assertEquals(100, WrappedMilestones.highestReached(120))
        assertEquals(365, WrappedMilestones.highestReached(400))

        assertEquals(30, WrappedMilestones.reachedOnTransition(29, 30))
        assertEquals(100, WrappedMilestones.reachedOnTransition(99, 100))
        assertNull(WrappedMilestones.reachedOnTransition(30, 31))
        assertNull(WrappedMilestones.reachedOnTransition(40, 39))
    }

    @Test
    fun minimalDataReturnsLockedPreviewWithRemainingDays() {
        val h = habit(1L, "Meditate", createdAt = LocalDate.of(2026, 12, 1))
        val logs = listOf(
            HabitLogEntity(h.id, LocalDate.of(2026, 12, 28).toEpochDay(), 1),
            HabitLogEntity(h.id, LocalDate.of(2026, 12, 29).toEpochDay(), 1)
        )
        val monthWrapped = WrappedCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, logs)),
            period = WrappedPeriod.Month(YearMonth.of(2026, 12)),
            today = today
        )
        assertFalse(monthWrapped.isUnlocked)
        assertEquals(2, monthWrapped.daysLoggedSoFar)
        assertEquals(1, monthWrapped.daysUntilUnlock)
    }

    @Test
    fun computesCompletionsCustomUnitsMvpComebacksAndRhythmLocally() {
        val read = habit(1L, "Read", TrackingType.COUNTABLE, dailyTarget = 20, unit = "pages", createdAt = LocalDate.of(2026, 12, 1))
        val monMask = 1 shl (DayOfWeek.MONDAY.value - 1)
        val stretch = habit(2L, "Stretch", scheduleType = ScheduleType.SPECIFIC_DAYS, scheduledDaysMask = monMask, createdAt = LocalDate.of(2026, 12, 1))
        val archived = habit(3L, "Old", archived = true)

        val readLogs = (1..10).map { day ->
            val d = LocalDate.of(2026, 12, day)
            val ts = d.atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
            HabitLogEntity(read.id, d.toEpochDay(), 25, completedAtEpochMillis = ts)
        } + listOf(
            HabitLogEntity(read.id, LocalDate.of(2026, 12, 11).toEpochDay(), 0, isRevived = true)
        )
        // Mondays in Dec 2026: 7, 14, 21, 28 (4 scheduled days)
        val stretchLogs = listOf(7, 14, 21, 28).map { day ->
            val d = LocalDate.of(2026, 12, day)
            val ts = d.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
            HabitLogEntity(stretch.id, d.toEpochDay(), 1, completedAtEpochMillis = ts)
        }
        val exception = HabitExceptionEntity(
            id = 1L,
            tag = ExceptionTag.HOLIDAY.name,
            startEpochDay = LocalDate.of(2026, 12, 12).toEpochDay(),
            endEpochDay = LocalDate.of(2026, 12, 29).toEpochDay(),
            appliesToAllActive = true
        )
        val coins = listOf(
            ReviveCoinTransactionEntity(1L, read.id, "Read", delta = 1, milestoneOrStreakDays = 30, epochDay = LocalDate.of(2026, 12, 10).toEpochDay(), note = "Milestone"),
            ReviveCoinTransactionEntity(2L, read.id, "Read", delta = -1, milestoneOrStreakDays = 10, epochDay = LocalDate.of(2026, 12, 11).toEpochDay(), note = "Revived")
        )

        val summary = WrappedCalculator.compute(
            habitsWithLogs = listOf(
                HabitWithLogs(read, readLogs),
                HabitWithLogs(stretch, stretchLogs),
                HabitWithLogs(archived, emptyList())
            ),
            coinTransactions = coins,
            period = WrappedPeriod.Month(YearMonth.of(2026, 12)),
            today = today,
            weekStartDay = DayOfWeek.MONDAY,
            zoneId = zone,
            exceptions = listOf(exception)
        )

        assertTrue(summary.isUnlocked)
        assertEquals(14, summary.totalCompletions) // 10 read + 4 stretch (revived excluded from real completions)
        assertEquals(1, summary.revivedDaysCount)
        assertEquals(1, summary.reviveCoinsEarned)
        assertEquals(1, summary.reviveCoinsUsed)
        assertEquals("250 pages", summary.volumeHighlights.first().formattedValue)
        assertNotNull(summary.topHabit)
        assertEquals(100, summary.overallConsistencyPercent)
        assertNotNull(summary.mostProductiveDay)
        assertNotNull(summary.avgCompletionTimeLabel)
        assertEquals("December", summary.peakMonthLabel)
        assertTrue(summary.isMonthCalendarGrid)
        assertTrue(summary.heatmapColumns.isNotEmpty())
        assertEquals(18, summary.protectedExceptionDays)
        assertEquals(com.example.domain.WrappedArchetype.COMEBACK_KID, summary.archetype.archetype)
    }

    @Test
    fun discoverPeriodsIncludesCurrentMonthYearAndPastData() {
        val h = habit(1L, "Walk", createdAt = LocalDate.of(2025, 11, 1))
        val logs = listOf(
            HabitLogEntity(h.id, LocalDate.of(2025, 11, 5).toEpochDay(), 1),
            HabitLogEntity(h.id, LocalDate.of(2026, 10, 12).toEpochDay(), 1),
            HabitLogEntity(h.id, LocalDate.of(2026, 12, 29).toEpochDay(), 1)
        )
        val periods = WrappedCalculator.discoverPeriods(listOf(HabitWithLogs(h, logs)), today)
        assertEquals("This Month", periods[0].label)
        assertEquals("This Year", periods[1].label)
        assertTrue(periods.any { it.period == WrappedPeriod.Year(2025) })
        assertTrue(periods.any { it.period == WrappedPeriod.Month(YearMonth.of(2026, 10)) })
        assertTrue(periods.any { it.period == WrappedPeriod.Month(YearMonth.of(2025, 11)) })
    }

    @Test
    fun archetypesDetectNightOwlAndEarlyRiserLocally() {
        val h = habit(1L, "Journal", createdAt = LocalDate.of(2026, 12, 1))
        val lateLogs = (1..5).map { day ->
            val d = LocalDate.of(2026, 12, day)
            val ts = d.atTime(22, 15).atZone(zone).toInstant().toEpochMilli()
            HabitLogEntity(h.id, d.toEpochDay(), 1, completedAtEpochMillis = ts)
        }
        val lateSummary = WrappedCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, lateLogs)),
            coinTransactions = emptyList(),
            period = WrappedPeriod.Month(YearMonth.of(2026, 12)),
            today = today,
            weekStartDay = DayOfWeek.MONDAY,
            zoneId = zone
        )
        assertEquals(com.example.domain.WrappedArchetype.NIGHT_OWL, lateSummary.archetype.archetype)

        val earlyLogs = (1..5).map { day ->
            val d = LocalDate.of(2026, 12, day)
            val ts = d.atTime(6, 30).atZone(zone).toInstant().toEpochMilli()
            HabitLogEntity(h.id, d.toEpochDay(), 1, completedAtEpochMillis = ts)
        }
        val earlySummary = WrappedCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(h, earlyLogs)),
            coinTransactions = emptyList(),
            period = WrappedPeriod.Month(YearMonth.of(2026, 12)),
            today = today,
            weekStartDay = DayOfWeek.MONDAY,
            zoneId = zone
        )
        assertEquals(com.example.domain.WrappedArchetype.EARLY_RISER, earlySummary.archetype.archetype)
    }
}
