package com.example.ai

import com.example.data.local.PreferencesRepository
import com.example.domain.WrappedSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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

@Serializable
data class WrappedAiCopy(
    val introHeadline: String? = null,
    val introSubtitle: String? = null,
    val totalsQuip: String? = null,
    val powerDayHeadline: String? = null,
    val personaTitle: String? = null,
    val personaBadge: String? = null,
    val personaDescription: String? = null,
    val mvpShoutout: String? = null,
    val streakComebackLine: String? = null,
    val finaleTagline: String? = null
)

/**
 * Generates compact, cached, witty copy for existing HabitGrid Wrapped slide slots.
 * Strictly text-in / text-out — never changes slide layout, colors, or animations.
 * Falls back seamlessly to `null` (local copy) on any error, offline state, or quota cap.
 */
object WrappedAiCopyGenerator {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun cacheKeyFor(summary: WrappedSummary): String = "wrapped_ai_${summary.period.storageKey}"

    fun buildPrompt(summary: WrappedSummary): String {
        val sb = StringBuilder()
        sb.appendLine("Write short, witty, warm, non-preachy recap copy for a habit tracker Wrapped deck.")
        sb.appendLine("Return ONLY valid JSON with these exact string keys (no markdown fences):")
        sb.appendLine("introHeadline, introSubtitle, totalsQuip, powerDayHeadline, personaTitle, personaBadge, personaDescription, mvpShoutout, streakComebackLine, finaleTagline")
        sb.appendLine("Limits: personaBadge <= 24 chars UPPERCASE, personaTitle <= 24 chars, headlines <= 38 chars, descriptions <= 90 chars.")
        sb.appendLine("Stats:")
        sb.appendLine("- Period: ${summary.title} (${summary.periodShortLabel})")
        sb.appendLine("- Active days: ${summary.totalActiveDays}${if (summary.isLateStarter) " (late starter, ${summary.lateStarterWindowDays}d window)" else ""}")
        sb.appendLine("- Completions: ${summary.totalCompletions}, Consistency: ${summary.overallConsistencyPercent ?: 0}%")
        if (summary.volumeHighlights.isNotEmpty()) {
            sb.appendLine("- Top volumes: ${summary.volumeHighlights.take(2).joinToString { "${it.habitName} ${it.formattedValue}" }}")
        }
        summary.mostProductiveDayLabel?.let { sb.appendLine("- Power day: $it") }
        summary.avgCompletionTimeLabel?.let { sb.appendLine("- Avg time: $it") }
        summary.topHabit?.let { sb.appendLine("- Top habit: ${it.habit.name} (${it.consistencyPercent}%, ${it.completions} logs)") }
        sb.appendLine("- Best streak: ${summary.bestStreakDays}d${summary.bestStreakHabitName?.let { " ($it)" } ?: ""}")
        sb.appendLine("- Revive coins earned: ${summary.reviveCoinsEarned}, used: ${summary.reviveCoinsUsed}, protected days: ${summary.protectedExceptionDays}")
        return sb.toString()
    }

    fun parseCopyJson(raw: String): WrappedAiCopy? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = runCatching { json.decodeFromString(WrappedAiCopy.serializer(), cleaned) }.getOrNull()
            ?: return null
        fun cap(s: String?, max: Int): String? = s?.trim()?.takeIf { it.isNotEmpty() }?.take(max)
        return WrappedAiCopy(
            introHeadline = cap(parsed.introHeadline, 42),
            introSubtitle = cap(parsed.introSubtitle, 72),
            totalsQuip = cap(parsed.totalsQuip, 72),
            powerDayHeadline = cap(parsed.powerDayHeadline, 42),
            personaTitle = cap(parsed.personaTitle, 28),
            personaBadge = cap(parsed.personaBadge, 26)?.uppercase(),
            personaDescription = cap(parsed.personaDescription, 100),
            mvpShoutout = cap(parsed.mvpShoutout, 72),
            streakComebackLine = cap(parsed.streakComebackLine, 72),
            finaleTagline = cap(parsed.finaleTagline, 64)
        )
    }

    suspend fun generateOrLoadCached(
        preferencesRepository: PreferencesRepository,
        summary: WrappedSummary,
        forceRegenerate: Boolean = false
    ): WrappedAiCopy? {
        val prefs = preferencesRepository.getPreferences()
        if (!prefs.aiHasApiKey || prefs.aiLocalOnlyMode) return null

        val key = cacheKeyFor(summary)
        if (!forceRegenerate) {
            val cached = preferencesRepository.getWrappedAiCopyJson(key)
            if (!cached.isNullOrBlank()) {
                parseCopyJson(cached)?.let { return it }
            }
        }

        val encrypted = preferencesRepository.getEncryptedApiKey() ?: return null
        val apiKey = SecureKeyStore.decrypt(encrypted)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val candidates = SmartModelSwitcher.candidateModels(
            primaryModelId = prefs.aiSelectedModelId,
            smartSwitchingEnabled = prefs.aiSmartSwitchingEnabled,
            excludedIds = prefs.aiExcludedSwitchModels,
            prefs = prefs
        )
        if (candidates.isEmpty()) return null

        val prompt = buildPrompt(summary)
        return withContext(Dispatchers.IO) {
            for (modelId in candidates) {
                val attempt = runCatching {
                    val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
                    val endpoint = URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$encodedKey"
                    )
                    val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 10_000
                        readTimeout = 20_000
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
                                put("temperature", 0.75)
                                put("maxOutputTokens", 360)
                            })
                        }.toString()
                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val raw = stream?.let {
                            BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
                        }.orEmpty()
                        code to raw
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull() ?: continue

                val (code, rawResponse) = attempt
                if (code == 400 || code == 401 || code == 403) {
                    return@withContext null
                }
                if (code == 429) {
                    // Quota hit -> try next free-tier candidate model if Smart Switching is enabled
                    continue
                }
                if (code !in 200..299) {
                    continue
                }

                val root = runCatching { json.parseToJsonElement(rawResponse).jsonObject }.getOrNull() ?: continue
                val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                val tokens = root["usageMetadata"]?.jsonObject?.get("totalTokenCount")?.jsonPrimitive?.intOrNull ?: 0
                val parsed = parseCopyJson(text) ?: continue

                preferencesRepository.recordAiUsageForModel(
                    modelId = modelId,
                    tokensUsed = tokens.coerceAtLeast(1),
                    wasAutoSwitched = modelId != prefs.aiSelectedModelId
                )
                preferencesRepository.setWrappedAiCopyJson(
                    key,
                    json.encodeToString(WrappedAiCopy.serializer(), parsed)
                )
                return@withContext parsed
            }
            null
        }
    }
}
