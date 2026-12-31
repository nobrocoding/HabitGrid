package com.example

import com.example.data.local.DailyHistoryLogger
import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.TrackingType
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class UnitCatalogTest {

    @Test
    fun filterSuggestions_ranksPrefixHitsAndIncludesCustomUnits() {
        val custom = listOf("chapters", "pods")
        val pMatches = UnitCatalog.filterSuggestions("p", custom)
        assertEquals(listOf("pages", "pods"), pMatches.take(2))
        assertTrue(pMatches.contains("reps"))
        assertTrue(pMatches.contains("steps"))
        assertTrue(pMatches.contains("cups"))
        assertTrue(pMatches.contains("chapters"))

        val chapMatches = UnitCatalog.filterSuggestions("chap", custom)
        assertEquals(listOf("chapters"), chapMatches)
    }

    @Test
    fun hasExactMatch_isCaseInsensitiveAndTrimmed() {
        val custom = listOf("chapters")
        assertTrue(UnitCatalog.hasExactMatch("  PAGES ", custom))
        assertTrue(UnitCatalog.hasExactMatch("l", custom))
        assertTrue(UnitCatalog.hasExactMatch("Chapters", custom))
        assertFalse(UnitCatalog.hasExactMatch("chapter", custom))
        assertFalse(UnitCatalog.hasExactMatch("   ", custom))
    }

    @Test
    fun formatValue_stripsTrailingZeroAndKeepsPrecision() {
        assertEquals("2", UnitCatalog.formatValue(2.0))
        assertEquals("250", UnitCatalog.formatValue(250.0))
        assertEquals("1.5", UnitCatalog.formatValue(1.5))
        assertEquals("0.25", UnitCatalog.formatValue(0.25))
        assertEquals("0", UnitCatalog.formatValue(0.0))
    }

    @Test
    fun displayUnit_handlesSingularPluralAbbreviationsAndTruncation() {
        assertEquals("glass", UnitCatalog.displayUnit("glasses", value = 1.0))
        assertEquals("glasses", UnitCatalog.displayUnit("glasses", value = 2.0))
        assertEquals("page", UnitCatalog.displayUnit("pages", value = 1.0))
        assertEquals("pages", UnitCatalog.displayUnit("pages", value = 20.0))
        assertEquals("chapter", UnitCatalog.displayUnit("chapters", value = 1.0))
        assertEquals("chapters", UnitCatalog.displayUnit("chapter", value = 3.0))

        // Invariant abbreviations stay untouched
        assertEquals("ml", UnitCatalog.displayUnit("ml", value = 1.0))
        assertEquals("ml", UnitCatalog.displayUnit("ml", value = 250.0))
        assertEquals("L", UnitCatalog.displayUnit("L", value = 1.5))
        assertEquals("km", UnitCatalog.displayUnit("km", value = 1.0))
        assertEquals("min", UnitCatalog.displayUnit("min", value = 30.0))
        assertEquals("hr", UnitCatalog.displayUnit("hr", value = 2.0))
        assertEquals("kcal", UnitCatalog.displayUnit("kcal", value = 500.0))
        assertEquals("oz", UnitCatalog.displayUnit("oz", value = 8.0))

        // Unusually long custom unit truncates cleanly in compact mode
        val compact = UnitCatalog.formatProgress(1.0, 2.0, "mindful_breaths", compact = true)
        assertTrue(compact.startsWith("1/2 "))
        assertTrue(compact.endsWith("…"))
    }

    @Test
    fun streakCalculator_evaluatesDecimalTargetsAndQuitLimits() {
        val today = LocalDate.of(2026, 12, 29)
        val buildWater = HabitEntity(
            id = 1L,
            name = "Hydrate",
            trackingType = TrackingType.COUNTABLE,
            dailyTarget = 2,
            dailyTargetDecimal = 2.0,
            quickStep = 0.5,
            unit = "L",
            createdAtEpochDay = today.minusDays(5).toEpochDay(),
            polarity = HabitPolarity.BUILD
        )

        val partialLog = HabitLogEntity(1L, today.toEpochDay(), count = 2, decimalCount = 1.5)
        val completeLog = HabitLogEntity(1L, today.toEpochDay(), count = 2, decimalCount = 2.0)

        assertFalse(StreakCalculator.isSatisfied(buildWater, partialLog))
        assertEquals(3, StreakCalculator.intensityLevel(buildWater, partialLog.effectiveCount()))
        assertTrue(StreakCalculator.isSatisfied(buildWater, completeLog))
        assertEquals(4, StreakCalculator.intensityLevel(buildWater, completeLog.effectiveCount()))

        val quitCaffeine = HabitEntity(
            id = 2L,
            name = "Coffee Limit",
            trackingType = TrackingType.COUNTABLE,
            dailyTarget = 2,
            dailyTargetDecimal = 2.0,
            quickStep = 0.5,
            unit = "cups",
            createdAtEpochDay = today.minusDays(5).toEpochDay(),
            polarity = HabitPolarity.QUIT
        )
        val underLimit = HabitLogEntity(2L, today.toEpochDay(), count = 2, decimalCount = 1.5)
        val overLimit = HabitLogEntity(2L, today.toEpochDay(), count = 3, decimalCount = 2.5)

        assertFalse(StreakCalculator.isSlipDay(quitCaffeine, underLimit))
        assertTrue(StreakCalculator.isSatisfied(quitCaffeine, underLimit))
        assertTrue(StreakCalculator.isSlipDay(quitCaffeine, overLimit))
        assertFalse(StreakCalculator.isSatisfied(quitCaffeine, overLimit))
    }

    @Test
    fun dailyHistoryLogger_formatsDecimalProgressWithUnit() {
        val date = LocalDate.of(2026, 12, 28)
        val habit = HabitEntity(
            id = 7L,
            name = "Water",
            trackingType = TrackingType.COUNTABLE,
            dailyTarget = 2,
            dailyTargetDecimal = 2.0,
            quickStep = 0.5,
            unit = "L",
            createdAtEpochDay = date.minusDays(2).toEpochDay()
        )
        val log = HabitLogEntity(
            habitId = 7L,
            epochDay = date.toEpochDay(),
            count = 2,
            decimalCount = 1.5,
            completedAtEpochMillis = date.atTime(18, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        )

        val line = DailyHistoryLogger.formatDailyLine(
            date = date,
            habit = habit,
            log = log,
            exceptions = emptyList(),
            zoneId = ZoneOffset.UTC
        )
        assertTrue("Expected '1.5/2 L' in '$line'", line.contains("1.5/2 L"))
        assertTrue("Expected 'missed' status for 1.5/2 L in '$line'", line.contains("| missed |"))
    }
}
