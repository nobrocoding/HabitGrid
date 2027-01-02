package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GridDensity
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TrackingType
import com.example.domain.ExceptionResolver
import com.example.domain.ExpiredStreakInfo
import com.example.domain.HeatmapTileState
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressBounce
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortTileDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

fun formatTileTooltipText(
    habit: HabitEntity,
    epochDay: Long,
    count: Int,
    isRevived: Boolean = false,
    tileState: HeatmapTileState = HeatmapTileState.NORMAL,
    exceptionLabel: String? = null,
    decimalValue: Double? = null,
    cleanStatus: Int = com.example.data.local.QuitCleanStatus.UNLOGGED
): String {
    val dateText = LocalDate.ofEpochDay(epochDay).format(shortTileDateFormatter)
    val effectiveValue = decimalValue ?: count.toDouble()
    val effectiveTarget = habit.effectiveDailyTarget()
    return when {
        isRevived || tileState == HeatmapTileState.REVIVED -> "$dateText · Revived with coin"
        tileState == HeatmapTileState.EXCEPTION -> {
            val label = exceptionLabel?.takeIf { it.isNotBlank() } ?: "Protected"
            "$dateText · Exception: $label"
        }
        tileState == HeatmapTileState.PAUSED -> "$dateText · Paused (streak frozen)"
        tileState == HeatmapTileState.REST -> "$dateText · Rest day"
        habit.isQuitHabit && habit.trackingType == TrackingType.BINARY -> when {
            cleanStatus == com.example.data.local.QuitCleanStatus.SLIP || effectiveValue >= 0.9999 -> "$dateText · Slip"
            cleanStatus == com.example.data.local.QuitCleanStatus.PARTIAL -> "$dateText · Partially clean"
            cleanStatus == com.example.data.local.QuitCleanStatus.CLEAN -> "$dateText · Fully clean"
            else -> "$dateText · Stayed clean"
        }
        habit.isQuitHabit -> {
            val progress = UnitCatalog.formatProgress(effectiveValue, effectiveTarget, habit.unit, compact = false)
            val suffix = when {
                cleanStatus == com.example.data.local.QuitCleanStatus.SLIP || effectiveValue > effectiveTarget * 1.5 + 0.0001 -> " (slip)"
                cleanStatus == com.example.data.local.QuitCleanStatus.PARTIAL || effectiveValue > effectiveTarget + 0.0001 -> " (partially clean)"
                else -> " (clean)"
            }
            "$dateText · $progress$suffix"
        }
        habit.trackingType == TrackingType.BINARY -> {
            val status = if (effectiveValue >= 0.9999) "Completed" else "Missed"
            val exSuffix = exceptionLabel?.takeIf { it.isNotBlank() }?.let { " (Exception: $it)" } ?: ""
            "$dateText · $status$exSuffix"
        }
        else -> {
            val progress = UnitCatalog.formatProgress(effectiveValue, effectiveTarget, habit.unit, compact = false)
            val exSuffix = exceptionLabel?.takeIf { it.isNotBlank() }?.let { " (Exception: $it)" } ?: ""
            "$dateText · $progress$exSuffix"
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HabitCard(
    habitWithLogs: HabitWithLogs,
    today: LocalDate,
    gridDensity: GridDensity,
    coinBalance: Int,
    onHeaderClick: () -> Unit,
    onToggleBinaryToday: () -> Unit,
    onIncrementToday: () -> Unit,
    onDecrementToday: () -> Unit,
    onEditTileDate: (Long) -> Unit,
    onReviveClick: (ExpiredStreakInfo) -> Unit,
    modifier: Modifier = Modifier,
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    globalVacationEnabled: Boolean = false,
    globalVacationSinceEpochDay: Long? = null,
    exceptions: List<HabitExceptionEntity> = emptyList(),
    stackedAfterName: String? = null,
    isHighlighted: Boolean = false,
    isDragging: Boolean = false,
    onResumeHabit: () -> Unit = {},
    onManageException: (HabitExceptionEntity) -> Unit = {},
    onClearTileNote: ((Long) -> Unit)? = null,
    transientMotivationLine: String? = null
) {
    val habit = habitWithLogs.habit
    val highContrast = LocalHighContrast.current
    val logsByDay = remember(habitWithLogs.logs) {
        StreakCalculator.logEntitiesByEpochDay(habitWithLogs.logs)
    }
    val countsMap = remember(habitWithLogs.logs) {
        StreakCalculator.logsByEpochDay(habitWithLogs.logs)
    }
    val revivedDays = remember(habitWithLogs.logs) {
        StreakCalculator.revivedDaysSet(habitWithLogs.logs)
    }
    val notesDays = remember(habitWithLogs.logs) {
        habitWithLogs.logs.asSequence().filter { it.cleanNote() != null }.map { it.epochDay }.toSet()
    }
    val cleanStatusMap = remember(habitWithLogs.logs) {
        if (!habit.isQuitHabit) emptyMap()
        else habitWithLogs.logs.associate { it.epochDay to StreakCalculator.quitCleanStatusForDay(habit, it) }
    }
    val currentStreak = remember(habit, logsByDay, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions) {
        StreakCalculator.calculateCurrentStreakFromLogs(
            habit = habit,
            logsByDay = logsByDay,
            today = today,
            weekStartDay = weekStartDay,
            globalVacationEnabled = globalVacationEnabled,
            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
            exceptions = exceptions
        )
    }
    val milestone = remember(currentStreak) {
        StreakCalculator.computeMilestoneProgress(currentStreak)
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
    val activeExceptionToday = remember(habit, today, exceptions) {
        ExceptionResolver.activeExceptionForHabit(habit, today, exceptions)
    }
    val todayEpoch = remember(today) { today.toEpochDay() }
    val todayLog = logsByDay[todayEpoch]
    val todayValue = todayLog?.effectiveCount() ?: 0.0
    val todayTarget = habit.effectiveDailyTarget()
    val todayStep = habit.effectiveQuickStep()
    val isSlipToday = StreakCalculator.isSlipDay(habit, todayLog)
    val isPartialToday = StreakCalculator.isPartialCleanDay(habit, todayLog)
    val todayCleanStatus = StreakCalculator.quitCleanStatusForDay(habit, todayLog)
    val isDoneToday = StreakCalculator.isSatisfiedOnDate(habit, today, todayLog, today)
    val isPausedToday = habit.isPausedOn(today, globalVacationEnabled, globalVacationSinceEpochDay)
    val isProtectedToday = isPausedToday || activeExceptionToday != null
    val isRestToday = !isProtectedToday && !habit.isScheduledOnDate(today)
    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val view = LocalView.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val hapticSettings = com.example.haptics.LocalHapticSettings.current
    val density = LocalDensity.current
    val swipeScope = rememberCoroutineScope()

    var selectedTileEpoch by remember(habit.id) { mutableStateOf<Long?>(null) }

    var bounceTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger) {
            delay(130)
            bounceTrigger = false
        }
    }
    val checkScale by animateFloatAsState(
        targetValue = if (bounceTrigger) 1.12f else 1f,
        animationSpec = MotionTokens.bouncyFloat,
        label = "check_scale"
    )
    val checkCornerRadius by animateDpAsState(
        targetValue = if (bounceTrigger) 12.dp else 21.dp,
        animationSpec = MotionTokens.bouncyDp,
        label = "check_corner_morph"
    )
    val checkShape = RoundedCornerShape(checkCornerRadius)

    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow

    val highlightBorderColor by animateColorAsState(
        targetValue = when {
            isDragging -> MaterialTheme.colorScheme.primary
            isHighlighted -> accent
            highContrast -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        },
        animationSpec = MotionTokens.snappyColor,
        label = "habit_card_highlight_border"
    )
    val borderWidth = when {
        isDragging -> if (highContrast) 2.5.dp else 2.dp
        isHighlighted -> 2.dp
        highContrast -> 1.5.dp
        else -> 0.75.dp
    }

    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = cardColor),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = when {
                highContrast -> 0.dp
                isDragging -> 12.dp
                isHighlighted -> 4.dp
                else -> 0.5.dp
            },
            pressedElevation = if (highContrast) 0.dp else 1.dp
        ),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (habit.isArchived || isProtectedToday) 0.88f else 1f)
            .testTag("habit_card_${habit.id}")
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(borderWidth, highlightBorderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val headerSwipeOffset = remember(habit.id) { Animatable(0f) }
                    val headerThresholdPx = with(density) { 64.dp.toPx() }
                    val headerMaxSwipePx = with(density) { 96.dp.toPx() }
                    var headerCrossed by remember(habit.id) { mutableStateOf(false) }
                    val canSwipeRight = !habit.isArchived && !isPausedToday
                    val isCountableDec = habit.trackingType != TrackingType.BINARY && todayValue > 0.0 && !habit.isArchived && !isPausedToday
                    val isQuitLogSwipe = habit.isQuitHabit && habit.trackingType == TrackingType.BINARY && !habit.isArchived && !isPausedToday
                    val isExplicitCleanState = habit.isQuitHabit && habit.trackingType == TrackingType.BINARY &&
                        todayCleanStatus == com.example.data.local.QuitCleanStatus.CLEAN
                    val headerProgress = (abs(headerSwipeOffset.value) / headerThresholdPx).coerceIn(0f, 1f)
                    val swipingRight = headerSwipeOffset.value > 2f
                    val swipingLeft = headerSwipeOffset.value < -2f

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        if (swipingRight || swipingLeft) {
                            val revealBg = when {
                                swipingRight -> accent.copy(alpha = 0.14f + 0.16f * headerProgress)
                                isCountableDec -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f + 0.65f * headerProgress)
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f + 0.55f * headerProgress)
                            }
                            val revealTint = when {
                                swipingRight -> accent
                                isCountableDec -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(revealBg)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = if (swipingRight) Arrangement.Start else Arrangement.End
                            ) {
                                val iconScale = 0.80f + 0.24f * headerProgress
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                        alpha = (0.35f + 0.65f * headerProgress).coerceIn(0f, 1f)
                                    }
                                ) {
                                    if (swipingRight) {
                                        Icon(
                                            imageVector = when {
                                                habit.isQuitHabit && habit.trackingType == TrackingType.BINARY -> Icons.Rounded.Shield
                                                habit.trackingType != TrackingType.BINARY -> Icons.Rounded.Add
                                                else -> Icons.Rounded.Check
                                            },
                                            contentDescription = null,
                                            tint = revealTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = when {
                                                habit.isQuitHabit && habit.trackingType == TrackingType.BINARY ->
                                                    if (isExplicitCleanState) "Undo" else "Clean"
                                                habit.trackingType != TrackingType.BINARY ->
                                                    "+${UnitCatalog.formatValue(todayStep)}"
                                                isDoneToday -> "Undo"
                                                else -> "Done"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = revealTint
                                        )
                                    } else {
                                        Text(
                                            text = when {
                                                isCountableDec -> "-${UnitCatalog.formatValue(todayStep)}"
                                                isQuitLogSwipe -> "Status"
                                                else -> "Details"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = revealTint
                                        )
                                        Icon(
                                            imageVector = if (isCountableDec) Icons.Rounded.Remove else Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = revealTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { translationX = headerSwipeOffset.value }
                                .background(cardColor)
                                .pointerInput(habit.id, canSwipeRight, isCountableDec, isQuitLogSwipe, isDoneToday, isExplicitCleanState, todayValue, todayStep, todayTarget) {
                                    var dragTotal = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            dragTotal = headerSwipeOffset.value
                                            headerCrossed = false
                                        },
                                        onDragEnd = {
                                            val settled = dragTotal
                                            headerCrossed = false
                                            dragTotal = 0f
                                            when {
                                                canSwipeRight && settled >= headerThresholdPx -> {
                                                    bounceTrigger = true
                                                    if (habit.isQuitHabit && habit.trackingType == TrackingType.BINARY) {
                                                        com.example.haptics.HapticsEngine.playHabitCheck(
                                                            context = context,
                                                            view = view,
                                                            isCompleting = !isExplicitCleanState,
                                                            settings = hapticSettings
                                                        )
                                                        onToggleBinaryToday()
                                                    } else if (habit.trackingType == TrackingType.BINARY) {
                                                        com.example.haptics.HapticsEngine.playHabitCheck(
                                                            context = context,
                                                            view = view,
                                                            isCompleting = !isDoneToday,
                                                            settings = hapticSettings
                                                        )
                                                        onToggleBinaryToday()
                                                    } else {
                                                        com.example.haptics.HapticsEngine.playHabitStep(
                                                            context = context,
                                                            view = view,
                                                            hitTarget = !habit.isQuitHabit && todayValue + todayStep + 0.0001 >= todayTarget,
                                                            settings = hapticSettings
                                                        )
                                                        onIncrementToday()
                                                    }
                                                }
                                                settled <= -headerThresholdPx -> {
                                                    when {
                                                        isCountableDec -> {
                                                            bounceTrigger = true
                                                            com.example.haptics.HapticsEngine.playHabitStep(
                                                                context = context,
                                                                view = view,
                                                                hitTarget = false,
                                                                settings = hapticSettings
                                                            )
                                                            onDecrementToday()
                                                        }
                                                        isQuitLogSwipe -> onEditTileDate(todayEpoch)
                                                        else -> onHeaderClick()
                                                    }
                                                }
                                            }
                                            swipeScope.launch {
                                                headerSwipeOffset.animateTo(0f, MotionTokens.bouncyFloat)
                                            }
                                        },
                                        onDragCancel = {
                                            dragTotal = 0f
                                            headerCrossed = false
                                            swipeScope.launch {
                                                headerSwipeOffset.animateTo(0f, MotionTokens.bouncyFloat)
                                            }
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            val candidate = dragTotal + dragAmount
                                            if (candidate > 0f && !canSwipeRight) return@detectHorizontalDragGestures
                                            change.consume()
                                            dragTotal = if (abs(candidate) > headerThresholdPx) {
                                                val sign = if (candidate >= 0f) 1f else -1f
                                                val extra = abs(candidate) - headerThresholdPx
                                                sign * (headerThresholdPx + extra * 0.32f).coerceAtMost(headerMaxSwipePx)
                                            } else {
                                                candidate
                                            }
                                            val nowCrossed = abs(dragTotal) >= headerThresholdPx
                                            if (nowCrossed && !headerCrossed) {
                                                headerCrossed = true
                                                com.example.haptics.HapticsEngine.playTick(context, view, hapticSettings)
                                            } else if (!nowCrossed && headerCrossed) {
                                                headerCrossed = false
                                            }
                                            val target = dragTotal
                                            swipeScope.launch {
                                                headerSwipeOffset.snapTo(target)
                                            }
                                        }
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onHeaderClick)
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = if (highContrast) 0.24f else 0.16f),
                                border = if (highContrast) BorderStroke(1.25.dp, accent) else null,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = IconRegistry.iconFor(habit.iconKey),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = habit.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Action control (Build vs Quit, Binary vs Countable)
                        Box(modifier = Modifier.wrapContentWidth()) {
                            if (habit.isQuitHabit && habit.trackingType == TrackingType.BINARY) {
                                val isExplicitCleanToday = todayCleanStatus == com.example.data.local.QuitCleanStatus.CLEAN
                                val containerColor by animateColorAsState(
                                    targetValue = when {
                                        isSlipToday -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        isPartialToday -> accent.copy(alpha = if (highContrast) 0.30f else 0.16f)
                                        isExplicitCleanToday -> accent
                                        else -> accent.copy(alpha = if (highContrast) 0.24f else 0.14f)
                                    },
                                    animationSpec = MotionTokens.snappyColor,
                                    label = "quit_binary_bg"
                                )
                                val contentTint by animateColorAsState(
                                    targetValue = when {
                                        isSlipToday -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isExplicitCleanToday -> Color.White
                                        else -> accent
                                    },
                                    animationSpec = MotionTokens.snappyColor,
                                    label = "quit_binary_tint"
                                )
                                val quitLabel = when {
                                    isSlipToday -> "Slip"
                                    isPartialToday -> "Partial"
                                    isExplicitCleanToday -> "Clean"
                                    else -> "Check in"
                                }
                                val quitInteraction = remember(habit.id) { MutableInteractionSource() }

                                Surface(
                                    shape = checkShape,
                                    color = containerColor,
                                    border = if (highContrast || isSlipToday || isPartialToday) {
                                        BorderStroke(
                                            1.dp,
                                            if (isSlipToday) MaterialTheme.colorScheme.outlineVariant else accent.copy(alpha = 0.55f)
                                        )
                                    } else null,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(40.dp)
                                        .scale(checkScale)
                                        .pressBounce(quitInteraction, pressedScale = 0.95f, enabled = !habit.isArchived && !isPausedToday)
                                        .clip(checkShape)
                                        .combinedClickable(
                                            interactionSource = quitInteraction,
                                            indication = androidx.compose.material3.ripple(bounded = true),
                                            enabled = !habit.isArchived && !isPausedToday,
                                            onClick = {
                                                com.example.haptics.HapticsEngine.playHabitCheck(
                                                    context = context,
                                                    view = view,
                                                    isCompleting = !isExplicitCleanToday,
                                                    settings = hapticSettings
                                                )
                                                bounceTrigger = true
                                                onToggleBinaryToday()
                                            },
                                            onLongClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                onEditTileDate(todayEpoch)
                                            }
                                        )
                                        .testTag("habit_check_${habit.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSlipToday) Icons.Rounded.WarningAmber else Icons.Rounded.Shield,
                                            contentDescription = "Tap to log clean, hold for Partial or Slip",
                                            tint = contentTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = quitLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isExplicitCleanToday) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else if (habit.trackingType == TrackingType.BINARY) {
                                val containerColor by animateColorAsState(
                                    targetValue = if (isDoneToday) accent
                                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    animationSpec = MotionTokens.snappyColor,
                                    label = "binary_bg"
                                )
                                val iconTint by animateColorAsState(
                                    targetValue = if (isDoneToday) Color.White
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = MotionTokens.snappyColor,
                                    label = "binary_tint"
                                )
                                val binaryInteraction = remember(habit.id) { MutableInteractionSource() }

                                Surface(
                                    shape = checkShape,
                                    color = containerColor,
                                    border = if (highContrast && !isDoneToday) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                                    } else null,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(42.dp)
                                        .scale(checkScale)
                                        .pressBounce(binaryInteraction, pressedScale = 0.95f, enabled = !habit.isArchived && !isPausedToday)
                                        .clip(checkShape)
                                        .clickable(
                                            interactionSource = binaryInteraction,
                                            indication = androidx.compose.material3.ripple(bounded = true),
                                            enabled = !habit.isArchived && !isPausedToday
                                        ) {
                                            com.example.haptics.HapticsEngine.playHabitCheck(
                                                context = context,
                                                view = view,
                                                isCompleting = !isDoneToday,
                                                settings = hapticSettings
                                            )
                                            bounceTrigger = true
                                            onToggleBinaryToday()
                                        }
                                        .testTag("habit_check_${habit.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = if (isDoneToday) "Completed today" else "Mark completed today",
                                            tint = iconTint,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            } else {
                                val pillColor by animateColorAsState(
                                    targetValue = when {
                                        isSlipToday -> MaterialTheme.colorScheme.errorContainer
                                        isDoneToday -> accent.copy(alpha = if (highContrast) 0.24f else 0.16f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    label = "countable_pill_bg"
                                )
                                val textColor = when {
                                    isSlipToday -> MaterialTheme.colorScheme.onErrorContainer
                                    highContrast -> MaterialTheme.colorScheme.onSurface
                                    isDoneToday -> accent
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                val progressLabel = remember(todayValue, todayTarget, habit.unit) {
                                    UnitCatalog.formatProgress(todayValue, todayTarget, habit.unit, compact = true)
                                }
                                val isLargeNumber = progressLabel.length >= 10 || todayValue >= 100.0 || todayTarget >= 100.0

                                Surface(
                                    shape = CircleShape,
                                    color = pillColor,
                                    border = if (highContrast || isSlipToday) {
                                        BorderStroke(
                                            1.25.dp,
                                            when {
                                                isSlipToday -> MaterialTheme.colorScheme.error
                                                isDoneToday -> accent
                                                else -> MaterialTheme.colorScheme.outline
                                            }
                                        )
                                    } else null,
                                    modifier = Modifier
                                        .scale(checkScale)
                                        .height(42.dp)
                                        .clip(CircleShape)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 3.dp)
                                    ) {
                                        if (todayValue > 0.0 && !habit.isArchived && !isPausedToday) {
                                            val decInteraction = remember(habit.id) { MutableInteractionSource() }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(width = 30.dp, height = 38.dp)
                                                    .pressBounce(decInteraction, pressedScale = 0.92f)
                                                    .clip(CircleShape)
                                                    .clickable(
                                                        interactionSource = decInteraction,
                                                        indication = androidx.compose.material3.ripple(bounded = true)
                                                    ) {
                                                        com.example.haptics.HapticsEngine.playHabitStep(
                                                            context = context,
                                                            view = view,
                                                            hitTarget = false,
                                                            settings = hapticSettings
                                                        )
                                                        onDecrementToday()
                                                    }
                                                    .testTag("habit_decrement_${habit.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Remove,
                                                    contentDescription = "Decrease by ${UnitCatalog.formatValue(todayStep)}",
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        val incInteraction = remember(habit.id) { MutableInteractionSource() }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .height(38.dp)
                                                .pressBounce(incInteraction, pressedScale = 0.95f, enabled = !habit.isArchived && !isPausedToday)
                                                .clip(CircleShape)
                                                .combinedClickable(
                                                    interactionSource = incInteraction,
                                                    indication = androidx.compose.material3.ripple(bounded = true),
                                                    enabled = !habit.isArchived && !isPausedToday,
                                                    onClick = {
                                                        com.example.haptics.HapticsEngine.playHabitStep(
                                                            context = context,
                                                            view = view,
                                                            hitTarget = !habit.isQuitHabit && todayValue + todayStep + 0.0001 >= todayTarget,
                                                            settings = hapticSettings
                                                        )
                                                        bounceTrigger = true
                                                        onIncrementToday()
                                                    },
                                                    onLongClick = {
                                                        if (todayValue > 0.0) {
                                                            com.example.haptics.HapticsEngine.playHabitStep(
                                                                context = context,
                                                                view = view,
                                                                hitTarget = false,
                                                                settings = hapticSettings
                                                            )
                                                            bounceTrigger = true
                                                            onDecrementToday()
                                                        }
                                                    }
                                                )
                                                .padding(
                                                    start = if (todayValue > 0.0 && !habit.isArchived && !isPausedToday) 4.dp else 10.dp,
                                                    end = 3.dp
                                                )
                                                .testTag("habit_counter_${habit.id}")
                                        ) {
                                            AnimatedContent(
                                                targetState = todayValue,
                                                transitionSpec = {
                                                    if (targetState >= initialState) {
                                                        (slideInVertically(MotionTokens.bouncyIntOffset) { it / 2 } + fadeIn(MotionTokens.snappyFloat))
                                                            .togetherWith(slideOutVertically(MotionTokens.bouncyIntOffset) { -it / 2 } + fadeOut(MotionTokens.snappyFloat))
                                                    } else {
                                                        (slideInVertically(MotionTokens.bouncyIntOffset) { -it / 2 } + fadeIn(MotionTokens.snappyFloat))
                                                            .togetherWith(slideOutVertically(MotionTokens.bouncyIntOffset) { it / 2 } + fadeOut(MotionTokens.snappyFloat))
                                                    }
                                                },
                                                label = "counter_roll"
                                            ) { displayedVal ->
                                                Text(
                                                    text = UnitCatalog.formatProgress(displayedVal, todayTarget, habit.unit, compact = true),
                                                    style = (if (isLargeNumber) MaterialTheme.typography.labelSmall
                                                    else MaterialTheme.typography.labelMedium).copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = textColor,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = when {
                                                    isSlipToday -> MaterialTheme.colorScheme.error
                                                    isDoneToday -> accent
                                                    else -> accent.copy(alpha = 0.22f)
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = when {
                                                            isSlipToday -> Icons.Rounded.WarningAmber
                                                            !habit.isQuitHabit && isDoneToday -> Icons.Rounded.Check
                                                            else -> Icons.Rounded.Add
                                                        },
                                                        contentDescription = "Increment today",
                                                        tint = if (isSlipToday || isDoneToday) Color.White else accent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }

                    // Wrapping FlowRow prevents truncation with streak + Quit + Schedule + Pause + Time chips
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onHeaderClick),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (currentStreak > 0) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = if (highContrast) 0.20f else 0.12f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (habit.isQuitHabit) {
                                            if (currentStreak == 1) "1 day clean" else "$currentStreak days clean"
                                        } else {
                                            "$currentStreak day streak"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (highContrast) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (!habit.isArchived && !isProtectedToday) {
                                Text(
                                    text = "${milestone.daysIntoCycle}/30",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(top = 3.dp)
                                )
                            }
                        } else if (habit.isArchived) {
                            Text(
                                text = "Archived",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        } else if (!isProtectedToday) {
                            Text(
                                text = when {
                                    isRestToday -> "Rest day today"
                                    habit.isQuitHabit && isSlipToday -> "Fresh start tomorrow"
                                    habit.isQuitHabit -> "Start clean streak"
                                    else -> "Start a streak today"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }

                        // Build/Quit badge
                        habit.polarityBadgeLabel()?.let { polarityLabel ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (highContrast) 1f else 0.72f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = polarityLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Flexible schedule badge
                        habit.scheduleBadgeLabel(weekStartDay)?.let { scheduleLabel ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.75f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventRepeat,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = scheduleLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Habit Stack chain indicator pill ("↳ After Drink Water")
                        if (!stackedAfterName.isNullOrBlank() && !habit.isArchived) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (highContrast) 1f else 0.65f),
                                border = if (highContrast) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                                modifier = Modifier.testTag("habit_stack_badge_${habit.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SubdirectoryArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "After $stackedAfterName",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Active Exception pill with one-tap End / Edit
                        if (activeExceptionToday != null && !habit.isArchived) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.onSecondaryContainer) else null,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onManageException(activeExceptionToday)
                                    }
                                    .testTag("habit_exception_chip_${habit.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Exception: ${activeExceptionToday.displayLabel()} · End / Edit",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Paused / Vacation chip with one-tap Resume for per-habit pauses
                        if (isPausedToday && !habit.isArchived) {
                            val isIndividualPause = habit.isPaused && !globalVacationEnabled
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .then(
                                        if (isIndividualPause) {
                                            Modifier.clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                onResumeHabit()
                                            }
                                        } else Modifier
                                    )
                                    .testTag("habit_paused_chip_${habit.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isIndividualPause) Icons.Rounded.PlayArrow else Icons.Rounded.PauseCircleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = when {
                                            globalVacationEnabled -> "Vacation Mode"
                                            habit.pauseUntilEpochDay != null -> "Paused · Resume"
                                            else -> "Paused · Resume"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        val scheduledTime = remember(habit.scheduledHour, habit.scheduledMinute) {
                            habit.formattedScheduledTime()
                        }
                        if (scheduledTime != null && !habit.isArchived) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (highContrast) BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = scheduledTime,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !transientMotivationLine.isNullOrBlank(),
                    enter = fadeIn(animationSpec = MotionTokens.snappyFloat) +
                        expandVertically(animationSpec = MotionTokens.spatialIntSize),
                    exit = fadeOut(animationSpec = MotionTokens.snappyFloat) +
                        shrinkVertically(animationSpec = MotionTokens.spatialIntSize)
                ) {
                    Text(
                        text = transientMotivationLine.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (highContrast) 1f else 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .testTag("habit_returning_motivation_${habit.id}")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (expiredInfo != null && !habit.isArchived && !isProtectedToday) {
                    ReviveStreakBanner(
                        expiredInfo = expiredInfo,
                        coinBalance = coinBalance,
                        onClick = { onReviveClick(expiredInfo) },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                when (gridDensity) {
                    GridDensity.WEEKLY -> {
                        MiniWeekStrip(
                            habit = habit,
                            countsByEpochDay = countsMap,
                            revivedEpochDays = revivedDays,
                            notesEpochDays = notesDays,
                            cleanStatusByEpochDay = cleanStatusMap,
                            selectedEpochDay = selectedTileEpoch,
                            today = today,
                            weekStartDay = weekStartDay,
                            globalVacationEnabled = globalVacationEnabled,
                            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                            exceptions = exceptions,
                            onTileClick = { epochDay ->
                                selectedTileEpoch = if (selectedTileEpoch == epochDay) null else epochDay
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GridDensity.MONTHLY -> {
                        MonthlyCalendarHeatmap(
                            habit = habit,
                            countsByEpochDay = countsMap,
                            revivedEpochDays = revivedDays,
                            notesEpochDays = notesDays,
                            cleanStatusByEpochDay = cleanStatusMap,
                            selectedEpochDay = selectedTileEpoch,
                            today = today,
                            weekStartDay = weekStartDay,
                            globalVacationEnabled = globalVacationEnabled,
                            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                            exceptions = exceptions,
                            onTileClick = { epochDay ->
                                selectedTileEpoch = if (selectedTileEpoch == epochDay) null else epochDay
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GridDensity.YEARLY -> {
                        ContributionHeatmap(
                            habit = habit,
                            countsByEpochDay = countsMap,
                            revivedEpochDays = revivedDays,
                            notesEpochDays = notesDays,
                            cleanStatusByEpochDay = cleanStatusMap,
                            weekCount = gridDensity.weekCount,
                            tileSize = gridDensity.tileSizeDp.dp,
                            tileSpacing = gridDensity.tileSpacingDp.dp,
                            tileCornerRadius = 3.dp,
                            fadeColor = cardColor,
                            selectedEpochDay = selectedTileEpoch,
                            today = today,
                            weekStartDay = weekStartDay,
                            globalVacationEnabled = globalVacationEnabled,
                            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                            exceptions = exceptions,
                            onTileClick = { epochDay ->
                                selectedTileEpoch = if (selectedTileEpoch == epochDay) null else epochDay
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                AnimatedVisibility(
                    visible = selectedTileEpoch != null,
                    enter = expandVertically(MotionTokens.spatialIntSize) + fadeIn(MotionTokens.snappyFloat),
                    exit = shrinkVertically(MotionTokens.spatialIntSize) + fadeOut(MotionTokens.snappyFloat)
                ) {
                    val epoch = selectedTileEpoch ?: return@AnimatedVisibility
                    val tileLog = logsByDay[epoch]
                    val tileCount = tileLog?.count ?: 0
                    val isRevived = revivedDays.contains(epoch)
                    val tileException = ExceptionResolver.activeExceptionForHabit(habit.id, epoch, exceptions)
                    val tileState = StreakCalculator.tileStateForDate(
                        habit = habit,
                        date = LocalDate.ofEpochDay(epoch),
                        log = tileLog,
                        today = today,
                        globalVacationEnabled = globalVacationEnabled,
                        globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                        exceptions = exceptions
                    )
                    val tileCleanStatus = StreakCalculator.quitCleanStatusForDay(habit, tileLog)
                    val tooltipText = remember(habit, epoch, tileLog, tileCount, isRevived, tileState, tileException, tileCleanStatus) {
                        formatTileTooltipText(
                            habit = habit,
                            epochDay = epoch,
                            count = tileCount,
                            isRevived = isRevived,
                            tileState = tileState,
                            exceptionLabel = tileException?.displayLabel(),
                            decimalValue = tileLog?.effectiveCount(),
                            cleanStatus = tileCleanStatus
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            width = if (highContrast) 1.25.dp else 0.75.dp,
                            color = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("tile_popover_${habit.id}")
                    ) {
                        val tileNote = tileLog?.cleanNote()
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
                                    text = tooltipText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (tileNote != null && onClearTileNote != null) {
                                    TextButton(
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            onClearTileNote(epoch)
                                        },
                                        modifier = Modifier.testTag("tile_popover_clear_note_${habit.id}")
                                    ) {
                                        Text("Clear")
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onEditTileDate(epoch)
                                    },
                                    modifier = Modifier.testTag("tile_popover_edit_${habit.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { selectedTileEpoch = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss tile details",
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
            }
        }
    }
}
