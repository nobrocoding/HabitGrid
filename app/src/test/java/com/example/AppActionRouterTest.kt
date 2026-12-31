package com.example

import com.example.navigation.AppActionRouter
import com.example.navigation.AppActionTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AppActionRouterTest {

    @Test
    fun parseHabitGridUri_createTaskWithDateAndTime_autoCreates() {
        val result = AppActionRouter.parseHabitGridUri(
            scheme = "habitgrid",
            host = "tasks",
            path = "/add",
            queryParams = mapOf(
                "title" to "Buy milk",
                "date" to "2026-12-31",
                "time" to "18:00"
            )
        )
        assertTrue(result is AppActionTarget.AddTask)
        val task = result as AppActionTarget.AddTask
        assertEquals("Buy milk", task.title)
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), task.dueEpochDay)
        assertEquals(18 * 60, task.dueMinutes)
        assertTrue(task.autoCreate)
    }

    @Test
    fun parseHabitGridUri_createTaskEmptyTitle_opensEditor() {
        val result = AppActionRouter.parseHabitGridUri(
            scheme = "habitgrid",
            host = "tasks",
            path = "/add",
            queryParams = mapOf("time" to "09:30")
        )
        val task = result as AppActionTarget.AddTask
        assertEquals("", task.title)
        assertEquals(9 * 60 + 30, task.dueMinutes)
        assertFalse(task.autoCreate)
    }

    @Test
    fun parseHabitGridUri_malformedDateAndTime_doesNotCrash() {
        val result = AppActionRouter.parseHabitGridUri(
            scheme = "habitgrid",
            host = "tasks",
            path = "/add",
            queryParams = mapOf(
                "title" to "Call Alex",
                "date" to "not-a-date",
                "time" to "99:99"
            )
        )
        val task = result as AppActionTarget.AddTask
        assertEquals("Call Alex", task.title)
        assertNull(task.dueEpochDay)
        assertNull(task.dueMinutes)
        assertTrue(task.autoCreate)
    }

    @Test
    fun parseHabitGridUri_routesCoreDestinations() {
        assertEquals(AppActionTarget.OpenTasks, AppActionRouter.parseHabitGridUri("habitgrid", "tasks", ""))
        assertEquals(AppActionTarget.OpenHabits, AppActionRouter.parseHabitGridUri("habitgrid", "habits", "/"))
        assertEquals(AppActionTarget.OpenNewHabit, AppActionRouter.parseHabitGridUri("habitgrid", "habits", "/new"))
        assertEquals(AppActionTarget.OpenStats, AppActionRouter.parseHabitGridUri("habitgrid", "stats", ""))
        assertNull(AppActionRouter.parseHabitGridUri("https", "tasks", ""))
        assertNull(AppActionRouter.parseHabitGridUri("habitgrid", "unknown", ""))
    }

    @Test
    fun parseSharedText_handlesSingleLineMultiLineAndBlank() {
        assertNull(AppActionRouter.parseSharedText("   \n  "))

        val single = AppActionRouter.parseSharedText("Read atomic habits chapter 3")
        assertEquals("Read atomic habits chapter 3", single?.title)
        assertEquals("", single?.notes)
        assertFalse(single?.autoCreate == true)

        val multi = AppActionRouter.parseSharedText("Project kickoff\nBring notebook\nConfirm slides")
        assertEquals("Project kickoff", multi?.title)
        assertEquals("Bring notebook\nConfirm slides", multi?.notes)
        assertFalse(multi?.autoCreate == true)
    }
}
