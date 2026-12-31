package com.example

import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TrackingType
import com.example.domain.MotivationContext
import com.example.domain.MotivationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MotivationEngineTest {

    private fun habit(
        id: Long = 1L,
        name: String = "Read",
        createdAt: LocalDate
    ) = HabitEntity(
        id = id,
        name = name,
        trackingType = TrackingType.BINARY,
        createdAtEpochDay = createdAt.toEpochDay()
    )

    private fun completedLog(habitId: Long, date: LocalDate) = HabitLogEntity(
        habitId = habitId,
        epochDay = date.toEpochDay(),
        count = 1
    )

    @Test
    fun assessGlobalState_detectsAllCoreContextsAndHabitNames() {
        val today = LocalDate.of(2026, 12, 31)

        val vacationAssessment = MotivationEngine.assessGlobalState(
            habitsWithLogs = listOf(HabitWithLogs(habit(name = "Stretch", createdAt = today.minusDays(30)), emptyList())),
            today = today,
            exceptions = emptyList(),
            vacationModeEnabled = true,
            vacationSinceEpochDay = today.toEpochDay()
        )
        assertEquals(MotivationContext.PROTECTED_REST, vacationAssessment.context)
        assertEquals(listOf("Stretch"), vacationAssessment.habitNames)
        assertTrue(vacationAssessment.toCompactPromptContext().contains("focus_habit=Stretch"))

        val gapHabit = habit(name = "Run", createdAt = today.minusDays(30))
        val returningAssessment = MotivationEngine.assessGlobalState(
            habitsWithLogs = listOf(
                HabitWithLogs(gapHabit, listOf(completedLog(gapHabit.id, today.minusDays(4))))
            ),
            today = today,
            exceptions = emptyList(),
            vacationModeEnabled = false
        )
        assertEquals(MotivationContext.RETURNING_AFTER_GAP, returningAssessment.context)
        assertEquals(4, returningAssessment.daysSinceLastLog)
        assertTrue(
            returningAssessment.toCompactPromptContext("recent_log(done=0,missed=3,rest=0)")
                .contains("pattern=recent_log(done=0,missed=3,rest=0)")
        )

        val youngHabit = habit(createdAt = today.minusDays(5))
        val earlyAssessment = MotivationEngine.assessGlobalState(
            habitsWithLogs = listOf(
                HabitWithLogs(youngHabit, listOf(completedLog(youngHabit.id, today.minusDays(1))))
            ),
            today = today,
            exceptions = emptyList(),
            vacationModeEnabled = false
        )
        assertEquals(MotivationContext.EARLY_STARTER, earlyAssessment.context)

        val matureHabit = habit(createdAt = today.minusDays(40))
        val strugglingAssessment = MotivationEngine.assessGlobalState(
            habitsWithLogs = listOf(
                HabitWithLogs(
                    matureHabit,
                    listOf(
                        completedLog(matureHabit.id, today.minusDays(1)),
                        completedLog(matureHabit.id, today.minusDays(6))
                    )
                )
            ),
            today = today,
            exceptions = emptyList(),
            vacationModeEnabled = false
        )
        assertEquals(MotivationContext.STRUGGLING, strugglingAssessment.context)

        val rollHabit = habit(createdAt = today.minusDays(40))
        val rollLogs = (1L..8L).map { offset -> completedLog(rollHabit.id, today.minusDays(offset)) }
        val rollAssessment = MotivationEngine.assessGlobalState(
            habitsWithLogs = listOf(HabitWithLogs(rollHabit, rollLogs)),
            today = today,
            exceptions = emptyList(),
            vacationModeEnabled = false
        )
        assertEquals(MotivationContext.ON_A_ROLL, rollAssessment.context)
    }

    @Test
    fun isReturningHabitBeforeCheckIn_requiresThreePlusDayGap() {
        val today = LocalDate.of(2026, 12, 31)
        val h = habit(name = "Journal", createdAt = today.minusDays(30))

        val oneDayGap = HabitWithLogs(h, listOf(completedLog(h.id, today.minusDays(1))))
        val twoDayGap = HabitWithLogs(h, listOf(completedLog(h.id, today.minusDays(2))))
        val threeDayGap = HabitWithLogs(h, listOf(completedLog(h.id, today.minusDays(3))))
        val fiveDayGap = HabitWithLogs(h, listOf(completedLog(h.id, today.minusDays(5))))
        val noPreviousLogs = HabitWithLogs(h, emptyList())

        assertFalse(MotivationEngine.isReturningHabitBeforeCheckIn(oneDayGap, today))
        assertFalse(MotivationEngine.isReturningHabitBeforeCheckIn(twoDayGap, today))
        assertFalse(MotivationEngine.isReturningHabitBeforeCheckIn(noPreviousLogs, today))
        assertTrue(MotivationEngine.isReturningHabitBeforeCheckIn(threeDayGap, today))
        assertTrue(MotivationEngine.isReturningHabitBeforeCheckIn(fiveDayGap, today))

        val summary = MotivationEngine.buildReturningContextSummary(fiveDayGap, today, "recent_log(done=1,missed=4,rest=0)")
        assertTrue(summary.contains("habit=Journal"))
        assertTrue(summary.contains("days_away=5"))
        assertTrue(summary.contains("pattern=recent_log(done=1,missed=4,rest=0)"))
    }

    @Test
    fun sanitizeAiLine_stripsQuotesExclamationsAndCapsLength() {
        assertEquals(
            "Keep it light today. One check-in counts.",
            MotivationEngine.sanitizeAiLine("  \"Keep it light today!!!\nOne check-in counts!!\"  ")
        )
        assertNull(MotivationEngine.sanitizeAiLine("   "))
        assertNull(MotivationEngine.sanitizeAiLine("Hi!"))
        assertNull(
            MotivationEngine.sanitizeAiLine(
                "One two three four five six seven eight nine ten eleven twelve thirteen"
            )
        )
    }

    @Test
    fun compactTailPattern_summarizesLocalHistoryLines() {
        val sampleLines = listOf(
            "2026-12-28 | Mon | Read | completed | 20/20 pages | 09:00 PM",
            "2026-12-29 | Tue | Read | missed | 0/20 pages | -",
            "2026-12-30 | Wed | Read | exception:sick | 0/20 pages | -"
        )
        val summary = MotivationEngine.compactTailPattern(sampleLines)
        assertNotNull(summary)
        assertEquals("recent_log(done=1,missed=1,rest=1)", summary)
        assertNull(MotivationEngine.compactTailPattern(emptyList()))
    }
}
