package com.example

import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TrackingType
import com.example.domain.PendingWrappedPrompt
import com.example.domain.WrappedAutoPromptEvaluator
import com.example.domain.WrappedCalculator
import com.example.domain.WrappedPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class WrappedAutoPromptTest {

    private fun buildHabit(
        id: Long,
        name: String,
        createdAt: LocalDate,
        archived: Boolean = false
    ) = HabitEntity(
        id = id,
        name = name,
        trackingType = TrackingType.BINARY,
        createdAtEpochDay = createdAt.toEpochDay(),
        isArchived = archived
    )

    @Test
    fun zeroDataGuard_skipsSilentlyWhenNoHabitsOrCompletionsInPreviousPeriod() {
        val jan1 = LocalDate.of(2027, 1, 1)
        // Brand new user with zero habits
        assertNull(
            WrappedAutoPromptEvaluator.evaluatePendingPrompt(
                habitsWithLogs = emptyList(),
                seenMonthlyKeys = emptySet(),
                seenYearlyKeys = emptySet(),
                today = jan1,
                locale = Locale.US
            )
        )

        // User who only created a habit today (Jan 2027) has zero 2026 habits and zero 2026 completions
        val brandNewHabit = HabitWithLogs(buildHabit(1L, "Walk", createdAt = jan1), emptyList())
        assertNull(
            WrappedAutoPromptEvaluator.evaluatePendingPrompt(
                habitsWithLogs = listOf(brandNewHabit),
                seenMonthlyKeys = emptySet(),
                seenYearlyKeys = emptySet(),
                today = jan1,
                locale = Locale.US
            )
        )
    }

    @Test
    fun newYear_prioritizesYearlyWrappedOverDecemberWithoutDoubleSpam() {
        val jan1 = LocalDate.of(2027, 1, 1)
        val habit = buildHabit(1L, "Read", createdAt = LocalDate.of(2026, 6, 1))
        val logs = (1..10).map { day ->
            HabitLogEntity(habit.id, LocalDate.of(2026, 12, day).toEpochDay(), 1)
        }

        val prompt = WrappedAutoPromptEvaluator.evaluatePendingPrompt(
            habitsWithLogs = listOf(HabitWithLogs(habit, logs)),
            seenMonthlyKeys = emptySet(),
            seenYearlyKeys = emptySet(),
            today = jan1,
            locale = Locale.US
        )
        assertTrue(prompt is PendingWrappedPrompt.Yearly)
        val yearly = prompt as PendingWrappedPrompt.Yearly
        assertEquals(2026, yearly.year)
        assertEquals("Hey, your 2026 Wrapped is ready!", yearly.title)
        assertEquals("Open Yearly Wrapped", yearly.primaryButtonLabel)
        assertTrue(yearly.alsoSuppressDecemberMonth)

        // Once yearly + December are marked seen, no second popup fires
        val afterDismiss = WrappedAutoPromptEvaluator.evaluatePendingPrompt(
            habitsWithLogs = listOf(HabitWithLogs(habit, logs)),
            seenMonthlyKeys = setOf("2026-12"),
            seenYearlyKeys = setOf("2026"),
            today = jan1,
            locale = Locale.US
        )
        assertNull(afterDismiss)
    }

    @Test
    fun monthlyPrompt_firesOnFirstOrMissedDayAndNeverNagsTwice() {
        val feb4 = LocalDate.of(2027, 2, 4) // missed the 1st
        val habit = buildHabit(1L, "Water", createdAt = LocalDate.of(2026, 12, 1))
        val logs = (1..12).map { day ->
            HabitLogEntity(habit.id, LocalDate.of(2027, 1, day).toEpochDay(), 1)
        }

        val prompt = WrappedAutoPromptEvaluator.evaluatePendingPrompt(
            habitsWithLogs = listOf(HabitWithLogs(habit, logs)),
            seenMonthlyKeys = emptySet(),
            seenYearlyKeys = setOf("2026"),
            today = feb4,
            locale = Locale.US
        )
        assertTrue(prompt is PendingWrappedPrompt.Monthly)
        val monthly = prompt as PendingWrappedPrompt.Monthly
        assertEquals(YearMonth.of(2027, 1), monthly.yearMonth)
        assertEquals("Hey, your Wrapped for January is ready!", monthly.title)
        assertEquals("Open Wrapped", monthly.primaryButtonLabel)
        assertFalse(monthly.isLateStarter)

        // Never nags twice once seen
        val second = WrappedAutoPromptEvaluator.evaluatePendingPrompt(
            habitsWithLogs = listOf(HabitWithLogs(habit, logs)),
            seenMonthlyKeys = setOf("2027-01"),
            seenYearlyKeys = setOf("2026"),
            today = feb4,
            locale = Locale.US
        )
        assertNull(second)
    }

    @Test
    fun lateStarter_scopesConsistencyFairlyAndSetsPlayfulMetadata() {
        val decStart = LocalDate.of(2026, 12, 23)
        val jan1 = LocalDate.of(2027, 1, 1)
        val habit = buildHabit(1L, "Stretch", createdAt = decStart)
        // Completed 8 of the 9 active days (Dec 23..Dec 31)
        val logs = (23..30).map { day ->
            HabitLogEntity(habit.id, LocalDate.of(2026, 12, day).toEpochDay(), 1)
        }

        val summary = WrappedCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(habit, logs)),
            period = WrappedPeriod.Month(YearMonth.of(2026, 12)),
            today = jan1,
            locale = Locale.US
        )

        assertTrue(summary.isLateStarter)
        assertEquals(decStart, summary.effectiveStartDate)
        assertEquals(9, summary.lateStarterWindowDays)
        assertEquals("Active for 9 days in December", summary.lateStarterSubtitle)
        // 8 / 9 = 89% (NOT 8 / 31 = 26%)
        assertEquals(89, summary.overallConsistencyPercent)
        assertTrue(summary.isUnlocked)
    }

    @Test
    fun completedPastMonthWithTwoActiveDays_unlocksWrappedStory() {
        val dec30 = LocalDate.of(2026, 12, 30)
        val jan1 = LocalDate.of(2027, 1, 1)
        val habit = buildHabit(1L, "Journal", createdAt = dec30)
        val logs = listOf(
            HabitLogEntity(habit.id, LocalDate.of(2026, 12, 30).toEpochDay(), 1),
            HabitLogEntity(habit.id, LocalDate.of(2026, 12, 31).toEpochDay(), 1)
        )

        val summary = WrappedCalculator.compute(
            habitsWithLogs = listOf(HabitWithLogs(habit, logs)),
            period = WrappedPeriod.Month(YearMonth.of(2026, 12)),
            today = jan1,
            locale = Locale.US
        )

        assertTrue(summary.isLateStarter)
        assertEquals(2, summary.lateStarterWindowDays)
        assertEquals(100, summary.overallConsistencyPercent)
        assertTrue(summary.isUnlocked)
        assertNotNull(summary.lateStarterSubtitle)
    }
}
