package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.BorderStroke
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
import com.example.ui.components.ReviveStreakBanner
import com.example.ui.components.rememberHeatmapLevelColors
import com.example.ui.theme.LocalHighContrast
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitDetailScreen(
    habitWithLogs: HabitWithLogs?,
    today: LocalDate,
    coinBalance: Int,
    onBack: () -> Unit,
    onEditClick: (HabitEntity) -> Unit,
    onReviveClick: (HabitEntity, ExpiredStreakInfo) -> Unit,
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
    var selectedEpochDay by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val view = LocalView.current

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = habitWithLogs?.habit?.name ?: "Habit Details",
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (habitWithLogs != null) {
                        IconButton(
                            onClick = { onEditClick(habitWithLogs.habit) },
                            modifier = Modifier.testTag("detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit habit"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (habitWithLogs == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Habit not found",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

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
        val todayLog = logsByDay[today.toEpochDay()]
        val todayValue = todayLog?.effectiveCount() ?: 0.0
        val targetValue = habit.effectiveDailyTarget()
        val stepValue = habit.effectiveQuickStep()
        val isDoneToday = StreakCalculator.isSatisfiedOnDate(habit, today, todayLog, today)
        val isPausedToday = habit.isPausedOn(today, globalVacationEnabled, globalVacationSinceEpochDay)
        val checkInEnabled = !habit.isArchived && !isPausedToday
        val totalLoggedVolume = remember(habitWithLogs.logs) {
            habitWithLogs.logs.filter { !it.isRevived }.sumOf { it.effectiveCount() }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero header card
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = IconRegistry.iconFor(habit.iconKey),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = habit.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (habit.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = habit.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val goalLabel = if (habit.trackingType == TrackingType.BINARY) {
                                        "Daily check-in"
                                    } else {
                                        "Daily goal: ${com.example.domain.UnitCatalog.formatAmount(targetValue, habit.unit, maxChars = 16)}"
                                    }
                                    Text(
                                        text = goalLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!motivationLine.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = motivationLine,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("habit_detail_motivation_line")
                                    )
                                }
                            }
                        }

                        val scheduleBadge = habit.scheduleBadgeLabel(weekStartDay)
                        val polarityBadge = habit.polarityBadgeLabel()
                        if (scheduleBadge != null || polarityBadge != null || (!habit.isArchived && !globalVacationEnabled)) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                polarityBadge?.let { label ->
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer) {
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
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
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
                                        onClick = { onTogglePause(habit.id, !habit.isPaused) }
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

                        habit.formattedScheduledTime()?.let { timeLabel ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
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
                                    modifier = Modifier.testTag("detail_preview_alarm")
                                ) {
                                    Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Preview Alarm")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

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
                                    enabled = checkInEnabled,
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
                                        .testTag("detail_toggle_today")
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
                                        selectedEpochDay = today.toEpochDay()
                                    },
                                    enabled = checkInEnabled,
                                    shape = CircleShape,
                                    color = if (checkInEnabled) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("detail_quit_options")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        Text(
                                            text = "Partial / Slip",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (checkInEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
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
                                enabled = checkInEnabled,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDoneToday) accent else MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("detail_toggle_today")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isDoneToday) "Completed Today" else "Mark Today Complete")
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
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
                                        enabled = checkInEnabled && todayValue > 0.0,
                                        modifier = Modifier.testTag("detail_decrement_today")
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease by ${com.example.domain.UnitCatalog.formatValue(stepValue)}")
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        val unitLabel = com.example.domain.UnitCatalog.displayUnit(habit.unit, value = targetValue, maxChars = 16)
                                        Text(
                                            text = "${com.example.domain.UnitCatalog.formatValue(todayValue)} / ${com.example.domain.UnitCatalog.formatValue(targetValue)}",
                                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (isDoneToday) accent else MaterialTheme.colorScheme.onSurface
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
                                        enabled = checkInEnabled,
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = accent.copy(alpha = 0.22f),
                                            contentColor = accent
                                        ),
                                        modifier = Modifier.testTag("detail_increment_today")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase by ${com.example.domain.UnitCatalog.formatValue(stepValue)}")
                                    }
                                }
                            }
                        }
                    }
                }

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

                // 2x2 Analytics stat grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = "Current Streak",
                        value = "${stats.currentStreak}d",
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        icon = Icons.Rounded.EmojiEvents,
                        label = "Longest Streak",
                        value = "${stats.longestStreak}d",
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val totalCardValue = if (habit.trackingType == TrackingType.COUNTABLE && totalLoggedVolume > 0.0) {
                        com.example.domain.UnitCatalog.formatAmount(totalLoggedVolume, habit.unit, maxChars = 10)
                    } else "${stats.totalCompletions}"
                    StatCard(
                        icon = Icons.Rounded.CheckCircle,
                        label = if (habit.trackingType == TrackingType.COUNTABLE && totalLoggedVolume > 0.0) "Total Logged" else "Total Completions",
                        value = totalCardValue,
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        icon = Icons.Rounded.TrendingUp,
                        label = "Consistency",
                        value = "${stats.consistency30DayPercent}%",
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!habit.isArchived && expiredInfo != null) {
                    ReviveStreakBanner(
                        expiredInfo = expiredInfo,
                        coinBalance = coinBalance,
                        onClick = { onReviveClick(habit, expiredInfo) }
                    )
                }

                if (!habit.isArchived) {
                    MilestoneProgressBar(progress = milestone)
                    val reachedMilestone = com.example.domain.WrappedMilestones.highestReached(
                        maxOf(stats.currentStreak, stats.longestStreak)
                    )
                    if (reachedMilestone != null) {
                        val hc = LocalHighContrast.current
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = if (hc) 0.24f else 0.14f),
                            border = BorderStroke(if (hc) 1.25.dp else 0.75.dp, accent.copy(alpha = 0.35f)),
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
                                .testTag("detail_screen_share_milestone")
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
                                    color = if (hc) MaterialTheme.colorScheme.onSurface else accent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Full-year 52-week contribution heatmap
                val highContrast = LocalHighContrast.current
                val legendColors = rememberHeatmapLevelColors(accent)
                val heatmapSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = heatmapSurfaceColor,
                    border = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
                    tonalElevation = if (highContrast) 0.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (habit.isQuitHabit) "365-Day Clean Grid" else "Last 52 Weeks",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap any square to log",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        ContributionHeatmap(
                            habit = habit,
                            countsByEpochDay = countsMap,
                            revivedEpochDays = revivedDays,
                            notesEpochDays = notesDays,
                            cleanStatusByEpochDay = cleanStatusMap,
                            weekCount = 52,
                            tileSize = 13.dp,
                            tileSpacing = 3.5.dp,
                            tileCornerRadius = 3.5.dp,
                            showMonthLabels = true,
                            showWeekdayLabels = true,
                            fadeColor = heatmapSurfaceColor,
                            today = today,
                            weekStartDay = weekStartDay,
                            globalVacationEnabled = globalVacationEnabled,
                            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                            exceptions = exceptions,
                            onTileClick = { epochDay -> selectedEpochDay = epochDay },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Harmonized intensity legend
                        if (habit.isQuitHabit) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(shape = RoundedCornerShape(3.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.size(11.dp)) {}
                                    Text("Slip", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(shape = RoundedCornerShape(3.dp), color = legendColors[2], modifier = Modifier.size(11.dp)) {}
                                    Text("Partial", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(shape = RoundedCornerShape(3.dp), color = legendColors[4], modifier = Modifier.size(11.dp)) {}
                                    Text("Clean", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Less",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                legendColors.forEach { swatchColor ->
                                    Surface(
                                        shape = RoundedCornerShape(3.dp),
                                        color = swatchColor,
                                        border = if (highContrast) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline) else null,
                                        modifier = Modifier.size(11.dp)
                                    ) {}
                                    Spacer(modifier = Modifier.width(3.dp))
                                }
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "More",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
    com.example.ui.components.StatusBarProgressiveBlurScrim(
        backdrop = null,
        featherTail = 12.dp,
        modifier = Modifier.align(Alignment.TopCenter)
    )
    }

    val tappedDay = selectedEpochDay
    if (habitWithLogs != null && tappedDay != null) {
        val logEntry = habitWithLogs.logs.firstOrNull { it.epochDay == tappedDay }
        DateLogBottomSheet(
            habit = habitWithLogs.habit,
            epochDay = tappedDay,
            initialCount = logEntry?.count ?: 0,
            initialDecimalValue = logEntry?.effectiveCount(),
            initialNote = logEntry?.cleanNote(),
            initialCleanStatus = StreakCalculator.quitCleanStatusForDay(habitWithLogs.habit, logEntry),
            onDismiss = { selectedEpochDay = null },
            onSaveCount = { newCount ->
                onSaveDayCount(habitWithLogs.habit.id, tappedDay, newCount)
            },
            onSaveDecimalValue = onSaveDayCountDecimal?.let { cb ->
                { newVal -> cb(habitWithLogs.habit.id, tappedDay, newVal) }
            },
            onSaveNote = onSaveDayNote?.let { cb ->
                { note -> cb(habitWithLogs.habit.id, tappedDay, note) }
            },
            onSaveQuitCleanStatus = onSaveQuitCleanStatus?.let { cb ->
                { status, note -> cb(habitWithLogs.habit.id, tappedDay, status, note) }
            }
        )
    }
}

@Composable
private fun StatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
