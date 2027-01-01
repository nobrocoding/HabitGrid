package com.example.ai

import com.example.data.local.UserPreferences

/**
 * Smart Free-Tier Model Switcher.
 *
 * HARD SAFETY RULE:
 * Strictly rotates ONLY across the built-in Free-Tier text-only model pool.
 * NEVER auto-switches to any Paid-Tier model (`gemini-4-carbon`, `gemini-4-neon`,
 * `gemini-helium`, `gemini-3.1-pro-preview`, or custom paid IDs).
 */
object SmartModelSwitcher {

    val FREE_TIER_SWITCH_POOL: List<String> = listOf(
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-3.7-flash",
        "gemma-4",
        "gemini-2.5-flash-lite",
        "gemini-2.5-flash",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite"
    )

    /**
     * Returns an ordered, de-duplicated list of candidate model IDs for a single request
     * (max 1 attempt per model, preventing infinite loops).
     */
    fun candidateModels(
        primaryModelId: String,
        smartSwitchingEnabled: Boolean,
        excludedIds: Set<String>,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): List<String> {
        val cleanPrimary = GeminiInsightsClient.sanitizeModelId(primaryModelId)
            .ifBlank { GeminiInsightsClient.DEFAULT_MODEL_ID }
        val normalizedExcluded = excludedIds.map { GeminiInsightsClient.sanitizeModelId(it).lowercase() }.toSet()

        if (!smartSwitchingEnabled) {
            return listOf(cleanPrimary)
        }

        val candidates = linkedSetOf<String>()
        val tier = AiBillingTier.fromName(prefs.aiBillingTierName)
        val overrides = AiLimitPresets.decodeOverrides(prefs.aiModelOverridesJson)
        val usageMap = AiLimitPresets.decodeUsageMap(prefs.aiModelUsageJson)

        fun isLocallyAvailable(modelId: String): Boolean {
            if (!prefs.aiEnforceAppLimits || tier == AiBillingTier.UNLIMITED) return true
            val limits = AiLimitPresets.effectiveLimitsFor(modelId, tier, overrides)
            val usage = AiLimitPresets.normalizedUsageFor(modelId, usageMap, nowMillis)
            if (limits.rpdLimit > 0 && usage.rpdUsed >= limits.rpdLimit) return false
            if (limits.dailyTokenLimit > 0 && usage.dailyTokensUsed >= limits.dailyTokenLimit) return false
            if (limits.monthlyTokenLimit > 0 && usage.monthlyTokensUsed >= limits.monthlyTokenLimit) return false
            if (limits.rpmLimit > 0 && usage.recentRequestTimestamps.size >= limits.rpmLimit) return false
            return true
        }

        // 1. Primary model first if locally available
        if (isLocallyAvailable(cleanPrimary)) {
            candidates.add(cleanPrimary)
        }

        // 2. Strictly Free-Tier text-only fallbacks (never paid-only or excluded IDs)
        for (modelId in FREE_TIER_SWITCH_POOL) {
            if (modelId.lowercase() in normalizedExcluded) continue
            if (AiLimitPresets.isPaidOnlyModel(modelId)) continue
            if (isLocallyAvailable(modelId)) {
                candidates.add(modelId)
            }
        }

        return candidates.toList()
    }
}
