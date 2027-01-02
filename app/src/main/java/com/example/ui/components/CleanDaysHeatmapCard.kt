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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.QuitCleanStatus
import com.example.domain.HeatmapGridBuilder
import com.example.domain.StreakCalculator
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val cleanDaySheetDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanDaysHeatmapCard(
    quitHabitsWithLogs: List<HabitWithLogs>,
    today: LocalDate,
    weekStartDay: DayOfWeek,
    modifier: Modifier = Modifier,
    globalVacationEnabled: Boolean = false,
    globalVacationSinceEpochDay: Long? = null,
    exceptions: List<HabitExceptionEntity> = emptyList(),
    onSaveQuitCleanStatus: ((habitId: Long, epochDay: Long, cleanStatus: Int, note: String?) -> Unit)? = null,
    onSaveDayCountDecimal: ((habitId: Long, epochDay: Long, value: Double) -> Unit)? = null,
    onSaveDayNote: ((habitId: Long, epochDay: Long, note: String?) -> Unit)? = null,
    onHabitClick: ((Long) -> Unit)? = null
) {
    val visibleQuitHabits = remember(quitHabitsWithLogs) {
        quitHabitsWithLogs.filter { it.habit.isQuitHabit && !it.habit.isArchived && !it.habit.isHidden }
    }
    val visibleHabitIds = remember(visibleQuitHabits) { visibleQuitHabits.map { it.habit.id } }
    var selectedHabitId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(visibleHabitIds) {
        if (selectedHabitId != null && selectedHabitId !in visibleHabitIds) {
            selectedHabitId = null
        }
    }
    var tappedEpochDay by remember { mutableStateOf<Long?>(null) }

    val scopedHabits = remember(visibleQuitHabits, selectedHabitId) {
        val targetId = selectedHabitId
        if (targetId == null) visibleQuitHabits
        else visibleQuitHabits.filter { it.habit.id == targetId }.ifEmpty { visibleQuitHabits }
    }

    val summary = remember(scopedHabits, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions) {
        StreakCalculator.computeCleanDays365Summary(
            quitHabitsWithLogs = scopedHabits,
            today = today,
            globalVacationEnabled = globalVacationEnabled,
            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
            exceptions = exceptions,
            includeHidden = false,
            daysWindow = 365
        )
    }

    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val density = LocalDensity.current
    val view = LocalView.current

    val accent = remember(scopedHabits, scheme.primary) {
        if (scopedHabits.size == 1) Color(scopedHabits.first().habit.colorArgb) else scheme.primary
    }
    val emptyColor = scheme.surfaceContainerHighest
    val slipColor = scheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.44f)
    val slipDotColor = scheme.onSurfaceVariant.copy(alpha = if (highContrast) 0.85f else 0.62f)
    val partialColor = lerp(emptyColor, accent, if (highContrast) 0.56f else 0.48f)
    val cleanMixedColor = lerp(emptyColor, accent, if (highContrast) 0.82f else 0.78f)
    val cleanFullColor = accent
    val todayRingColor = if (highContrast) scheme.onSurface else scheme.primary
    val futureStrokeColor = scheme.outlineVariant.copy(alpha = if (highContrast) 0.55f else 0.34f)
    val cardBorder = BorderStroke(
        width = if (highContrast) 1.5.dp else 0.75.dp,
        color = if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.65f)
    )

    val gridData = remember(today, weekStartDay) {
        HeatmapGridBuilder.build(weekCount = 53, today = today, weekStartDay = weekStartDay)
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(gridData.weeks.size) {
        val max = snapshotFlow { scrollState.maxValue }.first { it >= 0 }
        if (max > 0) scrollState.scrollTo(max)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        border = cardBorder,
        modifier = modifier
            .fillMaxWidth()
            .testTag("clean_days_heatmap_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (highContrast) 0.24f else 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${summary.cleanDaysCount} / ${summary.totalDaysWindow} clean days",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = scheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = if (scopedHabits.size == 1) scopedHabits.first().habit.name
                        else "${visibleQuitHabits.size} active Quit habits · Tap any day",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 compact summary pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CleanSummaryPill(
                    label = "Longest logged",
                    value = "${summary.longestCleanStreak}d",
                    modifier = Modifier.weight(1f)
                )
                CleanSummaryPill(
                    label = "Clean rate",
                    value = "${summary.cleanRatePercent}%",
                    modifier = Modifier.weight(1f)
                )
                CleanSummaryPill(
                    label = "Logged streak",
                    value = "${summary.currentCleanStreak}d",
                    modifier = Modifier.weight(1f)
                )
            }

            if (visibleQuitHabits.size > 1) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedHabitId == null,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            selectedHabitId = null
                        },
                        label = { Text("All Quit", maxLines = 1) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = scheme.primaryContainer,
                            selectedLabelColor = scheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("clean_days_scope_all")
                    )
                    visibleQuitHabits.forEach { hwl ->
                        val isSelected = selectedHabitId == hwl.habit.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                selectedHabitId = hwl.habit.id
                            },
                            label = { Text(hwl.habit.name, maxLines = 1) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(hwl.habit.colorArgb).copy(alpha = 0.22f),
                                selectedLabelColor = scheme.onSurface
                            ),
                            modifier = Modifier.testTag("clean_days_scope_${hwl.habit.id}")
                        )
                    }
                }
            }

            if (visibleQuitHabits.isEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Add a Quit habit to start tracking your 365-day clean heatmap.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            } else {
                Spacer(modifier = Modifier.height(14.dp))
                val tileSize = 12.5.dp
                val tileSpacing = 3.dp
                val tilePx = with(density) { tileSize.toPx() }
                val spacingPx = with(density) { tileSpacing.toPx() }
                val stepPx = tilePx + spacingPx
                val cornerPx = with(density) { 3.dp.toPx() }
                val strokePx = with(density) { 1.6.dp.toPx() }
                val thinStrokePx = with(density) { 0.75.dp.toPx() }
                val gridWidthDp = tileSize * gridData.weeks.size + tileSpacing * (gridData.weeks.size - 1).coerceAtLeast(0)
                val gridHeightDp = tileSize * 7 + tileSpacing * 6

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(tileSpacing)
                    ) {
                        Spacer(modifier = Modifier.height(18.dp))
                        val initials = remember(weekStartDay) {
                            HeatmapGridBuilder.orderedWeekdayInitials(weekStartDay)
                        }
                        initials.forEachIndexed { idx, dayLabel ->
                            Box(modifier = Modifier.height(tileSize), contentAlignment = Alignment.CenterEnd) {
                                if (idx % 2 == 0) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.horizontalScroll(scrollState)) {
                            Box(modifier = Modifier.width(gridWidthDp).height(18.dp)) {
                                gridData.weeks.forEach { week ->
                                    week.monthLabel?.let { month ->
                                        Text(
                                            text = month,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = (tileSize + tileSpacing) * week.weekIndex),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Canvas(
                                modifier = Modifier
                                    .width(gridWidthDp)
                                    .height(gridHeightDp)
                                    .semantics {
                                        contentDescription = "365-day clean days heatmap with ${summary.cleanDaysCount} clean days."
                                    }
                                    .pointerInput(gridData, stepPx, tilePx) {
                                        detectTapGestures { offset ->
                                            val weekIdx = (offset.x / stepPx).toInt()
                                            val dayIdx = (offset.y / stepPx).toInt()
                                            if (weekIdx in gridData.weeks.indices && dayIdx in 0..6) {
                                                val epochDay = gridData.epochDayAt(weekIdx, dayIdx)
                                                if (epochDay <= gridData.todayEpochDay) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    tappedEpochDay = epochDay
                                                }
                                            }
                                        }
                                    }
                            ) {
                                val todayEpoch = gridData.todayEpochDay
                                val cr = CornerRadius(cornerPx, cornerPx)
                                val cellSize = Size(tilePx, tilePx)
                                for (w in gridData.weeks.indices) {
                                    val x = w * stepPx
                                    val weekStart = gridData.weeks[w].startEpochDay
                                    for (d in 0..6) {
                                        val y = d * stepPx
                                        val epoch = weekStart + d.toLong()
                                        val topLeft = Offset(x, y)
                                        if (epoch > todayEpoch) {
                                            drawRoundRect(
                                                color = futureStrokeColor,
                                                topLeft = topLeft,
                                                size = cellSize,
                                                cornerRadius = cr,
                                                style = Stroke(width = thinStrokePx)
                                            )
                                        } else {
                                            val lvl = summary.levelByEpochDay[epoch] ?: 0
                                            val fill = when (lvl) {
                                                4 -> cleanFullColor
                                                3 -> cleanMixedColor
                                                2 -> partialColor
                                                1 -> slipColor
                                                else -> emptyColor
                                            }
                                            drawRoundRect(
                                                color = fill,
                                                topLeft = topLeft,
                                                size = cellSize,
                                                cornerRadius = cr
                                            )
                                            if (lvl == 1) {
                                                drawCircle(
                                                    color = slipDotColor,
                                                    radius = tilePx * 0.14f,
                                                    center = Offset(x + tilePx / 2f, y + tilePx / 2f)
                                                )
                                            }
                                            if (epoch == todayEpoch) {
                                                drawRoundRect(
                                                    color = todayRingColor,
                                                    topLeft = Offset(x + strokePx / 2f, y + strokePx / 2f),
                                                    size = Size(tilePx - strokePx, tilePx - strokePx),
                                                    cornerRadius = cr,
                                                    style = Stroke(width = strokePx)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = emptyColor, label = "Unlogged")
                    LegendDot(color = slipColor, label = "Slip", showInnerDot = slipDotColor)
                    LegendDot(color = partialColor, label = "Partial")
                    LegendDot(color = cleanFullColor, label = "Clean")
                }
            }
        }
    }

    val activeDay = tappedEpochDay
    if (activeDay != null && scopedHabits.isNotEmpty()) {
        if (scopedHabits.size == 1) {
            val hwl = scopedHabits.first()
            val logEntry = hwl.logs.firstOrNull { it.epochDay == activeDay }
            DateLogBottomSheet(
                habit = hwl.habit,
                epochDay = activeDay,
                initialCount = logEntry?.count ?: 0,
                initialDecimalValue = logEntry?.effectiveCount(),
                initialNote = logEntry?.cleanNote(),
                initialCleanStatus = StreakCalculator.quitCleanStatusForDay(hwl.habit, logEntry),
                onDismiss = { tappedEpochDay = null },
                onSaveCount = { count -> onSaveDayCountDecimal?.invoke(hwl.habit.id, activeDay, count.toDouble()) },
                onSaveDecimalValue = onSaveDayCountDecimal?.let { cb -> { v -> cb(hwl.habit.id, activeDay, v) } },
                onSaveNote = onSaveDayNote?.let { cb -> { n -> cb(hwl.habit.id, activeDay, n) } },
                onSaveQuitCleanStatus = onSaveQuitCleanStatus?.let { cb ->
                    { status, note -> cb(hwl.habit.id, activeDay, status, note) }
                }
            )
        } else {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { tappedEpochDay = null },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = scheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = LocalDate.ofEpochDay(activeDay).format(cleanDaySheetDateFormatter),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    scopedHabits.forEach { hwl ->
                        val log = hwl.logs.firstOrNull { it.epochDay == activeDay }
                        val initialStatus = StreakCalculator.quitCleanStatusForDay(hwl.habit, log)
                        var rowNote by remember(hwl.habit.id, activeDay, log?.note) {
                            mutableStateOf(log?.cleanNote().orEmpty())
                        }
                        val rowAccent = Color(hwl.habit.colorArgb)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = scheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = onHabitClick != null) {
                                            tappedEpochDay = null
                                            onHabitClick?.invoke(hwl.habit.id)
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(rowAccent)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = hwl.habit.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = scheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = QuitCleanStatus.label(initialStatus),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        QuitCleanStatus.SLIP to "Slip",
                                        QuitCleanStatus.PARTIAL to "Partial",
                                        QuitCleanStatus.CLEAN to "Clean"
                                    ).forEach { (status, label) ->
                                        val isSelected = initialStatus == status
                                        Button(
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                val cleaned = rowNote.trim().replace('\n', ' ').take(140).takeIf { it.isNotEmpty() }
                                                onSaveQuitCleanStatus?.invoke(hwl.habit.id, activeDay, status, cleaned)
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = when {
                                                    isSelected && status == QuitCleanStatus.CLEAN -> rowAccent
                                                    isSelected && status == QuitCleanStatus.PARTIAL -> rowAccent.copy(alpha = 0.65f)
                                                    isSelected -> scheme.surfaceContainerHighest
                                                    else -> scheme.surfaceContainerHigh
                                                },
                                                contentColor = if (isSelected && status == QuitCleanStatus.CLEAN) Color.White else scheme.onSurface
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                        ) {
                                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = rowNote,
                                    onValueChange = { rowNote = it.replace('\n', ' ').take(140) },
                                    placeholder = { Text("1-line note (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = if (onSaveDayNote != null) {
                                        {
                                            val savedNote = log?.cleanNote().orEmpty()
                                            val normalized = rowNote.trim().replace('\n', ' ').take(140)
                                            if (normalized != savedNote) {
                                                IconButton(
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        onSaveDayNote.invoke(
                                                            hwl.habit.id,
                                                            activeDay,
                                                            normalized.takeIf { it.isNotEmpty() }
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("clean_day_save_note_${hwl.habit.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = "Save note",
                                                        tint = rowAccent
                                                    )
                                                }
                                            }
                                        }
                                    } else null,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanSummaryPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
    showInnerDot: Color? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        ) {
            if (showInnerDot != null) {
                Box(
                    modifier = Modifier
                        .size(3.5.dp)
                        .clip(CircleShape)
                        .background(showInnerDot)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
