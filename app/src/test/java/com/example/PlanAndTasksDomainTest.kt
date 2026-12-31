package com.example

import com.example.data.local.HabitEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.PlanBlockEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import com.example.domain.PlanAndTasksDomain
import com.example.domain.TimelineNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class PlanAndTasksDomainTest {

    @Test
    fun weekDatesContaining_honorsWeekStartDays() {
        val wed = LocalDate.of(2026, 12, 30) // Wednesday
        val monWeek = PlanAndTasksDomain.weekDatesContaining(wed, DayOfWeek.MONDAY)
        assertEquals(DayOfWeek.MONDAY, monWeek.first().dayOfWeek)
        assertEquals(7, monWeek.size)
        assertTrue(monWeek.contains(wed))

        val sunWeek = PlanAndTasksDomain.weekDatesContaining(wed, DayOfWeek.SUNDAY)
        assertEquals(DayOfWeek.SUNDAY, sunWeek.first().dayOfWeek)
        assertEquals(7, sunWeek.size)

        val satWeek = PlanAndTasksDomain.weekDatesContaining(wed, DayOfWeek.SATURDAY)
        assertEquals(DayOfWeek.SATURDAY, satWeek.first().dayOfWeek)
        assertEquals(7, satWeek.size)
    }

    @Test
    fun buildDayTimeline_combinesHabitsBlocksNowMarkerGapAndWindDown() {
        val today = LocalDate.of(2026, 12, 31)
        val epoch = today.toEpochDay()
        val habit = HabitWithLogs(
            habit = HabitEntity(
                id = 10L,
                name = "Morning Run",
                scheduledHour = 7,
                scheduledMinute = 0,
                createdAtEpochDay = epoch - 5
            ),
            logs = emptyList()
        )
        val block = PlanBlockEntity(
            id = 20L,
            title = "Deep Work",
            epochDay = epoch,
            startMinutes = 10 * 60,
            durationMinutes = 60
        )

        val nodes = PlanAndTasksDomain.buildDayTimeline(
            date = today,
            today = today,
            nowTime = LocalTime.of(8, 30),
            habitsWithLogs = listOf(habit),
            planBlocks = listOf(block),
            exceptions = emptyList(),
            vacationModeEnabled = false,
            vacationSinceEpochDay = null,
            windDownEnabled = true,
            windDownHour = 22,
            windDownMinute = 0
        )

        assertTrue(nodes.any { it is TimelineNode.HabitNode })
        assertTrue(nodes.any { it is TimelineNode.BlockNode })
        assertTrue(nodes.any { it is TimelineNode.NowMarker })
        assertTrue(nodes.any { it is TimelineNode.GapSlot })
        assertTrue(nodes.any { it is TimelineNode.WindDownNode })

        // Chronological ordering check
        val starts = nodes.map { it.sortStartMinutes }
        assertEquals(starts.sorted(), starts)
    }

    @Test
    fun mergeRemoteTask_prefersNewerUpdatedAtMillis() {
        val localOlder = TaskEntity(
            id = 5L,
            listId = 2L,
            title = "Local old",
            externalTaskId = "ext_1",
            updatedAtMillis = 1_000L
        )
        val remoteNewer = TaskEntity(
            id = 0L,
            listId = 99L,
            title = "Remote new",
            externalTaskId = "ext_1",
            updatedAtMillis = 2_000L
        )
        val merged1 = PlanAndTasksDomain.mergeRemoteTask(localOlder, remoteNewer)
        assertEquals(5L, merged1.id)
        assertEquals(2L, merged1.listId)
        assertEquals("Remote new", merged1.title)

        val localNewer = localOlder.copy(title = "Local wins", updatedAtMillis = 3_000L)
        val merged2 = PlanAndTasksDomain.mergeRemoteTask(localNewer, remoteNewer)
        assertEquals("Local wins", merged2.title)
        assertEquals(3_000L, merged2.updatedAtMillis)
    }

    @Test
    fun buildTaskTimelineSections_separatesOverdueTodayUpcomingAndCompleted() {
        val today = LocalDate.of(2026, 12, 31)
        val myList = TaskListEntity(id = 1L, name = "My Tasks", isDefault = true)
        val tasks = listOf(
            TaskEntity(id = 1L, listId = 1L, title = "Overdue item", dueEpochDay = today.minusDays(1).toEpochDay(), isCompleted = false),
            TaskEntity(id = 2L, listId = 1L, title = "Today open", dueEpochDay = today.toEpochDay(), isCompleted = false),
            TaskEntity(id = 3L, listId = 1L, title = "Today done", dueEpochDay = today.toEpochDay(), isCompleted = true),
            TaskEntity(id = 4L, listId = 1L, title = "Tomorrow", dueEpochDay = today.plusDays(1).toEpochDay(), isCompleted = false)
        )

        val sections = PlanAndTasksDomain.buildTaskTimelineSections(tasks, listOf(myList), today)
        val overdue = sections.first { it.isOverdue }
        val todaySec = sections.first { it.isToday }
        val tomorrowSec = sections.first { it.date == today.plusDays(1) }

        assertEquals(1, overdue.totalCount)
        assertEquals(1, todaySec.completedCount)
        assertEquals(2, todaySec.totalCount)
        assertEquals(1, todaySec.completedTasks.size)
        assertEquals(1, tomorrowSec.totalCount)
        assertFalse(tomorrowSec.isToday)
    }

    @Test
    fun buildAllTasksBuckets_classifiesAndFiltersSearch() {
        val today = LocalDate.of(2026, 12, 31)
        val tasks = listOf(
            TaskEntity(id = 1L, title = "Buy milk", dueEpochDay = today.toEpochDay()),
            TaskEntity(id = 2L, title = "Plan trip", dueEpochDay = today.plusDays(3).toEpochDay()),
            TaskEntity(id = 3L, title = "Read book", dueEpochDay = null),
            TaskEntity(id = 4L, title = "Done milk", dueEpochDay = today.toEpochDay(), isCompleted = true)
        )

        val all = PlanAndTasksDomain.buildAllTasksBuckets(tasks, today)
        assertEquals(1, all.today.size)
        assertEquals(1, all.upcoming.size)
        assertEquals(1, all.anytime.size)
        assertEquals(1, all.completed.size)

        val searched = PlanAndTasksDomain.buildAllTasksBuckets(tasks, today, searchQuery = "milk")
        assertEquals(1, searched.today.size)
        assertEquals(0, searched.upcoming.size)
        assertEquals(0, searched.anytime.size)
        assertEquals(1, searched.completed.size)
    }

    @Test
    fun deduplicateTimelineBlocks_prefersGoogleApiOverPhoneCalendar() {
        val epoch = LocalDate.of(2026, 12, 31).toEpochDay()
        val phoneDup = PlanBlockEntity(
            id = 1L,
            title = "Team Standup",
            epochDay = epoch,
            startMinutes = 9 * 60 + 30,
            durationMinutes = 30,
            externalCalendarId = "phone:42",
            externalEventId = "phone_evt:100:12345"
        )
        val googleMatch = PlanBlockEntity(
            id = 2L,
            title = "  team standup ",
            epochDay = epoch,
            startMinutes = 9 * 60 + 30,
            durationMinutes = 30,
            externalCalendarId = "primary",
            externalEventId = "g_evt_999"
        )
        val phoneUnique = PlanBlockEntity(
            id = 3L,
            title = "Dentist",
            epochDay = epoch,
            startMinutes = 14 * 60,
            durationMinutes = 60,
            externalCalendarId = "phone:7",
            externalEventId = "phone_evt:200:67890"
        )
        val localBlock = PlanBlockEntity(
            id = 4L,
            title = "Focus Writing",
            epochDay = epoch,
            startMinutes = 11 * 60,
            durationMinutes = 60
        )

        val result = PlanAndTasksDomain.deduplicateTimelineBlocks(
            listOf(phoneDup, googleMatch, phoneUnique, localBlock)
        )
        assertEquals(3, result.size)
        assertTrue(result.any { it.id == 2L })
        assertFalse(result.any { it.id == 1L })
        assertTrue(result.any { it.id == 3L })
        assertTrue(result.any { it.id == 4L })
    }
}
