package com.example.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HabitWithLogs
import com.example.data.local.TaskEntity
import com.example.data.local.TrackingType
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import com.example.ui.components.IconRegistry
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * High-fidelity live Compose preview stage matching the Material 3 Expressive (v2)
 * Pixel-style Glance widgets 1:1.
 */
@Composable
fun WidgetLivePreviewStage(
    widgetKind: WidgetKind,
    colors: WidgetResolvedColors,
    config: WidgetConfig,
    selectedHabitWithLogs: HabitWithLogs?,
    allHabitsWithLogs: List<HabitWithLogs>,
    todayTasks: List<TaskEntity>,
    progressSummary: TodayProgressSummary,
    heatmapData: ExpressiveHeatmapData,
    tasksFeatureEnabled: Boolean,
    today: LocalDate,
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    previewCompactFiveRow: Boolean = false,
    modifier: Modifier = Modifier
) {
    val stageBg = if (colors.isTranslucent) {
        if (colors.isDark) Color(0xFF141C17) else Color(0xFFDFE9E2)
    } else {
        if (colors.isDark) Color(0xFF0E110F) else Color(0xFFEAEEEB)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(stageBg)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle wallpaper circles when translucent so transparency reads clearly.
        if (colors.isTranslucent) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = colors.primary.copy(alpha = 0.28f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.16f, size.height * 0.22f)
                )
                drawCircle(
                    color = colors.primaryContainer.copy(alpha = 0.42f),
                    radius = size.minDimension * 0.36f,
                    center = Offset(size.width * 0.86f, size.height * 0.78f)
                )
            }
        }

        when (widgetKind) {
            WidgetKind.HABIT_FOCUS -> HabitFocusPreview(
                hwl = selectedHabitWithLogs ?: allHabitsWithLogs.firstOrNull(),
                colors = colors,
                today = today
            )
            WidgetKind.TODAY_PROGRESS -> TodayProgressPreview(
                summary = progressSummary,
                colors = colors
            )
            WidgetKind.CONTRIBUTION_HEATMAP -> ContributionHeatmapPreview(
                data = heatmapData,
                colors = colors
            )
            WidgetKind.TODAY_HABITS_STACK,
            WidgetKind.TODAY_TASKS_STACK -> {
                val defaultVariant = if (widgetKind == WidgetKind.TODAY_TASKS_STACK) {
                    TodayStackVariant.TASKS
                } else {
                    TodayStackVariant.HABITS
                }
                val activeVariant = config.resolvedStackVariant(defaultVariant)
                if (activeVariant == TodayStackVariant.TASKS) {
                    if (!tasksFeatureEnabled) {
                        TasksPausedPreview(colors = colors)
                    } else {
                        TodayTasksStackPreview(tasks = todayTasks, colors = colors)
                    }
                } else {
                    TodayHabitsStackPreview(
                        habits = allHabitsWithLogs,
                        colors = colors,
                        today = today
                    )
                }
            }
            WidgetKind.SINGLE_HABIT_GITHUB_HEATMAP -> SingleHabitGithubHeatmapPreview(
                hwl = selectedHabitWithLogs ?: allHabitsWithLogs.firstOrNull(),
                colors = colors,
                today = today,
                weekStartDay = weekStartDay,
                compactFiveRow = previewCompactFiveRow
            )
        }
    }
}

@Composable
private fun HabitFocusPreview(
    hwl: HabitWithLogs?,
    colors: WidgetResolvedColors,
    today: LocalDate
) {
    val shape = RoundedCornerShape(32.dp)
    val border = if (colors.highContrast || colors.isTranslucent) colors.cardBorder else null

    val name: String
    val streak: Int
    val caption: String
    val completedToday: Boolean
    val iconVector = hwl?.habit?.iconKey?.let { IconRegistry.iconFor(it) } ?: Icons.Rounded.LocalLibrary

    if (hwl != null) {
        val habit = hwl.habit
        val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
        name = habit.name.split(" ").firstOrNull().orEmpty().take(12).ifEmpty { habit.name.take(12) }
        streak = StreakCalculator.calculateCurrentStreakFromLogs(habit, logsMap, today)
        val todayValue = logsMap[today.toEpochDay()]?.effectiveCount() ?: 0.0
        completedToday = StreakCalculator.isSatisfied(habit, logsMap[today.toEpochDay()])
        caption = if (habit.trackingType == TrackingType.COUNTABLE) {
            val target = habit.effectiveDailyTarget()
            val valLabel = UnitCatalog.formatAmount(todayValue, unit = "", maxChars = 6)
            val tgtLabel = UnitCatalog.formatAmount(target, unit = habit.unit, maxChars = 12)
            "$valLabel / $tgtLabel"
        } else {
            if (completedToday) "Done today" else "Not done yet"
        }
    } else {
        name = "Read"
        streak = 17
        caption = "12 / 20 pages"
        completedToday = false
    }

    Box(
        modifier = Modifier
            .width(184.dp)
            .aspectRatio(1f)
            .clip(shape)
            .background(colors.focusBlockBg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact tonal habit pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.focusPillBg)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = colors.focusBlockFg,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.focusBlockFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Giant chunky streak numeral
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$streak",
                    maxLines = 1,
                    color = colors.focusBlockFg,
                    fontSize = 56.sp,
                    lineHeight = 60.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "d",
                    maxLines = 1,
                    color = colors.focusBlockMutedFg,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Caption + bold squircle action button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.focusBlockFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 5.dp, end = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.focusActionBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (completedToday) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.focusActionFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayProgressPreview(
    summary: TodayProgressSummary,
    colors: WidgetResolvedColors
) {
    val shape = RoundedCornerShape(32.dp)
    val border = if (colors.highContrast || colors.isTranslucent) colors.cardBorder else null
    val doneLabel = when (summary.scheduledCount) {
        0 -> "No habits today"
        1 -> "${summary.doneCount} of 1 habit done"
        else -> "${summary.doneCount} of ${summary.scheduledCount} habits done"
    }

    Box(
        modifier = Modifier
            .width(184.dp)
            .aspectRatio(1f)
            .clip(shape)
            .background(colors.progressBlockBg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today",
                    color = colors.progressBlockAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.coinPillBg)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = null,
                        tint = colors.coinPillFg,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${summary.coinBalance}",
                        color = colors.coinPillFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${summary.consistencyPercent}",
                    color = colors.progressBlockFg,
                    fontSize = 54.sp,
                    lineHeight = 58.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "%",
                    color = colors.progressBlockAccent,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Thick rounded pill progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(colors.progressTrackBg)
            ) {
                if (summary.progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(summary.progressFraction.coerceIn(0.06f, 1f))
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(colors.progressFillColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = doneLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = colors.progressBlockFg.copy(alpha = 0.88f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ContributionHeatmapPreview(
    data: ExpressiveHeatmapData,
    colors: WidgetResolvedColors
) {
    val shape = RoundedCornerShape(32.dp)
    val accent = data.accentArgb?.let { Color(it) }
    val countColor = accent ?: colors.progressBlockAccent
    val palette = colors.heatmapLevelColors(accent)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .height(166.dp)
            .clip(shape)
            .background(colors.surfaceCardBg)
            .then(
                if (colors.cardBorder != null) Modifier.border(1.dp, colors.cardBorder, shape) else Modifier
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = data.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = colors.surfaceCardFg,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = data.subtitle,
                        maxLines = 1,
                        color = colors.surfaceCardMutedFg,
                        fontSize = 12.sp
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${data.activeDaysLast31}",
                        color = countColor,
                        fontSize = 30.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "/${data.totalDaysWindow}",
                        color = colors.surfaceCardMutedFg,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 14 cols × 4 rows chunky rounded squares, white outline on today (bottom-right)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val cols = 14
                val rows = 4
                val gap = 4.5.dp.toPx()
                val cellW = (size.width - gap * (cols - 1)) / cols
                val cellH = (size.height - gap * (rows - 1)) / rows
                val cellSize = minOf(cellW, cellH).coerceAtLeast(4f)
                val totalW = cellSize * cols + gap * (cols - 1)
                val totalH = cellSize * rows + gap * (rows - 1)
                val startX = (size.width - totalW) / 2f
                val startY = (size.height - totalH) / 2f
                val corner = CornerRadius(cellSize * 0.28f, cellSize * 0.28f)
                val strokeW = (cellSize * 0.11f).coerceAtLeast(1.8.dp.toPx())

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val level = data.intensityByIndex.getOrElse(idx) { 0 }.coerceIn(0, 4)
                        val x = startX + c * (cellSize + gap)
                        val y = startY + r * (cellSize + gap)
                        drawRoundRect(
                            color = Color(palette[level]),
                            topLeft = Offset(x, y),
                            size = Size(cellSize, cellSize),
                            cornerRadius = corner
                        )
                        if (r == rows - 1 && c == cols - 1) {
                            drawRoundRect(
                                color = colors.todayOutline,
                                topLeft = Offset(x + strokeW / 2f, y + strokeW / 2f),
                                size = Size(cellSize - strokeW, cellSize - strokeW),
                                cornerRadius = corner,
                                style = Stroke(width = strokeW)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHabitsStackPreview(
    habits: List<HabitWithLogs>,
    colors: WidgetResolvedColors,
    today: LocalDate
) {
    val shape = RoundedCornerShape(32.dp)
    val displayItems = habits.take(3)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
        shape = shape,
        color = colors.surfaceCardBg,
        border = colors.cardBorder?.let { androidx.compose.foundation.BorderStroke(1.dp, it) }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StackPreviewHeader(title = "Today's Habits", colors = colors)
            if (displayItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap + to add your first habit",
                        color = colors.surfaceCardMutedFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                displayItems.forEach { hwl ->
                    val habit = hwl.habit
                    val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
                    val doneToday = StreakCalculator.isSatisfied(habit, logsMap[today.toEpochDay()])
                    val todayVal = logsMap[today.toEpochDay()]?.effectiveCount() ?: 0.0
                    val streak = StreakCalculator.calculateCurrentStreakFromLogs(habit, logsMap, today)
                    val statText = if (habit.trackingType == TrackingType.COUNTABLE && !doneToday) {
                        val v = UnitCatalog.formatAmount(todayVal, unit = "", maxChars = 5)
                        val t = UnitCatalog.formatAmount(habit.effectiveDailyTarget(), unit = "", maxChars = 5)
                        "$v / $t"
                    } else {
                        "${streak}d"
                    }
                    TonalPreviewPillRow(
                        title = habit.name,
                        meta = statText,
                        itemColor = Color(habit.colorArgb),
                        isCompleted = doneToday,
                        colors = colors
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayTasksStackPreview(
    tasks: List<TaskEntity>,
    colors: WidgetResolvedColors
) {
    val shape = RoundedCornerShape(32.dp)
    val displayItems = tasks.take(3)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
        shape = shape,
        color = colors.surfaceCardBg,
        border = colors.cardBorder?.let { androidx.compose.foundation.BorderStroke(1.dp, it) }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StackPreviewHeader(title = "Today's Tasks", colors = colors)
            if (displayItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tasks due today",
                        color = colors.surfaceCardMutedFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                displayItems.forEach { task ->
                    val itemColor = task.colorArgb?.let { Color(it) } ?: colors.primary
                    val metaText = if (task.isCompleted) {
                        "Done"
                    } else {
                        task.formattedDueTime()?.replace(":00 ", " ").orEmpty()
                    }
                    TonalPreviewPillRow(
                        title = task.title,
                        meta = metaText,
                        itemColor = itemColor,
                        isCompleted = task.isCompleted,
                        colors = colors
                    )
                }
            }
        }
    }
}

@Composable
private fun StackPreviewHeader(
    title: String,
    colors: WidgetResolvedColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = colors.surfaceCardFg,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(colors.surfaceActionBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = colors.surfaceActionFg,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TonalPreviewPillRow(
    title: String,
    meta: String,
    itemColor: Color,
    isCompleted: Boolean,
    colors: WidgetResolvedColors
) {
    val rowStyle = colors.tonalRowStyle(itemColor, isCompleted)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(rowStyle.rowBg)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .then(
                    if (isCompleted) {
                        Modifier.background(rowStyle.filledColor)
                    } else {
                        Modifier.border(2.2.dp, rowStyle.ringColor, CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = rowStyle.checkFg,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = rowStyle.titleColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
            modifier = Modifier.weight(1f)
        )
        if (meta.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = meta,
                maxLines = 1,
                color = rowStyle.metaColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TasksPausedPreview(colors: WidgetResolvedColors) {
    val shape = RoundedCornerShape(32.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .height(148.dp),
        shape = shape,
        color = colors.surfaceCardBg,
        border = colors.cardBorder?.let { androidx.compose.foundation.BorderStroke(1.dp, it) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = colors.surfaceCardMutedFg,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tasks paused",
                    color = colors.surfaceCardFg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Tap to turn on in Settings",
                    color = colors.surfaceCardMutedFg,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SingleHabitGithubHeatmapPreview(
    hwl: HabitWithLogs?,
    colors: WidgetResolvedColors,
    today: LocalDate,
    weekStartDay: DayOfWeek,
    compactFiveRow: Boolean
) {
    val density = LocalDensity.current.density
    val shape = RoundedCornerShape(34.dp)

    val habitColor = hwl?.habit?.colorArgb?.let { Color(it) } ?: Color(0xFF81C784)
    val tinted = colors.habitTintedCardStyle(habitColor)
    val habitName = hwl?.habit?.name ?: "Read 20 Pages"
    val iconVector = hwl?.habit?.iconKey?.let { IconRegistry.iconFor(it) } ?: Icons.Rounded.LocalLibrary
    val isCountable = hwl?.habit?.trackingType == TrackingType.COUNTABLE
    val streak: Int
    val subtitle: String
    val intensityMap: Map<Long, Int>

    if (hwl != null) {
        val habit = hwl.habit
        val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
        val todayEpoch = today.toEpochDay()
        val todayLog = logsMap[todayEpoch]
        val todayVal = todayLog?.effectiveCount() ?: 0.0
        val completedToday = StreakCalculator.isSatisfied(habit, todayLog)
        streak = StreakCalculator.calculateCurrentStreakFromLogs(habit, logsMap, today)
        val totalCheckIns = hwl.logs.count { StreakCalculator.isSatisfied(habit, it) }
        subtitle = if (isCountable) {
            val valStr = UnitCatalog.formatAmount(todayVal, unit = "", maxChars = 6)
            val tgtStr = UnitCatalog.formatAmount(habit.effectiveDailyTarget(), unit = habit.unit, maxChars = 12)
            if (totalCheckIns > 0) "$valStr / $tgtStr today · $totalCheckIns total check-ins" else "$valStr / $tgtStr today"
        } else {
            when {
                completedToday && totalCheckIns > 0 -> "Completed today · $totalCheckIns total check-ins"
                completedToday -> "Completed today"
                else -> "Tap checkmark to log today"
            }
        }
        val map = HashMap<Long, Int>(hwl.logs.size)
        val earliest = todayEpoch - 245L
        for ((epoch, log) in logsMap) {
            if (epoch in earliest..todayEpoch) {
                val lvl = if (log.isRevived) 2 else StreakCalculator.intensityLevel(habit, log.count).coerceIn(0, 4)
                if (lvl > 0) map[epoch] = lvl
            }
        }
        intensityMap = map
    } else {
        streak = 17
        subtitle = "12 / 20 pages today · 186 total check-ins"
        intensityMap = emptyMap()
    }

    val cardHeight = if (compactFiveRow) 172.dp else 218.dp
    val gridBitmap = androidx.compose.runtime.remember(
        intensityMap,
        today,
        weekStartDay,
        compactFiveRow,
        habitColor,
        colors.isDark,
        colors.isTranslucent,
        colors.highContrast,
        density
    ) {
        WidgetBitmapRenderer.renderSingleHabitGithubHeatmap(
            intensityByEpochDay = intensityMap,
            today = today,
            weekStartDay = weekStartDay,
            compactFiveRow = compactFiveRow,
            tintedStyle = tinted,
            availableWidthDp = 316f,
            availableHeightDp = if (compactFiveRow) 90f else 132f,
            density = density
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .height(cardHeight)
            .clip(shape)
            .background(tinted.cardBg)
            .then(
                if (tinted.borderColor != null) Modifier.border(1.dp, tinted.borderColor, shape) else Modifier
            )
            .padding(horizontal = if (compactFiveRow) 16.dp else 18.dp, vertical = if (compactFiveRow) 14.dp else 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compactFiveRow) 42.dp else 46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(tinted.iconContainerBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = tinted.iconFg,
                        modifier = Modifier.size(if (compactFiveRow) 22.dp else 24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habitName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = tinted.titleFg,
                        fontSize = if (compactFiveRow) 17.sp else 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = tinted.subtitleFg,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "$streak",
                            color = tinted.streakNumFg,
                            fontSize = if (compactFiveRow) 24.sp else 26.sp,
                            lineHeight = if (compactFiveRow) 26.sp else 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "d",
                            color = tinted.streakNumFg.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Text(
                        text = "STREAK",
                        color = tinted.streakLabelFg,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .size(if (compactFiveRow) 42.dp else 44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(tinted.actionBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCountable) Icons.Rounded.Add else Icons.Rounded.Check,
                        contentDescription = null,
                        tint = tinted.actionFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compactFiveRow) 10.dp else 12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = gridBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
