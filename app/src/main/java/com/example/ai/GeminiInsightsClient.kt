package com.example.ai

import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.domain.StatsSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.format.TextStyle
import java.util.Locale

@Serializable
data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val description: String = "",
    val inputTokenLimit: Int = 0,
    val outputTokenLimit: Int = 0,
    val badges: List<String> = emptyList(),
    val isFreeTier: Boolean? = null
)

sealed interface TestModelResult {
    data class Success(
        val modelId: String,
        val latencyMs: Long,
        val reply: String,
        val tokensUsed: Int = 0
    ) : TestModelResult

    data class Failure(
        val modelId: String,
        val statusCode: Int?,
        val message: String
    ) : TestModelResult
}

enum class AiGuardrailStatus {
    READY,
    LOCAL_ONLY,
    NO_KEY,
    DAILY_LIMIT_REACHED,
    MONTHLY_LIMIT_REACHED,
    RPM_LIMITED
}

sealed interface AiInsightResult {
    data class Success(
        val text: String,
        val tokensUsed: Int,
        val statusBadge: String = "Gemini AI",
        val modelName: String = ""
    ) : AiInsightResult

    data class Fallback(
        val reason: AiGuardrailStatus?,
        val statusBadge: String,
        val message: String,
        val retryAfterSeconds: Int = 0
    ) : AiInsightResult
}

object GeminiInsightsClient {
    const val DEFAULT_MODEL_ID = "gemini-2.5-flash"
    const val DEFAULT_MODEL_DISPLAY_NAME = "Gemini 2.5 Flash"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000

    /**
     * Built-in catalog of Free (2.0+ through newest) and Paid Gemini models so users can search,
     * filter, and select a model immediately without hunting down or manually typing IDs.
     */
    val builtInModelCatalog: List<GeminiModelOption> = listOf(
        // Free Tier Eligible (Newest -> Gemini 2.0)
        GeminiModelOption(
            id = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            description = "Recommended entry Gemini 4 model (1M context, thinking levels)",
            badges = listOf("Free"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            description = "Fast high-throughput workhorse (1M context)",
            badges = listOf("Free"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            description = "Ultra-fast, lowest token cost for lightweight tasks",
            badges = listOf("Free"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-3.1-flash-lite",
            displayName = "Gemini 3.1 Flash-Lite",
            description = "Lightweight Flash Lite option",
            badges = listOf("Free"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-3.7-flash",
            displayName = "Gemini 3.7 Flash",
            description = "Fast Flash alias (auto-routes to current Flash)",
            badges = listOf("Free"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemma-4",
            displayName = "Gemma 4",
            description = "Open-weights model (where hosted)",
            badges = listOf("Free", "Open"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-2.5-flash-lite",
            displayName = "Gemini 2.5 Flash-Lite",
            description = "Low-latency cost-efficient 2.5 Lite (optional thinking)",
            badges = listOf("Free"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            description = "Legacy 2.5 Flash (may auto-route to newer Flash)",
            badges = listOf("Free", "Legacy"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-2.0-flash",
            displayName = "Gemini 2.0 Flash",
            description = "Legacy 2.0 Flash (deprecated/fallback endpoint)",
            badges = listOf("Free", "Legacy"),
            isFreeTier = true
        ),
        GeminiModelOption(
            id = "gemini-2.0-flash-lite",
            displayName = "Gemini 2.0 Flash-Lite",
            description = "Legacy 2.0 Flash-Lite (deprecated/fallback endpoint)",
            badges = listOf("Free", "Legacy"),
            isFreeTier = true
        ),
        // Paid Tier Only (Requires Billing)
        GeminiModelOption(
            id = "gemini-4-carbon",
            displayName = "Gemini 4 Carbon",
            description = "Top-tier frontier reasoning",
            badges = listOf("Paid"),
            isFreeTier = false
        ),
        GeminiModelOption(
            id = "gemini-4-neon",
            displayName = "Gemini 4 Neon",
            description = "Balanced frontier intelligence & speed",
            badges = listOf("Paid"),
            isFreeTier = false
        ),
        GeminiModelOption(
            id = "gemini-helium",
            displayName = "Gemini Helium",
            description = "High-performance parallel reasoning",
            badges = listOf("Paid"),
            isFreeTier = false
        ),
        GeminiModelOption(
            id = "gemini-3.1-pro-preview",
            displayName = "Gemini 3.1 Pro Preview",
            description = "Advanced multimodal reasoning",
            badges = listOf("Paid"),
            isFreeTier = false
        )
    )

    /**
     * Merges live API-fetched models cleanly onto [builtInModelCatalog], preserving built-in
     * badges/descriptions for known IDs while surfacing any newly released models below.
     */
    private val NON_TEXT_MODEL_KEYWORDS = listOf(
        "imagen", "veo", "aqa", "native-audio", "whisper", "tts",
        "embedding", "embed", "live", "robotics", "computer-use",
        "audio", "video", "image", "lyria", "music", "transcribe",
        "speech", "realtime", "bidi"
    )

    /** Returns true strictly for text-generation models (excludes image/video/audio/TTS/embed/live/etc.). */
    fun isTextOnlyModel(id: String, displayName: String = "", description: String = ""): Boolean {
        val idLower = sanitizeModelId(id).lowercase(Locale.ROOT)
        if (idLower.isBlank()) return false
        if (NON_TEXT_MODEL_KEYWORDS.any { it in idLower }) return false
        val nameLower = displayName.lowercase(Locale.ROOT)
        if (NON_TEXT_MODEL_KEYWORDS.any { it == "tts" && "tts" in nameLower || it == "imagen" && "imagen" in nameLower || it == "veo" && "veo" in nameLower }) {
            return false
        }
        return true
    }

    /**
     * Merges live API-fetched models cleanly onto [builtInModelCatalog], filtering out any
     * non-text or stale cached entries automatically.
     */
    fun mergeWithBuiltInCatalog(apiModels: List<GeminiModelOption>): List<GeminiModelOption> {
        val byId = linkedMapOf<String, GeminiModelOption>()
        builtInModelCatalog.forEach { byId[it.id] = it }
        apiModels
            .filter { isTextOnlyModel(it.id, it.displayName, it.description) }
            .forEach { remote ->
                val existing = byId[remote.id]
                if (existing != null) {
                    byId[remote.id] = existing.copy(
                        inputTokenLimit = if (remote.inputTokenLimit > 0) remote.inputTokenLimit else existing.inputTokenLimit,
                        outputTokenLimit = if (remote.outputTokenLimit > 0) remote.outputTokenLimit else existing.outputTokenLimit
                    )
                } else {
                    byId[remote.id] = remote
                }
            }
        return byId.values.toList()
    }

    private val jsonParser = Json {
        ignoreUnknownKeys = true
    }

    /** Strips optional `models/` prefix and whitespace from any user-typed or API-returned model ID. */
    fun sanitizeModelId(raw: String): String =
        raw.trim().removePrefix("models/").trim()

    /**
     * Pure parser for `GET /v1beta/models` response JSON.
     * Filters strictly to `generateContent`-capable models and sorts newer Gemini models first.
     */
    fun parseModelsListJson(rawJson: String): List<GeminiModelOption> {
        val root = runCatching { jsonParser.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return emptyList()
        val array = root["models"] as? JsonArray ?: return emptyList()

        val parsed = array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val methods = (obj["supportedGenerationMethods"] as? JsonArray)
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                .orEmpty()
            if ("generateContent" !in methods) return@mapNotNull null

            val rawName = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val id = sanitizeModelId(rawName)
            if (id.isBlank()) return@mapNotNull null

            val displayName = obj["displayName"]?.jsonPrimitive?.contentOrNull
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: id
            val description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
            if (!isTextOnlyModel(id, displayName, description)) return@mapNotNull null
            val inputLimit = obj["inputTokenLimit"]?.jsonPrimitive?.intOrNull ?: 0
            val outputLimit = obj["outputTokenLimit"]?.jsonPrimitive?.intOrNull ?: 0

            GeminiModelOption(
                id = id,
                displayName = displayName,
                description = description,
                inputTokenLimit = inputLimit,
                outputTokenLimit = outputLimit
            )
        }

        return parsed.distinctBy { it.id }.sortedWith(
            compareByDescending<GeminiModelOption> { it.id.startsWith("gemini-") }
                .thenByDescending { modelVersionRank(it.id) }
                .thenBy { it.id }
        )
    }

    private fun modelVersionRank(id: String): Int {
        val lower = id.lowercase(Locale.ROOT)
        val majorMinor = Regex("""gemini-(\d+)(?:\.(\d+))?""").find(lower)
        val score = if (majorMinor != null) {
            val major = majorMinor.groupValues[1].toIntOrNull() ?: 0
            val minor = majorMinor.groupValues[2].toIntOrNull() ?: 0
            major * 100 + minor * 10
        } else 0
        val tierBonus = when {
            "flash-lite" in lower -> 2
            "flash" in lower -> 4
            "pro" in lower -> 3
            else -> 1
        }
        return score + tierBonus
    }

    /** Pure check so guardrails are easily unit-testable without Android Context or network. */
    fun evaluateGuardrail(
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<AiGuardrailStatus, Int> {
        if (prefs.aiLocalOnlyMode) return AiGuardrailStatus.LOCAL_ONLY to 0
        if (!prefs.aiHasApiKey) return AiGuardrailStatus.NO_KEY to 0

        val tier = AiBillingTier.fromName(prefs.aiBillingTierName)
        if (!prefs.aiEnforceAppLimits || tier == AiBillingTier.UNLIMITED) {
            return AiGuardrailStatus.READY to 0
        }

        val overrides = AiLimitPresets.decodeOverrides(prefs.aiModelOverridesJson)
        val limits = AiLimitPresets.effectiveLimitsFor(prefs.aiSelectedModelId, tier, overrides)
        val usageMap = AiLimitPresets.decodeUsageMap(prefs.aiModelUsageJson)
        val usage = AiLimitPresets.normalizedUsageFor(prefs.aiSelectedModelId, usageMap, nowMillis)

        val effectiveDailyUsed = maxOf(usage.dailyTokensUsed, prefs.aiDailyTokensUsed)
        val effectiveMonthlyUsed = maxOf(usage.monthlyTokensUsed, prefs.aiMonthlyTokensUsed)

        if (limits.dailyTokenLimit > 0 && effectiveDailyUsed >= limits.dailyTokenLimit) {
            return AiGuardrailStatus.DAILY_LIMIT_REACHED to 0
        }
        if (limits.monthlyTokenLimit > 0 && effectiveMonthlyUsed >= limits.monthlyTokenLimit) {
            return AiGuardrailStatus.MONTHLY_LIMIT_REACHED to 0
        }
        if (limits.rpdLimit > 0 && usage.rpdUsed >= limits.rpdLimit) {
            return AiGuardrailStatus.DAILY_LIMIT_REACHED to 0
        }

        val windowStart = nowMillis - 60_000L
        val recentInWindow = (usage.recentRequestTimestamps + prefs.aiRecentRequestTimestamps)
            .distinct()
            .filter { it >= windowStart }
            .sorted()
        if (limits.rpmLimit > 0 && recentInWindow.size >= limits.rpmLimit) {
            val oldest = recentInWindow.first()
            val retrySeconds = (((oldest + 60_000L) - nowMillis) / 1000L).toInt().coerceAtLeast(1)
            return AiGuardrailStatus.RPM_LIMITED to retrySeconds
        }
        return AiGuardrailStatus.READY to 0
    }

    fun buildSummaryPrompt(stats: StatsSnapshot, userQuestion: String?): String {
        val sb = StringBuilder()
        sb.appendLine("You are a concise habit coach analyzing a user's offline habit summary.")
        sb.appendLine("Keep the reply under 130 words, practical, warm, and bullet-free unless helpful.")
        sb.appendLine()
        sb.appendLine("Stats snapshot:")
        sb.appendLine("- Weekly consistency: ${stats.weeklyConsistencyPercent}% (${stats.weeklyTotalCompletions}/${stats.weeklyPossibleCompletions})")
        sb.appendLine("- Current month rate: ${stats.currentMonthRatePercent}% (${stats.monthOverMonthDeltaPercent}% vs last month)")
        sb.appendLine("- Active streaks: ${stats.activeStreaksCount}")
        stats.strongestDayOfWeek?.let {
            sb.appendLine("- Strongest day: ${it.getDisplayName(TextStyle.FULL, Locale.getDefault())}")
        }
        stats.weakestDayOfWeek?.let {
            sb.appendLine("- Day most often skipped: ${it.getDisplayName(TextStyle.FULL, Locale.getDefault())}")
        }
        sb.appendLine("- Yearly projection: ${stats.yearlyProjection.projectedAnnualCheckIns} check-ins/yr, ~${stats.yearlyProjection.estimatedReviveCoinsNext12Months} Revive Coins")
        sb.appendLine("- Habits:")
        stats.rankedHabits.take(10).forEach { h ->
            val avgTime = stats.habitAverageTimes.firstOrNull { it.habitId == h.habitWithLogs.habit.id }?.formattedTime
            val timePart = if (avgTime != null) ", avg time $avgTime" else ""
            val kind = if (h.habitWithLogs.habit.isQuitHabit) " [Quit]" else ""
            sb.appendLine("  * ${h.habitWithLogs.habit.name}$kind: ${h.completionRate30d}% (30d), streak ${h.currentStreak}d, best ${h.longestStreak}d$timePart")
        }
        sb.appendLine()
        val promptQuestion = userQuestion?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Identify my strongest timing/day patterns and suggest 2 concrete scheduling or goal tweaks."
        sb.appendLine("User question: $promptQuestion")
        return sb.toString()
    }

    private fun friendlyHttpMessage(code: Int, modelId: String, contextVerb: String): String = when (code) {
        404 -> "Model \"$modelId\" not found (404). Pick another model or refresh available models."
        403 -> "Access denied (403) for \"$modelId\". Your API key tier may not include this model."
        400, 401 -> "Invalid API key or request ($code). Verify your key in Settings."
        429 -> "Quota or rate limit reached (429) for \"$modelId\". Try a lighter model or wait a moment."
        else -> "Unable to $contextVerb (HTTP $code). Check connection or model availability."
    }

    suspend fun fetchAvailableModels(
        preferencesRepository: PreferencesRepository
    ): Result<List<GeminiModelOption>> {
        val encrypted = preferencesRepository.getEncryptedApiKey()
        val apiKey = encrypted?.let { SecureKeyStore.decrypt(it) }?.trim()
        if (apiKey.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Save your Gemini API key first to load available models."))
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
                val endpoint = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models?key=$encodedKey&pageSize=100"
                )
                val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val rawResponse = stream?.let {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
                }.orEmpty()
                conn.disconnect()

                if (code !in 200..299) {
                    throw IllegalStateException(
                        when (code) {
                            400, 401, 403 -> "API key rejected ($code). Check your Gemini API key."
                            429 -> "Rate limit hit (429). Try again shortly."
                            else -> "Could not fetch models (HTTP $code)."
                        }
                    )
                }

                val models = parseModelsListJson(rawResponse)
                if (models.isEmpty()) {
                    throw IllegalStateException("No generateContent-capable models returned for this key.")
                }
                preferencesRepository.setAiAvailableModelsCache(models)
                models
            }
        }
    }

    suspend fun testModel(
        preferencesRepository: PreferencesRepository,
        modelId: String
    ): TestModelResult {
        val cleanId = sanitizeModelId(modelId).ifBlank { DEFAULT_MODEL_ID }
        val encrypted = preferencesRepository.getEncryptedApiKey()
        val apiKey = encrypted?.let { SecureKeyStore.decrypt(it) }?.trim()
        if (apiKey.isNullOrBlank()) {
            return TestModelResult.Failure(cleanId, null, "Save a Gemini API key first.")
        }

        return withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            runCatching {
                val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
                val endpoint = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/$cleanId:generateContent?key=$encodedKey"
                )

                fun executePing(includeThinkingBudgetZero: Boolean): Pair<Int, String> {
                    val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    }
                    val body = buildJsonObject {
                        put("contents", buildJsonArray {
                            add(buildJsonObject {
                                put("parts", buildJsonArray {
                                    add(buildJsonObject { put("text", "Reply with OK") })
                                })
                            })
                        })
                        put("generationConfig", buildJsonObject {
                            put("temperature", 0.0)
                            put("maxOutputTokens", 4)
                            if (includeThinkingBudgetZero) {
                                put("thinkingConfig", buildJsonObject {
                                    put("thinkingBudget", 0)
                                })
                            }
                        })
                    }.toString()

                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                    val responseCode = conn.responseCode
                    val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
                    val responseText = stream?.let {
                        BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
                    }.orEmpty()
                    conn.disconnect()
                    return responseCode to responseText
                }

                var (code, rawResponse) = executePing(includeThinkingBudgetZero = true)
                // Safe fallback if a model rejects thinkingConfig
                if (code == 400 && rawResponse.contains("thinking", ignoreCase = true)) {
                    val retry = executePing(includeThinkingBudgetZero = false)
                    code = retry.first
                    rawResponse = retry.second
                }
                val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)

                if (code !in 200..299) {
                    return@withContext TestModelResult.Failure(
                        modelId = cleanId,
                        statusCode = code,
                        message = friendlyHttpMessage(code, cleanId, "test model")
                    )
                }

                val root = runCatching { jsonParser.parseToJsonElement(rawResponse).jsonObject }.getOrNull()
                val reply = root?.get("candidates")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val tokens = root?.get("usageMetadata")?.jsonObject
                    ?.get("totalTokenCount")?.jsonPrimitive?.intOrNull ?: 0
                preferencesRepository.recordAiUsageForModel(
                    modelId = cleanId,
                    tokensUsed = tokens.coerceAtLeast(0),
                    wasAutoSwitched = false
                )

                TestModelResult.Success(
                    modelId = cleanId,
                    latencyMs = latency,
                    reply = reply.ifBlank { "OK" },
                    tokensUsed = tokens
                )
            }.getOrElse { err ->
                TestModelResult.Failure(
                    modelId = cleanId,
                    statusCode = null,
                    message = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Device appears offline or unreachable."
                )
            }
        }
    }

    suspend fun generateInsights(
        preferencesRepository: PreferencesRepository,
        stats: StatsSnapshot,
        userQuestion: String? = null
    ): AiInsightResult {
        val prefs = preferencesRepository.getPreferences()
        val primaryModelId = sanitizeModelId(prefs.aiSelectedModelId).ifBlank { DEFAULT_MODEL_ID }
        val modelLabel = prefs.aiSelectedModelDisplayName.ifBlank { primaryModelId }
        val candidates = SmartModelSwitcher.candidateModels(
            primaryModelId = primaryModelId,
            smartSwitchingEnabled = prefs.aiSmartSwitchingEnabled,
            excludedIds = prefs.aiExcludedSwitchModels,
            prefs = prefs
        )
        val (status, retryAfter) = evaluateGuardrail(prefs)
        val mustFallback = when {
            status == AiGuardrailStatus.LOCAL_ONLY || status == AiGuardrailStatus.NO_KEY -> true
            prefs.aiSmartSwitchingEnabled -> candidates.isEmpty()
            else -> status != AiGuardrailStatus.READY
        }
        if (mustFallback) {
            val tier = AiBillingTier.fromName(prefs.aiBillingTierName)
            val overrides = AiLimitPresets.decodeOverrides(prefs.aiModelOverridesJson)
            val limits = AiLimitPresets.effectiveLimitsFor(primaryModelId, tier, overrides)
            val usageMap = AiLimitPresets.decodeUsageMap(prefs.aiModelUsageJson)
            val usage = AiLimitPresets.normalizedUsageFor(primaryModelId, usageMap)
            return when (status) {
                AiGuardrailStatus.LOCAL_ONLY -> AiInsightResult.Fallback(
                    status, "Local Only", "AI Insights is in Local Only mode. Showing on-device patterns."
                )
                AiGuardrailStatus.NO_KEY -> AiInsightResult.Fallback(
                    status, "No Key Set", "Add your own Gemini API key in Settings to unlock AI coaching."
                )
                AiGuardrailStatus.DAILY_LIMIT_REACHED -> {
                    val detail = if (limits.rpdLimit > 0 && usage.rpdUsed >= limits.rpdLimit) {
                        "Daily request cap reached for $primaryModelId (${usage.rpdUsed}/${limits.rpdLimit})."
                    } else {
                        "Daily token cap reached for $primaryModelId (${usage.dailyTokensUsed}/${limits.dailyTokenLimit})."
                    }
                    AiInsightResult.Fallback(status, "Daily Cap Hit", "$detail Showing local insights.")
                }
                AiGuardrailStatus.MONTHLY_LIMIT_REACHED -> AiInsightResult.Fallback(
                    status,
                    "Monthly Cap Hit",
                    "Monthly token cap reached for $primaryModelId (${usage.monthlyTokensUsed}/${limits.monthlyTokenLimit}). Showing local insights."
                )
                AiGuardrailStatus.RPM_LIMITED -> AiInsightResult.Fallback(
                    status,
                    "Rate Limited",
                    "RPM cap reached for $primaryModelId (${limits.rpmLimit}/min). Try again in ${retryAfter}s.",
                    retryAfter
                )
                AiGuardrailStatus.READY -> AiInsightResult.Fallback(
                    null, "No Model Available", "All eligible free-tier models reached their limits. Showing local insights."
                )
            }
        }

        val encrypted = preferencesRepository.getEncryptedApiKey()
        val apiKey = encrypted?.let { SecureKeyStore.decrypt(it) }?.trim()
        if (apiKey.isNullOrBlank()) {
            return AiInsightResult.Fallback(
                AiGuardrailStatus.NO_KEY,
                "Key Unreadable",
                "Please re-save your Gemini API key in Settings."
            )
        }

        val prompt = buildSummaryPrompt(stats, userQuestion)
        val estimatedPromptTokens = (prompt.length / 4).coerceAtLeast(30)

        return withContext(Dispatchers.IO) {
            var lastFallback: AiInsightResult.Fallback? = null
            for (modelId in candidates) {
                val attempt = runCatching {
                    val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
                    val endpoint = URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$encodedKey"
                    )
                    val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    }
                    try {
                        val body = buildJsonObject {
                            put("contents", buildJsonArray {
                                add(buildJsonObject {
                                    put("parts", buildJsonArray {
                                        add(buildJsonObject { put("text", prompt) })
                                    })
                                })
                            })
                            put("generationConfig", buildJsonObject {
                                put("temperature", 0.5)
                                put("maxOutputTokens", 280)
                            })
                        }.toString()

                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }

                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val rawResponse = stream?.let {
                            BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
                        }.orEmpty()
                        code to rawResponse
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()

                if (attempt == null) {
                    lastFallback = AiInsightResult.Fallback(
                        reason = null,
                        statusBadge = "Offline Fallback",
                        message = "Device appears offline or unreachable. Showing local on-device patterns."
                    )
                    continue
                }

                val (code, rawResponse) = attempt
                if (code !in 200..299) {
                    val badge = when (code) {
                        404 -> "Model Not Found"
                        403 -> "Tier / Key Error"
                        400, 401 -> "Invalid Key"
                        429 -> "Quota Hit"
                        else -> "Offline Fallback"
                    }
                    val msg = friendlyHttpMessage(code, modelId, "reach Gemini right now") + " Showing local insights."
                    val fallback = AiInsightResult.Fallback(null, badge, msg)
                    if (code == 400 || code == 401 || code == 403) {
                        return@withContext fallback
                    }
                    lastFallback = fallback
                    continue
                }

                val parsed = runCatching {
                    val root = jsonParser.parseToJsonElement(rawResponse).jsonObject
                    val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject
                        ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("text")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val tokens = root["usageMetadata"]?.jsonObject
                        ?.get("totalTokenCount")?.jsonPrimitive?.intOrNull
                        ?.takeIf { it > 0 }
                        ?: (estimatedPromptTokens + (text.length / 4).coerceAtLeast(20))
                    text to tokens
                }.getOrNull()

                if (parsed == null || parsed.first.isBlank()) {
                    lastFallback = AiInsightResult.Fallback(
                        null, "Offline Fallback", "Received an empty response. Showing local insights."
                    )
                    continue
                }

                val (text, totalTokens) = parsed
                val wasSwitched = modelId != primaryModelId
                preferencesRepository.recordAiUsageForModel(
                    modelId = modelId,
                    tokensUsed = totalTokens,
                    wasAutoSwitched = wasSwitched
                )
                return@withContext AiInsightResult.Success(
                    text = text,
                    tokensUsed = totalTokens,
                    statusBadge = if (wasSwitched) "Gemini AI (Auto)" else "Gemini AI",
                    modelName = if (wasSwitched) modelId else modelLabel
                )
            }
            lastFallback ?: AiInsightResult.Fallback(
                reason = null,
                statusBadge = "Offline Fallback",
                message = "Device appears offline or unreachable. Showing local on-device patterns."
            )
        }
    }

    /**
     * Generates a single short, warm, tailored motivation line powered strictly by the user's
     * configured Gemini API key (respecting chosen model, token limits, and RPM limits).
     * Returns null silently on any error, missing key, disabled toggle, local-only mode, or quota
     * limit so the UI collapses cleanly with zero canned fallback text.
     */
    suspend fun generateDailyMotivationLine(
        preferencesRepository: PreferencesRepository,
        contextSummary: String,
        previousLine: String?,
        isReturningWhisper: Boolean = false
    ): String? {
        val prefs = preferencesRepository.getPreferences()
        if (!prefs.subtleMotivationEnabled || prefs.aiLocalOnlyMode || !prefs.aiHasApiKey) return null
        val primaryModelId = sanitizeModelId(prefs.aiSelectedModelId).ifBlank { DEFAULT_MODEL_ID }
        val candidates = SmartModelSwitcher.candidateModels(
            primaryModelId = primaryModelId,
            smartSwitchingEnabled = prefs.aiSmartSwitchingEnabled,
            excludedIds = prefs.aiExcludedSwitchModels,
            prefs = prefs
        )
        if (!prefs.aiSmartSwitchingEnabled && evaluateGuardrail(prefs).first != AiGuardrailStatus.READY) {
            return null
        }
        if (candidates.isEmpty()) return null

        val apiKey = preferencesRepository.getEncryptedApiKey()
            ?.let { SecureKeyStore.decrypt(it) }
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val avoidClause = if (!previousLine.isNullOrBlank()) {
            "Do not repeat: \"$previousLine\"."
        } else ""
        val toneClause = if (isReturningWhisper) {
            "The user just checked off this habit after days away. Acknowledge the calm return."
        } else {
            "Reference their real habit focus, momentum, or rest state naturally without lecturing."
        }
        val prompt = """
            Write ONE quiet, warm, human-sounding encouragement line for a habit tracker user.
            $toneClause
            Context: $contextSummary
            Rules: Max 12 words. One short sentence. Grounded in context. No exclamation marks. No emojis. No quotes. No cheesy clichés or AI phrases. $avoidClause
        """.trimIndent()
        val estimatedPromptTokens = (prompt.length / 4).coerceAtLeast(24)

        return withContext(Dispatchers.IO) {
            for (modelId in candidates) {
                val attempt = runCatching {
                    val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
                    val endpoint = URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$encodedKey"
                    )
                    val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    }
                    try {
                        val body = buildJsonObject {
                            put("contents", buildJsonArray {
                                add(buildJsonObject {
                                    put("parts", buildJsonArray {
                                        add(buildJsonObject { put("text", prompt) })
                                    })
                                })
                            })
                            put("generationConfig", buildJsonObject {
                                put("temperature", 0.65)
                                put("maxOutputTokens", 48)
                            })
                        }.toString()

                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                        val code = conn.responseCode
                        val rawResponse = if (code in 200..299) {
                            conn.inputStream?.let {
                                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
                            }.orEmpty()
                        } else ""
                        code to rawResponse
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull() ?: continue

                val (code, rawResponse) = attempt
                if (code == 400 || code == 401 || code == 403) {
                    return@withContext null
                }
                if (code !in 200..299) {
                    continue
                }

                val parsed = runCatching {
                    val root = jsonParser.parseToJsonElement(rawResponse).jsonObject
                    val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject
                        ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("text")?.jsonPrimitive?.contentOrNull
                    val sanitized = com.example.domain.MotivationEngine.sanitizeAiLine(text)
                        ?: return@runCatching null
                    val tokens = root["usageMetadata"]?.jsonObject
                        ?.get("totalTokenCount")?.jsonPrimitive?.intOrNull
                        ?.takeIf { it > 0 }
                        ?: (estimatedPromptTokens + (sanitized.length / 4).coerceAtLeast(8))
                    sanitized to tokens
                }.getOrNull() ?: continue

                val (sanitized, totalTokens) = parsed
                preferencesRepository.recordAiUsageForModel(
                    modelId = modelId,
                    tokensUsed = totalTokens,
                    wasAutoSwitched = modelId != primaryModelId
                )
                return@withContext sanitized
            }
            null
        }
    }
}

