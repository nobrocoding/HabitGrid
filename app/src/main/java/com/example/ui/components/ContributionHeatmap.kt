package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.TrackingType
import androidx.compose.ui.draw.rotate
import com.example.domain.HeatmapGridBuilder
import com.example.domain.HeatmapTileState
import com.example.domain.StreakCalculator
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

/**
 * Accessible 5-step heatmap color ramp adapted to Light, Dark, and High Contrast modes.
 */
@Composable
fun rememberHeatmapLevelColors(accentColor: Color): List<Color> {
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current

    return remember(accentColor, emptyColor, isDark, highContrast) {
        val strongAccent = when {
            highContrast && isDark -> lerp(accentColor, Color.White, 0.22f)
            highContrast && !isDark -> lerp(accentColor, Color.Black, 0.16f)
            isDark -> lerp(accentColor, Color.White, 0.08f)
            else -> accentColor
        }
        when {
            highContrast -> listOf(
                emptyColor,
                lerp(emptyColor, strongAccent, 0.34f),
                lerp(emptyColor, strongAccent, 0.58f),
                lerp(emptyColor, strongAccent, 0.80f),
                strongAccent
            )
            isDark -> listOf(
                emptyColor,
                lerp(emptyColor, strongAccent, 0.28f),
                lerp(emptyColor, strongAccent, 0.52f),
                lerp(emptyColor, strongAccent, 0.76f),
                strongAccent
            )
            else -> listOf(
                emptyColor,
                lerp(emptyColor, strongAccent, 0.26f),
                lerp(emptyColor, strongAccent, 0.50f),
                lerp(emptyColor, strongAccent, 0.75f),
                strongAccent
            )
        }
    }
}

@Composable
fun ContributionHeatmap(
    habit: HabitEntity,
    countsByEpochDay: Map<Long, Int>,
    modifier: Modifier = Modifier,
    revivedEpochDays: Set<Long> = emptySet(),
    notesEpochDays: Set<Long> = emptySet(),
    cleanStatusByEpochDay: Map<Long, Int> = emptyMap(),
    weekCount: Int = 12,
    tileSize: Dp = 14.dp,
    tileSpacing: Dp = 3.5.dp,
    tileCornerRadius: Dp = 3.5.dp,
    showMonthLabels: Boolean = false,
    showWeekdayLabels: Boolean = false,
    fadeColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    selectedEpochDay: Long? = null,
    today: LocalDate = LocalDate.now(),
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    globalVacationEnabled: Boolean = false,
    globalVacationSinceEpochDay: Long? = null,
    exceptions: List<HabitExceptionEntity> = emptyList(),
    onTileClick: ((Long) -> Unit)? = null
) {
    val gridData = remember(weekCount, today, weekStartDay) {
        HeatmapGridBuilder.build(weekCount = weekCount, today = today, weekStartDay = weekStartDay)
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(gridData.weeks.size, tileSize, tileSpacing) {
        val targetMax = snapshotFlow { scrollState.maxValue }.first { it >= 0 }
        if (targetMax > 0) {
            scrollState.scrollTo(targetMax)
        }
    }

    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val view = LocalView.current

    val coinTokens = remember(isDark, highContrast) {
        HabitPalettes.coinTokens(dark = isDark, highContrast = highContrast)
    }

    val tilePx = with(density) { tileSize.toPx() }
    val spacingPx = with(density) { tileSpacing.toPx() }
    val stepPx = tilePx + spacingPx
    val cornerPx = with(density) { tileCornerRadius.toPx() }
    val strokePx = with(density) { if (highContrast) 2.dp.toPx() else 1.5.dp.toPx() }
    val selectedStrokePx = with(density) { 2.2.dp.toPx() }
    val emptyStrokePx = with(density) { 0.75.dp.toPx() }
    val dashedEffect = remember(tilePx) {
        PathEffect.dashPathEffect(floatArrayOf(tilePx * 0.25f, tilePx * 0.18f), 0f)
    }
    val gridWidthDp = tileSize * gridData.weeks.size + tileSpacing * (gridData.weeks.size - 1).coerceAtLeast(0)
    val gridHeightDp = tileSize * 7 + tileSpacing * 6

    val accentColor = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val levelColors = rememberHeatmapLevelColors(accentColor)
    val emptyBorderColor = if (highContrast) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f)
    }
    val futureStrokeColor = if (highContrast) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
    }
    val todayRingColor = if (highContrast) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.primary
    }
    val selectedRingColor = MaterialTheme.colorScheme.onSurface
    val restFillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.55f else 0.72f)
    val restDotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 0.9f else 0.6f)
    val pausedFillColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (highContrast) 0.85f else 0.5f)
    val pausedMarkColor = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = if (highContrast) 0.9f else 0.65f)
    val exceptionFillColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 0.92f else 0.68f)
    val exceptionMarkColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = if (highContrast) 0.95f else 0.72f)
    val slipFillColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.44f)
    val slipMarkColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (highContrast) 0.90f else 0.65f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top
    ) {
        if (showWeekdayLabels) {
            Column(
                modifier = Modifier.padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(tileSpacing)
            ) {
                if (showMonthLabels) Spacer(modifier = Modifier.height(18.dp))
                val initials = remember(weekStartDay) {
                    HeatmapGridBuilder.orderedWeekdayInitials(weekStartDay)
                }
                initials.forEachIndexed { idx, dayLabel ->
                    Box(modifier = Modifier.height(tileSize), contentAlignment = Alignment.CenterEnd) {
                        if (idx % 2 == 0) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = labelColor
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f, fill = false)) {
            Column(modifier = Modifier.horizontalScroll(scrollState)) {
                if (showMonthLabels) {
                    Box(modifier = Modifier.width(gridWidthDp).height(18.dp)) {
                        gridData.weeks.forEach { week ->
                            val month = week.monthLabel
                            if (month != null) {
                                Text(
                                    text = month,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = labelColor,
                                    modifier = Modifier.padding(start = (tileSize + tileSpacing) * week.weekIndex),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }

                val cornerRadius = remember(cornerPx) { CornerRadius(cornerPx, cornerPx) }
                val cellSize = remember(tilePx) { Size(tilePx, tilePx) }

                Canvas(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(gridHeightDp)
                        .semantics {
                            contentDescription = "${habit.name} contribution heatmap showing $weekCount weeks."
                        }
                        .then(
                            if (onTileClick != null) {
                                Modifier.pointerInput(gridData, stepPx, tilePx) {
                                    detectTapGestures { offset ->
                                        val weekIdx = (offset.x / stepPx).toInt()
                                        val dayIdx = (offset.y / stepPx).toInt()
                                        if (weekIdx in gridData.weeks.indices && dayIdx in 0..6) {
                                            val localX = offset.x - weekIdx * stepPx
                                            val localY = offset.y - dayIdx * stepPx
                                            if (localX <= tilePx + spacingPx && localY <= tilePx + spacingPx) {
                                                val epochDay = gridData.epochDayAt(weekIdx, dayIdx)
                                                if (epochDay <= gridData.todayEpochDay) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    onTileClick(epochDay)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else Modifier
                        )
                ) {
                    val todayEpoch = gridData.todayEpochDay
                    for (w in gridData.weeks.indices) {
                        val x = w * stepPx
                        val mondayEpoch = gridData.weeks[w].startEpochDay
                        for (d in 0..6) {
                            val y = d * stepPx
                            val epochDay = mondayEpoch + d.toLong()
                            val topLeft = Offset(x, y)

                            if (epochDay > todayEpoch) {
                                drawRoundRect(
                                    color = futureStrokeColor,
                                    topLeft = topLeft,
                                    size = cellSize,
                                    cornerRadius = cornerRadius,
                                    style = Stroke(width = emptyStrokePx)
                                )
                            } else {
                                val count = countsByEpochDay[epochDay] ?: 0
                                val isRevived = epochDay in revivedEpochDays
                                val cleanStatus = cleanStatusByEpochDay[epochDay] ?: 0
                                val pseudoLog = if (count > 0 || isRevived || cleanStatus > 0) {
                                    com.example.data.local.HabitLogEntity(
                                        habitId = habit.id,
                                        epochDay = epochDay,
                                        count = count,
                                        isRevived = isRevived,
                                        cleanStatus = cleanStatus
                                    )
                                } else null
                                val tileState = StreakCalculator.tileStateForDate(
                                    habit = habit,
                                    date = LocalDate.ofEpochDay(epochDay),
                                    log = pseudoLog,
                                    today = today,
                                    globalVacationEnabled = globalVacationEnabled,
                                    globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                                    exceptions = exceptions
                                )
                                when (tileState) {
                                    HeatmapTileState.REVIVED -> {
                                        drawRoundRect(
                                            color = coinTokens.revivedTileFill,
                                            topLeft = topLeft,
                                            size = cellSize,
                                            cornerRadius = cornerRadius
                                        )
                                        drawRoundRect(
                                            color = coinTokens.revivedTileStroke,
                                            topLeft = Offset(x + strokePx / 2f, y + strokePx / 2f),
                                            size = Size(tilePx - strokePx, tilePx - strokePx),
                                            cornerRadius = cornerRadius,
                                            style = Stroke(width = emptyStrokePx * 1.3f, pathEffect = dashedEffect)
                                        )
                                        drawCircle(
                                            color = coinTokens.revivedTileStroke,
                                            radius = tilePx * 0.14f,
                                            center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                                        )
                                    }
                                    HeatmapTileState.EXCEPTION -> {
                                        drawRoundRect(
                                            color = exceptionFillColor,
                                            topLeft = topLeft,
                                            size = cellSize,
                                            cornerRadius = cornerRadius
                                        )
                                        drawRoundRect(
                                            color = exceptionMarkColor.copy(alpha = if (highContrast) 0.85f else 0.35f),
                                            topLeft = Offset(x + emptyStrokePx / 2f, y + emptyStrokePx / 2f),
                                            size = Size(tilePx - emptyStrokePx, tilePx - emptyStrokePx),
                                            cornerRadius = cornerRadius,
                                            style = Stroke(width = emptyStrokePx)
                                        )
                                        drawLine(
                                            color = exceptionMarkColor,
                                            start = Offset(x + tilePx * 0.28f, y + tilePx * 0.72f),
                                            end = Offset(x + tilePx * 0.72f, y + tilePx * 0.28f),
                                            strokeWidth = (tilePx * 0.11f).coerceAtLeast(1.2f)
                                        )
                                    }
                                    HeatmapTileState.PAUSED -> {
                                        drawRoundRect(
                                            color = pausedFillColor,
                                            topLeft = topLeft,
                                            size = cellSize,
                                            cornerRadius = cornerRadius
                                        )
                                        drawLine(
                                            color = pausedMarkColor,
                                            start = Offset(x + tilePx * 0.28f, y + tilePx * 0.5f),
                                            end = Offset(x + tilePx * 0.72f, y + tilePx * 0.5f),
                                            strokeWidth = (tilePx * 0.12f).coerceAtLeast(1.2f)
                                        )
                                    }
                                    HeatmapTileState.REST -> {
                                        drawRoundRect(
                                            color = restFillColor,
                                            topLeft = topLeft,
                                            size = cellSize,
                                            cornerRadius = cornerRadius
                                        )
                                        drawCircle(
                                            color = restDotColor,
                                            radius = tilePx * 0.11f,
                                            center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                                        )
                                    }
                                    HeatmapTileState.SLIP -> {
                                        drawRoundRect(
                                            color = slipFillColor,
                                            topLeft = topLeft,
                                            size = cellSize,
                                            cornerRadius = cornerRadius
                                        )
                                        drawRoundRect(
                                            color = slipMarkColor,
                                            topLeft = Offset(x + emptyStrokePx / 2f, y + emptyStrokePx / 2f),
                                            size = Size(tilePx - emptyStrokePx, tilePx - emptyStrokePx),
                                            cornerRadius = cornerRadius,
                                            style = Stroke(width = emptyStrokePx * 1.2f)
                                        )
                                        drawCircle(
                                            color = slipMarkColor,
                                            radius = tilePx * 0.15f,
                                            center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                                        )
                                    }
                                    HeatmapTileState.NORMAL, HeatmapTileState.FUTURE -> {
                                        val level = StreakCalculator.intensityLevel(habit, pseudoLog)
                                        drawRoundRect(
                                            color = levelColors[level],
                                            topLeft = topLeft,
                                            size = cellSize,
                                            cornerRadius = cornerRadius
                                        )
                                        if (level == 0) {
                                            drawRoundRect(
                                                color = emptyBorderColor,
                                                topLeft = Offset(x + emptyStrokePx / 2f, y + emptyStrokePx / 2f),
                                                size = Size(tilePx - emptyStrokePx, tilePx - emptyStrokePx),
                                                cornerRadius = cornerRadius,
                                                style = Stroke(width = emptyStrokePx)
                                            )
                                        }
                                    }
                                }
                            }

                            if (epochDay <= todayEpoch) {
                                if (epochDay in notesEpochDays) {
                                    val noteDotRadius = (tilePx * 0.14f).coerceIn(1.6f, 3.2f)
                                    val isFilledDark = epochDay !in revivedEpochDays && StreakCalculator.intensityLevel(habit, countsByEpochDay[epochDay] ?: 0) >= 3
                                    val noteColor = when {
                                        highContrast -> if (isFilledDark) Color.White else selectedRingColor
                                        isFilledDark -> Color.White.copy(alpha = 0.92f)
                                        isDark -> selectedRingColor.copy(alpha = 0.88f)
                                        else -> selectedRingColor.copy(alpha = 0.78f)
                                    }
                                    drawCircle(
                                        color = noteColor,
                                        radius = noteDotRadius,
                                        center = Offset(
                                            x = x + tilePx - noteDotRadius - (tilePx * 0.11f),
                                            y = y + tilePx - noteDotRadius - (tilePx * 0.11f)
                                        )
                                    )
                                }
                                if (epochDay == selectedEpochDay) {
                                    drawRoundRect(
                                        color = selectedRingColor,
                                        topLeft = Offset(x + selectedStrokePx / 2f, y + selectedStrokePx / 2f),
                                        size = Size(tilePx - selectedStrokePx, tilePx - selectedStrokePx),
                                        cornerRadius = cornerRadius,
                                        style = Stroke(width = selectedStrokePx)
                                    )
                                } else if (epochDay == todayEpoch) {
                                    drawRoundRect(
                                        color = todayRingColor,
                                        topLeft = Offset(x + strokePx / 2f, y + strokePx / 2f),
                                        size = Size(tilePx - strokePx, tilePx - strokePx),
                                        cornerRadius = cornerRadius,
                                        style = Stroke(width = strokePx)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (scrollState.value > 4) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(24.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(listOf(fadeColor, fadeColor.copy(alpha = 0f)))
                        )
                )
            }
            if (scrollState.value < scrollState.maxValue - 4) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(24.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(listOf(fadeColor.copy(alpha = 0f), fadeColor))
                        )
                )
            }
        }
    }
}

/**
 * Mini 7-day strip (ending on today) for GridDensity.WEEKLY mode.
 */
@Composable
fun MiniWeekStrip(
    habit: HabitEntity,
    countsByEpochDay: Map<Long, Int>,
    revivedEpochDays: Set<Long>,
    selectedEpochDay: Long?,
    today: LocalDate,
    notesEpochDays: Set<Long> = emptySet(),
    cleanStatusByEpochDay: Map<Long, Int> = emptyMap(),
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    globalVacationEnabled: Boolean = false,
    globalVacationSinceEpochDay: Long? = null,
    exceptions: List<HabitExceptionEntity> = emptyList(),
    onTileClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val levelColors = rememberHeatmapLevelColors(accent)
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val days = remember(today, weekStartDay) {
        val start = today.with(TemporalAdjusters.previousOrSame(weekStartDay))
        (0L..6L).map { start.plusDays(it) }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEach { date ->
            val epoch = date.toEpochDay()
            val isToday = date == today
            val isFuture = date.isAfter(today)
            val isRevived = epoch in revivedEpochDays
            val isSelected = epoch == selectedEpochDay
            val count = countsByEpochDay[epoch] ?: 0
            val cleanStatus = cleanStatusByEpochDay[epoch] ?: 0
            val pseudoLog = if (count > 0 || isRevived || cleanStatus > 0) {
                com.example.data.local.HabitLogEntity(habit.id, epoch, count, isRevived, cleanStatus = cleanStatus)
            } else null
            val tileState = StreakCalculator.tileStateForDate(
                habit = habit,
                date = date,
                log = pseudoLog,
                today = today,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                exceptions = exceptions
            )
            val level = StreakCalculator.intensityLevel(habit, pseudoLog)
            val bg = when {
                isFuture -> Color.Transparent
                tileState == HeatmapTileState.REVIVED -> coinTokens.revivedTileFill
                tileState == HeatmapTileState.EXCEPTION -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 0.94f else 0.72f)
                tileState == HeatmapTileState.PAUSED -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (highContrast) 0.9f else 0.55f)
                tileState == HeatmapTileState.REST -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.55f else 0.72f)
                tileState == HeatmapTileState.SLIP -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.44f)
                else -> levelColors[level]
            }
            val textColor = when {
                isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                tileState == HeatmapTileState.REVIVED -> if (bg.luminance() > 0.45f) Color(0xFF1A1200) else Color.White
                tileState == HeatmapTileState.EXCEPTION -> MaterialTheme.colorScheme.onSecondaryContainer
                tileState == HeatmapTileState.PAUSED -> MaterialTheme.colorScheme.onTertiaryContainer
                tileState == HeatmapTileState.REST -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                tileState == HeatmapTileState.SLIP -> MaterialTheme.colorScheme.onSurfaceVariant
                level == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                bg.luminance() > 0.48f -> Color(0xFF101316)
                else -> Color.White
            }
            val border = when {
                isSelected -> BorderStroke(2.2.dp, MaterialTheme.colorScheme.onSurface)
                isToday -> BorderStroke(2.dp, if (highContrast) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
                tileState == HeatmapTileState.REVIVED -> BorderStroke(1.5.dp, coinTokens.revivedTileStroke)
                tileState == HeatmapTileState.EXCEPTION -> BorderStroke(1.dp, MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = if (highContrast) 0.85f else 0.35f))
                tileState == HeatmapTileState.SLIP -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                isFuture -> BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                highContrast && level == 0 -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                else -> null
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bg,
                    border = border,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isFuture) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onTileClick(epoch)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${date.dayOfMonth}",
                                style = MaterialTheme.typography.labelLarge,
                                color = textColor
                            )
                            when (tileState) {
                                HeatmapTileState.REVIVED -> Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(coinTokens.revivedTileStroke)
                                )
                                HeatmapTileState.REST -> Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                                HeatmapTileState.EXCEPTION -> Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .rotate(45f)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                                )
                                HeatmapTileState.PAUSED -> Box(
                                    modifier = Modifier
                                        .width(8.dp)
                                        .height(2.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f))
                                )
                                HeatmapTileState.SLIP -> Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                )
                                else -> {}
                            }
                        }
                        if (!isFuture && epoch in notesEpochDays) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(textColor.copy(alpha = if (highContrast) 1f else 0.85f))
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Monthly GitHub-style contribution heatmap displaying the current month as a compact
 * 7-row weekday × week-column square grid with stepped month edges, weekday axis,
 * intensity ramp, revived coin indicators, today ring, and companion month summary.
 */
@Composable
fun MonthlyCalendarHeatmap(
    habit: HabitEntity,
    countsByEpochDay: Map<Long, Int>,
    revivedEpochDays: Set<Long> = emptySet(),
    selectedEpochDay: Long? = null,
    today: LocalDate = LocalDate.now(),
    notesEpochDays: Set<Long> = emptySet(),
    cleanStatusByEpochDay: Map<Long, Int> = emptyMap(),
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    showLegend: Boolean = true,
    tileSize: Dp = 15.dp,
    tileSpacing: Dp = 3.5.dp,
    tileCornerRadius: Dp = 3.5.dp,
    globalVacationEnabled: Boolean = false,
    globalVacationSinceEpochDay: Long? = null,
    exceptions: List<HabitExceptionEntity> = emptyList(),
    onTileClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val view = LocalView.current

    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val levelColors = rememberHeatmapLevelColors(accent)
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }

    val yearMonth = remember(today) { YearMonth.from(today) }
    val firstOfMonth = remember(yearMonth) { yearMonth.atDay(1) }
    val lastOfMonth = remember(yearMonth) { yearMonth.atEndOfMonth() }
    val monthStartEpoch = remember(firstOfMonth) { firstOfMonth.toEpochDay() }
    val monthEndEpoch = remember(lastOfMonth) { lastOfMonth.toEpochDay() }
    val gridStart = remember(firstOfMonth, weekStartDay) {
        firstOfMonth.with(TemporalAdjusters.previousOrSame(weekStartDay))
    }
    val gridEnd = remember(lastOfMonth, weekStartDay) {
        lastOfMonth.with(TemporalAdjusters.nextOrSame(weekStartDay.plus(6)))
    }
    val gridStartEpoch = remember(gridStart) { gridStart.toEpochDay() }
    val weekCount = remember(gridStart, gridEnd) {
        ((ChronoUnit.DAYS.between(gridStart, gridEnd) / 7L).toInt() + 1).coerceIn(4, 6)
    }
    val orderedInitials = remember(weekStartDay) {
        HeatmapGridBuilder.orderedWeekdayInitials(weekStartDay)
    }
    val todayEpoch = today.toEpochDay()
    val elapsedDays = remember(yearMonth, today) {
        when {
            yearMonth == YearMonth.from(today) -> today.dayOfMonth
            yearMonth.isBefore(YearMonth.from(today)) -> yearMonth.lengthOfMonth()
            else -> 0
        }
    }

    val monthStats = remember(habit, countsByEpochDay, revivedEpochDays, cleanStatusByEpochDay, monthStartEpoch, elapsedDays, globalVacationEnabled, globalVacationSinceEpochDay, exceptions) {
        var completed = 0
        var possible = 0
        var revived = 0
        var totalLogged = 0
        for (offset in 0 until elapsedDays) {
            val epoch = monthStartEpoch + offset.toLong()
            val date = LocalDate.ofEpochDay(epoch)
            val count = countsByEpochDay[epoch] ?: 0
            totalLogged += count
            val isRevived = epoch in revivedEpochDays
            if (isRevived) revived++
            val cleanStatus = cleanStatusByEpochDay[epoch] ?: 0
            val pseudoLog = if (count > 0 || isRevived || cleanStatus > 0) {
                com.example.data.local.HabitLogEntity(
                    habitId = habit.id,
                    epochDay = epoch,
                    count = count,
                    isRevived = isRevived,
                    cleanStatus = cleanStatus
                )
            } else null
            val state = StreakCalculator.tileStateForDate(
                habit = habit,
                date = date,
                log = pseudoLog,
                today = today,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                exceptions = exceptions
            )
            if (state == HeatmapTileState.REST || state == HeatmapTileState.PAUSED || state == HeatmapTileState.EXCEPTION) continue
            possible++
            if (isRevived || StreakCalculator.isSatisfiedOnDate(habit, date, pseudoLog, today)) {
                completed++
            }
        }
        intArrayOf(completed, possible, revived, totalLogged)
    }
    val completedDays = monthStats[0]
    val possibleDays = monthStats[1]
    val revivedCount = monthStats[2]
    val totalLogged = monthStats[3]
    val completionRatio = if (possibleDays > 0) (completedDays.toFloat() / possibleDays.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedRatio = animateFloatAsState(
        targetValue = completionRatio,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "monthly_heatmap_progress"
    ).value
    val percentInt = (completionRatio * 100f).toInt()

    val tilePx = with(density) { tileSize.toPx() }
    val spacingPx = with(density) { tileSpacing.toPx() }
    val stepPx = tilePx + spacingPx
    val cornerPx = with(density) { tileCornerRadius.toPx() }
    val strokePx = with(density) { if (highContrast) 2.dp.toPx() else 1.5.dp.toPx() }
    val selectedStrokePx = with(density) { 2.2.dp.toPx() }
    val emptyStrokePx = with(density) { 0.75.dp.toPx() }
    val dashedEffect = remember(tilePx) {
        PathEffect.dashPathEffect(floatArrayOf(tilePx * 0.25f, tilePx * 0.18f), 0f)
    }
    val gridWidthDp = tileSize * weekCount + tileSpacing * (weekCount - 1).coerceAtLeast(0)
    val gridHeightDp = tileSize * 7 + tileSpacing * 6

    val emptyBorderColor = if (highContrast) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f)
    }
    val futureStrokeColor = if (highContrast) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
    }
    val todayRingColor = if (highContrast) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.primary
    }
    val selectedRingColor = MaterialTheme.colorScheme.onSurface
    val restFillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.55f else 0.72f)
    val restDotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 0.9f else 0.6f)
    val pausedFillColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (highContrast) 0.85f else 0.5f)
    val pausedMarkColor = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = if (highContrast) 0.9f else 0.65f)
    val exceptionFillColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 0.92f else 0.68f)
    val exceptionMarkColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = if (highContrast) 0.95f else 0.72f)
    val slipFillColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.44f)
    val slipMarkColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (highContrast) 0.90f else 0.65f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cornerRadius = remember(cornerPx) { CornerRadius(cornerPx, cornerPx) }
    val cellSize = remember(tilePx) { Size(tilePx, tilePx) }

    val secondarySummary = remember(habit, revivedCount, totalLogged, percentInt) {
        when {
            habit.trackingType == TrackingType.COUNTABLE && totalLogged > 0 -> {
                "${com.example.domain.UnitCatalog.formatAmount(totalLogged.toDouble(), habit.unit, maxChars = 14)} logged"
            }
            revivedCount > 0 -> "$revivedCount revived · $percentInt%"
            else -> "$percentInt% this month"
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left: authentic GitHub-style 7-row × week-column contribution graph for the current month
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(tileSpacing)
            ) {
                orderedInitials.forEachIndexed { idx, dayLabel ->
                    Box(
                        modifier = Modifier.height(tileSize),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (idx % 2 == 0) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = labelColor
                            )
                        }
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .width(gridWidthDp)
                    .height(gridHeightDp)
                    .semantics {
                        contentDescription =
                            "${habit.name} monthly contribution heatmap for ${yearMonth.format(monthYearFormatter)}: $completedDays of $elapsedDays days completed."
                    }
                    .pointerInput(gridStartEpoch, monthStartEpoch, monthEndEpoch, todayEpoch, weekCount, stepPx, tilePx) {
                        detectTapGestures { offset ->
                            val weekIdx = (offset.x / stepPx).toInt()
                            val dayIdx = (offset.y / stepPx).toInt()
                            if (weekIdx in 0 until weekCount && dayIdx in 0..6) {
                                val localX = offset.x - weekIdx * stepPx
                                val localY = offset.y - dayIdx * stepPx
                                if (localX <= tilePx + spacingPx && localY <= tilePx + spacingPx) {
                                    val epochDay = gridStartEpoch + (weekIdx * 7 + dayIdx).toLong()
                                    if (epochDay in monthStartEpoch..monthEndEpoch && epochDay <= todayEpoch) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onTileClick(epochDay)
                                    }
                                }
                            }
                        }
                    }
            ) {
                for (w in 0 until weekCount) {
                    val x = w * stepPx
                    val weekEpoch = gridStartEpoch + (w * 7).toLong()
                    for (d in 0..6) {
                        val epochDay = weekEpoch + d.toLong()
                        if (epochDay !in monthStartEpoch..monthEndEpoch) continue

                        val y = d * stepPx
                        val topLeft = Offset(x, y)

                        if (epochDay > todayEpoch) {
                            drawRoundRect(
                                color = futureStrokeColor,
                                topLeft = topLeft,
                                size = cellSize,
                                cornerRadius = cornerRadius,
                                style = Stroke(width = emptyStrokePx)
                            )
                        } else {
                            val count = countsByEpochDay[epochDay] ?: 0
                            val isRevived = epochDay in revivedEpochDays
                            val cleanStatus = cleanStatusByEpochDay[epochDay] ?: 0
                            val pseudoLog = if (count > 0 || isRevived || cleanStatus > 0) {
                                com.example.data.local.HabitLogEntity(habit.id, epochDay, count, isRevived, cleanStatus = cleanStatus)
                            } else null
                            val tileState = StreakCalculator.tileStateForDate(
                                habit = habit,
                                date = LocalDate.ofEpochDay(epochDay),
                                log = pseudoLog,
                                today = today,
                                globalVacationEnabled = globalVacationEnabled,
                                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                                exceptions = exceptions
                            )
                            when (tileState) {
                                HeatmapTileState.REVIVED -> {
                                    drawRoundRect(
                                        color = coinTokens.revivedTileFill,
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = cornerRadius
                                    )
                                    drawRoundRect(
                                        color = coinTokens.revivedTileStroke,
                                        topLeft = Offset(x + strokePx / 2f, y + strokePx / 2f),
                                        size = Size(tilePx - strokePx, tilePx - strokePx),
                                        cornerRadius = cornerRadius,
                                        style = Stroke(width = emptyStrokePx * 1.3f, pathEffect = dashedEffect)
                                    )
                                    drawCircle(
                                        color = coinTokens.revivedTileStroke,
                                        radius = tilePx * 0.14f,
                                        center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                                    )
                                }
                                HeatmapTileState.EXCEPTION -> {
                                    drawRoundRect(
                                        color = exceptionFillColor,
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = cornerRadius
                                    )
                                    drawRoundRect(
                                        color = exceptionMarkColor.copy(alpha = if (highContrast) 0.85f else 0.35f),
                                        topLeft = Offset(x + emptyStrokePx / 2f, y + emptyStrokePx / 2f),
                                        size = Size(tilePx - emptyStrokePx, tilePx - emptyStrokePx),
                                        cornerRadius = cornerRadius,
                                        style = Stroke(width = emptyStrokePx)
                                    )
                                    drawLine(
                                        color = exceptionMarkColor,
                                        start = Offset(x + tilePx * 0.28f, y + tilePx * 0.72f),
                                        end = Offset(x + tilePx * 0.72f, y + tilePx * 0.28f),
                                        strokeWidth = (tilePx * 0.11f).coerceAtLeast(1.2f)
                                    )
                                }
                                HeatmapTileState.PAUSED -> {
                                    drawRoundRect(
                                        color = pausedFillColor,
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = cornerRadius
                                    )
                                    drawLine(
                                        color = pausedMarkColor,
                                        start = Offset(x + tilePx * 0.28f, y + tilePx * 0.5f),
                                        end = Offset(x + tilePx * 0.72f, y + tilePx * 0.5f),
                                        strokeWidth = (tilePx * 0.12f).coerceAtLeast(1.2f)
                                    )
                                }
                                HeatmapTileState.REST -> {
                                    drawRoundRect(
                                        color = restFillColor,
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = cornerRadius
                                    )
                                    drawCircle(
                                        color = restDotColor,
                                        radius = tilePx * 0.11f,
                                        center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                                    )
                                }
                                HeatmapTileState.SLIP -> {
                                    drawRoundRect(
                                        color = slipFillColor,
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = cornerRadius
                                    )
                                    drawRoundRect(
                                        color = slipMarkColor,
                                        topLeft = Offset(x + emptyStrokePx / 2f, y + emptyStrokePx / 2f),
                                        size = Size(tilePx - emptyStrokePx, tilePx - emptyStrokePx),
                                        cornerRadius = cornerRadius,
                                        style = Stroke(width = emptyStrokePx * 1.2f)
                                    )
                                    drawCircle(
                                        color = slipMarkColor,
                                        radius = tilePx * 0.15f,
                                        center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                                    )
                                }
                                HeatmapTileState.NORMAL, HeatmapTileState.FUTURE -> {
                                    val level = StreakCalculator.intensityLevel(habit, pseudoLog)
                                    drawRoundRect(
                                        color = levelColors[level],
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = cornerRadius
                                    )
                                    if (level == 0) {
                                        drawRoundRect(
                                            color = emptyBorderColor,
                                            topLeft = Offset(x + emptyStrokePx / 2f, y + emptyStrokePx / 2f),
                                            size = Size(tilePx - emptyStrokePx, tilePx - emptyStrokePx),
                                            cornerRadius = cornerRadius,
                                            style = Stroke(width = emptyStrokePx)
                                        )
                                    }
                                }
                            }
                        }

                        if (epochDay <= todayEpoch) {
                            if (epochDay in notesEpochDays) {
                                val noteDotRadius = (tilePx * 0.14f).coerceIn(1.8f, 3.4f)
                                val count = countsByEpochDay[epochDay] ?: 0
                                val isRevived = epochDay in revivedEpochDays
                                val isFilledDark = !isRevived && StreakCalculator.intensityLevel(habit, count) >= 3
                                val noteColor = when {
                                    highContrast -> if (isFilledDark) Color.White else selectedRingColor
                                    isFilledDark -> Color.White.copy(alpha = 0.92f)
                                    isDark -> selectedRingColor.copy(alpha = 0.88f)
                                    else -> selectedRingColor.copy(alpha = 0.78f)
                                }
                                drawCircle(
                                    color = noteColor,
                                    radius = noteDotRadius,
                                    center = Offset(
                                        x = x + tilePx - noteDotRadius - (tilePx * 0.11f),
                                        y = y + tilePx - noteDotRadius - (tilePx * 0.11f)
                                    )
                                )
                            }
                            if (epochDay == selectedEpochDay) {
                                drawRoundRect(
                                    color = selectedRingColor,
                                    topLeft = Offset(x + selectedStrokePx / 2f, y + selectedStrokePx / 2f),
                                    size = Size(tilePx - selectedStrokePx, tilePx - selectedStrokePx),
                                    cornerRadius = cornerRadius,
                                    style = Stroke(width = selectedStrokePx)
                                )
                            } else if (epochDay == todayEpoch) {
                                drawRoundRect(
                                    color = todayRingColor,
                                    topLeft = Offset(x + strokePx / 2f, y + strokePx / 2f),
                                    size = Size(tilePx - strokePx, tilePx - strokePx),
                                    cornerRadius = cornerRadius,
                                    style = Stroke(width = strokePx)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right: companion monthly summary, progress bar, and GitHub-style intensity legend
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = gridHeightDp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = yearMonth.format(monthYearFormatter),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                fontSize = MaterialTheme.typography.titleLarge.fontSize,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            append("$completedDays")
                        }
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Medium,
                                fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                color = labelColor
                            )
                        ) {
                            append(" / $possibleDays days")
                        }
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedRatio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(levelColors[4])
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = secondarySummary,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (showLegend) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Less",
                            style = MaterialTheme.typography.labelSmall,
                            color = labelColor,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        levelColors.forEachIndexed { idx, color ->
                            Surface(
                                shape = RoundedCornerShape(2.5.dp),
                                color = color,
                                border = if (idx == 0) {
                                    BorderStroke(0.75.dp, emptyBorderColor)
                                } else {
                                    null
                                },
                                modifier = Modifier.size(9.5.dp)
                            ) {}
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "More",
                            style = MaterialTheme.typography.labelSmall,
                            color = labelColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
