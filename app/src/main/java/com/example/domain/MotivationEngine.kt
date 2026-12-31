package com.example.domain

import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import java.time.LocalDate

enum class MotivationContext {
    PROTECTED_REST,
    RETURNING_AFTER_GAP,
    EARLY_STARTER,
    STRUGGLING,
    ON_A_ROLL,
    STEADY
}

data class MotivationAssessment(
    val context: MotivationContext,
    val daysSinceLastLog: Int?,
    val accountAgeDays: Int,
    val bestActiveStreak: Int,
    val recentCompletionRatePercent: Int?,
    val hasProtectedToday: Boolean,
    val habitNames: List<String> = emptyList(),
    val primaryHabitName: String? = null
) {
    /** Compact, grounded context summary passed strictly to the user's Gemini API call. */
    fun toCompactPromptContext(localPatternSnippet: String? = null): String = buildString {
        append("state=${context.name.lowercase()}")
        primaryHabitName?.takeIf { it.isNotBlank() }?.let { append(", focus_habit=$it") }
        if (habitNames.isNotEmpty()) {
            append(", habits=${habitNames.joinToString("/")}")
        }
        daysSinceLastLog?.let { append(", days_since_last_log=$it") }
        append(", age_days=$accountAgeDays")
        append(", best_streak=$bestActiveStreak")
        recentCompletionRatePercent?.let { append(", recent_rate=$it%") }
        if (hasProtectedToday) append(", rest_or_exception_today=true")
        if (!localPatternSnippet.isNullOrBlank()) {
            append(", pattern=$localPatternSnippet")
        }
    }
}

/**
 * Pure context assessor and sanitizer for Gemini-only subtle motivation lines.
 * Holds zero hardcoded/canned motivational copy: when Gemini API is unavailable,
 * unconfigured, disabled, offline, or rate-limited, callers must render nothing.
 */
object MotivationEngine {

    const val MAX_LINE_WORDS = 12
    private const val MAX_HABIT_NAMES_IN_CONTEXT = 5

    fun assessGlobalState(
        habitsWithLogs: List<HabitWithLogs>,
        today: LocalDate,
        exceptions: List<HabitExceptionEntity>,
        vacationModeEnabled: Boolean,
        vacationSinceEpochDay: Long? = null
    ): MotivationAssessment {
        val active = habitsWithLogs.filter { !it.habit.isArchived }
        val todayEpoch = today.toEpochDay()
        val hasProtectedToday = vacationModeEnabled ||
            exceptions.any { it.coversEpochDay(todayEpoch) } ||
            (active.isNotEmpty() && active.all {
                it.habit.isPausedOn(today, vacationModeEnabled, vacationSinceEpochDay) ||
                    ExceptionResolver.isCoveredByException(it.habit, today, exceptions)
            })

        if (active.isEmpty()) {
            return MotivationAssessment(
                context = if (hasProtectedToday) MotivationContext.PROTECTED_REST else MotivationContext.EARLY_STARTER,
                daysSinceLastLog = null,
                accountAgeDays = 0,
                bestActiveStreak = 0,
                recentCompletionRatePercent = null,
                hasProtectedToday = hasProtectedToday,
                habitNames = emptyList()
            )
        }

        val earliestCreated = active.minOf { it.habit.createdAtEpochDay }
        val accountAgeDays = (todayEpoch - earliestCreated).toInt().coerceAtLeast(0)

        val lastRealLogEpoch = active
            .flatMap { it.logs }
            .filter { !it.isRevived && it.effectiveCount() > 0.0 && it.epochDay <= todayEpoch }
            .maxOfOrNull { it.epochDay }
        val daysSinceLastLog = lastRealLogEpoch?.let { (todayEpoch - it).toInt().coerceAtLeast(0) }

        val bestStreak = active.maxOfOrNull { hwl ->
            val map = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
            StreakCalculator.calculateCurrentStreakFromLogs(
                hwl.habit, map, today,
                globalVacationEnabled = vacationModeEnabled,
                globalVacationSinceEpochDay = vacationSinceEpochDay,
                exceptions = exceptions
            )
        } ?: 0

        var recentDone = 0
        var recentPossible = 0
        for (hwl in active) {
            val habit = hwl.habit
            val map = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
            for (offset in 1L..7L) {
                val d = today.minusDays(offset)
                val e = d.toEpochDay()
                if (e < habit.createdAtEpochDay) continue
                if (habit.isPausedOn(d, vacationModeEnabled, vacationSinceEpochDay)) continue
                if (ExceptionResolver.isCoveredByException(habit, d, exceptions)) continue
                if (!habit.isScheduledOnDate(d)) continue
                recentPossible++
                if (StreakCalculator.isSatisfiedOnDate(habit, d, map[e], today)) {
                    recentDone++
                }
            }
        }
        val recentRate = if (recentPossible > 0) ((recentDone * 100f) / recentPossible).toInt() else null

        val context = when {
            hasProtectedToday -> MotivationContext.PROTECTED_REST
            daysSinceLastLog != null && daysSinceLastLog >= 3 -> MotivationContext.RETURNING_AFTER_GAP
            accountAgeDays <= 14 -> MotivationContext.EARLY_STARTER
            bestStreak >= 7 || (recentRate != null && recentRate >= 75) -> MotivationContext.ON_A_ROLL
            recentRate != null && recentRate < 45 -> MotivationContext.STRUGGLING
            else -> MotivationContext.STEADY
        }

        val cleanNames = active
            .map { it.habit.name.replace(Regex("[,|\n\r]"), " ").trim() }
            .filter { it.isNotBlank() }
            .take(MAX_HABIT_NAMES_IN_CONTEXT)

        return MotivationAssessment(
            context = context,
            daysSinceLastLog = daysSinceLastLog,
            accountAgeDays = accountAgeDays,
            bestActiveStreak = bestStreak,
            recentCompletionRatePercent = recentRate,
            hasProtectedToday = hasProtectedToday,
            habitNames = cleanNames,
            primaryHabitName = if (active.size == 1) cleanNames.firstOrNull() else null
        )
    }

    fun assessHabitState(
        habitWithLogs: HabitWithLogs,
        today: LocalDate,
        exceptions: List<HabitExceptionEntity>,
        vacationModeEnabled: Boolean,
        vacationSinceEpochDay: Long? = null
    ): MotivationAssessment {
        return assessGlobalState(
            habitsWithLogs = listOf(habitWithLogs),
            today = today,
            exceptions = exceptions,
            vacationModeEnabled = vacationModeEnabled,
            vacationSinceEpochDay = vacationSinceEpochDay
        )
    }

    /**
     * Checks whether checking off [habitWithLogs] right now represents returning after 3+ inactive days.
     */
    fun isReturningHabitBeforeCheckIn(
        habitWithLogs: HabitWithLogs,
        today: LocalDate
    ): Boolean {
        val todayEpoch = today.toEpochDay()
        val lastPreviousEpoch = habitWithLogs.logs
            .filter { !it.isRevived && it.effectiveCount() > 0.0 && it.epochDay < todayEpoch }
            .maxOfOrNull { it.epochDay } ?: return false
        return (todayEpoch - lastPreviousEpoch) >= 3L
    }

    fun buildReturningContextSummary(
        habitWithLogs: HabitWithLogs,
        today: LocalDate,
        localPatternSnippet: String? = null
    ): String {
        val todayEpoch = today.toEpochDay()
        val lastPreviousEpoch = habitWithLogs.logs
            .filter { !it.isRevived && it.effectiveCount() > 0.0 && it.epochDay < todayEpoch }
            .maxOfOrNull { it.epochDay }
        val gapDays = lastPreviousEpoch?.let { (todayEpoch - it).toInt().coerceAtLeast(0) } ?: 0
        val cleanName = habitWithLogs.habit.name.replace(Regex("[,|\n\r]"), " ").trim()
        return buildString {
            append("event=just_checked_off_returning_habit")
            if (cleanName.isNotBlank()) append(", habit=$cleanName")
            if (gapDays > 0) append(", days_away=$gapDays")
            if (!localPatternSnippet.isNullOrBlank()) {
                append(", pattern=$localPatternSnippet")
            }
        }
    }

    /**
     * Sanitizes Gemini-generated motivation copy: single short line, <= 12 words,
     * no surrounding quotes, no exclamation-mark spam. Returns null if unusable.
     */
    fun sanitizeAiLine(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace("\n", " ")
            .replace("\r", " ")
            .trim()
            .trim('"', '\'', '“', '”', '‘', '’', '*', '`', '-')
            .replace(Regex("!+"), ".")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.length < 6) return null
        val words = cleaned.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > MAX_LINE_WORDS) return null
        return cleaned
    }

    /**
     * Builds a tiny 1-line summary from the local plain-text daily log file tail if available.
     * Strictly read-only, zero mutation.
     */
    fun compactTailPattern(lines: List<String>, maxLines: Int = 6): String? {
        if (lines.isEmpty()) return null
        val tail = lines.takeLast(maxLines)
        val completed = tail.count { it.contains("| completed |") }
        val missed = tail.count { it.contains("| missed |") }
        val exception = tail.count { it.contains("| exception:") }
        return "recent_log(done=$completed,missed=$missed,rest=$exception)"
    }
}
