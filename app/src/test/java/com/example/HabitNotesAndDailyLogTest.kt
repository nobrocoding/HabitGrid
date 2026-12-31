package com.example

import com.example.data.local.AppLockTimeout
import com.example.data.local.BackupLog
import com.example.data.local.BackupPreferences
import com.example.data.local.DailyHistoryLogger
import com.example.data.local.HabitBackupPayload
import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.TrackingType
import com.example.domain.StreakCalculator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HabitNotesAndDailyLogTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun cleanNote_trimsFlattensNewlinesAndDropsBlank() {
        val today = LocalDate.of(2026, 5, 10).toEpochDay()
        assertNull(HabitLogEntity(1L, today, 0, note = null).cleanNote())
        assertNull(HabitLogEntity(1L, today, 0, note = "   \n\t  ").cleanNote())
        assertEquals(
            "Great morning session",
            HabitLogEntity(1L, today, 1, note = "  Great\nmorning session  ").cleanNote()
        )
    }

    @Test
    fun formatDailyLine_appendsAndSanitizesNoteWhenPresent() {
        val date = LocalDate.of(2026, 5, 10)
        val habit = HabitEntity(
            id = 1L,
            name = "Read",
            trackingType = TrackingType.COUNTABLE,
            dailyTarget = 20,
            unit = "pages",
            createdAtEpochDay = date.minusDays(5).toEpochDay()
        )
        val logWithoutNote = HabitLogEntity(1L, date.toEpochDay(), count = 20, note = "   ")
        val lineNoNote = DailyHistoryLogger.formatDailyLine(
            date = date,
            habit = habit,
            log = logWithoutNote,
            exceptions = emptyList(),
            zoneId = ZoneId.of("UTC")
        )
        assertFalse(lineNoNote.contains("| note:"))

        val longNote = "Ch 3 | great plot\n" + "a".repeat(200)
        val logWithNote = HabitLogEntity(1L, date.toEpochDay(), count = 20, note = longNote)
        val lineWithNote = DailyHistoryLogger.formatDailyLine(
            date = date,
            habit = habit,
            log = logWithNote,
            exceptions = emptyList(),
            zoneId = ZoneId.of("UTC")
        )
        assertTrue(lineWithNote.contains(" | note: Ch 3 / great plot "))
        val notePart = lineWithNote.substringAfter(" | note: ")
        assertEquals(140, notePart.length)
        assertFalse(notePart.contains("|"))
        assertFalse(notePart.contains("\n"))
    }

    @Test
    fun backupV8RoundTrip_preservesNotesAndQuickTilePins() {
        val payload = HabitBackupPayload(
            version = 8,
            exportedAtIso = "2026-05-10T08:00:00Z",
            logs = listOf(
                BackupLog(
                    habitId = 42L,
                    isoDate = "2026-05-10",
                    count = 0,
                    isRevived = false,
                    note = "Rested knee today"
                )
            ),
            preferences = BackupPreferences(
                quickSettingsTileHabitIds = listOf(42L, 7L, 99L)
            )
        )

        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<HabitBackupPayload>(encoded)

        assertEquals(8, decoded.version)
        assertEquals("Rested knee today", decoded.logs.single().note)
        assertEquals(listOf(42L, 7L, 99L), decoded.preferences?.quickSettingsTileHabitIds)
    }

    @Test
    fun noteOnlyRow_doesNotCountAsCompletionOrSlip() {
        val today = LocalDate.of(2026, 5, 10)
        val buildHabit = HabitEntity(
            id = 1L,
            name = "Workout",
            trackingType = TrackingType.BINARY,
            createdAtEpochDay = today.minusDays(5).toEpochDay()
        )
        val noteOnlyLog = HabitLogEntity(
            habitId = 1L,
            epochDay = today.toEpochDay(),
            count = 0,
            isRevived = false,
            note = "Feeling sore"
        )
        val noteOnlyMap = mapOf(noteOnlyLog.epochDay to noteOnlyLog)
        assertEquals(0, StreakCalculator.calculateTotalCompletionsFromLogs(buildHabit, noteOnlyMap))
        assertEquals(0, StreakCalculator.calculateCurrentStreakFromLogs(buildHabit, noteOnlyMap, today))

        val quitHabit = HabitEntity(
            id = 2L,
            name = "No Sugar",
            trackingType = TrackingType.BINARY,
            polarity = HabitPolarity.QUIT,
            createdAtEpochDay = today.minusDays(5).toEpochDay()
        )
        val quitNoteOnlyLog = HabitLogEntity(
            habitId = 2L,
            epochDay = today.toEpochDay(),
            count = 0,
            isRevived = false,
            note = "Avoided donuts at office"
        )
        assertFalse(StreakCalculator.isSlipDay(quitHabit, quitNoteOnlyLog))
    }

    @Test
    fun appLockTimeout_fromNameParsesAllValuesWithSafeFallback() {
        assertEquals(AppLockTimeout.IMMEDIATE, AppLockTimeout.fromName("IMMEDIATE"))
        assertEquals(AppLockTimeout.ONE_MINUTE, AppLockTimeout.fromName("ONE_MINUTE"))
        assertEquals(AppLockTimeout.FIVE_MINUTES, AppLockTimeout.fromName("FIVE_MINUTES"))
        assertEquals(AppLockTimeout.FIFTEEN_MINUTES, AppLockTimeout.fromName("FIFTEEN_MINUTES"))
        assertEquals(AppLockTimeout.IMMEDIATE, AppLockTimeout.fromName(null))
        assertEquals(AppLockTimeout.IMMEDIATE, AppLockTimeout.fromName("UNKNOWN"))
    }
}
