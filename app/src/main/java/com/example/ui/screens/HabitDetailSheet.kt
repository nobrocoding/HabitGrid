package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TrackingType
import com.example.domain.ExpiredStreakInfo
import com.example.domain.HabitStackResolver
import com.example.domain.StreakCalculator
import com.example.ui.components.ContributionHeatmap
import com.example.ui.components.DateLogBottomSheet
import com.example.ui.components.HabitStackChainCard
import com.example.ui.components.IconRegistry
import com.example.ui.components.MilestoneProgressBar
import com.example.ui.components.MonthlyCalendarHeatmap
import com.example.ui.components.ReviveStreakBanner
import com.example.ui.components.formatTileTooltipText
import com.example.ui.components.rememberHeatmapLevelColors
import com.example.ui.theme.LocalHighContrast
import java.time.DayOfWeek
import java.time.LocalDate

private enum class DetailCalendarMode(val label: String) {
    MONTH("Month"),
    YEAR("Year (52w)")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitDetailSheet(
    habitWithLogs: HabitWithLogs,
    today: LocalDate,
    coinBalance: Int,
    onDismiss: () -> Unit,
    onExpandFullScreen: () -> Unit,
    onEditClick: (HabitEntity) -> Unit,
    onReviveClick: (ExpiredStreakInfo) -> Unit,
    onToggleBinaryToday: (Long) -> Unit,
    onIncrementToday: (Long) -> Unit,
    onDecrementToday: (Long) -> Unit,
    onSaveDayCount: (habitId: Long, epochDay: Long, count: Int) -> Unit,
    onSaveDayCountDecimal: ((habitId: Long, epochDay: Long, value: Double) -> Unit)? = null,
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    globalVacationEnabled: Boolean = false,
    globalVacationSinceEpochDay: Long? = null,
    exceptions: List<com.example.data.local.HabitExceptionEntity> = emptyList(),
    allHabits: List<HabitEntity> = emptyList(),
    onNavigateToHabit: (Long) -> Unit = {},
    onTogglePause: (habitId: Long, paused: Boolean) -> Unit = { _, _ -> },
    onOpenMilestoneCard: (com.example.domain.MilestoneCardData) -> Unit = {},
    onSaveDayNote: ((habitId: Long, epochDay: Long, note: String?) -> Unit)? = null,
    onSaveQuitCleanStatus: ((habitId: Long, epochDay: Long, cleanStatus: Int, note: String?) -> Unit)? = null,
    motivationLine: String? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val highContrast = LocalHighContrast.current
    val context = LocalContext.current
    val view = LocalView.current

    var calendarMode by remember { mutableStateOf(DetailCalendarMode.YEAR) }
    var inspectedEpochDay by remember { mutableStateOf<Long?>(null) }
    var editingEpochDay by remember { mutableStateOf<Long?>(null) }

    val habit = habitWithLogs.habit
    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val logsByDay = remember(habitWithLogs.logs) { StreakCalculator.logEntitiesByEpochDay(habitWithLogs.logs) }
    val countsMap = remember(habitWithLogs.logs) { StreakCalculator.logsByEpochDay(habitWithLogs.logs) }
    val revivedDays = remember(habitWithLogs.logs) { StreakCalculator.revivedDaysSet(habitWithLogs.logs) }
    val notesDays = remember(habitWithLogs.logs) {
        habitWithLogs.logs.asSequence().filter { it.cleanNote() != null }.map { it.epochDay }.toSet()
    }
    val cleanStatusMap = remember(habitWithLogs.logs) {
        if (!habit.isQuitHabit) emptyMap()
        else habitWithLogs.logs.associate { it.epochDay to StreakCalculator.quitCleanStatusForDay(habit, it) }
    }
    val stats = remember(habit, habitWithLogs.logs, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions) {
        StreakCalculator.computeStats(
            habit = habit,
            logs = habitWithLogs.logs,
            today = today,
            weekStartDay = weekStartDay,
            globalVacationEnabled = globalVacationEnabled,
            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
            exceptions = exceptions
        )
    }
    val milestone = remember(stats.currentStreak) {
        StreakCalculator.computeMilestoneProgress(stats.currentStreak)
    }
    val expiredInfo = remember(habit, logsByDay, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions) {
        StreakCalculator.detectExpiredStreak(
            habit = habit,
            logsByDay = logsByDay,
            today = today,
            weekStartDay = weekStartDay,
            globalVacationEnabled = globalVacationEnabled,
            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
            exceptions = exceptions
        )
    }
    val isPausedToday = habit.isPausedOn(today, globalVacationEnabled, globalVacationSinceEpochDay)
    val todayLog = logsByDay[today.toEpochDay()]
    val todayValue = todayLog?.effectiveCount() ?: 0.0
    val targetValue = habit.effectiveDailyTarget()
    val stepValue = habit.effectiveQuickStep()
    val isDoneToday = StreakCalculator.isSatisfiedOnDate(habit, today, todayLog, today)
    val totalLoggedVolume = remember(habitWithLogs.logs) {
        habitWithLogs.logs.filter { !it.isRevived }.sumOf { it.effectiveCount() }
    }
    val legendColors = rememberHeatmapLevelColors(accent)

    val containerBg = if (highContrast) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.surfaceContainerLow

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = containerBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (highContrast) 0.24f else 0.16f),
                    border = if (highContrast) BorderStroke(1.5.dp, accent) else null,
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = IconRegistry.iconFor(habit.iconKey),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = habit.description.ifBlank {
                            if (habit.trackingType == TrackingType.BINARY) "Daily check-in"
                            else "Goal: ${com.example.domain.UnitCatalog.formatAmount(targetValue, habit.unit, maxChars = 16)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!motivationLine.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = motivationLine,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (highContrast) 1f else 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("habit_detail_sheet_motivation_line")
                        )
                    }
                }
                IconButton(
                    onClick = { onEditClick(habit) },
                    modifier = Modifier.testTag("detail_sheet_edit")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit habit")
                }
                IconButton(
                    onClick = onExpandFullScreen,
                    modifier = Modifier.testTag("detail_sheet_expand")
                ) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = "Open full screen view")
                }
            }

            // Schedule, Build/Quit & Pause chips
            val scheduleBadge = habit.scheduleBadgeLabel(weekStartDay)
            val polarityBadge = habit.polarityBadgeLabel()
            if (scheduleBadge != null || polarityBadge != null || (!habit.isArchived && !globalVacationEnabled)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    polarityBadge?.let { label ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(14.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                    scheduleBadge?.let { label ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(14.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                    if (!habit.isArchived && !globalVacationEnabled) {
                        Surface(
                            shape = CircleShape,
                            color = if (habit.isPaused) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onTogglePause(habit.id, !habit.isPaused)
                                }
                                .testTag("detail_sheet_pause_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (habit.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.PauseCircleOutline,
                                    contentDescription = null,
                                    tint = if (habit.isPaused) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (habit.isPaused) "Resume Habit" else "Pause",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (habit.isPaused) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Full Habit Stack order trail (tap any step to jump to it)
            val stackChain = remember(habit.id, allHabits) {
                HabitStackResolver.getFullChain(habit.id, allHabits)
            }
            if (stackChain.size > 1) {
                HabitStackChainCard(
                    chain = stackChain,
                    currentHabitId = habit.id,
                    onStepClick = onNavigateToHabit
                )
            }

            // Scheduled time badge + Preview Alarm trigger
            habit.formattedScheduledTime()?.let { timeLabel ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = if (highContrast) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (habit.reminderEnabled) "Alarm · $timeLabel" else "Scheduled · $timeLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    TextButton(
                        onClick = { HabitAlarmActivity.launchPreview(context, habit, stats.currentStreak) },
                        modifier = Modifier.testTag("detail_sheet_preview_alarm")
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Preview Alarm")
                    }
                }
            }

            // Quick Today Action
            if (habit.isQuitHabit && habit.trackingType == TrackingType.BINARY) {
                val todayStatus = StreakCalculator.quitCleanStatusForDay(habit, todayLog)
                val isCleanToday = todayStatus == com.example.data.local.QuitCleanStatus.CLEAN
                val isPartialToday = todayStatus == com.example.data.local.QuitCleanStatus.PARTIAL
                val isSlipToday = todayStatus == com.example.data.local.QuitCleanStatus.SLIP
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            view.performHapticFeedback(
                                if (isCleanToday) HapticFeedbackConstants.CLOCK_TICK
                                else HapticFeedbackConstants.CONFIRM
                            )
                            onToggleBinaryToday(habit.id)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isCleanToday -> accent
                                isPartialToday -> accent.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("detail_sheet_toggle_today")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when {
                                isCleanToday -> "Clean Today"
                                isPartialToday -> "Partially Clean"
                                isSlipToday -> "Restore Clean"
                                else -> "Mark Clean Today"
                            }
                        )
                    }
                    Surface(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            editingEpochDay = today.toEpochDay()
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("detail_sheet_quit_options")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = "Partial / Slip",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } else if (habit.trackingType == TrackingType.BINARY) {
                Button(
                    onClick = {
                        view.performHapticFeedback(
                            if (isDoneToday) HapticFeedbackConstants.CLOCK_TICK
                            else HapticFeedbackConstants.CONFIRM
                        )
                        onToggleBinaryToday(habit.id)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDoneToday) accent else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("detail_sheet_toggle_today")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isDoneToday) "Completed Today" else "Mark Today Complete")
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                if (todayValue > 0.0) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onDecrementToday(habit.id)
                                }
                            },
                            enabled = todayValue > 0.0,
                            modifier = Modifier.testTag("detail_sheet_decrement")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease by ${com.example.domain.UnitCatalog.formatValue(stepValue)}")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val unitLabel = com.example.domain.UnitCatalog.displayUnit(habit.unit, value = targetValue, maxChars = 16)
                            Text(
                                text = "${com.example.domain.UnitCatalog.formatValue(todayValue)} / ${com.example.domain.UnitCatalog.formatValue(targetValue)}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (highContrast) MaterialTheme.colorScheme.onSurface
                                else if (isDoneToday) accent else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (unitLabel.isNotBlank()) "Today · $unitLabel" else "Today",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                view.performHapticFeedback(
                                    if (todayValue + stepValue + 0.0001 >= targetValue) HapticFeedbackConstants.CONFIRM
                                    else HapticFeedbackConstants.CLOCK_TICK
                                )
                                onIncrementToday(habit.id)
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = accent.copy(alpha = 0.22f),
                                contentColor = accent
                            ),
                            modifier = Modifier.testTag("detail_sheet_increment")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase by ${com.example.domain.UnitCatalog.formatValue(stepValue)}")
                        }
                    }
                }
            }

            // 2x2 Stats grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SheetStatCard(Icons.Rounded.LocalFireDepartment, "Current", "${stats.currentStreak}d", accent, Modifier.weight(1f))
                SheetStatCard(Icons.Rounded.EmojiEvents, "Longest", "${stats.longestStreak}d", accent, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val totalCardValue = if (habit.trackingType == TrackingType.COUNTABLE && totalLoggedVolume > 0.0) {
                    com.example.domain.UnitCatalog.formatAmount(totalLoggedVolume, habit.unit, maxChars = 10)
                } else "${stats.totalCompletions}"
                SheetStatCard(Icons.Rounded.CheckCircle, "Total", totalCardValue, accent, Modifier.weight(1f))
                SheetStatCard(Icons.Rounded.TrendingUp, "Consistency", "${stats.consistency30DayPercent}%", accent, Modifier.weight(1f))
            }

            if (!habit.isArchived && expiredInfo != null) {
                ReviveStreakBanner(
                    expiredInfo = expiredInfo,
                    coinBalance = coinBalance,
                    onClick = { onReviveClick(expiredInfo) }
                )
            }

            if (!habit.isArchived) {
                MilestoneProgressBar(progress = milestone)
                val reachedMilestone = com.example.domain.WrappedMilestones.highestReached(
                    maxOf(stats.currentStreak, stats.longestStreak)
                )
                if (reachedMilestone != null) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (highContrast) 0.24f else 0.14f),
                        border = BorderStroke(if (highContrast) 1.25.dp else 0.75.dp, accent.copy(alpha = 0.35f)),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onOpenMilestoneCard(
                                com.example.domain.WrappedCalculator.buildMilestoneCard(
                                    habit = habit,
                                    logs = habitWithLogs.logs,
                                    milestoneDays = reachedMilestone,
                                    today = today,
                                    weekStartDay = weekStartDay,
                                    exceptions = exceptions,
                                    globalVacationEnabled = globalVacationEnabled,
                                    globalVacationSinceEpochDay = globalVacationSinceEpochDay
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_sheet_share_milestone")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Share $reachedMilestone-Day Milestone Card",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                                color = if (highContrast) MaterialTheme.colorScheme.onSurface else accent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Month / Year segmented toggle
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                DetailCalendarMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = calendarMode == mode,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            calendarMode = mode
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, DetailCalendarMode.entries.size),
                        modifier = Modifier.testTag("detail_calendar_mode_${mode.name.lowercase()}")
                    ) {
                        Text(mode.label)
                    }
                }
            }

            // Heatmap card
            val heatmapCardColor = MaterialTheme.colorScheme.surfaceContainer
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = heatmapCardColor,
                border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    AnimatedContent(
                        targetState = calendarMode,
                        transitionSpec = { fadeIn().togetherWith(fadeOut()) },
                        label = "calendar_mode_switch"
                    ) { mode ->
                        if (mode == DetailCalendarMode.MONTH) {
                            MonthlyCalendarHeatmap(
                                habit = habit,
                                countsByEpochDay = countsMap,
                                revivedEpochDays = revivedDays,
                                notesEpochDays = notesDays,
                                cleanStatusByEpochDay = cleanStatusMap,
                                selectedEpochDay = inspectedEpochDay,
                                today = today,
                                weekStartDay = weekStartDay,
                                showLegend = false,
                                globalVacationEnabled = globalVacationEnabled,
                                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                                exceptions = exceptions,
                                onTileClick = { epochDay ->
                                    inspectedEpochDay = if (inspectedEpochDay == epochDay) null else epochDay
                                }
                            )
                        } else {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (habit.isQuitHabit) "365-Day Clean Grid" else "Last 52 Weeks",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap a tile to inspect",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                ContributionHeatmap(
                                    habit = habit,
                                    countsByEpochDay = countsMap,
                                    revivedEpochDays = revivedDays,
                                    notesEpochDays = notesDays,
                                    cleanStatusByEpochDay = cleanStatusMap,
                                    weekCount = 52,
                                    tileSize = 12.5.dp,
                                    tileSpacing = 3.dp,
                                    tileCornerRadius = 3.dp,
                                    showMonthLabels = true,
                                    showWeekdayLabels = true,
                                    fadeColor = heatmapCardColor,
                                    selectedEpochDay = inspectedEpochDay,
                                    today = today,
                                    weekStartDay = weekStartDay,
                                    globalVacationEnabled = globalVacationEnabled,
                                    globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                                    exceptions = exceptions,
                                    onTileClick = { epochDay ->
                                        inspectedEpochDay = if (inspectedEpochDay == epochDay) null else epochDay
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Inline tile inspection popover
                    AnimatedVisibility(
                        visible = inspectedEpochDay != null,
                        enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val epoch = inspectedEpochDay ?: return@AnimatedVisibility
                        val count = countsMap[epoch] ?: 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = if (highContrast) 1.25.dp else 0.75.dp,
                                color = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            val tileNote = logsByDay[epoch]?.cleanNote()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatTileTooltipText(
                                            habit = habit,
                                            epochDay = epoch,
                                            count = count,
                                            isRevived = revivedDays.contains(epoch),
                                            tileState = StreakCalculator.tileStateForDate(
                                                habit = habit,
                                                date = LocalDate.ofEpochDay(epoch),
                                                log = logsByDay[epoch],
                                                today = today,
                                                globalVacationEnabled = globalVacationEnabled,
                                                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                                                exceptions = exceptions
                                            ),
                                            exceptionLabel = com.example.domain.ExceptionResolver
                                                .activeExceptionForHabit(habit.id, epoch, exceptions)
                                                ?.displayLabel(),
                                            decimalValue = logsByDay[epoch]?.effectiveCount(),
                                            cleanStatus = StreakCalculator.quitCleanStatusForDay(habit, logsByDay[epoch])
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (tileNote != null && onSaveDayNote != null) {
                                        TextButton(
                                            onClick = { onSaveDayNote(habit.id, epoch, null) },
                                            modifier = Modifier.testTag("detail_popover_clear_note")
                                        ) {
                                            Text("Clear")
                                        }
                                    }
                                    TextButton(
                                        onClick = { editingEpochDay = epoch },
                                        modifier = Modifier.testTag("detail_popover_edit")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable { inspectedEpochDay = null },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (tileNote != null) {
                                    Text(
                                        text = "“$tileNote”",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(end = 10.dp, bottom = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(6.dp))
                        legendColors.forEach { color ->
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = color,
                                border = if (highContrast) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline) else null,
                                modifier = Modifier.size(11.dp)
                            ) {}
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    val editDay = editingEpochDay
    if (editDay != null) {
        val logEntry = habitWithLogs.logs.firstOrNull { it.epochDay == editDay }
        DateLogBottomSheet(
            habit = habit,
            epochDay = editDay,
            initialCount = logEntry?.count ?: 0,
            initialDecimalValue = logEntry?.effectiveCount(),
            initialNote = logEntry?.cleanNote(),
            initialCleanStatus = StreakCalculator.quitCleanStatusForDay(habit, logEntry),
            onDismiss = { editingEpochDay = null },
            onSaveCount = { newCount -> onSaveDayCount(habit.id, editDay, newCount) },
            onSaveDecimalValue = onSaveDayCountDecimal?.let { cb ->
                { newVal -> cb(habit.id, editDay, newVal) }
            },
            onSaveNote = onSaveDayNote?.let { cb ->
                { note -> cb(habit.id, editDay, note) }
            },
            onSaveQuitCleanStatus = onSaveQuitCleanStatus?.let { cb ->
                { status, note -> cb(habit.id, editDay, status, note) }
            }
        )
    }
}

@Composable
private fun SheetStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = if (highContrast) 0.24f else 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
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
}
