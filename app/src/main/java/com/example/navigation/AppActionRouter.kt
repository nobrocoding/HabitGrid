package com.example.navigation

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

sealed interface AppActionTarget {
    data object OpenHabits : AppActionTarget
    data object OpenNewHabit : AppActionTarget
    data object OpenTasks : AppActionTarget
    data object OpenStats : AppActionTarget
    data object OpenSettings : AppActionTarget

    data class AddTask(
        val title: String = "",
        val notes: String = "",
        val dueEpochDay: Long? = null,
        val dueMinutes: Int? = null,
        val autoCreate: Boolean = false
    ) : AppActionTarget
}

/**
 * Pure Kotlin parser for `habitgrid://` deep links, Android App Actions (BIIs),
 * launcher shortcuts, and Share Sheet (`ACTION_SEND` `text/plain`) payloads.
 *
 * Kept free of Android framework dependencies so malformed input and edge cases
 * can be verified directly in fast JVM unit tests.
 */
object AppActionRouter {

    const val SCHEME = "habitgrid"
    private const val MAX_TITLE_LENGTH = 120
    private val TIME_FMT_24 = DateTimeFormatter.ofPattern("H:mm")

    fun parseHabitGridUri(
        scheme: String?,
        host: String?,
        path: String?,
        queryParams: Map<String, String> = emptyMap()
    ): AppActionTarget? {
        if (!scheme.equals(SCHEME, ignoreCase = true)) return null
        val normalizedHost = host.orEmpty().trim().lowercase()
        val normalizedPath = path.orEmpty().trim().trimEnd('/').lowercase()

        return when {
            normalizedHost == "tasks" && normalizedPath == "/add" -> {
                val title = queryParams["title"]?.trim().orEmpty().take(MAX_TITLE_LENGTH)
                val notes = queryParams["notes"]?.trim().orEmpty()
                val dueEpoch = parseSafeDate(queryParams["date"])?.toEpochDay()
                val dueMinutes = parseSafeTimeMinutes(queryParams["time"])
                AppActionTarget.AddTask(
                    title = title,
                    notes = notes,
                    dueEpochDay = dueEpoch,
                    dueMinutes = dueMinutes,
                    autoCreate = title.isNotBlank()
                )
            }
            normalizedHost == "tasks" && normalizedPath.isEmpty() -> AppActionTarget.OpenTasks
            normalizedHost == "habits" && normalizedPath == "/new" -> AppActionTarget.OpenNewHabit
            normalizedHost == "habits" && normalizedPath.isEmpty() -> AppActionTarget.OpenHabits
            normalizedHost == "stats" && normalizedPath.isEmpty() -> AppActionTarget.OpenStats
            normalizedHost == "settings" && normalizedPath.isEmpty() -> AppActionTarget.OpenSettings
            else -> null
        }
    }

    fun parseSharedText(rawText: String?, subject: String? = null): AppActionTarget.AddTask? {
        val cleanedText = rawText?.trim().orEmpty()
        val cleanedSubject = subject?.trim().orEmpty()
        if (cleanedText.isEmpty() && cleanedSubject.isEmpty()) return null

        val lines = cleanedText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        return if (cleanedSubject.isNotEmpty()) {
            AppActionTarget.AddTask(
                title = cleanedSubject.take(MAX_TITLE_LENGTH),
                notes = cleanedText,
                autoCreate = false
            )
        } else {
            val firstLine = lines.first().take(MAX_TITLE_LENGTH)
            val rest = if (lines.size > 1) lines.drop(1).joinToString("\n") else ""
            AppActionTarget.AddTask(
                title = firstLine,
                notes = rest,
                autoCreate = false
            )
        }
    }

    fun parseSafeDate(raw: String?): LocalDate? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        return runCatching { LocalDate.parse(value) }.getOrNull()
    }

    fun parseSafeTimeMinutes(raw: String?): Int? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val parsed = runCatching { LocalTime.parse(value, TIME_FMT_24) }.getOrNull()
            ?: runCatching { LocalTime.parse(value) }.getOrNull()
            ?: return null
        return parsed.hour * 60 + parsed.minute
    }
}
