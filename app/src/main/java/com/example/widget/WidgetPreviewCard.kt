package com.example.widget

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HabitEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TrackingType
import com.example.domain.HeatmapGridBuilder
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import com.example.ui.components.IconRegistry
import java.time.DayOfWeek
import java.time.LocalDate

enum class WidgetPreviewSize(val label: String, val widthDp: Float, val heightDp: Float) {
    COMPACT("2×2", 164f, 134f),
    WIDE("4×2", 316f, 136f)
}

/**
 * Real-time Compose preview of a placed HabitGrid home screen widget over a subtle
 * wallpaper backdrop so users can accurately judge Solid vs Frosted contrast and
 * how tiles reflow between 2×2 and 4×2 sizes.
 */
@Composable
fun WidgetLivePreviewStage(
    habitWithLogs: HabitWithLogs?,
    config: WidgetConfig,
    colors: WidgetResolvedColors,
    previewSize: WidgetPreviewSize,
    onPreviewSizeChange: (WidgetPreviewSize) -> Unit,
    weekStartDay: DayOfWeek,
    today: LocalDate,
    modifier: Modifier = Modifier
) {
    val wallpaperBrush = remember(colors.isDark, colors.primary) {
        if (colors.isDark) {
            Brush.linearGradient(
                listOf(
                    Color(0xFF141824),
                    Color(0xFF23293B),
                    colors.primary.copy(alpha = 0.28f),
                    Color(0xFF11141C)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color(0xFFDDE6F2),
                    colors.primary.copy(alpha = 0.24f),
                    Color(0xFFEBE4D9),
                    Color(0xFFCFDCE6)
                )
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (colors.highContrast) 1.25.dp else 0.75.dp,
            color = if (colors.highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(wallpaperBrush)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Subtle decorative wallpaper orbs to make Frosted translucency visibly unmistakable
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.28f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.16f, size.height * 0.25f)
                )
                drawCircle(
                    color = colors.streakBadgeFg.copy(alpha = if (colors.isDark) 0.16f else 0.20f),
                    radius = size.minDimension * 0.36f,
                    center = Offset(size.width * 0.84f, size.height * 0.78f)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live Preview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (colors.isDark) Color.White.copy(alpha = 0.86f) else Color(0xFF1A1E24)
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (colors.isDark) Color.Black.copy(alpha = 0.38f)
                                else Color.White.copy(alpha = 0.65f)
                            )
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        WidgetPreviewSize.entries.forEach { sizeOption ->
                            val selected = previewSize == sizeOption
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                    )
                                    .clickable { onPreviewSizeChange(sizeOption) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sizeOption.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else if (colors.isDark) {
                                        Color.White.copy(alpha = 0.80f)
                                    } else {
                                        Color(0xFF1D232A)
                                    }
                                )
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = previewSize,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "widget_preview_size"
                ) { targetSize ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (habitWithLogs == null) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = colors.cardBackground,
                                border = colors.cardBorder?.let { BorderStroke(1.dp, it) },
                                modifier = Modifier
                                    .widthIn(max = targetSize.widthDp.dp)
                                    .fillMaxWidth()
                                    .height(targetSize.heightDp.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Select a habit below",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            WidgetPreviewCard(
                                habitWithLogs = habitWithLogs,
                                config = config,
                                colors = colors,
                                previewSize = targetSize,
                                weekStartDay = weekStartDay,
                                today = today
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    habitWithLogs: HabitWithLogs,
    config: WidgetConfig,
    colors: WidgetResolvedColors,
    previewSize: WidgetPreviewSize,
    weekStartDay: DayOfWeek,
    today: LocalDate
) {
    val habit = habitWithLogs.habit
    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val logsByDay = remember(habitWithLogs.logs) { StreakCalculator.logEntitiesByEpochDay(habitWithLogs.logs) }
    val countsMap = remember(habitWithLogs.logs) { StreakCalculator.logsByEpochDay(habitWithLogs.logs) }
    val revivedDays = remember(habitWithLogs.logs) { StreakCalculator.revivedDaysSet(habitWithLogs.logs) }
    val streak = remember(habit, logsByDay, today) {
        StreakCalculator.calculateCurrentStreakFromLogs(habit, logsByDay, today)
    }
    val todayValue = logsByDay[today.toEpochDay()]?.effectiveCount() ?: 0.0
    val completedToday = StreakCalculator.isSatisfied(habit, logsByDay[today.toEpochDay()])

    val isCompact = previewSize == WidgetPreviewSize.COMPACT
    val radius = if (isCompact) 20.dp else 22.dp
    val pad = if (isCompact) 10.dp else 12.dp
    val animatedBg by animateColorAsState(colors.cardBackground, tween(180), label = "preview_bg")
    val borderColor = colors.cardBorder
    val borderWidth = if (colors.highContrast) 1.5.dp else 1.dp

    Surface(
        shape = RoundedCornerShape(radius),
        color = animatedBg,
        border = borderColor?.let { BorderStroke(borderWidth, it) },
        modifier = Modifier
            .widthIn(max = previewSize.widthDp.dp)
            .fillMaxWidth()
            .height(previewSize.heightDp.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            verticalArrangement = Arrangement.Center
        ) {
            if (config.hasAnyHeaderElement) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (config.showIcon) {
                        val badgeSize = if (isCompact) 26.dp else 30.dp
                        Box(
                            modifier = Modifier
                                .size(badgeSize)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = if (colors.isDark) 0.24f else 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = IconRegistry.iconFor(habit.iconKey),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(if (isCompact) 15.dp else 17.dp)
                            )
                        }
                        if (config.showName) {
                            Spacer(modifier = Modifier.width(if (isCompact) 6.dp else 8.dp))
                        }
                    }

                    if (config.showName) {
                        Text(
                            text = habit.name,
                            maxLines = if (isCompact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (isCompact) 12.sp else 14.sp,
                                lineHeight = if (isCompact) 15.sp else 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (config.showStreak) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.streakBadgeBg)
                                .padding(horizontal = if (isCompact) 6.dp else 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = colors.streakBadgeFg,
                                modifier = Modifier.size(if (isCompact) 12.dp else 13.dp)
                            )
                            Text(
                                text = "${streak}d",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (isCompact) 11.sp else 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.streakBadgeFg
                            )
                        }
                    }

                    if (config.showQuickLog) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val isCountable = habit.trackingType == TrackingType.COUNTABLE
                        val showCountLabel = isCountable && !isCompact
                        val buttonBg = if (completedToday) accent else colors.quickLogIdleBg
                        val buttonFg = if (completedToday) {
                            colors.contrastForegroundFor(accent)
                        } else {
                            colors.quickLogIdleFg
                        }

                        if (showCountLabel) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(buttonBg)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = UnitCatalog.formatProgress(
                                        value = todayValue,
                                        target = habit.effectiveDailyTarget(),
                                        unit = habit.unit,
                                        compact = true
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = buttonFg
                                )
                            }
                        } else {
                            val btnSize = if (isCompact) 28.dp else 32.dp
                            Box(
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(CircleShape)
                                    .background(buttonBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (completedToday) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = buttonFg,
                                    modifier = Modifier.size(if (isCompact) 16.dp else 18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val availW = maxWidth.value.coerceAtLeast(48f)
                val availH = maxHeight.value.coerceAtLeast(40f)
                PreviewHeatmapCanvas(
                    habit = habit,
                    countsByEpochDay = countsMap,
                    revivedEpochDays = revivedDays,
                    gridRange = config.gridRange,
                    availableWidthDp = availW,
                    availableHeightDp = availH,
                    colors = colors,
                    showTodayOutline = config.showTodayOutline,
                    weekStartDay = weekStartDay,
                    today = today
                )
            }
        }
    }
}

@Composable
private fun PreviewHeatmapCanvas(
    habit: HabitEntity,
    countsByEpochDay: Map<Long, Int>,
    revivedEpochDays: Set<Long>,
    gridRange: WidgetGridRange,
    availableWidthDp: Float,
    availableHeightDp: Float,
    colors: WidgetResolvedColors,
    showTodayOutline: Boolean,
    weekStartDay: DayOfWeek,
    today: LocalDate
) {
    val density = LocalDensity.current
    val metrics = remember(availableWidthDp, availableHeightDp, gridRange) {
        WidgetGridMetricsCalculator.compute(availableWidthDp, availableHeightDp, gridRange)
    }
    val grid = remember(metrics.weekCount, today, weekStartDay) {
        HeatmapGridBuilder.build(metrics.weekCount, today, weekStartDay)
    }
    val levelColors = remember(habit.colorArgb, colors) {
        colors.heatmapLevelColors(Color(habit.colorArgb)).map { Color(it) }
    }

    Canvas(
        modifier = Modifier
            .width(metrics.gridWidthDp.dp)
            .height(metrics.gridHeightDp.dp)
    ) {
        val tilePx = with(density) { metrics.tileDp.dp.toPx() }
        val spacingPx = with(density) { metrics.spacingDp.dp.toPx() }
        val stepPx = tilePx + spacingPx
        val cornerPx = with(density) { metrics.cornerRadiusDp.dp.toPx() }
        val corner = CornerRadius(cornerPx, cornerPx)
        val cellSize = Size(tilePx, tilePx)
        val borderPx = with(density) { 0.8.dp.toPx() }
        val todayStrokePx = with(density) { (if (colors.highContrast) 2.dp else 1.6.dp).toPx() }
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(tilePx * 0.25f, tilePx * 0.18f), 0f)
        val todayEpoch = grid.todayEpochDay

        for (w in grid.weeks.indices) {
            val x = w * stepPx
            val weekStartEpoch = grid.weeks[w].startEpochDay
            for (d in 0..6) {
                val y = d * stepPx
                val epochDay = weekStartEpoch + d.toLong()
                if (epochDay > todayEpoch) {
                    val half = borderPx / 2f
                    drawRoundRect(
                        color = colors.futureTileStroke,
                        topLeft = Offset(x + half, y + half),
                        size = Size(tilePx - borderPx, tilePx - borderPx),
                        cornerRadius = corner,
                        style = Stroke(width = borderPx)
                    )
                } else {
                    if (epochDay in revivedEpochDays) {
                        drawRoundRect(
                            color = colors.revivedTileFill,
                            topLeft = Offset(x, y),
                            size = cellSize,
                            cornerRadius = corner
                        )
                        val half = borderPx * 0.6f
                        drawRoundRect(
                            color = colors.revivedTileStroke,
                            topLeft = Offset(x + half, y + half),
                            size = Size(tilePx - half * 2f, tilePx - half * 2f),
                            cornerRadius = corner,
                            style = Stroke(width = borderPx * 1.2f, pathEffect = dashEffect)
                        )
                        drawCircle(
                            color = colors.revivedTileStroke,
                            radius = tilePx * 0.14f,
                            center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                        )
                    } else {
                        val count = countsByEpochDay[epochDay] ?: 0
                        val level = StreakCalculator.intensityLevel(habit, count)
                        drawRoundRect(
                            color = levelColors[level],
                            topLeft = Offset(x, y),
                            size = cellSize,
                            cornerRadius = corner
                        )
                        if (level == 0) {
                            val half = borderPx / 2f
                            drawRoundRect(
                                color = colors.emptyTileBorder,
                                topLeft = Offset(x + half, y + half),
                                size = Size(tilePx - borderPx, tilePx - borderPx),
                                cornerRadius = corner,
                                style = Stroke(width = borderPx)
                            )
                        }
                    }

                    if (showTodayOutline && epochDay == todayEpoch) {
                        val half = todayStrokePx / 2f
                        drawRoundRect(
                            color = colors.todayRing,
                            topLeft = Offset(x + half, y + half),
                            size = Size(tilePx - todayStrokePx, tilePx - todayStrokePx),
                            cornerRadius = corner,
                            style = Stroke(width = todayStrokePx)
                        )
                    }
                }
            }
        }
    }
}
