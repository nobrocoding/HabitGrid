package com.example

import com.example.ai.AiGuardrailStatus
import com.example.ai.GeminiInsightsClient
import com.example.data.local.HabitEntity
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.notifications.HabitReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class GeminiAndReminderTest {

    @Test
    fun guardrailChecksAllModesInPriorityOrder() {
        val now = 1_000_000L

        val localOnly = UserPreferences(aiLocalOnlyMode = true, aiHasApiKey = true)
        assertEquals(AiGuardrailStatus.LOCAL_ONLY, GeminiInsightsClient.evaluateGuardrail(localOnly, now).first)

        val noKey = UserPreferences(aiLocalOnlyMode = false, aiHasApiKey = false)
        assertEquals(AiGuardrailStatus.NO_KEY, GeminiInsightsClient.evaluateGuardrail(noKey, now).first)

        val dailyCap = UserPreferences(
            aiLocalOnlyMode = false,
            aiHasApiKey = true,
            aiDailyTokenLimit = 1000,
            aiDailyTokensUsed = 1000,
            aiMonthlyTokenLimit = 10_000,
            aiMonthlyTokensUsed = 1000
        )
        assertEquals(AiGuardrailStatus.DAILY_LIMIT_REACHED, GeminiInsightsClient.evaluateGuardrail(dailyCap, now).first)

        val monthlyCap = UserPreferences(
            aiLocalOnlyMode = false,
            aiHasApiKey = true,
            aiDailyTokenLimit = 5000,
            aiDailyTokensUsed = 500,
            aiMonthlyTokenLimit = 2000,
            aiMonthlyTokensUsed = 2000
        )
        assertEquals(AiGuardrailStatus.MONTHLY_LIMIT_REACHED, GeminiInsightsClient.evaluateGuardrail(monthlyCap, now).first)

        val rpmLimited = UserPreferences(
            aiLocalOnlyMode = false,
            aiHasApiKey = true,
            aiRpmLimit = 2,
            aiRecentRequestTimestamps = listOf(now - 20_000L, now - 5_000L)
        )
        val (rpmStatus, retrySeconds) = GeminiInsightsClient.evaluateGuardrail(rpmLimited, now)
        assertEquals(AiGuardrailStatus.RPM_LIMITED, rpmStatus)
        assertTrue(retrySeconds in 1..60)

        val ready = UserPreferences(
            aiLocalOnlyMode = false,
            aiHasApiKey = true,
            aiDailyTokenLimit = 5000,
            aiDailyTokensUsed = 200,
            aiMonthlyTokenLimit = 50_000,
            aiMonthlyTokensUsed = 500,
            aiRpmLimit = 5,
            aiRecentRequestTimestamps = listOf(now - 120_000L) // outside 60s window
        )
        assertEquals(AiGuardrailStatus.READY, GeminiInsightsClient.evaluateGuardrail(ready, now).first)
    }

    @Test
    fun computeNextTriggerRespectsScheduleAndSelectedDays() {
        val zone = ZoneId.of("UTC")
        // Tuesday, Dec 29 2026 at 09:00 UTC
        val now = ZonedDateTime.of(2026, 12, 29, 9, 0, 0, 0, zone)

        val unscheduled = HabitEntity(
            name = "No time",
            trackingType = TrackingType.BINARY,
            createdAtEpochDay = 20_000L
        )
        assertNull(HabitReminderScheduler.computeNextTriggerEpochMillis(unscheduled, now))

        val noDays = HabitEntity(
            name = "No days",
            scheduledHour = 10,
            scheduledMinute = 0,
            scheduledDaysMask = 0,
            reminderEnabled = true,
            createdAtEpochDay = 20_000L
        )
        assertNull(HabitReminderScheduler.computeNextTriggerEpochMillis(noDays, now))

        // Later today (10:30 UTC)
        val laterToday = HabitEntity(
            name = "Read",
            scheduledHour = 10,
            scheduledMinute = 30,
            scheduledDaysMask = HabitEntity.ALL_DAYS_MASK,
            reminderEnabled = true,
            createdAtEpochDay = 20_000L
        )
        val todayTrigger = HabitReminderScheduler.computeNextTriggerEpochMillis(laterToday, now)
        assertNotNull(todayTrigger)
        val todayZdt = Instant.ofEpochMilli(todayTrigger!!).atZone(zone)
        assertEquals(29, todayZdt.dayOfMonth)
        assertEquals(10, todayZdt.hour)
        assertEquals(30, todayZdt.minute)

        // Earlier today (07:00 UTC), only scheduled for Friday -> next Friday Jan 1, 2027
        val fridayOnlyMask = 1 shl (DayOfWeek.FRIDAY.value - 1)
        val fridayHabit = HabitEntity(
            name = "Review",
            scheduledHour = 7,
            scheduledMinute = 0,
            scheduledDaysMask = fridayOnlyMask,
            reminderEnabled = true,
            createdAtEpochDay = 20_000L
        )
        val fridayTrigger = HabitReminderScheduler.computeNextTriggerEpochMillis(fridayHabit, now)
        assertNotNull(fridayTrigger)
        val fridayZdt = Instant.ofEpochMilli(fridayTrigger!!).atZone(zone)
        assertEquals(DayOfWeek.FRIDAY, fridayZdt.dayOfWeek)
        assertEquals(2027, fridayZdt.year)
        assertEquals(1, fridayZdt.monthValue)
        assertEquals(1, fridayZdt.dayOfMonth)
    }
}
