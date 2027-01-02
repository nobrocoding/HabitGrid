package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import android.view.HapticFeedbackConstants
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.haptics.HapticsEngine
import com.example.haptics.LocalHapticSettings
import com.example.data.local.GridDensity
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitTimeOfDay
import com.example.data.local.HabitWithLogs
import com.example.data.local.WeekStartDay
import com.example.domain.ExpiredStreakInfo
import com.example.domain.HabitStackResolver
import com.example.domain.StreakCalculator
import com.example.ui.DashboardUiState
import com.example.ui.HabitFilter
import com.example.ui.UpNextPrompt
import com.example.ui.components.DailySummaryCard
import com.example.ui.components.DateLogBottomSheet
import com.example.ui.components.FilterChipRow
import com.example.ui.components.FloatingLiquidGlassHeader
import com.example.ui.components.HabitCard
import com.example.ui.components.LiquidGlassCoinPill
import com.example.ui.components.LiquidGlassExtendedFab
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.SlidingSegmentedTrack
import com.example.ui.components.TimeOfDaySectionHeader
import com.example.ui.components.UpNextStackPill
import com.example.ui.components.bindToGridScroll
import com.example.ui.components.bindToScroll
import com.example.ui.components.liquidGlassSource
import com.example.ui.components.rememberLiquidGlassBackdrop
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressBounce
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    gridDensity: GridDensity,
    weekStartDay: WeekStartDay,
    snackbarHostState: SnackbarHostState,
    onSelectFilter: (HabitFilter) -> Unit,
    onSelectGridDensity: (GridDensity) -> Unit,
    onOpenWallet: () -> Unit,
    onOpenStats: () -> Unit,
    onReviveClick: (HabitEntity, ExpiredStreakInfo) -> Unit,
    onHabitClick: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onCreateHabitClick: () -> Unit,
    onToggleBinaryToday: (Long) -> Unit,
    onIncrementToday: (Long) -> Unit,
    onDecrementToday: (Long) -> Unit,
    onSaveDayCount: (habitId: Long, epochDay: Long, count: Int) -> Unit,
    onSaveDayCountDecimal: ((habitId: Long, epochDay: Long, value: Double) -> Unit)? = null,
    onResumeHabit: (Long) -> Unit = {},
    onResumeVacation: () -> Unit = {},
    onToggleSickToday: () -> Unit = {},
    onOpenExceptions: () -> Unit = {},
    onManageException: (HabitExceptionEntity) -> Unit = {},
    upNextPrompt: UpNextPrompt? = null,
    onUpNextDone: (Long) -> Unit = {},
    onUpNextDismiss: () -> Unit = {},
    onSaveDayNote: ((habitId: Long, epochDay: Long, note: String?) -> Unit)? = null,
    onSaveQuitCleanStatus: ((habitId: Long, epochDay: Long, cleanStatus: Int, note: String?) -> Unit)? = null,
    dailyMotivationLine: String? = null,
    returningHabitLines: Map<Long, String> = emptyMap(),
    /** Reserved slot for future Tasks bottom destination; unused for now. */
    bottomBarSlot: @Composable () -> Unit = {},
    showFab: Boolean = true,
    sharedBackdrop: com.example.ui.components.LiquidGlassBackdrop? = null,
    onReorderHabits: (List<Long>) -> Unit = {},
    groupByTimeOfDay: Boolean = false,
    collapsedTimeOfDaySections: Set<String> = emptySet(),
    onToggleTimeOfDaySection: (HabitTimeOfDay) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val view = LocalView.current
    val context = LocalContext.current
    val hapticSettings = LocalHapticSettings.current
    val reorderScope = rememberCoroutineScope()
    val canReorder = uiState.filter == HabitFilter.ACTIVE || uiState.filter == HabitFilter.ALL

    var orderedHabits by remember { mutableStateOf(uiState.filteredHabits) }
    var draggedHabitId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var didReorderDuringDrag by remember { mutableStateOf(false) }

    var currentTimeBucket by remember { mutableStateOf(HabitTimeOfDay.current()) }
    LaunchedEffect(groupByTimeOfDay) {
        if (!groupByTimeOfDay) return@LaunchedEffect
        while (true) {
            currentTimeBucket = HabitTimeOfDay.current()
            val now = java.time.LocalTime.now()
            val delayMs = ((60 - now.second).coerceAtLeast(1)) * 1000L
            delay(delayMs)
        }
    }

    LaunchedEffect(uiState.filteredHabits, draggedHabitId) {
        if (draggedHabitId == null) {
            orderedHabits = uiState.filteredHabits
        }
    }

    val timeOfDayGroups = remember(
        groupByTimeOfDay,
        orderedHabits,
        uiState.today,
        weekStartDay,
        uiState.vacationModeEnabled,
        uiState.vacationSinceEpochDay,
        uiState.exceptions
    ) {
        if (!groupByTimeOfDay) emptyList()
        else {
            val todayEpoch = uiState.today.toEpochDay()
            val byBucket = orderedHabits
                .filter { !it.habit.isHidden }
                .groupBy { it.habit.timeOfDayBucket() }
            HabitTimeOfDay.sectionOrder.mapNotNull { bucket ->
                val items = byBucket[bucket].orEmpty()
                if (items.isEmpty()) null
                else {
                    val dueHabits = items.filter { hwl ->
                        val logsByDay = hwl.logs.associateBy { it.epochDay }
                        StreakCalculator.isDueToday(
                            habit = hwl.habit,
                            logsByDay = logsByDay,
                            today = uiState.today,
                            weekStartDay = weekStartDay.dayOfWeek,
                            globalVacationEnabled = uiState.vacationModeEnabled,
                            globalVacationSinceEpochDay = uiState.vacationSinceEpochDay,
                            exceptions = uiState.exceptions
                        )
                    }
                    val counting = if (dueHabits.isNotEmpty()) dueHabits else items
                    val done = counting.count { hwl ->
                        val todayLog = hwl.logs.firstOrNull { it.epochDay == todayEpoch }
                        StreakCalculator.isSatisfiedOnDate(hwl.habit, uiState.today, todayLog, uiState.today)
                    }
                    TimeOfDayGroup(
                        bucket = bucket,
                        items = items,
                        completedCount = done,
                        totalCount = counting.size
                    )
                }
            }
        }
    }

    fun commitMoveBy(habitId: Long, delta: Int) {
        val current = orderedHabits.toMutableList()
        val fromIndex = current.indexOfFirst { it.habit.id == habitId }
        if (fromIndex < 0) return
        if (groupByTimeOfDay) {
            val bucket = current[fromIndex].habit.timeOfDayBucket()
            val groupIndices = current.indices.filter { current[it].habit.timeOfDayBucket() == bucket }
            val posInGroup = groupIndices.indexOf(fromIndex)
            val targetPos = (posInGroup + delta).coerceIn(0, groupIndices.lastIndex)
            if (posInGroup == targetPos) return
            val groupItems = groupIndices.map { current[it] }.toMutableList()
            val moved = groupItems.removeAt(posInGroup)
            groupItems.add(targetPos, moved)
            groupIndices.forEachIndexed { idx, slotIndex ->
                current[slotIndex] = groupItems[idx]
            }
        } else {
            val toIndex = (fromIndex + delta).coerceIn(0, current.lastIndex)
            if (fromIndex == toIndex) return
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
        }
        orderedHabits = current
        HapticsEngine.playDragSnap(context, view, hapticSettings)
        onReorderHabits(current.map { it.habit.id })
    }

    fun moveHabitIntoTargetSlot(current: List<HabitWithLogs>, habitId: Long, targetKey: Any?): List<HabitWithLogs>? {
        val targetId = targetKey as? Long ?: return null
        if (targetId == habitId) return null
        val fromIndex = current.indexOfFirst { it.habit.id == habitId }
        val toIndex = current.indexOfFirst { it.habit.id == targetId }
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return null
        val updated = current.toMutableList()
        if (groupByTimeOfDay) {
            val bucket = updated[fromIndex].habit.timeOfDayBucket()
            if (updated[toIndex].habit.timeOfDayBucket() != bucket) return null
            val groupIndices = updated.indices.filter { updated[it].habit.timeOfDayBucket() == bucket }
            val posFrom = groupIndices.indexOf(fromIndex)
            val posTo = groupIndices.indexOf(toIndex)
            if (posFrom < 0 || posTo < 0 || posFrom == posTo) return null
            val groupItems = groupIndices.map { updated[it] }.toMutableList()
            val moved = groupItems.removeAt(posFrom)
            groupItems.add(posTo, moved)
            groupIndices.forEachIndexed { idx, slotIndex ->
                updated[slotIndex] = groupItems[idx]
            }
        } else {
            val moved = updated.removeAt(fromIndex)
            updated.add(toIndex, moved)
        }
        return updated
    }

    val density = LocalDensity.current
    val autoScrollEdgePx = remember(density) { with(density) { 96.dp.toPx() } }
    val autoScrollMaxStepPx = remember(density) { with(density) { 14.dp.toPx() } }
    val localBackdrop = rememberLiquidGlassBackdrop()
    val backdrop = sharedBackdrop ?: localBackdrop
    backdrop.bindToScroll(listState)
    backdrop.bindToGridScroll(gridState)
    val collapseRangePx = remember(density) { with(density) { 68.dp.toPx() } }

    var isFabExpanded by remember { mutableStateOf(true) }
    var lastListIndex by remember { mutableIntStateOf(0) }
    var lastListOffset by remember { mutableIntStateOf(0) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collectLatest { (index, offset) ->
                if (index == 0 && offset < 20) {
                    isFabExpanded = true
                } else if (index > lastListIndex || (index == lastListIndex && offset > lastListOffset + 8)) {
                    isFabExpanded = false
                } else if (index < lastListIndex || (index == lastListIndex && offset < lastListOffset - 8)) {
                    isFabExpanded = true
                }
                lastListIndex = index
                lastListOffset = offset
            }
    }

    var lastGridIndex by remember { mutableIntStateOf(0) }
    var lastGridOffset by remember { mutableIntStateOf(0) }
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collectLatest { (index, offset) ->
                if (index == 0 && offset < 20) {
                    isFabExpanded = true
                } else if (index > lastGridIndex || (index == lastGridIndex && offset > lastGridOffset + 8)) {
                    isFabExpanded = false
                } else if (index < lastGridIndex || (index == lastGridIndex && offset < lastGridOffset - 8)) {
                    isFabExpanded = true
                }
                lastGridIndex = index
                lastGridOffset = offset
            }
    }

    var selectedDateTarget by remember { mutableStateOf<Pair<HabitWithLogs, Long>?>(null) }
    var highlightedHabitId by remember { mutableStateOf<Long?>(null) }
    var pendingScrollHabitId by remember { mutableStateOf<Long?>(null) }

    val allHabitsById = remember(uiState.allHabits) {
        uiState.allHabits.associate { it.habit.id to it.habit }
    }

    LaunchedEffect(highlightedHabitId) {
        if (highlightedHabitId != null) {
            delay(2400L)
            highlightedHabitId = null
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val headerReserveTop = statusBarTop + 114.dp
    val listBottomPadding = navBarBottom + if (upNextPrompt != null) 196.dp else 112.dp

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = if (upNextPrompt != null) 184.dp else 88.dp)
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = bottomBarSlot,
        floatingActionButton = {
            if (showFab) {
                LiquidGlassExtendedFab(
                    backdrop = backdrop,
                    expanded = isFabExpanded,
                    icon = Icons.Rounded.Add,
                    text = "New Habit",
                    onClick = onCreateHabitClick,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useTwoColumns = maxWidth >= 600.dp

            LaunchedEffect(pendingScrollHabitId, uiState.filteredHabits, useTwoColumns, groupByTimeOfDay, collapsedTimeOfDaySections) {
                val targetId = pendingScrollHabitId ?: return@LaunchedEffect
                val targetHwl = uiState.filteredHabits.firstOrNull { it.habit.id == targetId }
                if (targetHwl != null) {
                    val itemIndex = if (groupByTimeOfDay) {
                        val targetBucket = targetHwl.habit.timeOfDayBucket()
                        if (targetBucket.name in collapsedTimeOfDaySections) {
                            onToggleTimeOfDaySection(targetBucket)
                            return@LaunchedEffect
                        }
                        var idx = 1 // header_block
                        var found = -1
                        for (group in timeOfDayGroups) {
                            idx += 1 // section header
                            if (group.bucket.name !in collapsedTimeOfDaySections) {
                                val pos = group.items.indexOfFirst { it.habit.id == targetId }
                                if (pos >= 0) {
                                    found = idx + pos
                                    break
                                }
                                idx += group.items.size
                            }
                        }
                        found
                    } else {
                        val index = uiState.filteredHabits.indexOfFirst { it.habit.id == targetId }
                        if (index >= 0) index + 1 else -1
                    }
                    if (itemIndex >= 0) {
                        if (useTwoColumns) {
                            gridState.animateScrollToItem(itemIndex)
                        } else {
                            listState.animateScrollToItem(itemIndex)
                        }
                    }
                    highlightedHabitId = targetId
                    pendingScrollHabitId = null
                } else if (uiState.filter != HabitFilter.ACTIVE) {
                    onSelectFilter(HabitFilter.ACTIVE)
                } else {
                    pendingScrollHabitId = null
                }
            }

            val scrollFraction by remember(useTwoColumns, collapseRangePx) {
                derivedStateOf {
                    val raw = if (useTwoColumns) {
                        if (gridState.firstVisibleItemIndex > 0) 1f
                        else (gridState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
                    } else {
                        if (listState.firstVisibleItemIndex > 0) 1f
                        else (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
                    }
                    raw
                }
            }

            val isDark = LocalIsDarkTheme.current
            val highContrast = LocalHighContrast.current
            val glowColor = MaterialTheme.colorScheme.primary
            val ambientGlowBrush = remember(glowColor, isDark, highContrast) {
                if (highContrast) null
                else Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = if (isDark) 0.11f else 0.08f),
                        Color.Transparent
                    ),
                    radius = 900f
                )
            }

            // Full-bleed edge-to-edge scrollable content captured for liquid-glass blur pills
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (ambientGlowBrush != null) Modifier.background(ambientGlowBrush) else Modifier)
                    .liquidGlassSource(backdrop)
            ) {
                if (useTwoColumns) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = headerReserveTop,
                            bottom = listBottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(span = { GridItemSpan(2) }) {
                            DashboardHeaderBlock(
                                uiState = uiState,
                                gridDensity = gridDensity,
                                onSelectFilter = onSelectFilter,
                                onSelectGridDensity = onSelectGridDensity,
                                onResumeVacation = onResumeVacation,
                                onToggleSickToday = onToggleSickToday,
                                onOpenExceptions = onOpenExceptions,
                                dailyMotivationLine = dailyMotivationLine
                            )
                        }
                        if (!uiState.isLoading && uiState.filteredHabits.isEmpty()) {
                            item(span = { GridItemSpan(2) }) {
                                DashboardEmptyState(
                                    filter = uiState.filter,
                                    archivedCount = uiState.archivedCount,
                                    onCreateHabitClick = onCreateHabitClick,
                                    onShowArchivedClick = { onSelectFilter(HabitFilter.ARCHIVED) }
                                )
                            }
                        } else if (groupByTimeOfDay) {
                            timeOfDayGroups.forEach { group ->
                                val isCollapsed = group.bucket.name in collapsedTimeOfDaySections
                                item(
                                    key = "tod_header_${group.bucket.name}",
                                    span = { GridItemSpan(2) }
                                ) {
                                    TimeOfDaySectionHeader(
                                        bucket = group.bucket,
                                        completedCount = group.completedCount,
                                        totalCount = group.totalCount,
                                        isCurrentTimeBucket = group.bucket == currentTimeBucket,
                                        isCollapsed = isCollapsed,
                                        onToggleCollapse = { onToggleTimeOfDaySection(group.bucket) },
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .animateItem(
                                                fadeInSpec = MotionTokens.snappyFloat,
                                                fadeOutSpec = MotionTokens.snappyFloat,
                                                placementSpec = MotionTokens.spatialIntOffset
                                            )
                                    )
                                }
                                if (!isCollapsed) {
                                    gridItems(group.items, key = { it.habit.id }) { hwl ->
                                        val habitId = hwl.habit.id
                                        val isDragging = draggedHabitId == habitId
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.03f else 1f,
                                            animationSpec = MotionTokens.spatialFloat,
                                            label = "drag_scale_grid_tod_$habitId"
                                        )
                                        val posInGroup = group.items.indexOfFirst { it.habit.id == habitId }
                                        val reorderActions = if (canReorder && group.items.size > 1) {
                                            buildList {
                                                if (posInGroup > 0) {
                                                    add(CustomAccessibilityAction("Move up") { commitMoveBy(habitId, -1); true })
                                                }
                                                if (posInGroup in 0 until group.items.lastIndex) {
                                                    add(CustomAccessibilityAction("Move down") { commitMoveBy(habitId, 1); true })
                                                }
                                            }
                                        } else emptyList()

                                        HabitCard(
                                            habitWithLogs = hwl,
                                            today = uiState.today,
                                            gridDensity = gridDensity,
                                            coinBalance = uiState.coinBalance,
                                            weekStartDay = weekStartDay.dayOfWeek,
                                            globalVacationEnabled = uiState.vacationModeEnabled,
                                            globalVacationSinceEpochDay = uiState.vacationSinceEpochDay,
                                            exceptions = uiState.exceptions,
                                            stackedAfterName = HabitStackResolver.parentNameFor(hwl.habit, allHabitsById),
                                            isHighlighted = highlightedHabitId == habitId,
                                            isDragging = isDragging,
                                            onHeaderClick = { onHabitClick(habitId) },
                                            onToggleBinaryToday = { onToggleBinaryToday(habitId) },
                                            onIncrementToday = { onIncrementToday(habitId) },
                                            onDecrementToday = { onDecrementToday(habitId) },
                                            onEditTileDate = { epochDay -> selectedDateTarget = hwl to epochDay },
                                            onReviveClick = { expired -> onReviveClick(hwl.habit, expired) },
                                            onResumeHabit = { onResumeHabit(habitId) },
                                            onManageException = onManageException,
                                            onClearTileNote = onSaveDayNote?.let { cb ->
                                                { epochDay -> cb(habitId, epochDay, null) }
                                            },
                                            transientMotivationLine = returningHabitLines[habitId],
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = MotionTokens.snappyFloat,
                                                    fadeOutSpec = MotionTokens.snappyFloat,
                                                    placementSpec = MotionTokens.spatialIntOffset
                                                )
                                                .zIndex(if (isDragging) 10f else 0f)
                                                .graphicsLayer {
                                                    scaleX = dragScale
                                                    scaleY = dragScale
                                                    translationX = if (isDragging) dragOffsetX else 0f
                                                    translationY = if (isDragging) dragOffsetY else 0f
                                                }
                                                .semantics {
                                                    if (reorderActions.isNotEmpty()) {
                                                        customActions = reorderActions
                                                    }
                                                }
                                                .then(
                                                    if (!canReorder) Modifier
                                                    else Modifier.pointerInput(habitId, group.bucket) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = {
                                                                draggedHabitId = habitId
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                didReorderDuringDrag = false
                                                                HapticsEngine.playDragGrab(context, view, hapticSettings)
                                                            },
                                                            onDragEnd = {
                                                                if (didReorderDuringDrag) {
                                                                    onReorderHabits(orderedHabits.map { it.habit.id })
                                                                }
                                                                draggedHabitId = null
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                didReorderDuringDrag = false
                                                            },
                                                            onDragCancel = {
                                                                if (didReorderDuringDrag) {
                                                                    onReorderHabits(orderedHabits.map { it.habit.id })
                                                                }
                                                                draggedHabitId = null
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                didReorderDuringDrag = false
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                dragOffsetX += dragAmount.x
                                                                dragOffsetY += dragAmount.y
                                                                val visibleItems = gridState.layoutInfo.visibleItemsInfo
                                                                val draggedInfo = visibleItems.firstOrNull { it.key == habitId } ?: return@detectDragGesturesAfterLongPress
                                                                val centerX = draggedInfo.offset.x + dragOffsetX + draggedInfo.size.width / 2f
                                                                val centerY = draggedInfo.offset.y + dragOffsetY + draggedInfo.size.height / 2f
                                                                val targetInfo = visibleItems.firstOrNull { info ->
                                                                    val targetId = info.key as? Long ?: return@firstOrNull false
                                                                    targetId != habitId &&
                                                                        orderedHabits.firstOrNull { it.habit.id == targetId }?.habit?.timeOfDayBucket() == group.bucket &&
                                                                        centerX in info.offset.x.toFloat()..(info.offset.x + info.size.width).toFloat() &&
                                                                        centerY in info.offset.y.toFloat()..(info.offset.y + info.size.height).toFloat()
                                                                }
                                                                if (targetInfo != null) {
                                                                    val updated = moveHabitIntoTargetSlot(orderedHabits, habitId, targetInfo.key)
                                                                    if (updated != null) {
                                                                        orderedHabits = updated
                                                                        dragOffsetX += (draggedInfo.offset.x - targetInfo.offset.x).toFloat()
                                                                        dragOffsetY += (draggedInfo.offset.y - targetInfo.offset.y).toFloat()
                                                                        didReorderDuringDrag = true
                                                                        HapticsEngine.playDragSnap(context, view, hapticSettings)
                                                                    }
                                                                }
                                                                val vpStart = gridState.layoutInfo.viewportStartOffset.toFloat()
                                                                val vpEnd = gridState.layoutInfo.viewportEndOffset.toFloat()
                                                                val scrollDelta = when {
                                                                    centerY < vpStart + autoScrollEdgePx -> -autoScrollMaxStepPx * 0.5f
                                                                    centerY > vpEnd - autoScrollEdgePx -> autoScrollMaxStepPx * 0.5f
                                                                    else -> 0f
                                                                }
                                                                if (scrollDelta != 0f) {
                                                                    reorderScope.launch { gridState.scrollBy(scrollDelta) }
                                                                }
                                                            }
                                                        )
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        } else {
                            gridItems(orderedHabits, key = { it.habit.id }) { hwl ->
                                val habitId = hwl.habit.id
                                val isDragging = draggedHabitId == habitId
                                val dragScale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.03f else 1f,
                                    animationSpec = spring(stiffness = 500f, dampingRatio = 0.78f),
                                    label = "drag_scale_grid_$habitId"
                                )
                                val itemIndex = orderedHabits.indexOfFirst { it.habit.id == habitId }
                                val reorderActions = if (canReorder && orderedHabits.size > 1) {
                                    buildList {
                                        if (itemIndex > 0) {
                                            add(CustomAccessibilityAction("Move up") { commitMoveBy(habitId, -1); true })
                                        }
                                        if (itemIndex in 0 until orderedHabits.lastIndex) {
                                            add(CustomAccessibilityAction("Move down") { commitMoveBy(habitId, 1); true })
                                        }
                                    }
                                } else emptyList()

                                HabitCard(
                                    habitWithLogs = hwl,
                                    today = uiState.today,
                                    gridDensity = gridDensity,
                                    coinBalance = uiState.coinBalance,
                                    weekStartDay = weekStartDay.dayOfWeek,
                                    globalVacationEnabled = uiState.vacationModeEnabled,
                                    globalVacationSinceEpochDay = uiState.vacationSinceEpochDay,
                                    exceptions = uiState.exceptions,
                                    stackedAfterName = HabitStackResolver.parentNameFor(hwl.habit, allHabitsById),
                                    isHighlighted = highlightedHabitId == habitId,
                                    isDragging = isDragging,
                                    onHeaderClick = { onHabitClick(habitId) },
                                    onToggleBinaryToday = { onToggleBinaryToday(habitId) },
                                    onIncrementToday = { onIncrementToday(habitId) },
                                    onDecrementToday = { onDecrementToday(habitId) },
                                    onEditTileDate = { epochDay -> selectedDateTarget = hwl to epochDay },
                                    onReviveClick = { expired -> onReviveClick(hwl.habit, expired) },
                                    onResumeHabit = { onResumeHabit(habitId) },
                                    onManageException = onManageException,
                                    onClearTileNote = onSaveDayNote?.let { cb ->
                                        { epochDay -> cb(habitId, epochDay, null) }
                                    },
                                    transientMotivationLine = returningHabitLines[habitId],
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = MotionTokens.snappyFloat,
                                            fadeOutSpec = MotionTokens.snappyFloat,
                                            placementSpec = MotionTokens.spatialIntOffset
                                        )
                                        .zIndex(if (isDragging) 10f else 0f)
                                        .graphicsLayer {
                                            scaleX = dragScale
                                            scaleY = dragScale
                                            translationX = if (isDragging) dragOffsetX else 0f
                                            translationY = if (isDragging) dragOffsetY else 0f
                                        }
                                        .semantics {
                                            if (reorderActions.isNotEmpty()) {
                                                customActions = reorderActions
                                            }
                                        }
                                        .then(
                                            if (!canReorder) Modifier
                                            else Modifier.pointerInput(habitId) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        draggedHabitId = habitId
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                        didReorderDuringDrag = false
                                                        HapticsEngine.playDragGrab(context, view, hapticSettings)
                                                    },
                                                    onDragEnd = {
                                                        if (didReorderDuringDrag) {
                                                            onReorderHabits(orderedHabits.map { it.habit.id })
                                                        }
                                                        draggedHabitId = null
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                        didReorderDuringDrag = false
                                                    },
                                                    onDragCancel = {
                                                        if (didReorderDuringDrag) {
                                                            onReorderHabits(orderedHabits.map { it.habit.id })
                                                        }
                                                        draggedHabitId = null
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                        didReorderDuringDrag = false
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffsetX += dragAmount.x
                                                        dragOffsetY += dragAmount.y
                                                        val currentList = orderedHabits
                                                        val fromIndex = currentList.indexOfFirst { it.habit.id == habitId }
                                                        if (fromIndex < 0) return@detectDragGesturesAfterLongPress
                                                        val visibleItems = gridState.layoutInfo.visibleItemsInfo
                                                        val draggedInfo = visibleItems.firstOrNull { it.key == habitId } ?: return@detectDragGesturesAfterLongPress
                                                        val centerX = draggedInfo.offset.x + dragOffsetX + draggedInfo.size.width / 2f
                                                        val centerY = draggedInfo.offset.y + dragOffsetY + draggedInfo.size.height / 2f
                                                        val targetInfo = visibleItems.firstOrNull { info ->
                                                            info.key != habitId &&
                                                                info.key != "header_block" &&
                                                                centerX in info.offset.x.toFloat()..(info.offset.x + info.size.width).toFloat() &&
                                                                centerY in info.offset.y.toFloat()..(info.offset.y + info.size.height).toFloat()
                                                        }
                                                        if (targetInfo != null) {
                                                            val toIndex = currentList.indexOfFirst { it.habit.id == targetInfo.key }
                                                            if (toIndex >= 0 && toIndex != fromIndex) {
                                                                val updated = currentList.toMutableList()
                                                                val moved = updated.removeAt(fromIndex)
                                                                updated.add(toIndex, moved)
                                                                orderedHabits = updated
                                                                dragOffsetX += (draggedInfo.offset.x - targetInfo.offset.x).toFloat()
                                                                dragOffsetY += (draggedInfo.offset.y - targetInfo.offset.y).toFloat()
                                                                didReorderDuringDrag = true
                                                                HapticsEngine.playDragSnap(context, view, hapticSettings)
                                                            }
                                                        }
                                                        val vpStart = gridState.layoutInfo.viewportStartOffset.toFloat()
                                                        val vpEnd = gridState.layoutInfo.viewportEndOffset.toFloat()
                                                        val scrollDelta = when {
                                                            centerY < vpStart + autoScrollEdgePx -> -autoScrollMaxStepPx * 0.5f
                                                            centerY > vpEnd - autoScrollEdgePx -> autoScrollMaxStepPx * 0.5f
                                                            else -> 0f
                                                        }
                                                        if (scrollDelta != 0f) {
                                                            reorderScope.launch { gridState.scrollBy(scrollDelta) }
                                                        }
                                                    }
                                                )
                                            }
                                        )
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = headerReserveTop,
                            bottom = listBottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "header_block") {
                            DashboardHeaderBlock(
                                uiState = uiState,
                                gridDensity = gridDensity,
                                onSelectFilter = onSelectFilter,
                                onSelectGridDensity = onSelectGridDensity,
                                onResumeVacation = onResumeVacation,
                                onToggleSickToday = onToggleSickToday,
                                onOpenExceptions = onOpenExceptions,
                                dailyMotivationLine = dailyMotivationLine
                            )
                        }
                        if (!uiState.isLoading && uiState.filteredHabits.isEmpty()) {
                            item(key = "empty_state") {
                                DashboardEmptyState(
                                    filter = uiState.filter,
                                    archivedCount = uiState.archivedCount,
                                    onCreateHabitClick = onCreateHabitClick,
                                    onShowArchivedClick = { onSelectFilter(HabitFilter.ARCHIVED) }
                                )
                            }
                        } else if (groupByTimeOfDay) {
                            timeOfDayGroups.forEach { group ->
                                val isCollapsed = group.bucket.name in collapsedTimeOfDaySections
                                item(key = "tod_header_${group.bucket.name}") {
                                    TimeOfDaySectionHeader(
                                        bucket = group.bucket,
                                        completedCount = group.completedCount,
                                        totalCount = group.totalCount,
                                        isCurrentTimeBucket = group.bucket == currentTimeBucket,
                                        isCollapsed = isCollapsed,
                                        onToggleCollapse = { onToggleTimeOfDaySection(group.bucket) },
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .animateItem(
                                                fadeInSpec = MotionTokens.snappyFloat,
                                                fadeOutSpec = MotionTokens.snappyFloat,
                                                placementSpec = MotionTokens.spatialIntOffset
                                            )
                                    )
                                }
                                if (!isCollapsed) {
                                    items(group.items, key = { it.habit.id }) { hwl ->
                                        val habitId = hwl.habit.id
                                        val isDragging = draggedHabitId == habitId
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.03f else 1f,
                                            animationSpec = MotionTokens.spatialFloat,
                                            label = "drag_scale_list_tod_$habitId"
                                        )
                                        val posInGroup = group.items.indexOfFirst { it.habit.id == habitId }
                                        val reorderActions = if (canReorder && group.items.size > 1) {
                                            buildList {
                                                if (posInGroup > 0) {
                                                    add(CustomAccessibilityAction("Move up") { commitMoveBy(habitId, -1); true })
                                                }
                                                if (posInGroup in 0 until group.items.lastIndex) {
                                                    add(CustomAccessibilityAction("Move down") { commitMoveBy(habitId, 1); true })
                                                }
                                            }
                                        } else emptyList()

                                        HabitCard(
                                            habitWithLogs = hwl,
                                            today = uiState.today,
                                            gridDensity = gridDensity,
                                            coinBalance = uiState.coinBalance,
                                            weekStartDay = weekStartDay.dayOfWeek,
                                            globalVacationEnabled = uiState.vacationModeEnabled,
                                            globalVacationSinceEpochDay = uiState.vacationSinceEpochDay,
                                            exceptions = uiState.exceptions,
                                            stackedAfterName = HabitStackResolver.parentNameFor(hwl.habit, allHabitsById),
                                            isHighlighted = highlightedHabitId == habitId,
                                            isDragging = isDragging,
                                            onHeaderClick = { onHabitClick(habitId) },
                                            onToggleBinaryToday = { onToggleBinaryToday(habitId) },
                                            onIncrementToday = { onIncrementToday(habitId) },
                                            onDecrementToday = { onDecrementToday(habitId) },
                                            onEditTileDate = { epochDay -> selectedDateTarget = hwl to epochDay },
                                            onReviveClick = { expired -> onReviveClick(hwl.habit, expired) },
                                            onResumeHabit = { onResumeHabit(habitId) },
                                            onManageException = onManageException,
                                            onClearTileNote = onSaveDayNote?.let { cb ->
                                                { epochDay -> cb(habitId, epochDay, null) }
                                            },
                                            transientMotivationLine = returningHabitLines[habitId],
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = MotionTokens.snappyFloat,
                                                    fadeOutSpec = MotionTokens.snappyFloat,
                                                    placementSpec = MotionTokens.spatialIntOffset
                                                )
                                                .zIndex(if (isDragging) 10f else 0f)
                                                .graphicsLayer {
                                                    scaleX = dragScale
                                                    scaleY = dragScale
                                                    translationY = if (isDragging) dragOffsetY else 0f
                                                }
                                                .semantics {
                                                    if (reorderActions.isNotEmpty()) {
                                                        customActions = reorderActions
                                                    }
                                                }
                                                .then(
                                                    if (!canReorder) Modifier
                                                    else Modifier.pointerInput(habitId, group.bucket) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = {
                                                                draggedHabitId = habitId
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                didReorderDuringDrag = false
                                                                HapticsEngine.playDragGrab(context, view, hapticSettings)
                                                            },
                                                            onDragEnd = {
                                                                if (didReorderDuringDrag) {
                                                                    onReorderHabits(orderedHabits.map { it.habit.id })
                                                                }
                                                                draggedHabitId = null
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                didReorderDuringDrag = false
                                                            },
                                                            onDragCancel = {
                                                                if (didReorderDuringDrag) {
                                                                    onReorderHabits(orderedHabits.map { it.habit.id })
                                                                }
                                                                draggedHabitId = null
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                didReorderDuringDrag = false
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                dragOffsetY += dragAmount.y
                                                                val visibleItems = listState.layoutInfo.visibleItemsInfo
                                                                val draggedInfo = visibleItems.firstOrNull { it.key == habitId } ?: return@detectDragGesturesAfterLongPress
                                                                val centerY = draggedInfo.offset + dragOffsetY + draggedInfo.size / 2f
                                                                val targetInfo = visibleItems.firstOrNull { info ->
                                                                    val targetId = info.key as? Long ?: return@firstOrNull false
                                                                    targetId != habitId &&
                                                                        orderedHabits.firstOrNull { it.habit.id == targetId }?.habit?.timeOfDayBucket() == group.bucket &&
                                                                        centerY in info.offset.toFloat()..(info.offset + info.size).toFloat()
                                                                }
                                                                if (targetInfo != null) {
                                                                    val updated = moveHabitIntoTargetSlot(orderedHabits, habitId, targetInfo.key)
                                                                    if (updated != null) {
                                                                        orderedHabits = updated
                                                                        dragOffsetY += (draggedInfo.offset - targetInfo.offset).toFloat()
                                                                        didReorderDuringDrag = true
                                                                        HapticsEngine.playDragSnap(context, view, hapticSettings)
                                                                    }
                                                                }
                                                                val vpStart = listState.layoutInfo.viewportStartOffset.toFloat()
                                                                val vpEnd = listState.layoutInfo.viewportEndOffset.toFloat()
                                                                val scrollDelta = when {
                                                                    centerY < vpStart + autoScrollEdgePx -> -autoScrollMaxStepPx * 0.5f
                                                                    centerY > vpEnd - autoScrollEdgePx -> autoScrollMaxStepPx * 0.5f
                                                                    else -> 0f
                                                                }
                                                                if (scrollDelta != 0f) {
                                                                    reorderScope.launch { listState.scrollBy(scrollDelta) }
                                                                }
                                                            }
                                                        )
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        } else {
                            items(orderedHabits, key = { it.habit.id }) { hwl ->
                                val habitId = hwl.habit.id
                                val isDragging = draggedHabitId == habitId
                                val dragScale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.03f else 1f,
                                    animationSpec = spring(stiffness = 500f, dampingRatio = 0.78f),
                                    label = "drag_scale_list_$habitId"
                                )
                                val itemIndex = orderedHabits.indexOfFirst { it.habit.id == habitId }
                                val reorderActions = if (canReorder && orderedHabits.size > 1) {
                                    buildList {
                                        if (itemIndex > 0) {
                                            add(CustomAccessibilityAction("Move up") { commitMoveBy(habitId, -1); true })
                                        }
                                        if (itemIndex in 0 until orderedHabits.lastIndex) {
                                            add(CustomAccessibilityAction("Move down") { commitMoveBy(habitId, 1); true })
                                        }
                                    }
                                } else emptyList()

                                HabitCard(
                                    habitWithLogs = hwl,
                                    today = uiState.today,
                                    gridDensity = gridDensity,
                                    coinBalance = uiState.coinBalance,
                                    weekStartDay = weekStartDay.dayOfWeek,
                                    globalVacationEnabled = uiState.vacationModeEnabled,
                                    globalVacationSinceEpochDay = uiState.vacationSinceEpochDay,
                                    exceptions = uiState.exceptions,
                                    stackedAfterName = HabitStackResolver.parentNameFor(hwl.habit, allHabitsById),
                                    isHighlighted = highlightedHabitId == habitId,
                                    isDragging = isDragging,
                                    onHeaderClick = { onHabitClick(habitId) },
                                    onToggleBinaryToday = { onToggleBinaryToday(habitId) },
                                    onIncrementToday = { onIncrementToday(habitId) },
                                    onDecrementToday = { onDecrementToday(habitId) },
                                    onEditTileDate = { epochDay -> selectedDateTarget = hwl to epochDay },
                                    onReviveClick = { expired -> onReviveClick(hwl.habit, expired) },
                                    onResumeHabit = { onResumeHabit(habitId) },
                                    onManageException = onManageException,
                                    onClearTileNote = onSaveDayNote?.let { cb ->
                                        { epochDay -> cb(habitId, epochDay, null) }
                                    },
                                    transientMotivationLine = returningHabitLines[habitId],
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = MotionTokens.snappyFloat,
                                            fadeOutSpec = MotionTokens.snappyFloat,
                                            placementSpec = MotionTokens.spatialIntOffset
                                        )
                                        .zIndex(if (isDragging) 10f else 0f)
                                        .graphicsLayer {
                                            scaleX = dragScale
                                            scaleY = dragScale
                                            translationY = if (isDragging) dragOffsetY else 0f
                                        }
                                        .semantics {
                                            if (reorderActions.isNotEmpty()) {
                                                customActions = reorderActions
                                            }
                                        }
                                        .then(
                                            if (!canReorder) Modifier
                                            else Modifier.pointerInput(habitId) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        draggedHabitId = habitId
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                        didReorderDuringDrag = false
                                                        HapticsEngine.playDragGrab(context, view, hapticSettings)
                                                    },
                                                    onDragEnd = {
                                                        if (didReorderDuringDrag) {
                                                            onReorderHabits(orderedHabits.map { it.habit.id })
                                                        }
                                                        draggedHabitId = null
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                        didReorderDuringDrag = false
                                                    },
                                                    onDragCancel = {
                                                        if (didReorderDuringDrag) {
                                                            onReorderHabits(orderedHabits.map { it.habit.id })
                                                        }
                                                        draggedHabitId = null
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                        didReorderDuringDrag = false
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffsetY += dragAmount.y
                                                        val currentList = orderedHabits
                                                        val fromIndex = currentList.indexOfFirst { it.habit.id == habitId }
                                                        if (fromIndex < 0) return@detectDragGesturesAfterLongPress
                                                        val visibleItems = listState.layoutInfo.visibleItemsInfo
                                                        val draggedInfo = visibleItems.firstOrNull { it.key == habitId } ?: return@detectDragGesturesAfterLongPress
                                                        val centerY = draggedInfo.offset + dragOffsetY + draggedInfo.size / 2f
                                                        val targetInfo = visibleItems.firstOrNull { info ->
                                                            info.key != habitId &&
                                                                info.key != "header_block" &&
                                                                info.key != "empty_state" &&
                                                                centerY in info.offset.toFloat()..(info.offset + info.size).toFloat()
                                                        }
                                                        if (targetInfo != null) {
                                                            val toIndex = currentList.indexOfFirst { it.habit.id == targetInfo.key }
                                                            if (toIndex >= 0 && toIndex != fromIndex) {
                                                                val updated = currentList.toMutableList()
                                                                val moved = updated.removeAt(fromIndex)
                                                                updated.add(toIndex, moved)
                                                                orderedHabits = updated
                                                                dragOffsetY += (draggedInfo.offset - targetInfo.offset).toFloat()
                                                                didReorderDuringDrag = true
                                                                HapticsEngine.playDragSnap(context, view, hapticSettings)
                                                            }
                                                        }
                                                        val vpStart = listState.layoutInfo.viewportStartOffset.toFloat()
                                                        val vpEnd = listState.layoutInfo.viewportEndOffset.toFloat()
                                                        val scrollDelta = when {
                                                            centerY < vpStart + autoScrollEdgePx -> -autoScrollMaxStepPx * 0.5f
                                                            centerY > vpEnd - autoScrollEdgePx -> autoScrollMaxStepPx * 0.5f
                                                            else -> 0f
                                                        }
                                                        if (scrollDelta != 0f) {
                                                            reorderScope.launch { listState.scrollBy(scrollDelta) }
                                                        }
                                                    }
                                                )
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Soft progressive blur + fade scrim strictly behind the status bar / camera cutout
            com.example.ui.components.StatusBarProgressiveBlurScrim(
                backdrop = backdrop,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // 100% transparent floating liquid-glass pill header (zero full-width bar)
            FloatingLiquidGlassHeader(
                backdrop = backdrop,
                title = "HabitGrid",
                scrollFraction = scrollFraction,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            ) {
                LiquidGlassCoinPill(
                    backdrop = backdrop,
                    balance = uiState.coinBalance,
                    onClick = onOpenWallet
                )
                LiquidGlassIconButton(
                    backdrop = backdrop,
                    icon = Icons.Rounded.BarChart,
                    contentDescription = "Stats and insights",
                    onClick = onOpenStats,
                    modifier = Modifier.testTag("stats_button")
                )
                LiquidGlassIconButton(
                    backdrop = backdrop,
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Appearance and settings",
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_button")
                )
            }

            // Frosted liquid-glass "Up next" Habit Stack prompt floating above the FAB
            UpNextStackPill(
                prompt = upNextPrompt,
                backdrop = backdrop,
                onDone = { nextId -> onUpNextDone(nextId) },
                onOpen = { nextId ->
                    onUpNextDismiss()
                    pendingScrollHabitId = nextId
                },
                onDismiss = onUpNextDismiss,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 86.dp)
            )
        }
    }

    selectedDateTarget?.let { (hwl, epochDay) ->
        val logEntry = hwl.logs.firstOrNull { it.epochDay == epochDay }
        DateLogBottomSheet(
            habit = hwl.habit,
            epochDay = epochDay,
            initialCount = logEntry?.count ?: 0,
            initialDecimalValue = logEntry?.effectiveCount(),
            initialNote = logEntry?.cleanNote(),
            initialCleanStatus = com.example.domain.StreakCalculator.quitCleanStatusForDay(hwl.habit, logEntry),
            onDismiss = { selectedDateTarget = null },
            onSaveCount = { newCount ->
                onSaveDayCount(hwl.habit.id, epochDay, newCount)
            },
            onSaveDecimalValue = onSaveDayCountDecimal?.let { cb ->
                { newVal -> cb(hwl.habit.id, epochDay, newVal) }
            },
            onSaveNote = onSaveDayNote?.let { cb ->
                { note -> cb(hwl.habit.id, epochDay, note) }
            },
            onSaveQuitCleanStatus = onSaveQuitCleanStatus?.let { cb ->
                { status, note -> cb(hwl.habit.id, epochDay, status, note) }
            }
        )
    }
}

private data class TimeOfDayGroup(
    val bucket: HabitTimeOfDay,
    val items: List<HabitWithLogs>,
    val completedCount: Int,
    val totalCount: Int
)

@Composable
private fun DashboardHeaderBlock(
    uiState: DashboardUiState,
    gridDensity: GridDensity,
    onSelectFilter: (HabitFilter) -> Unit,
    onSelectGridDensity: (GridDensity) -> Unit,
    onResumeVacation: () -> Unit,
    onToggleSickToday: () -> Unit,
    onOpenExceptions: () -> Unit,
    dailyMotivationLine: String? = null
) {
    val view = LocalView.current
    val context = LocalContext.current
    val hapticSettings = LocalHapticSettings.current
    val highContrast = LocalHighContrast.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.vacationModeEnabled) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                border = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vacation_mode_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Luggage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vacation Mode On",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "All streaks frozen · reminders silenced",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    TextButton(
                        onClick = {
                            HapticsEngine.playTick(context, view, hapticSettings)
                            onResumeVacation()
                        },
                        modifier = Modifier.testTag("vacation_mode_resume_button")
                    ) {
                        Text("Resume")
                    }
                }
            }
        } else if (uiState.dueTodayCount > 0) {
            DailySummaryCard(
                today = uiState.today,
                completedCount = uiState.completedTodayCount,
                activeCount = uiState.dueTodayCount,
                motivationLine = dailyMotivationLine
            )
        } else if (uiState.activeCount > 0) {
            val todayEpoch = uiState.today.toEpochDay()
            val hasActiveExceptionToday = uiState.exceptions.any { it.coversEpochDay(todayEpoch) }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (hasActiveExceptionToday) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (hasActiveExceptionToday) Icons.Rounded.Shield else Icons.Rounded.Spa,
                        contentDescription = null,
                        tint = if (hasActiveExceptionToday) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (uiState.isSickToday) "Sick today · Streaks protected"
                        else if (hasActiveExceptionToday) "Exception active · Streaks protected"
                        else "Rest day · No habits due today",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (hasActiveExceptionToday) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        FilterChipRow(
            selectedFilter = uiState.filter,
            allCount = uiState.allHabits.size,
            activeCount = uiState.activeCount,
            archivedCount = uiState.archivedCount,
            quitCount = uiState.quitCount,
            onSelectFilter = onSelectFilter
        )
        // Compact frosted quick actions for Exceptions & one-tap Sick today
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val pillBorder = BorderStroke(
                width = if (highContrast) 1.25.dp else 0.75.dp,
                color = if (highContrast) MaterialTheme.colorScheme.outline
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            val activeOrUpcomingCount = remember(uiState.exceptions, uiState.today) {
                val todayEpoch = uiState.today.toEpochDay()
                uiState.exceptions.count { it.endEpochDay >= todayEpoch }
            }
            Surface(
                shape = CircleShape,
                color = if (uiState.isSickToday) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = pillBorder,
                onClick = {
                    HapticsEngine.playTick(context, view, hapticSettings)
                    onToggleSickToday()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("sick_today_toggle_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Healing,
                        contentDescription = null,
                        tint = if (uiState.isSickToday) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isSickToday) "Sick today · On" else "Sick today",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (uiState.isSickToday) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = pillBorder,
                onClick = {
                    HapticsEngine.playTick(context, view, hapticSettings)
                    onOpenExceptions()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("exceptions_open_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (activeOrUpcomingCount > 0) "Exceptions ($activeOrUpcomingCount)" else "Exceptions",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = if (highContrast) 1.25.dp else 0.75.dp,
                color = if (highContrast) MaterialTheme.colorScheme.outline
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grid_density_segmented_row")
        ) {
            SlidingSegmentedTrack(
                selectedIndex = GridDensity.entries.indexOf(gridDensity).coerceAtLeast(0),
                itemCount = GridDensity.entries.size,
                indicatorColor = MaterialTheme.colorScheme.primary,
                height = 48.dp,
                spacing = 4.dp,
                modifier = Modifier.padding(4.dp)
            ) {
                GridDensity.entries.forEach { density ->
                    val selected = gridDensity == density
                    val interaction = remember(density) { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pressBounce(interaction, pressedScale = 0.96f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = androidx.compose.material3.ripple(bounded = true)
                            ) {
                                HapticsEngine.playTick(context, view, hapticSettings)
                                onSelectGridDensity(density)
                            }
                            .testTag("density_segment_${density.name.lowercase()}")
                    ) {
                        Text(
                            text = density.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardEmptyState(
    filter: HabitFilter,
    archivedCount: Int,
    onCreateHabitClick: () -> Unit,
    onShowArchivedClick: () -> Unit
) {
    val highContrast = LocalHighContrast.current
    val (icon, title, subtitle) = when {
        filter == HabitFilter.ARCHIVED -> Triple(
            Icons.Rounded.Archive,
            "No archived habits",
            "Paused habits rest safely here with their entire contribution history intact."
        )
        filter == HabitFilter.ACTIVE && archivedCount > 0 -> Triple(
            Icons.Rounded.CheckCircle,
            "No active habits",
            "All your habits are currently archived. Restore one or start a fresh daily habit."
        )
        else -> Triple(
            Icons.Rounded.GridView,
            "Build your first habit grid",
            "Every check-in fills another square. Start small and watch your consistency grow."
        )
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp)
            .testTag("dashboard_empty_state_${filter.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (filter != HabitFilter.ARCHIVED) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onCreateHabitClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("empty_create_habit_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Habit")
                    }
                    if (filter == HabitFilter.ACTIVE && archivedCount > 0) {
                        OutlinedButton(
                            onClick = onShowArchivedClick,
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("empty_view_archived_button")
                        ) {
                            Text("Archived ($archivedCount)")
                        }
                    }
                }
            }
        }
    }
}
