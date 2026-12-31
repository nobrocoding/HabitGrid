package com.example

import com.example.data.local.BackupHabit
import com.example.data.local.HabitBackupPayload
import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import com.example.domain.HabitStackResolver
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitStackResolverTest {

    private val today = LocalDate.of(2026, 12, 29) // Tuesday

    private fun habit(
        id: Long,
        name: String,
        stackedAfter: Long? = null,
        archived: Boolean = false,
        paused: Boolean = false,
        pauseUntil: Long? = null,
        scheduleType: ScheduleType = ScheduleType.DAILY,
        scheduledDaysMask: Int = HabitEntity.ALL_DAYS_MASK,
        polarity: HabitPolarity = HabitPolarity.BUILD,
        trackingType: TrackingType = TrackingType.BINARY,
        dailyTarget: Int = 1,
        sortOrder: Int = id.toInt()
    ) = HabitEntity(
        id = id,
        name = name,
        trackingType = trackingType,
        dailyTarget = dailyTarget,
        isArchived = archived,
        sortOrder = sortOrder,
        createdAtEpochDay = today.minusDays(30).toEpochDay(),
        scheduleType = scheduleType,
        scheduledDaysMask = scheduledDaysMask,
        polarity = polarity,
        isPaused = paused,
        pausedSinceEpochDay = if (paused) today.minusDays(2).toEpochDay() else null,
        pauseUntilEpochDay = pauseUntil,
        stackedAfterHabitId = stackedAfter
    )

    @Test
    fun cyclePrevention_blocksSelfAndDescendants() {
        val a = habit(1, "Drink Water")
        val b = habit(2, "Stretch", stackedAfter = 1)
        val c = habit(3, "Read 20 Pages", stackedAfter = 2)
        val d = habit(4, "Journal")
        val all = listOf(a, b, c, d)

        assertTrue(HabitStackResolver.wouldCreateCycle(all, 1, 1))
        assertTrue(HabitStackResolver.wouldCreateCycle(all, 1, 2))
        assertTrue(HabitStackResolver.wouldCreateCycle(all, 1, 3))
        assertFalse(HabitStackResolver.wouldCreateCycle(all, 1, 4))
        assertFalse(HabitStackResolver.wouldCreateCycle(all, 1, null))

        val eligibleForA = HabitStackResolver.eligibleParentHabits(all, editingHabitId = 1)
        assertEquals(listOf(4L), eligibleForA.map { it.id })

        val eligibleForC = HabitStackResolver.eligibleParentHabits(all, editingHabitId = 3)
        assertEquals(listOf(1L, 2L, 4L), eligibleForC.map { it.id })
    }

    @Test
    fun getFullChain_returnsOrderedSequenceFromAnyMember() {
        val a = habit(1, "Drink Water", sortOrder = 0)
        val b = habit(2, "Stretch", stackedAfter = 1, sortOrder = 1)
        val c = habit(3, "Meditate", stackedAfter = 2, sortOrder = 2)
        val d = habit(4, "Read 20 Pages", stackedAfter = 3, sortOrder = 3)
        val all = listOf(d, b, a, c)

        val expected = listOf(1L, 2L, 3L, 4L)
        assertEquals(expected, HabitStackResolver.getFullChain(1, all).map { it.id })
        assertEquals(expected, HabitStackResolver.getFullChain(2, all).map { it.id })
        assertEquals(expected, HabitStackResolver.getFullChain(4, all).map { it.id })
        assertEquals(
            "Drink Water → Stretch → Meditate → Read 20 Pages",
            HabitStackResolver.formatChainPreview(HabitStackResolver.getFullChain(2, all))
        )
    }

    @Test
    fun resolveNextDue_skipsCompletedPausedRestArchivedAndQuitHabits() {
        val mondayOnlyMask = 1 shl (DayOfWeek.MONDAY.value - 1) // today is Tuesday
        val start = habit(1, "Drink Water")
        val alreadyDone = habit(2, "Vitamins", stackedAfter = 1)
        val paused = habit(3, "Pushups", stackedAfter = 2, paused = true)
        val restDay = habit(4, "Run", stackedAfter = 3, scheduleType = ScheduleType.SPECIFIC_DAYS, scheduledDaysMask = mondayOnlyMask)
        val archived = habit(5, "Old Habit", stackedAfter = 4, archived = true)
        val quitHabit = habit(6, "No Sugar", stackedAfter = 5, polarity = HabitPolarity.QUIT)
        val dueNext = habit(7, "Read 20 Pages", stackedAfter = 6, trackingType = TrackingType.COUNTABLE, dailyTarget = 20)

        val all = listOf(start, alreadyDone, paused, restDay, archived, quitHabit, dueNext)
        val logs = mapOf(
            1L to listOf(HabitLogEntity(1L, today.toEpochDay(), 1)),
            2L to listOf(HabitLogEntity(2L, today.toEpochDay(), 1))
        )

        val next = HabitStackResolver.resolveNextDueHabitInChain(
            completedHabitId = 1L,
            habits = all,
            logsByHabitId = logs,
            today = today
        )
        assertNotNull(next)
        assertEquals(7L, next?.id)
        assertEquals("Read 20 Pages", next?.name)

        // When global Vacation Mode is enabled, no habit is due.
        val duringVacation = HabitStackResolver.resolveNextDueHabitInChain(
            completedHabitId = 1L,
            habits = all,
            logsByHabitId = logs,
            today = today,
            globalVacationEnabled = true,
            globalVacationSinceEpochDay = today.toEpochDay()
        )
        assertNull(duringVacation)
    }

    @Test
    fun sanitizeStackLinks_breaksCyclesAndDanglingRefs() {
        val a = habit(1, "A", stackedAfter = 3)
        val b = habit(2, "B", stackedAfter = 1)
        val c = habit(3, "C", stackedAfter = 2)
        val dangling = habit(4, "Dangling", stackedAfter = 999)
        val selfLoop = habit(5, "Self", stackedAfter = 5)

        val sanitized = HabitStackResolver.sanitizeStackLinks(listOf(a, b, c, dangling, selfLoop))
        val byId = sanitized.associateBy { it.id }

        assertNull(byId[4]?.stackedAfterHabitId)
        assertNull(byId[5]?.stackedAfterHabitId)
        // Verify no cycle remains starting from any habit
        for (h in sanitized) {
            assertFalse(HabitStackResolver.wouldCreateCycle(sanitized, h.id, h.stackedAfterHabitId))
        }
    }

    @Test
    fun previewStackLabel_showsFullResultingChain() {
        val a = habit(1, "Drink Water", sortOrder = 0)
        val b = habit(2, "Stretch", stackedAfter = 1, sortOrder = 1)
        val preview = HabitStackResolver.previewStackLabel(
            habits = listOf(a, b),
            parentId = 2L,
            editingHabitId = null,
            candidateName = "Read 20 Pages"
        )
        assertEquals("Drink Water → Stretch → Read 20 Pages", preview)
    }

    @Test
    fun backupPayload_roundTripsStackedAfterHabitId() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val payload = HabitBackupPayload(
            version = 5,
            exportedAtIso = "2026-12-29T00:00:00Z",
            habits = listOf(
                BackupHabit(id = 1, name = "Drink Water", createdAtIsoDate = "2026-12-01"),
                BackupHabit(id = 2, name = "Stretch", createdAtIsoDate = "2026-12-01", stackedAfterHabitId = 1)
            )
        )
        val encoded = json.encodeToString(HabitBackupPayload.serializer(), payload)
        val decoded = json.decodeFromString(HabitBackupPayload.serializer(), encoded)
        assertEquals(5, decoded.version)
        assertNull(decoded.habits[0].stackedAfterHabitId)
        assertEquals(1L, decoded.habits[1].stackedAfterHabitId)
    }
}
