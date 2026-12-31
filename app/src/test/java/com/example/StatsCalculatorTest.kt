package com.example

import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TrackingType
import com.example.domain.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class StatsCalculatorTest {

    // Wednesday, Dec 29 2026 is a Tuesday
    private val today = LocalDate.of(2026, 12, 29)

    private fun habit(id: Long, name: String, archived: Boolean = false) = HabitEntity(
        id = id,
        name = name,
        trackingType = TrackingType.BINARY,
        dailyTarget = 1,
        isArchived = archived,
        createdAtEpochDay = today.minusDays(90).toEpochDay()
    )

    @Test
    fun emptyActiveHabitsReturnsEmptySnapshot() {
        val snapshot = StatsCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(habit(1L, "Archived", archived = true), emptyList())),
            today = today
        )
        assertFalse(snapshot.hasActiveHabits)
        assertTrue(snapshot.rankedHabits.isEmpty())
    }

    @Test
    fun weeklyPointsAlignToSelectedWeekStartDay() {
        val hwl = HabitWithLogs(habit(1L, "Read"), listOf(HabitLogEntity(1L, today.toEpochDay(), 1)))

        val mondayStart = StatsCalculator.compute(listOf(hwl), today, DayOfWeek.MONDAY)
        assertEquals(DayOfWeek.MONDAY, mondayStart.weeklyPoints.first().date.dayOfWeek)
        assertEquals(7, mondayStart.weeklyPoints.size)

        val sundayStart = StatsCalculator.compute(listOf(hwl), today, DayOfWeek.SUNDAY)
        assertEquals(DayOfWeek.SUNDAY, sundayStart.weeklyPoints.first().date.dayOfWeek)

        val saturdayStart = StatsCalculator.compute(listOf(hwl), today, DayOfWeek.SATURDAY)
        assertEquals(DayOfWeek.SATURDAY, saturdayStart.weeklyPoints.first().date.dayOfWeek)
    }

    @Test
    fun computesMonthOverMonthDeltaProjectionAndRanking() {
        val strongLogs = (0L until 30L).map { HabitLogEntity(1L, today.minusDays(it).toEpochDay(), 1) }
        val weakLogs = (0L until 5L).map { HabitLogEntity(2L, today.minusDays(it).toEpochDay(), 1) }
        val snapshot = StatsCalculator.compute(
            habitsWithLogs = listOf(
                HabitWithLogs(habit(1L, "Workout"), strongLogs),
                HabitWithLogs(habit(2L, "Journal"), weakLogs)
            ),
            today = today
        )
        assertTrue(snapshot.hasActiveHabits)
        assertEquals(6, snapshot.monthlyHistory.size)
        assertEquals("Workout", snapshot.rankedHabits.first().habitWithLogs.habit.name)
        assertEquals("Workout", snapshot.bestHabit?.habit?.name)
        assertEquals("Journal", snapshot.needsAttentionHabit?.habit?.name)
        assertTrue(snapshot.yearlyProjection.estimatedReviveCoinsNext12Months >= 12)
    }

    @Test
    fun computesTimeOfDayPatternsDayExtremesAndLocalInsights() {
        val zone = java.time.ZoneId.systemDefault()
        val morningLogs = (0L until 10L).map { offset ->
            val day = today.minusDays(offset)
            val ts = day.atTime(8, 30).atZone(zone).toInstant().toEpochMilli()
            HabitLogEntity(1L, day.toEpochDay(), 1, completedAtEpochMillis = ts)
        }
        val snapshot = StatsCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(habit(1L, "Morning Stretch"), morningLogs)),
            today = today
        )
        assertEquals(1, snapshot.habitAverageTimes.size)
        val avg = snapshot.habitAverageTimes.first()
        assertEquals(8 * 60 + 30, avg.avgMinutesOfDay)
        assertEquals(10, avg.sampleCount)
        assertTrue(snapshot.dayOfWeekPatterns.isNotEmpty())
        assertTrue(snapshot.strongestDayOfWeek != null)
        assertTrue(snapshot.weakestDayOfWeek != null)
        assertTrue(snapshot.localInsightBullets.isNotEmpty())
    }
}
