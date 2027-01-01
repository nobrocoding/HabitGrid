package com.example.widget

import kotlinx.serialization.Serializable

/**
 * Clean Material 3 Expressive (v2) Home Screen Widget suite matching the Pixel-style render:
 * 1. Habit Focus (2×2)
 * 2. Today Progress (2×2)
 * 3. Contribution Heatmap (4×2, resizable)
 * 4. Today Stack (4×2 – 4×3) — Habits & Tasks variants
 */
enum class WidgetKind(
    val displayTitle: String,
    val shortTitle: String,
    val description: String,
    val defaultSizeLabel: String,
    val supportsHabitPicker: Boolean,
    val supportsAllHabitsOption: Boolean,
    val supportsStackVariant: Boolean
) {
    HABIT_FOCUS(
        displayTitle = "Habit Focus",
        shortTitle = "Habit Focus",
        description = "2×2 · Bold tonal habit card with streak & check-in",
        defaultSizeLabel = "2×2",
        supportsHabitPicker = true,
        supportsAllHabitsOption = false,
        supportsStackVariant = false
    ),
    TODAY_PROGRESS(
        displayTitle = "Today Progress",
        shortTitle = "Today Progress",
        description = "2×2 · Daily percentage, pill bar & Revive Coins",
        defaultSizeLabel = "2×2",
        supportsHabitPicker = false,
        supportsAllHabitsOption = false,
        supportsStackVariant = false
    ),
    CONTRIBUTION_HEATMAP(
        displayTitle = "Contribution Heatmap",
        shortTitle = "Heatmap",
        description = "4×2 · Chunky 14×4 grid (Last 8 weeks)",
        defaultSizeLabel = "4×2",
        supportsHabitPicker = true,
        supportsAllHabitsOption = true,
        supportsStackVariant = false
    ),
    TODAY_HABITS_STACK(
        displayTitle = "Today's Habits",
        shortTitle = "Today's Habits",
        description = "4×2 – 4×3 · Tonal pill rows with 1-tap check-in",
        defaultSizeLabel = "4×2",
        supportsHabitPicker = false,
        supportsAllHabitsOption = false,
        supportsStackVariant = true
    ),
    TODAY_TASKS_STACK(
        displayTitle = "Today's Tasks",
        shortTitle = "Today's Tasks",
        description = "4×2 – 4×3 · Due today tasks with 1-tap check-off",
        defaultSizeLabel = "4×2",
        supportsHabitPicker = false,
        supportsAllHabitsOption = false,
        supportsStackVariant = true
    ),
    SINGLE_HABIT_GITHUB_HEATMAP(
        displayTitle = "Single-Habit Heatmap",
        shortTitle = "Habit Heatmap",
        description = "4×2 – 4×3 · Per-habit GitHub-style contribution grid",
        defaultSizeLabel = "4×2 – 4×3",
        supportsHabitPicker = true,
        supportsAllHabitsOption = false,
        supportsStackVariant = false
    )
}

@Serializable
enum class TodayStackVariant(val label: String) {
    HABITS("Habits"),
    TASKS("Tasks")
}

/**
 * Background style chosen per-widget. Legacy `SOLID` is kept for backward compatibility
 * with already-saved widget configs and resolves identically to [MATCH_APP_THEME].
 */
@Serializable
enum class WidgetBackgroundStyle(val label: String) {
    MATCH_APP_THEME("App Theme"),
    LIGHT("Light"),
    DARK("Dark"),
    TRANSLUCENT("Translucent"),
    SOLID("App Theme");

    fun normalized(): WidgetBackgroundStyle = if (this == SOLID) MATCH_APP_THEME else this

    companion object {
        val selectableEntries: List<WidgetBackgroundStyle> = listOf(
            MATCH_APP_THEME,
            LIGHT,
            DARK,
            TRANSLUCENT
        )
    }
}

@Serializable
data class WidgetConfig(
    val habitId: Long = -1L,
    /** Nullable target habit ID (null = "All Habits" for Contribution Heatmap). */
    val targetHabitId: Long? = null,
    val backgroundStyle: WidgetBackgroundStyle = WidgetBackgroundStyle.MATCH_APP_THEME,
    /** Optional variant override for Today Stack widgets. Null uses the receiver default. */
    val stackVariant: TodayStackVariant? = null
) {
    val effectiveBackgroundStyle: WidgetBackgroundStyle
        get() = backgroundStyle.normalized()

    fun resolvedHeatmapHabitId(): Long? = targetHabitId?.takeIf { it > 0L }

    fun resolvedStackVariant(defaultVariant: TodayStackVariant): TodayStackVariant =
        stackVariant ?: defaultVariant
}
