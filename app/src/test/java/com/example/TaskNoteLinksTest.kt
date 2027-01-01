package com.example

import com.example.domain.TaskNoteLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskNoteLinksTest {

    @Test
    fun normalizeSafeHttpUrl_allowsOnlyHttpAndHttps() {
        assertEquals("https://example.com", TaskNoteLinks.normalizeSafeHttpUrl("https://example.com"))
        assertEquals("https://www.example.com/path", TaskNoteLinks.normalizeSafeHttpUrl("www.example.com/path"))
        assertEquals("http://docs.example.org", TaskNoteLinks.normalizeSafeHttpUrl("http://docs.example.org"))
        assertNull(TaskNoteLinks.normalizeSafeHttpUrl("javascript:alert(1)"))
        assertNull(TaskNoteLinks.normalizeSafeHttpUrl("file:///etc/passwd"))
        assertNull(TaskNoteLinks.normalizeSafeHttpUrl("not a url"))
    }

    @Test
    fun parseNoteLinks_parsesMarkdownAndBareUrls() {
        val text = "Check [HabitGrid](https://github.com/nobrocoding/HabitGrid) and www.android.com."
        val links = TaskNoteLinks.parseNoteLinks(text)
        assertEquals(2, links.size)
        assertEquals("HabitGrid", links[0].label)
        assertEquals("https://github.com/nobrocoding/HabitGrid", links[0].url)
        assertEquals("https://www.android.com", links[1].url)
        assertTrue(TaskNoteLinks.hasLinks(text))
    }
}
