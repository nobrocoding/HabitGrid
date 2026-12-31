package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.PlanBlockEntity
import com.example.data.local.UserPreferences
import com.example.data.local.WeekStartDay
import com.example.ui.components.IconRegistry
import com.example.domain.PlanAndTasksDomain
import com.example.domain.TimelineNode
import com.example.ui.components.FloatingLiquidGlassHeader
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassCoinPill
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.StatusBarProgressiveBlurScrim
import com.example.ui.components.bindToScroll
import com.example.ui.components.liquidGlassSource
import com.example.sync.PhoneCalendarSyncClient
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    backdrop: LiquidGlassBackdrop,
    today: LocalDate,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    habitsWithLogs: List<HabitWithLogs>,
    planBlocks: List<PlanBlockEntity>,
    exceptions: List<HabitExceptionEntity>,
    preferences: UserPreferences,
    coinBalance: Int,
    isRefreshingCalendar: Boolean,
    snackbarHostState: SnackbarHostState,
    onRefreshCalendar: () -> Unit,
    onOpenCalendarConnect: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleBlockCompleted: (Long) -> Unit,
    onToggleHabitCompleted: (Long) -> Unit,
    onEditBlock: (PlanBlockEntity) -> Unit,
    onOpenHabitDetail: (Long) -> Unit,
    onPlanGapSlot: (startMinutes: Int, durationMinutes: Int) -> Unit,
    onDropTaskInGapSlot: (startMinutes: Int, durationMinutes: Int) -> Unit,
    onEditWindDown: () -> Unit
) {
    val listState = rememberLazyListState()
    backdrop.bindToScroll(listState)
    val density = LocalDensity.current
    val collapseRangePx = remember(density) { with(density) { 68.dp.toPx() } }
    val scrollFraction by remember(collapseRangePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
        }
    }

    // Live current-time marker updates every 30s so it tracks real clock time
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            delay(30_000L)
        }
    }

    val weekDates = remember(selectedDate, preferences.weekStartDay) {
        PlanAndTasksDomain.weekDatesContaining(selectedDate, preferences.weekStartDay.dayOfWeek)
    }

    val timelineNodes = remember(
        selectedDate,
        today,
        nowTime.hour,
        nowTime.minute,
        habitsWithLogs,
        planBlocks,
        exceptions,
        preferences.vacationModeEnabled,
        preferences.vacationSinceEpochDay,
        preferences.windDownEnabled,
        preferences.windDownHour,
        preferences.windDownMinute
    ) {
        PlanAndTasksDomain.buildDayTimeline(
            date = selectedDate,
            today = today,
            nowTime = nowTime,
            habitsWithLogs = habitsWithLogs,
            planBlocks = planBlocks,
            exceptions = exceptions,
            vacationModeEnabled = preferences.vacationModeEnabled,
            vacationSinceEpochDay = preferences.vacationSinceEpochDay,
            windDownEnabled = preferences.windDownEnabled,
            windDownHour = preferences.windDownHour,
            windDownMinute = preferences.windDownMinute
        )
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val headerReserveTop = statusBarTop + 112.dp
    val listBottomPadding = navBarBottom + 112.dp

    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val ambientGlowBrush = remember(primaryColor, isDark, highContrast) {
        if (highContrast) null
        else Brush.radialGradient(
            colors = listOf(primaryColor.copy(alpha = if (isDark) 0.10f else 0.07f), Color.Transparent),
            radius = 900f
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBarBottom + 92.dp)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshingCalendar,
                onRefresh = onRefreshCalendar,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (ambientGlowBrush != null) Modifier.background(ambientGlowBrush) else Modifier)
                    .liquidGlassSource(backdrop)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp),
                        contentPadding = PaddingValues(
                            top = headerReserveTop,
                            bottom = listBottomPadding,
                            start = 16.dp,
                            end = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // 7-day Week Strip honoring Week Start Day
                        item(key = "week_strip") {
                            PlanWeekStrip(
                                weekDates = weekDates,
                                selectedDate = selectedDate,
                                today = today,
                                onSelectDate = onSelectDate,
                                onShiftWeek = { deltaDays -> onSelectDate(selectedDate.plusDays(deltaDays)) }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        // Date header row + Import Calendar / Google Calendar sync status pill
                        item(key = "date_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = PlanAndTasksDomain.formatHeaderDate(selectedDate),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.5).sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val sub = if (selectedDate == today) "Today" else if (selectedDate == today.plusDays(1)) "Tomorrow" else if (selectedDate == today.minusDays(1)) "Yesterday" else selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selectedDate == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                val pillIcon = when {
                                    isRefreshingCalendar -> Icons.Rounded.Sync
                                    preferences.phoneCalendarEnabled -> Icons.Rounded.PhoneAndroid
                                    else -> Icons.Rounded.CalendarMonth
                                }
                                val pillBg = if (preferences.phoneCalendarEnabled || isRefreshingCalendar) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                                val pillFg = if (preferences.phoneCalendarEnabled || isRefreshingCalendar) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                                val pillText = when {
                                    isRefreshingCalendar -> "Refreshing..."
                                    preferences.phoneCalendarEnabled -> "Phone Calendar"
                                    else -> "Import Calendar"
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = pillBg,
                                    border = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                                    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(40.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onOpenCalendarConnect)
                                        .testTag("plan_import_calendar_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = pillIcon,
                                            contentDescription = null,
                                            tint = pillFg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = pillText,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = pillFg
                                        )
                                    }
                                }
                            }
                        }

                        // Vertical dashed timeline nodes
                        items(
                            items = timelineNodes,
                            key = { node ->
                                when (node) {
                                    is TimelineNode.BlockNode -> "block_${node.block.id}"
                                    is TimelineNode.HabitNode -> "habit_${node.habitWithLogs.habit.id}_${node.startMinutes}"
                                    is TimelineNode.WindDownNode -> "wind_${node.startMinutes}"
                                    is TimelineNode.NowMarker -> "now_${node.minutesOfDay}"
                                    is TimelineNode.GapSlot -> "gap_${node.startMinutes}_${node.endMinutes}"
                                }
                            }
                        ) { node ->
                            TimelineNodeRow(
                                node = node,
                                onToggleBlock = onToggleBlockCompleted,
                                onToggleHabit = onToggleHabitCompleted,
                                onClickBlock = onEditBlock,
                                onClickHabit = onOpenHabitDetail,
                                onPlanGap = onPlanGapSlot,
                                onDropTaskInGap = onDropTaskInGapSlot,
                                onEditWindDown = onEditWindDown
                            )
                        }
                    }
                }
            }

            // Soft progressive blur + vertical fade scrim behind status bar / camera cutout
            StatusBarProgressiveBlurScrim(
                backdrop = backdrop,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Floating heavy-frosted liquid-glass top header (matches Habits & Stats)
            FloatingLiquidGlassHeader(
                backdrop = backdrop,
                title = "Plan",
                scrollFraction = scrollFraction,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = statusBarTop),
                actions = {
                    LiquidGlassCoinPill(
                        backdrop = backdrop,
                        balance = coinBalance,
                        onClick = onOpenWallet
                    )
                    LiquidGlassIconButton(
                        backdrop = backdrop,
                        icon = Icons.Rounded.BarChart,
                        contentDescription = "Stats",
                        onClick = onOpenStats,
                        modifier = Modifier.testTag("plan_stats_button")
                    )
                    LiquidGlassIconButton(
                        backdrop = backdrop,
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("plan_settings_button")
                    )
                }
            )
        }
    }
}

@Composable
private fun PlanWeekStrip(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onShiftWeek: (Long) -> Unit
) {
    val highContrast = LocalHighContrast.current
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        border = if (highContrast) BorderStroke(1.5.dp, scheme.outline)
        else BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onShiftWeek(-7) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous week", tint = scheme.onSurfaceVariant)
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                weekDates.forEach { date ->
                    val isSelected = date == selectedDate
                    val isToday = date == today
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                when {
                                    isSelected -> scheme.primary
                                    isToday -> scheme.primaryContainer.copy(alpha = 0.55f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelectDate(date)
                            }
                            .padding(vertical = 8.dp)
                            .testTag("plan_day_${date.dayOfMonth}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(1).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                isSelected -> scheme.onPrimary.copy(alpha = 0.85f)
                                isToday -> scheme.primary
                                else -> scheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = when {
                                isSelected -> scheme.onPrimary
                                isToday -> scheme.onPrimaryContainer
                                else -> scheme.onSurface
                            }
                        )
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected && isToday -> scheme.onPrimary
                                        isToday -> scheme.primary
                                        else -> Color.Transparent
                                    }
                                )
                        )
                    }
                }
            }

            IconButton(
                onClick = { onShiftWeek(7) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next week", tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TimelineNodeRow(
    node: TimelineNode,
    onToggleBlock: (Long) -> Unit,
    onToggleHabit: (Long) -> Unit,
    onClickBlock: (PlanBlockEntity) -> Unit,
    onClickHabit: (Long) -> Unit,
    onPlanGap: (startMinutes: Int, durationMinutes: Int) -> Unit,
    onDropTaskInGap: (startMinutes: Int, durationMinutes: Int) -> Unit,
    onEditWindDown: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val railColor = scheme.outlineVariant.copy(alpha = 0.75f)
    val timeColumnWidth = 66.dp
    val railColumnWidth = 34.dp

    when (node) {
        is TimelineNode.NowMarker -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = PlanAndTasksDomain.formatMinutesOfDay(node.minutesOfDay),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(timeColumnWidth)
                )
                Box(
                    modifier = Modifier
                        .width(railColumnWidth)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    DashedRail(color = railColor)
                    // Glowing current-time dot
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(scheme.primary)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(scheme.primary.copy(alpha = 0.85f), scheme.primary.copy(alpha = 0.08f))
                            )
                        )
                )
            }
        }

        is TimelineNode.GapSlot -> {
            val slotDuration = node.durationMinutes.coerceAtMost(60).coerceAtLeast(30)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(timeColumnWidth))
                Box(
                    modifier = Modifier
                        .width(railColumnWidth)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    DashedRail(color = railColor)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = PlanAndTasksDomain.formatGapDuration(node.durationMinutes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                    // Compact "+ Plan this slot | ✓=" dual pill
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(34.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .fillMaxHeight()
                                    .clickable { onPlanGap(node.startMinutes, slotDuration) }
                                    .padding(start = 10.dp, end = 8.dp)
                                    .testTag("plan_gap_add_${node.startMinutes}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Plan this slot", modifier = Modifier.size(14.dp), tint = scheme.primary)
                                Text(
                                    text = "Plan this slot",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.onSurface
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(scheme.outlineVariant.copy(alpha = 0.6f))
                            )
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .fillMaxHeight()
                                    .clickable { onDropTaskInGap(node.startMinutes, slotDuration) }
                                    .padding(horizontal = 10.dp)
                                    .semantics { contentDescription = "Drop a task into this slot" }
                                    .testTag("plan_gap_task_${node.startMinutes}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(15.dp), tint = scheme.primary)
                            }
                        }
                    }
                }
            }
        }

        is TimelineNode.WindDownNode -> {
            ScheduledTimelineCard(
                timeLabel = PlanAndTasksDomain.formatMinutesOfDay(node.startMinutes),
                rangeLabel = "Evening anchor",
                title = node.label,
                pillColor = scheme.tertiary,
                pillHeight = 42.dp,
                icon = Icons.Rounded.NightsStay,
                isCompleted = false,
                showCheck = false,
                railColor = railColor,
                timeColumnWidth = timeColumnWidth,
                railColumnWidth = railColumnWidth,
                onClick = onEditWindDown,
                onToggleCheck = {}
            )
        }

        is TimelineNode.HabitNode -> {
            val h = node.habitWithLogs.habit
            val pillHeight = (44 + ((node.durationMinutes - 30) / 15) * 6).coerceIn(44, 88).dp
            ScheduledTimelineCard(
                timeLabel = PlanAndTasksDomain.formatMinutesOfDay(node.startMinutes),
                rangeLabel = "${PlanAndTasksDomain.formatMinutesOfDay(node.startMinutes)} – ${PlanAndTasksDomain.formatMinutesOfDay(node.endMinutes)} · Habit",
                title = h.name,
                pillColor = Color(h.colorArgb),
                pillHeight = pillHeight,
                icon = IconRegistry.iconFor(h.iconKey),
                isCompleted = node.isCompletedToday,
                showCheck = true,
                railColor = railColor,
                timeColumnWidth = timeColumnWidth,
                railColumnWidth = railColumnWidth,
                onClick = { onClickHabit(h.id) },
                onToggleCheck = { onToggleHabit(h.id) }
            )
        }

        is TimelineNode.BlockNode -> {
            val b = node.block
            val pillHeight = (44 + ((b.durationMinutes - 30) / 15) * 6).coerceIn(44, 108).dp
            val isPhone = PhoneCalendarSyncClient.isPhoneCalendarBlock(b)
            val icon = when (b.iconKey) {
                "phone_event" -> Icons.Rounded.PhoneAndroid
                "event" -> Icons.Rounded.Event
                "task" -> Icons.Rounded.TaskAlt
                "wind_down" -> Icons.Rounded.NightsStay
                else -> Icons.Rounded.Schedule
            }
            val sourceTag = when {
                isPhone -> " · Phone"
                b.sourceTaskId != null -> " · Task"
                else -> ""
            }
            ScheduledTimelineCard(
                timeLabel = b.formattedStart(),
                rangeLabel = "${b.formattedRange()} (${b.formattedDuration()})$sourceTag",
                title = b.title,
                pillColor = Color(b.colorArgb),
                pillHeight = pillHeight,
                icon = icon,
                isCompleted = b.isCompleted,
                showCheck = !b.isWindDown,
                railColor = railColor,
                timeColumnWidth = timeColumnWidth,
                railColumnWidth = railColumnWidth,
                onClick = { onClickBlock(b) },
                onToggleCheck = { onToggleBlock(b.id) }
            )
        }
    }
}

@Composable
private fun ScheduledTimelineCard(
    timeLabel: String,
    rangeLabel: String,
    title: String,
    pillColor: Color,
    pillHeight: androidx.compose.ui.unit.Dp,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isCompleted: Boolean,
    showCheck: Boolean,
    railColor: Color,
    timeColumnWidth: androidx.compose.ui.unit.Dp,
    railColumnWidth: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onToggleCheck: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val view = LocalView.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(timeColumnWidth)
        )

        Box(
            modifier = Modifier
                .width(railColumnWidth)
                .height(pillHeight + 16.dp),
            contentAlignment = Alignment.Center
        ) {
            DashedRail(color = railColor)
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(pillHeight)
                    .clip(CircleShape)
                    .background(pillColor.copy(alpha = if (isCompleted) 0.45f else 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surfaceContainerLow.copy(alpha = if (isCompleted) 0.65f else 1f),
            border = if (highContrast) BorderStroke(1.5.dp, scheme.outline)
            else BorderStroke(1.dp, pillColor.copy(alpha = if (isCompleted) 0.14f else 0.25f)),
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rangeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (isCompleted) scheme.onSurfaceVariant else scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (showCheck) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onToggleCheck()
                            }
                            .semantics {
                                contentDescription = if (isCompleted) "Mark $title incomplete" else "Mark $title complete"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(if (isCompleted) pillColor else Color.Transparent)
                                .border(
                                    width = 2.dp,
                                    color = if (isCompleted) pillColor else scheme.outline,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCompleted) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashedRail(color: Color) {
    Canvas(modifier = Modifier.fillMaxHeight().width(2.dp)) {
        val cx = size.width / 2f
        drawLine(
            color = color,
            start = Offset(cx, 0f),
            end = Offset(cx, size.height),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        )
    }
}
