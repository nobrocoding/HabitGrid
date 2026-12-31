package com.example

import com.example.ai.GeminiInsightsClient
import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import com.example.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ScheduleQuitPauseAndModelPickerTest {

    private val tuesday = LocalDate.of(2026, 12, 29) // Tuesday

    @Test
    fun specificDaysSchedule_restDaysDoNotBreakStreakOrTriggerExpiry() {
        // Mon, Wed, Fri schedule
        val mwfMask = (1 shl 0) or (1 shl 2) or (1 shl 4)
        val habit = HabitEntity(
            id = 1,
            name = "Gym",
            createdAtEpochDay = tuesday.minusDays(14).toEpochDay(),
            scheduleType = ScheduleType.SPECIFIC_DAYS,
            scheduledDaysMask = mwfMask
        )
        assertFalse(habit.isScheduledOnDate(tuesday))
        assertEquals("Mon · Wed · Fri", habit.scheduleBadgeLabel(DayOfWeek.MONDAY))

        // Completed Mon Dec 28, Fri Dec 25, Wed Dec 23
        val logs = listOf(
            HabitLogEntity(1, tuesday.minusDays(1).toEpochDay(), 1),
            HabitLogEntity(1, tuesday.minusDays(4).toEpochDay(), 1),
            HabitLogEntity(1, tuesday.minusDays(6).toEpochDay(), 1)
        )
        val map = StreakCalculator.logEntitiesByEpochDay(logs)
        assertFalse(StreakCalculator.isDueToday(habit, map, tuesday))
        assertEquals(3, StreakCalculator.calculateCurrentStreakFromLogs(habit, map, tuesday))
        assertNull(StreakCalculator.detectExpiredStreak(habit, map, tuesday))
    }

    @Test
    fun intervalSchedule_respectsEveryNDays() {
        val created = tuesday.minusDays(4)
        val habit = HabitEntity(
            id = 2,
            name = "Water Plants",
            createdAtEpochDay = created.toEpochDay(),
            scheduleType = ScheduleType.INTERVAL,
            scheduleTargetCount = 2
        )
        assertTrue(habit.isScheduledOnDate(tuesday))
        assertFalse(habit.isScheduledOnDate(tuesday.minusDays(1)))
        assertEquals("Every 2 days", habit.scheduleBadgeLabel())
    }

    @Test
    fun timesPerWeekAndMonth_quotaSatisfiedHidesDueToday() {
        val weekly = HabitEntity(
            id = 3,
            name = "Run",
            createdAtEpochDay = tuesday.minusDays(20).toEpochDay(),
            scheduleType = ScheduleType.TIMES_PER_WEEK,
            scheduleTargetCount = 2
        )
        val logs = mapOf(
            tuesday.minusDays(1).toEpochDay() to HabitLogEntity(3, tuesday.minusDays(1).toEpochDay(), 1),
            tuesday.minusDays(8).toEpochDay() to HabitLogEntity(3, tuesday.minusDays(8).toEpochDay(), 1)
        )
        // Only 1 done in current Mon-Sun week -> still due
        assertTrue(StreakCalculator.isDueToday(weekly, logs, tuesday, DayOfWeek.MONDAY))
        assertEquals("2× / week", weekly.scheduleBadgeLabel())

        val monthly = weekly.copy(id = 4, scheduleType = ScheduleType.TIMES_PER_MONTH, scheduleTargetCount = 2)
        assertEquals("2× / month", monthly.scheduleBadgeLabel())
    }

    @Test
    fun quitHabit_binaryCleanStreakAndSlipBreaksToZero() {
        val created = tuesday.minusDays(4)
        val quit = HabitEntity(
            id = 10,
            name = "No Sugar",
            trackingType = TrackingType.BINARY,
            polarity = HabitPolarity.QUIT,
            createdAtEpochDay = created.toEpochDay()
        )
        assertEquals("Avoid", quit.polarityBadgeLabel())
        // 5 clean days (created..today inclusive)
        assertEquals(5, StreakCalculator.calculateCurrentStreakFromLogs(quit, emptyMap(), tuesday))

        // Slip today breaks streak to 0 and becomes revivable (prior 4-day streak)
        val slipLog = mapOf(tuesday.toEpochDay() to HabitLogEntity(10, tuesday.toEpochDay(), 1))
        assertEquals(0, StreakCalculator.calculateCurrentStreakFromLogs(quit, slipLog, tuesday))
        val expired = StreakCalculator.detectExpiredStreak(quit, slipLog, tuesday)
        assertNotNull(expired)
        assertEquals(4, expired?.previousStreak)
    }

    @Test
    fun quitHabit_countableRespectsDailyLimit() {
        val limitHabit = HabitEntity(
            id = 11,
            name = "Caffeine",
            trackingType = TrackingType.COUNTABLE,
            dailyTarget = 2,
            unit = "cups",
            polarity = HabitPolarity.QUIT,
            createdAtEpochDay = tuesday.minusDays(3).toEpochDay()
        )
        assertEquals("Limit: 2 cups", limitHabit.polarityBadgeLabel())
        val withinLimit = mapOf(tuesday.toEpochDay() to HabitLogEntity(11, tuesday.toEpochDay(), 2))
        assertFalse(StreakCalculator.isSlipDay(limitHabit, withinLimit[tuesday.toEpochDay()]))
        assertEquals(4, StreakCalculator.calculateCurrentStreakFromLogs(limitHabit, withinLimit, tuesday))

        val overLimit = mapOf(tuesday.toEpochDay() to HabitLogEntity(11, tuesday.toEpochDay(), 3))
        assertTrue(StreakCalculator.isSlipDay(limitHabit, overLimit[tuesday.toEpochDay()]))
        assertEquals(0, StreakCalculator.calculateCurrentStreakFromLogs(limitHabit, overLimit, tuesday))
    }

    @Test
    fun pauseAndVacationMode_freezeStreakAndSuppressExpiry() {
        val habit = HabitEntity(
            id = 20,
            name = "Read",
            createdAtEpochDay = tuesday.minusDays(10).toEpochDay(),
            isPaused = true,
            pausedSinceEpochDay = tuesday.minusDays(2).toEpochDay(),
            pauseUntilEpochDay = tuesday.plusDays(3).toEpochDay()
        )
        val logs = mapOf(
            tuesday.minusDays(3).toEpochDay() to HabitLogEntity(20, tuesday.minusDays(3).toEpochDay(), 1),
            tuesday.minusDays(4).toEpochDay() to HabitLogEntity(20, tuesday.minusDays(4).toEpochDay(), 1)
        )
        assertFalse(StreakCalculator.isDueToday(habit, logs, tuesday))
        assertEquals(2, StreakCalculator.calculateCurrentStreakFromLogs(habit, logs, tuesday))
        assertNull(StreakCalculator.detectExpiredStreak(habit, logs, tuesday))

        val unpaused = habit.copy(isPaused = false, pausedSinceEpochDay = null, pauseUntilEpochDay = null)
        assertFalse(
            StreakCalculator.isDueToday(
                unpaused, logs, tuesday,
                globalVacationEnabled = true,
                globalVacationSinceEpochDay = tuesday.minusDays(2).toEpochDay()
            )
        )
        assertEquals(
            2,
            StreakCalculator.calculateCurrentStreakFromLogs(
                unpaused, logs, tuesday,
                globalVacationEnabled = true,
                globalVacationSinceEpochDay = tuesday.minusDays(2).toEpochDay()
            )
        )
    }

    @Test
    fun geminiModelPicker_sanitizesAndParsesLiveModelsList() {
        assertEquals("gemini-2.5-flash", GeminiInsightsClient.sanitizeModelId("models/gemini-2.5-flash"))
        assertEquals("gemini-2.0-flash", GeminiInsightsClient.sanitizeModelId("  gemini-2.0-flash  "))

        val sampleJson = """
            {
              "models": [
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Text Embedding",
                  "supportedGenerationMethods": ["embedContent"]
                },
                {
                  "name": "models/gemini-2.0-flash",
                  "displayName": "Gemini 2.0 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-pro",
                  "displayName": "Gemini 2.5 Pro",
                  "supportedGenerationMethods": ["generateContent", "countTokens"]
                },
                {
                  "name": "models/gemini-2.5-flash",
                  "displayName": "Gemini 2.5 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiInsightsClient.parseModelsListJson(sampleJson)
        assertEquals(3, parsed.size)
        assertTrue(parsed.none { it.id.contains("embedding") })
        // Newer 2.5 models sorted ahead of 2.0
        assertTrue(parsed[0].id.startsWith("gemini-2.5"))
        assertTrue(GeminiInsightsClient.parseModelsListJson("{invalid").isEmpty())
    }
}
