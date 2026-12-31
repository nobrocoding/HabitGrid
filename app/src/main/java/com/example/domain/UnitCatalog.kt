package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Preset units, live type-to-filter helpers, decimal formatting, and smart
 * singular/plural display rules for countable/measurable habits.
 */
object UnitCatalog {

    val PRESET_UNITS: List<String> = listOf(
        "pages",
        "glasses",
        "ml",
        "L",
        "km",
        "m",
        "min",
        "hr",
        "kcal",
        "reps",
        "sets",
        "steps",
        "oz",
        "cups"
    )

    private val PRESET_LOWER_SET: Set<String> = PRESET_UNITS.map { it.lowercase(Locale.ROOT) }.toSet()

    // Abbreviations / invariant symbols that should never be pluralized or stripped.
    private val INVARIANT_UNITS: Set<String> = setOf(
        "ml", "l", "dl", "cl", "km", "m", "cm", "mm", "min", "mins", "hr", "hrs",
        "sec", "secs", "s", "h", "kcal", "cal", "g", "kg", "mg", "lb", "lbs",
        "oz", "fl oz", "mi", "ft", "yd", "in", "%"
    )

    // Explicit irregular singular/plural pairs (lowercase plural -> singular).
    private val IRREGULAR_PLURAL_TO_SINGULAR: Map<String, String> = mapOf(
        "glasses" to "glass",
        "boxes" to "box",
        "dishes" to "dish",
        "batches" to "batch",
        "classes" to "class",
        "watches" to "watch",
        "calories" to "calorie",
        "berries" to "berry",
        "entries" to "entry",
        "stories" to "story",
        "minutes" to "minute",
        "hours" to "hour",
        "pages" to "page",
        "miles" to "mile",
        "times" to "time",
        "bites" to "bite",
        "doses" to "dose"
    )

    private val IRREGULAR_SINGULAR_TO_PLURAL: Map<String, String> =
        IRREGULAR_PLURAL_TO_SINGULAR.entries.associate { (p, s) -> s to p }

    private val decimalSymbols = DecimalFormatSymbols(Locale.US)

    /**
     * Combines built-in presets with user-saved custom units (case-insensitively deduplicated),
     * keeping presets in their curated order followed by saved custom units.
     */
    fun mergedUnits(customUnits: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (u in PRESET_UNITS + customUnits) {
            val trimmed = u.trim()
            if (trimmed.isEmpty()) continue
            val key = trimmed.lowercase(Locale.ROOT)
            if (seen.add(key)) {
                result.add(trimmed)
            }
        }
        return result
    }

    /**
     * Dynamically filters preset + custom units by [query]. Prefix hits rank ahead of substring hits.
     */
    fun filterSuggestions(query: String, customUnits: List<String>): List<String> {
        val all = mergedUnits(customUnits)
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return all
        val prefixMatches = mutableListOf<String>()
        val containsMatches = mutableListOf<String>()
        for (candidate in all) {
            val lower = candidate.lowercase(Locale.ROOT)
            when {
                lower.startsWith(needle) -> prefixMatches.add(candidate)
                lower.contains(needle) -> containsMatches.add(candidate)
            }
        }
        return prefixMatches + containsMatches
    }

    fun hasExactMatch(query: String, customUnits: List<String>): Boolean {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return false
        return mergedUnits(customUnits).any { it.lowercase(Locale.ROOT) == needle }
    }

    fun isPresetUnit(unit: String): Boolean =
        unit.trim().lowercase(Locale.ROOT) in PRESET_LOWER_SET

    /**
     * Formats numbers cleanly without trailing `.0` for whole values (e.g., `2.0` -> `"2"`,
     * `1.5` -> `"1.5"`, `0.25` -> `"0.25"`, `250.0` -> `"250"`).
     */
    fun formatValue(value: Double): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val roundedInt = safe.roundToInt()
        if (abs(safe - roundedInt.toDouble()) < 0.0001) {
            return roundedInt.toString()
        }
        val df = DecimalFormat("0.##", decimalSymbols)
        return df.format(safe)
    }

    fun parsePositiveDecimal(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite() || parsed <= 0.0) return null
        return parsed
    }

    fun parseNonNegativeDecimal(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite() || parsed < 0.0) return null
        return parsed
    }

    /**
     * Returns a grammatically neat singular/plural unit label when [value] is provided,
     * preserving abbreviations (`ml`, `L`, `km`, `m`, `min`, `hr`, `kcal`, `oz`) and
     * truncating only unusually long custom units past [maxChars].
     */
    fun displayUnit(
        unit: String,
        value: Double? = null,
        maxChars: Int = 14
    ): String {
        val trimmed = unit.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase(Locale.ROOT)

        val resolved = if (value == null || lower in INVARIANT_UNITS) {
            trimmed
        } else {
            val isSingular = abs(abs(value) - 1.0) < 0.0001
            if (isSingular) {
                toSingularPreserveCase(trimmed, lower)
            } else {
                toPluralPreserveCase(trimmed, lower)
            }
        }

        return if (maxChars > 1 && resolved.length > maxChars) {
            resolved.take(maxChars - 1).trimEnd() + "…"
        } else {
            resolved
        }
    }

    private fun toSingularPreserveCase(original: String, lower: String): String {
        val irregular = IRREGULAR_PLURAL_TO_SINGULAR[lower]
        if (irregular != null) return matchCase(original, irregular)
        if (original.length > 3 && lower.endsWith("s") && !lower.endsWith("ss") && !lower.endsWith("us") && !lower.endsWith("is")) {
            return original.dropLast(1)
        }
        return original
    }

    private fun toPluralPreserveCase(original: String, lower: String): String {
        val irregular = IRREGULAR_SINGULAR_TO_PLURAL[lower]
        if (irregular != null) return matchCase(original, irregular)
        if (original.length <= 2) return original
        // Don't double-pluralize words already ending in 's'.
        if (lower.endsWith("s")) return original
        // Only auto-pluralize single alphabetic words (skip multi-word phrases with numbers/symbols).
        if (!original.all { it.isLetter() }) return original
        val plural = when {
            lower.endsWith("ch") || lower.endsWith("sh") || lower.endsWith("x") || lower.endsWith("z") ->
                "${original}es"
            else -> "${original}s"
        }
        return plural
    }

    private fun matchCase(template: String, target: String): String = when {
        template.all { it.isUpperCase() } -> target.uppercase(Locale.ROOT)
        template.firstOrNull()?.isUpperCase() == true ->
            target.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        else -> target
    }

    /**
     * Formats progress like `"21/20 pages"`, `"1.5/2 L"`, or `"5/8"` (when unit is blank).
     */
    fun formatProgress(
        value: Double,
        target: Double,
        unit: String,
        compact: Boolean = false
    ): String {
        val base = "${formatValue(value)}/${formatValue(target)}"
        val trimmed = unit.trim()
        if (trimmed.isEmpty()) return base
        val maxLen = if (compact) 8 else 14
        val label = displayUnit(trimmed, value = target, maxChars = maxLen)
        return "$base $label"
    }

    /**
     * Formats a single total/average amount with unit, e.g., `"420 pages"`, `"1 glass"`, `"1.5 L"`.
     */
    fun formatAmount(value: Double, unit: String, maxChars: Int = 14): String {
        val num = formatValue(value)
        val label = displayUnit(unit, value = value, maxChars = maxChars)
        return if (label.isEmpty()) num else "$num $label"
    }

    /**
     * Suggests a convenient default quick-step increment for common measurable units.
     */
    fun suggestedQuickStepFor(unit: String): Double = when (unit.trim().lowercase(Locale.ROOT)) {
        "ml" -> 250.0
        "kcal" -> 100.0
        "steps" -> 500.0
        "min", "mins", "minutes" -> 5.0
        "m" -> 50.0
        "l", "km", "hr", "hrs", "hours" -> 0.5
        else -> 1.0
    }

    /**
     * Quick-step preset chips tailored to the selected unit so users can tap once to configure.
     */
    fun quickStepPresetsFor(unit: String): List<Double> = when (unit.trim().lowercase(Locale.ROOT)) {
        "ml" -> listOf(50.0, 100.0, 250.0, 500.0)
        "l", "km", "hr", "hrs", "hours" -> listOf(0.25, 0.5, 1.0, 2.0)
        "steps" -> listOf(100.0, 500.0, 1000.0)
        "kcal" -> listOf(50.0, 100.0, 250.0)
        "min", "mins", "minutes" -> listOf(1.0, 5.0, 10.0, 15.0)
        "m" -> listOf(10.0, 25.0, 50.0, 100.0)
        else -> listOf(0.5, 1.0, 5.0, 10.0)
    }
}
