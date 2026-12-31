package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.platform.LocalView
import com.example.data.local.GridDensity
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.WeekStartDay
import com.example.domain.ExpiredStreakInfo
import com.example.domain.HabitStackResolver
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
import com.example.ui.components.UpNextStackPill
import com.example.ui.components.bindToGridScroll
import com.example.ui.components.bindToScroll
import com.example.ui.components.liquidGlassSource
import com.example.ui.components.rememberLiquidGlassBackdrop
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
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
    dailyMotivationLine: String? = null,
    returningHabitLines: Map<Long, String> = emptyMap(),
    /** Reserved slot for future Tasks bottom destination; unused for now. */
    bottomBarSlot: @Composable () -> Unit = {},
    showFab: Boolean = true,
    sharedBackdrop: com.example.ui.components.LiquidGlassBackdrop? = null,
    onReorderHabits: (List<Long>) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val view = LocalView.current
    val reorderScope = rememberCoroutineScope()
    val canReorder = uiState.filter != HabitFilter.ARCHIVED

    var orderedHabits by remember { mutableStateOf(uiState.filteredHabits) }
    var draggedHabitId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var didReorderDuringDrag by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.filteredHabits, draggedHabitId) {
        if (draggedHabitId == null) {
            orderedHabits = uiState.filteredHabits
        }
    }

    fun commitMoveBy(habitId: Long, delta: Int) {
        val current = orderedHabits.toMutableList()
        val fromIndex = current.indexOfFirst { it.habit.id == habitId }
        if (fromIndex < 0) return
        val toIndex = (fromIndex + delta).coerceIn(0, current.lastIndex)
        if (fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        orderedHabits = current
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onReorderHabits(current.map { it.habit.id })
    }

    val autoScrollEdgePx = remember(LocalDensity.current) { with(LocalDensity.current) { 96.dp.toPx() } }
    val autoScrollMaxStepPx = remember(LocalDensity.current) { with(LocalDensity.current) { 14.dp.toPx() } }
    val localBackdrop = rememberLiquidGlassBackdrop()
    val backdrop = sharedBackdrop ?: localBackdrop
    backdrop.bindToScroll(listState)
    backdrop.bindToGridScroll(gridState)
    val density = LocalDensity.current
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

            LaunchedEffect(pendingScrollHabitId, uiState.filteredHabits, useTwoColumns) {
                val targetId = pendingScrollHabitId ?: return@LaunchedEffect
                val index = uiState.filteredHabits.indexOfFirst { it.habit.id == targetId }
                if (index >= 0) {
                    val itemIndex = index + 1 // +1 for header block
                    if (useTwoColumns) {
                        gridState.animateScrollToItem(itemIndex)
                    } else {
                        listState.animateScrollToItem(itemIndex)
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
                                        .animateItem()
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
                                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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
                                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
                                        .animateItem()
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
                                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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
                                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
            onDismiss = { selectedDateTarget = null },
            onSaveCount = { newCount ->
                onSaveDayCount(hwl.habit.id, epochDay, newCount)
            },
            onSaveDecimalValue = onSaveDayCountDecimal?.let { cb ->
                { newVal -> cb(hwl.habit.id, epochDay, newVal) }
            },
            onSaveNote = onSaveDayNote?.let { cb ->
                { note -> cb(hwl.habit.id, epochDay, note) }
            }
        )
    }
}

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
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GridDensity.entries.forEach { density ->
                    val selected = gridDensity == density
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else Color.Transparent,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSelectGridDensity(density)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("density_segment_${density.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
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
