package com.example

import com.example.ai.SmartModelSwitcher
import com.example.ai.WrappedAiCopyGenerator
import com.example.data.local.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSwitchingAndWrappedAiTest {

    @Test
    fun candidateModels_disabled_returnsOnlyPrimary() {
        val prefs = UserPreferences(aiSelectedModelId = "gemini-3.8-flash")
        val result = SmartModelSwitcher.candidateModels(
            primaryModelId = "gemini-3.8-flash",
            smartSwitchingEnabled = false,
            excludedIds = emptySet(),
            prefs = prefs
        )
        assertEquals(listOf("gemini-3.8-flash"), result)
    }

    @Test
    fun candidateModels_enabled_neverIncludesPaidModelsAndHonorsExclusions() {
        val prefs = UserPreferences(
            aiSelectedModelId = "gemini-4-hydrogen",
            aiEnforceAppLimits = true
        )
        val result = SmartModelSwitcher.candidateModels(
            primaryModelId = "gemini-4-hydrogen",
            smartSwitchingEnabled = true,
            excludedIds = setOf("gemini-2.0-flash", "gemini-2.0-flash-lite"),
            prefs = prefs
        )
        assertTrue(result.first() == "gemini-4-hydrogen")
        assertFalse(result.contains("gemini-2.0-flash"))
        assertFalse(result.contains("gemini-2.0-flash-lite"))
        assertFalse(result.contains("gemini-4-carbon"))
        assertFalse(result.contains("gemini-4-neon"))
        assertFalse(result.contains("gemini-helium"))
        assertFalse(result.contains("gemini-3.1-pro-preview"))
    }

    @Test
    fun parseCopyJson_handlesCodeFencesAndInvalidInput() {
        val fenced = """
            ```json
            {
              "personaBadge": "early craft",
              "personaTitle": "The Quiet Closer",
              "personaDescription": "You kept every small promise without a single loud gesture."
            }
            ```
        """.trimIndent()
        val parsed = WrappedAiCopyGenerator.parseCopyJson(fenced)
        assertNotNull(parsed)
        assertEquals("EARLY CRAFT", parsed?.personaBadge)
        assertEquals("The Quiet Closer", parsed?.personaTitle)

        assertNull(WrappedAiCopyGenerator.parseCopyJson("not valid json"))
    }
}
