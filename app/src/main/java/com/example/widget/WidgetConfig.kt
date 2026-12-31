package com.example.widget

import kotlinx.serialization.Serializable

/**
 * High-level starting layout presets for per-habit Home Screen Widgets.
 * Selecting a preset pre-fills the individual visibility toggles so users can
 * further customize any combination they like.
 */
@Serializable
enum class WidgetPreset(
    val label: String,
    val shortLabel: String,
    val description: String,
    val defaultShowName: Boolean,
    val defaultShowIcon: Boolean,
    val defaultShowStreak: Boolean,
    val defaultShowQuickLog: Boolean,
    val defaultShowTodayOutline: Boolean
) {
    GRID_ONLY(
        label = "Grid Only",
        shortLabel = "Grid",
        description = "Pure heatmap grid",
        defaultShowName = false,
        defaultShowIcon = false,
        defaultShowStreak = false,
        defaultShowQuickLog = false,
        defaultShowTodayOutline = true
    ),
    GRID_NAME(
        label = "Grid + Name",
        shortLabel = "Name",
        description = "Title & icon with grid",
        defaultShowName = true,
        defaultShowIcon = true,
        defaultShowStreak = false,
        defaultShowQuickLog = false,
        defaultShowTodayOutline = true
    ),
    GRID_STREAK(
        label = "Grid + Streak",
        shortLabel = "Streak",
        description = "Flame streak badge & grid",
        defaultShowName = false,
        defaultShowIcon = false,
        defaultShowStreak = true,
        defaultShowQuickLog = false,
        defaultShowTodayOutline = true
    ),
    FULL_CARD(
        label = "Full Card",
        shortLabel = "Full",
        description = "All customizable controls",
        defaultShowName = true,
        defaultShowIcon = true,
        defaultShowStreak = true,
        defaultShowQuickLog = true,
        defaultShowTodayOutline = true
    )
}

@Serializable
enum class WidgetGridRange(val weekCount: Int, val label: String) {
    WEEKS_4(4, "4w"),
    WEEKS_8(8, "8w"),
    WEEKS_12(12, "12w"),
    AUTO(0, "Auto")
}

@Serializable
enum class WidgetBackgroundStyle(val label: String) {
    SOLID("Solid"),
    TRANSLUCENT("Frosted")
}

@Serializable
data class WidgetConfig(
    val habitId: Long,
    val preset: WidgetPreset = WidgetPreset.FULL_CARD,
    val showName: Boolean = true,
    val showIcon: Boolean = true,
    val showStreak: Boolean = true,
    val showQuickLog: Boolean = true,
    val showTodayOutline: Boolean = true,
    val gridRange: WidgetGridRange = WidgetGridRange.AUTO,
    val backgroundStyle: WidgetBackgroundStyle = WidgetBackgroundStyle.SOLID
) {
    val hasAnyHeaderElement: Boolean
        get() = showName || showIcon || showStreak || showQuickLog

    fun applyPreset(target: WidgetPreset): WidgetConfig = copy(
        preset = target,
        showName = target.defaultShowName,
        showIcon = target.defaultShowIcon,
        showStreak = target.defaultShowStreak,
        showQuickLog = target.defaultShowQuickLog,
        showTodayOutline = target.defaultShowTodayOutline
    )

    /**
     * Resolves matching preset automatically if user toggles match one cleanly;
     * otherwise falls back to [WidgetPreset.FULL_CARD] (customizable card).
     */
    fun withSyncedPreset(): WidgetConfig {
        val matched = WidgetPreset.entries.firstOrNull { p ->
            p.defaultShowName == showName &&
                p.defaultShowIcon == showIcon &&
                p.defaultShowStreak == showStreak &&
                p.defaultShowQuickLog == showQuickLog
        }
        return copy(preset = matched ?: WidgetPreset.FULL_CARD)
    }

    companion object {
        fun fromPreset(habitId: Long, preset: WidgetPreset = WidgetPreset.FULL_CARD): WidgetConfig =
            WidgetConfig(habitId = habitId).applyPreset(preset)
    }
}

/**
 * Computed square-tile geometry guaranteeing tiles stay evenly rounded squares
 * without stretching or clipping at any widget size.
 */
data class WidgetGridMetrics(
    val weekCount: Int,
    val tileDp: Float,
    val spacingDp: Float,
    val cornerRadiusDp: Float,
    val gridWidthDp: Float,
    val gridHeightDp: Float
)

object WidgetGridMetricsCalculator {
    private const val ROWS = 7
    private const val GAP_RATIO = 0.24f
    private const val CORNER_RATIO = 0.24f
    private const val MIN_AUTO_TILE_DP = 7.5f
    private const val MAX_AUTO_TILE_DP = 24f
    private const val MIN_AUTO_WEEKS = 4
    private const val MAX_AUTO_WEEKS = 24

    fun compute(
        availableWidthDp: Float,
        availableHeightDp: Float,
        gridRange: WidgetGridRange
    ): WidgetGridMetrics {
        val safeW = availableWidthDp.coerceAtLeast(48f)
        val safeH = availableHeightDp.coerceAtLeast(48f)
        val rowSpan = ROWS + (ROWS - 1) * GAP_RATIO

        val resolvedWeeks: Int
        val tileDp: Float
        if (gridRange == WidgetGridRange.AUTO) {
            val heightDrivenTile = (safeH / rowSpan).coerceIn(MIN_AUTO_TILE_DP, MAX_AUTO_TILE_DP)
            val gapForTile = heightDrivenTile * GAP_RATIO
            val fitCols = ((safeW + gapForTile) / (heightDrivenTile + gapForTile)).toInt()
            resolvedWeeks = fitCols.coerceIn(MIN_AUTO_WEEKS, MAX_AUTO_WEEKS)
            val colSpan = resolvedWeeks + (resolvedWeeks - 1) * GAP_RATIO
            tileDp = minOf(safeW / colSpan, safeH / rowSpan).coerceAtLeast(4f)
        } else {
            resolvedWeeks = gridRange.weekCount.coerceAtLeast(1)
            val colSpan = resolvedWeeks + (resolvedWeeks - 1) * GAP_RATIO
            tileDp = minOf(safeW / colSpan, safeH / rowSpan).coerceAtLeast(4f)
        }

        val spacingDp = tileDp * GAP_RATIO
        val cornerRadiusDp = (tileDp * CORNER_RATIO).coerceAtLeast(1.5f)
        val gridWidthDp = resolvedWeeks * tileDp + (resolvedWeeks - 1).coerceAtLeast(0) * spacingDp
        val gridHeightDp = ROWS * tileDp + (ROWS - 1) * spacingDp

        return WidgetGridMetrics(
            weekCount = resolvedWeeks,
            tileDp = tileDp,
            spacingDp = spacingDp,
            cornerRadiusDp = cornerRadiusDp,
            gridWidthDp = gridWidthDp,
            gridHeightDp = gridHeightDp
        )
    }
}
