package com.example

import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.TrackingType
import com.example.domain.HeatmapGridBuilder
import com.example.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 6, 15) // Monday

    private fun binaryHabit(
        archived: Boolean = false,
        highestMilestone: Int = 0
    ) = HabitEntity(
        id = 1L,
        name = "Workout",
        trackingType = TrackingType.BINARY,
        dailyTarget = 1,
        createdAtEpochDay = today.minusDays(60).toEpochDay(),
        isArchived = archived,
        highestRewardedMilestone = highestMilestone
    )

    private fun countableHabit(target: Int = 8) = HabitEntity(
        id = 2L,
        name = "Drink Water",
        trackingType = TrackingType.COUNTABLE,
        dailyTarget = target,
        unit = "glasses",
        createdAtEpochDay = today.minusDays(60).toEpochDay()
    )

    @Test
    fun binaryStreakPreservedWhenTodayIncomplete() {
        val habit = binaryHabit()
        val logs = listOf(1L, 2L, 3L).map {
            HabitLogEntity(habit.id, today.minusDays(it).toEpochDay(), 1)
        }
        val stats = StreakCalculator.computeStats(habit, logs, today)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(3, stats.totalCompletions)
        assertEquals(10, stats.consistency30DayPercent)
    }

    @Test
    fun binaryStreakExtendsWhenTodayComplete() {
        val habit = binaryHabit()
        val logs = listOf(0L, 1L, 2L, 3L).map {
            HabitLogEntity(habit.id, today.minusDays(it).toEpochDay(), 1)
        }
        val stats = StreakCalculator.computeStats(habit, logs, today)
        assertEquals(4, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
    }

    @Test
    fun countableStreakRequiresMeetingDailyTarget() {
        val habit = countableHabit(target = 8)
        val logs = listOf(
            HabitLogEntity(habit.id, today.toEpochDay(), 8),
            HabitLogEntity(habit.id, today.minusDays(1).toEpochDay(), 10),
            HabitLogEntity(habit.id, today.minusDays(2).toEpochDay(), 7), // missed goal!
            HabitLogEntity(habit.id, today.minusDays(3).toEpochDay(), 8),
            HabitLogEntity(habit.id, today.minusDays(4).toEpochDay(), 8),
            HabitLogEntity(habit.id, today.minusDays(5).toEpochDay(), 8)
        )
        val stats = StreakCalculator.computeStats(habit, logs, today)
        assertEquals(2, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(5, stats.totalCompletions)
    }

    @Test
    fun intensityLevelsScaleCorrectly() {
        val habit = countableHabit(target = 8)
        assertEquals(0, StreakCalculator.intensityLevel(habit, 0))
        assertEquals(1, StreakCalculator.intensityLevel(habit, 2)) // 25%
        assertEquals(2, StreakCalculator.intensityLevel(habit, 4)) // 50%
        assertEquals(3, StreakCalculator.intensityLevel(habit, 6)) // 75%
        assertEquals(4, StreakCalculator.intensityLevel(habit, 8)) // 100%
        assertEquals(4, StreakCalculator.intensityLevel(habit, 12)) // >100%
        assertEquals(4, StreakCalculator.intensityLevel(binaryHabit(), 1))
    }

    @Test
    fun heatmapGridStartsOnMondayAndContainsToday() {
        val grid = HeatmapGridBuilder.build(weekCount = 52, today = today)
        assertEquals(52, grid.weeks.size)
        val firstMonday = LocalDate.ofEpochDay(grid.firstEpochDay)
        assertEquals(DayOfWeek.MONDAY, firstMonday.dayOfWeek)
        val lastWeekStart = grid.weeks.last().startEpochDay
        assertTrue(today.toEpochDay() in lastWeekStart..(lastWeekStart + 6L))
    }

    @Test
    fun revivedDayBridgesStreakWithoutAddingRawCompletionCount() {
        val habit = binaryHabit()
        val logs = listOf(
            HabitLogEntity(habit.id, today.toEpochDay(), 1),
            HabitLogEntity(habit.id, today.minusDays(1).toEpochDay(), 0, isRevived = true),
            HabitLogEntity(habit.id, today.minusDays(2).toEpochDay(), 1),
            HabitLogEntity(habit.id, today.minusDays(3).toEpochDay(), 1)
        )
        val stats = StreakCalculator.computeStats(habit, logs, today)
        assertEquals(4, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
        assertEquals(1, StreakCalculator.revivedDaysSet(logs).size)
    }

    @Test
    fun milestoneRewardIsIdempotentAt30And60Days() {
        assertNull(StreakCalculator.eligibleMilestoneReward(currentStreak = 29, highestRewardedMilestone = 0))
        assertEquals(30, StreakCalculator.eligibleMilestoneReward(currentStreak = 30, highestRewardedMilestone = 0))
        // No double-claiming on uncheck/recheck at 30
        assertNull(StreakCalculator.eligibleMilestoneReward(currentStreak = 30, highestRewardedMilestone = 30))
        assertNull(StreakCalculator.eligibleMilestoneReward(currentStreak = 59, highestRewardedMilestone = 30))
        assertEquals(60, StreakCalculator.eligibleMilestoneReward(currentStreak = 60, highestRewardedMilestone = 30))
    }

    @Test
    fun milestoneProgressTracksNext30DayCycle() {
        val p0 = StreakCalculator.computeMilestoneProgress(0)
        assertEquals(0, p0.daysIntoCycle)
        assertEquals(30, p0.daysRemaining)
        assertEquals(30, p0.nextMilestone)

        val p18 = StreakCalculator.computeMilestoneProgress(18)
        assertEquals(18, p18.daysIntoCycle)
        assertEquals(12, p18.daysRemaining)
        assertEquals(30, p18.nextMilestone)

        val p30 = StreakCalculator.computeMilestoneProgress(30)
        assertEquals(0, p30.daysIntoCycle)
        assertEquals(30, p30.daysRemaining)
        assertEquals(60, p30.nextMilestone)
    }

    @Test
    fun detectExpiredStreakHandlesSingleAndMultipleMissedDays() {
        val habit = binaryHabit()
        // Missed yesterday only, prior 3-day streak
        val oneDayLogs = listOf(2L, 3L, 4L).map {
            HabitLogEntity(habit.id, today.minusDays(it).toEpochDay(), 1)
        }
        val oneDayInfo = StreakCalculator.detectExpiredStreak(
            habit,
            StreakCalculator.logEntitiesByEpochDay(oneDayLogs),
            today
        )
        assertEquals(1, oneDayInfo?.missedEpochDays?.size)
        assertEquals(3, oneDayInfo?.previousStreak)

        // Missed 3 days, prior 5-day streak
        val threeDayLogs = listOf(4L, 5L, 6L, 7L, 8L).map {
            HabitLogEntity(habit.id, today.minusDays(it).toEpochDay(), 1)
        }
        val threeDayInfo = StreakCalculator.detectExpiredStreak(
            habit,
            StreakCalculator.logEntitiesByEpochDay(threeDayLogs),
            today
        )
        assertEquals(3, threeDayInfo?.missedEpochDays?.size)
        assertEquals(5, threeDayInfo?.previousStreak)

        // Archived habit never prompts revive
        assertNull(
            StreakCalculator.detectExpiredStreak(
                binaryHabit(archived = true),
                StreakCalculator.logEntitiesByEpochDay(oneDayLogs),
                today
            )
        )

        // Gap > 7 days is not revivable
        val oldLogs = listOf(9L, 10L, 11L).map {
            HabitLogEntity(habit.id, today.minusDays(it).toEpochDay(), 1)
        }
        assertNull(
            StreakCalculator.detectExpiredStreak(
                habit,
                StreakCalculator.logEntitiesByEpochDay(oldLogs),
                today
            )
        )
    }
}
