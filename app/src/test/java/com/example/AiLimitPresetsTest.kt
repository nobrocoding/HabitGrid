package com.example

import com.example.ai.AiBillingTier
import com.example.ai.AiGuardrailStatus
import com.example.ai.AiLimitPresets
import com.example.ai.AiModelLimitOverride
import com.example.ai.GeminiInsightsClient
import com.example.data.local.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiLimitPresetsTest {

    @Test
    fun defaultPresets_matchFreeTierAndPaidTierSpecs() {
        val hydrogen = AiLimitPresets.defaultPresetFor("gemini-4-hydrogen", AiBillingTier.FREE_TIER)
        assertEquals(5, hydrogen.rpmLimit)
        assertEquals(250_000, hydrogen.tpmLimit)
        assertEquals(20, hydrogen.rpdLimit)

        val flash = AiLimitPresets.defaultPresetFor("gemini-3.8-flash", AiBillingTier.FREE_TIER)
        assertEquals(10, flash.rpmLimit)
        assertEquals(250, flash.rpdLimit)

        val lite = AiLimitPresets.defaultPresetFor("gemini-3.5-flash-lite", AiBillingTier.FREE_TIER)
        assertEquals(15, lite.rpmLimit)
        assertEquals(500, lite.rpdLimit)

        val gemma = AiLimitPresets.defaultPresetFor("gemma-4", AiBillingTier.FREE_TIER)
        assertEquals(15, gemma.rpmLimit)
        assertEquals(15_000, gemma.tpmLimit)
        assertEquals(500, gemma.rpdLimit)

        val tier1 = AiLimitPresets.defaultPresetFor("gemini-3.8-flash", AiBillingTier.TIER_1_PAID)
        assertEquals(150, tier1.rpmLimit)
        assertEquals(1_000_000, tier1.tpmLimit)
        assertEquals(0, tier1.rpdLimit)

        assertTrue(AiLimitPresets.isPaidOnlyModel("gemini-4-carbon"))
        assertFalse(AiLimitPresets.isPaidOnlyModel("gemini-3.8-flash"))
    }

    @Test
    fun evaluateGuardrail_skipsAppCapsWhenDisabledOrUnlimited() {
        val base = UserPreferences(
            aiLocalOnlyMode = false,
            aiHasApiKey = true,
            aiDailyTokensUsed = 999_999,
            aiDailyTokenLimit = 100
        )
        val disabled = base.copy(aiEnforceAppLimits = false)
        assertEquals(AiGuardrailStatus.READY, GeminiInsightsClient.evaluateGuardrail(disabled).first)

        val unlimited = base.copy(aiEnforceAppLimits = true, aiBillingTierName = AiBillingTier.UNLIMITED.name)
        assertEquals(AiGuardrailStatus.READY, GeminiInsightsClient.evaluateGuardrail(unlimited).first)
    }

    @Test
    fun overrideSerialization_roundTripsCleanly() {
        val orig = mapOf(
            "gemini-4-hydrogen" to AiModelLimitOverride(rpmLimit = 8, tpmLimit = 100_000, rpdLimit = 40)
        )
        val encoded = AiLimitPresets.encodeOverrides(orig)
        val decoded = AiLimitPresets.decodeOverrides(encoded)
        assertEquals(orig, decoded)
    }

    @Test
    fun isTextOnlyModel_filtersOutNonTextModels() {
        assertTrue(GeminiInsightsClient.isTextOnlyModel("gemini-4-hydrogen"))
        assertTrue(GeminiInsightsClient.isTextOnlyModel("gemini-3.8-flash"))
        assertTrue(GeminiInsightsClient.isTextOnlyModel("gemma-4"))
        assertFalse(GeminiInsightsClient.isTextOnlyModel("imagen-3.0-generate-002"))
        assertFalse(GeminiInsightsClient.isTextOnlyModel("veo-2.0-generate-001"))
        assertFalse(GeminiInsightsClient.isTextOnlyModel("gemini-2.5-flash-tts"))
        assertFalse(GeminiInsightsClient.isTextOnlyModel("text-embedding-004"))
        assertFalse(GeminiInsightsClient.isTextOnlyModel("gemini-2.0-flash-live-001"))
        assertFalse(GeminiInsightsClient.isTextOnlyModel("gemini-2.5-computer-use-preview"))
    }
}
