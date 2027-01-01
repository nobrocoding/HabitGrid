package com.example.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth

enum class AiBillingTier(val label: String, val shortLabel: String) {
    FREE_TIER("Free Tier", "Free"),
    TIER_1_PAID("Tier 1 (Paid)", "Tier 1"),
    CUSTOM("Custom", "Custom"),
    UNLIMITED("Unlimited", "Unlimited");

    companion object {
        fun fromName(name: String?): AiBillingTier =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: FREE_TIER
    }
}

@Serializable
data class AiModelLimitOverride(
    val rpmLimit: Int = 10,
    val tpmLimit: Int = 250_000,
    /** 0 means Unlimited. */
    val rpdLimit: Int = 250,
    /** 0 means Unlimited. */
    val dailyTokenLimit: Int = 10_000,
    /** 0 means Unlimited. */
    val monthlyTokenLimit: Int = 100_000
)

@Serializable
data class AiModelUsageSnapshot(
    val rpdUsed: Int = 0,
    val tpmUsed: Int = 0,
    val dailyTokensUsed: Int = 0,
    val monthlyTokensUsed: Int = 0,
    val lastDailyResetEpochDay: Long = 0L,
    val lastMonthlyResetYm: String = "",
    val recentRequestTimestamps: List<Long> = emptyList()
)

object AiLimitPresets {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val PAID_ONLY_IDS = setOf(
        "gemini-4-carbon",
        "gemini-4-neon",
        "gemini-helium",
        "gemini-3.1-pro-preview"
    )

    private val FLASH_LITE_IDS = setOf(
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash-lite"
    )

    private val FLASH_IDS = setOf(
        "gemini-3.8-flash",
        "gemini-3.7-flash",
        "gemini-2.5-flash",
        "gemini-2.0-flash"
    )

    fun isPaidOnlyModel(modelId: String): Boolean =
        GeminiInsightsClient.sanitizeModelId(modelId).lowercase() in PAID_ONLY_IDS

    fun defaultPresetFor(modelId: String, tier: AiBillingTier): AiModelLimitOverride {
        val id = GeminiInsightsClient.sanitizeModelId(modelId).lowercase()
        return when (tier) {
            AiBillingTier.UNLIMITED -> AiModelLimitOverride(
                rpmLimit = 0,
                tpmLimit = 0,
                rpdLimit = 0,
                dailyTokenLimit = 0,
                monthlyTokenLimit = 0
            )
            AiBillingTier.TIER_1_PAID -> AiModelLimitOverride(
                rpmLimit = 150,
                tpmLimit = 1_000_000,
                rpdLimit = 0,
                dailyTokenLimit = 0,
                monthlyTokenLimit = 0
            )
            AiBillingTier.FREE_TIER, AiBillingTier.CUSTOM -> when {
                id == "gemini-4-hydrogen" -> AiModelLimitOverride(rpmLimit = 5, tpmLimit = 250_000, rpdLimit = 20)
                id == "gemma-4" -> AiModelLimitOverride(rpmLimit = 15, tpmLimit = 15_000, rpdLimit = 500)
                id in FLASH_LITE_IDS || id.contains("flash-lite") ->
                    AiModelLimitOverride(rpmLimit = 15, tpmLimit = 250_000, rpdLimit = 500)
                id in FLASH_IDS || id.contains("flash") ->
                    AiModelLimitOverride(rpmLimit = 10, tpmLimit = 250_000, rpdLimit = 250)
                id in PAID_ONLY_IDS ->
                    AiModelLimitOverride(rpmLimit = 5, tpmLimit = 250_000, rpdLimit = 20)
                else -> AiModelLimitOverride(rpmLimit = 10, tpmLimit = 250_000, rpdLimit = 250)
            }
        }
    }

    fun effectiveLimitsFor(
        modelId: String,
        tier: AiBillingTier,
        overrides: Map<String, AiModelLimitOverride>
    ): AiModelLimitOverride {
        val key = GeminiInsightsClient.sanitizeModelId(modelId)
        if (tier == AiBillingTier.UNLIMITED) return defaultPresetFor(key, AiBillingTier.UNLIMITED)
        return overrides[key] ?: defaultPresetFor(key, tier)
    }

    fun normalizedUsageFor(
        modelId: String,
        usageMap: Map<String, AiModelUsageSnapshot>,
        nowMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
        currentYm: String = YearMonth.now().toString()
    ): AiModelUsageSnapshot {
        val key = GeminiInsightsClient.sanitizeModelId(modelId)
        val raw = usageMap[key] ?: return AiModelUsageSnapshot(
            lastDailyResetEpochDay = todayEpochDay,
            lastMonthlyResetYm = currentYm
        )
        val sameDay = raw.lastDailyResetEpochDay == todayEpochDay
        val sameMonth = raw.lastMonthlyResetYm == currentYm
        val windowStart = nowMillis - 60_000L
        return raw.copy(
            rpdUsed = if (sameDay) raw.rpdUsed else 0,
            dailyTokensUsed = if (sameDay) raw.dailyTokensUsed else 0,
            monthlyTokensUsed = if (sameMonth) raw.monthlyTokensUsed else 0,
            lastDailyResetEpochDay = todayEpochDay,
            lastMonthlyResetYm = currentYm,
            recentRequestTimestamps = raw.recentRequestTimestamps.filter { it >= windowStart }.sorted()
        )
    }

    fun decodeOverrides(rawJson: String): Map<String, AiModelLimitOverride> =
        runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), AiModelLimitOverride.serializer()), rawJson)
        }.getOrDefault(emptyMap())

    fun encodeOverrides(map: Map<String, AiModelLimitOverride>): String =
        json.encodeToString(MapSerializer(String.serializer(), AiModelLimitOverride.serializer()), map)

    fun decodeUsageMap(rawJson: String): Map<String, AiModelUsageSnapshot> =
        runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), AiModelUsageSnapshot.serializer()), rawJson)
        }.getOrDefault(emptyMap())

    fun encodeUsageMap(map: Map<String, AiModelUsageSnapshot>): String =
        json.encodeToString(MapSerializer(String.serializer(), AiModelUsageSnapshot.serializer()), map)
}
