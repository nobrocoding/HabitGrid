package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import com.example.domain.TaskNoteLinks
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import com.example.domain.PlanAndTasksDomain
import com.example.domain.TaskTimelineDaySection
import com.example.ui.components.FloatingLiquidGlassHeader
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassCoinPill
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.SlidingSegmentedTrack
import com.example.ui.components.StatusBarProgressiveBlurScrim
import com.example.ui.components.TaskHaptics
import com.example.ui.components.bindToScroll
import com.example.ui.components.liquidGlassSource
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressBounce
import kotlinx.coroutines.delay
import kotlin.math.min
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private enum class TasksSubTab { TIMELINE, ALL_TASKS }

private enum class TaskTimelineFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    PRIORITY("Priority")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    backdrop: LiquidGlassBackdrop,
    today: LocalDate,
    tasks: List<TaskEntity>,
    taskLists: List<TaskListEntity>,
    coinBalance: Int,
    snackbarHostState: SnackbarHostState,
    onOpenWallet: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTaskCompleted: (Long) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onQuickAddTaskForDate: (epochDay: Long?) -> Unit,
    hapticsEnabled: Boolean = true,
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY
) {
    var subTab by remember { mutableStateOf(TasksSubTab.TIMELINE) }
    var filterMode by remember { mutableStateOf(TaskTimelineFilter.ALL) }
    var selectedListFilterId by remember { mutableStateOf<Long?>(null) }
    var showFilterDropdown by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    // Preserves in-flight strike-off progress when a task moves between active/completed sections.
    val animProgressCache = remember { mutableStateMapOf<Long, Float>() }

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

    val timelineSections = remember(tasks, taskLists, today, filterMode, selectedListFilterId, searchQuery) {
        PlanAndTasksDomain.buildTaskTimelineSections(
            tasks = tasks,
            taskLists = taskLists,
            today = today,
            upcomingDays = 6,
            selectedListIdFilter = selectedListFilterId,
            priorityOnly = filterMode == TaskTimelineFilter.PRIORITY,
            pendingOnly = filterMode == TaskTimelineFilter.PENDING,
            searchQuery = searchQuery
        )
    }

    val allBuckets = remember(tasks, today, filterMode, selectedListFilterId, searchQuery) {
        PlanAndTasksDomain.buildAllTasksBuckets(
            tasks = tasks,
            today = today,
            selectedListIdFilter = selectedListFilterId,
            priorityOnly = filterMode == TaskTimelineFilter.PRIORITY,
            searchQuery = searchQuery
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
            Box(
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top sub-tabs: Timeline (with dropdown filter) | All Tasks + Search icon
                        item(key = "tasks_sub_tabs") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    SlidingSegmentedTrack(
                                        selectedIndex = if (subTab == TasksSubTab.TIMELINE) 0 else 1,
                                        itemCount = 2,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        height = 40.dp,
                                        spacing = 0.dp,
                                        modifier = Modifier.padding(4.dp)
                                    ) {
                                        // Timeline tab with inline dropdown filter
                                        Box(modifier = Modifier.weight(1f)) {
                                            val isSelected = subTab == TasksSubTab.TIMELINE
                                            val timelineInteraction = remember { MutableInteractionSource() }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
                                                    .pressBounce(timelineInteraction, pressedScale = 0.96f)
                                                    .clip(CircleShape)
                                                    .clickable(
                                                        interactionSource = timelineInteraction,
                                                        indication = androidx.compose.material3.ripple(bounded = true)
                                                    ) {
                                                        if (isSelected) showFilterDropdown = true
                                                        else subTab = TasksSubTab.TIMELINE
                                                    }
                                                    .testTag("tasks_subtab_timeline")
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 8.dp)
                                                ) {
                                                    val activeLabel = when {
                                                        selectedListFilterId != null -> taskLists.firstOrNull { it.id == selectedListFilterId }?.name ?: "Timeline"
                                                        filterMode != TaskTimelineFilter.ALL -> "Timeline · ${filterMode.label}"
                                                        else -> "Timeline"
                                                    }
                                                    Text(
                                                        text = activeLabel,
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.ArrowDropDown,
                                                        contentDescription = "Filter tasks",
                                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = showFilterDropdown,
                                                onDismissRequest = { showFilterDropdown = false }
                                            ) {
                                                TaskTimelineFilter.entries.forEach { mode ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                mode.label,
                                                                fontWeight = if (filterMode == mode && selectedListFilterId == null) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        },
                                                        onClick = {
                                                            filterMode = mode
                                                            selectedListFilterId = null
                                                            showFilterDropdown = false
                                                        }
                                                    )
                                                }
                                                taskLists.forEach { list ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                "List: ${list.name}",
                                                                fontWeight = if (selectedListFilterId == list.id) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        },
                                                        onClick = {
                                                            selectedListFilterId = list.id
                                                            filterMode = TaskTimelineFilter.ALL
                                                            showFilterDropdown = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        // All Tasks tab
                                        val allSelected = subTab == TasksSubTab.ALL_TASKS
                                        val allInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .pressBounce(allInteraction, pressedScale = 0.96f)
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = allInteraction,
                                                    indication = androidx.compose.material3.ripple(bounded = true)
                                                ) { subTab = TasksSubTab.ALL_TASKS }
                                                .testTag("tasks_subtab_all")
                                        ) {
                                            Text(
                                                text = "All Tasks",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (allSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        searchVisible = !searchVisible
                                        if (!searchVisible) searchQuery = ""
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .testTag("tasks_search_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = if (searchVisible) "Close search" else "Search tasks",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = searchVisible,
                                enter = expandVertically(MotionTokens.spatialIntSize) + fadeIn(MotionTokens.snappyFloat),
                                exit = shrinkVertically(MotionTokens.spatialIntSize) + fadeOut(MotionTokens.snappyFloat)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search tasks or notes...") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                        .testTag("tasks_search_input")
                                )
                            }
                        }

                        if (subTab == TasksSubTab.TIMELINE) {
                            items(
                                items = timelineSections,
                                key = { "tl_${it.date.toEpochDay()}" }
                            ) { section ->
                                val epoch = section.date.toEpochDay()
                                TaskTimelineSectionRow(
                                    section = section,
                                    onToggleTask = onToggleTaskCompleted,
                                    onEditTask = onEditTask,
                                    onQuickAdd = { onQuickAddTaskForDate(epoch) },
                                    hapticsEnabled = hapticsEnabled,
                                    animProgressCache = animProgressCache,
                                    weekStartDay = weekStartDay
                                )
                            }
                        } else {
                            // All Tasks searchable buckets — completed tasks stay inline (strikethrough) right below active ones
                            val todayEpoch = today.toEpochDay()
                            val todayInline = (allBuckets.today + allBuckets.completed.filter { it.dueEpochDay != null && it.dueEpochDay <= todayEpoch })
                                .sortedBy { it.isCompleted }
                            val upcomingInline = (allBuckets.upcoming + allBuckets.completed.filter { it.dueEpochDay != null && it.dueEpochDay > todayEpoch })
                                .sortedBy { it.isCompleted }
                            val anytimeInline = (allBuckets.anytime + allBuckets.completed.filter { it.dueEpochDay == null })
                                .sortedBy { it.isCompleted }

                            if (todayInline.isNotEmpty()) {
                                item(key = "hdr_today") { BucketHeader("Today", todayInline.size, MaterialTheme.colorScheme.primary) }
                                items(todayInline, key = { "all_t_${it.id}" }) { task ->
                                    TaskRowCard(
                                        task = task,
                                        showDateBadge = true,
                                        today = today,
                                        onToggle = onToggleTaskCompleted,
                                        onClick = { onEditTask(task) },
                                        hapticsEnabled = hapticsEnabled,
                                        animProgressCache = animProgressCache,
                                        weekStartDay = weekStartDay,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = MotionTokens.snappyFloat,
                                            fadeOutSpec = MotionTokens.snappyFloat,
                                            placementSpec = MotionTokens.spatialIntOffset
                                        )
                                    )
                                }
                            }
                            if (upcomingInline.isNotEmpty()) {
                                item(key = "hdr_upcoming") { BucketHeader("Upcoming", upcomingInline.size, MaterialTheme.colorScheme.onSurface) }
                                items(upcomingInline, key = { "all_u_${it.id}" }) { task ->
                                    TaskRowCard(
                                        task = task,
                                        showDateBadge = true,
                                        today = today,
                                        onToggle = onToggleTaskCompleted,
                                        onClick = { onEditTask(task) },
                                        hapticsEnabled = hapticsEnabled,
                                        animProgressCache = animProgressCache,
                                        weekStartDay = weekStartDay,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = MotionTokens.snappyFloat,
                                            fadeOutSpec = MotionTokens.snappyFloat,
                                            placementSpec = MotionTokens.spatialIntOffset
                                        )
                                    )
                                }
                            }
                            if (anytimeInline.isNotEmpty()) {
                                item(key = "hdr_anytime") { BucketHeader("Anytime", anytimeInline.size, MaterialTheme.colorScheme.onSurfaceVariant) }
                                items(anytimeInline, key = { "all_a_${it.id}" }) { task ->
                                    TaskRowCard(
                                        task = task,
                                        showDateBadge = false,
                                        today = today,
                                        onToggle = onToggleTaskCompleted,
                                        onClick = { onEditTask(task) },
                                        hapticsEnabled = hapticsEnabled,
                                        animProgressCache = animProgressCache,
                                        weekStartDay = weekStartDay,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = MotionTokens.snappyFloat,
                                            fadeOutSpec = MotionTokens.snappyFloat,
                                            placementSpec = MotionTokens.spatialIntOffset
                                        )
                                    )
                                }
                            }
                            if (todayInline.isEmpty() && upcomingInline.isEmpty() && anytimeInline.isEmpty()) {
                                item(key = "all_empty") {
                                    Surface(
                                        shape = RoundedCornerShape(22.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 20.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(28.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (searchQuery.isNotBlank()) "No matching tasks" else "Your task list is clear",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Text(
                                                text = if (searchQuery.isNotBlank()) "Try a different keyword." else "Tap + to capture a task for today or anytime.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            StatusBarProgressiveBlurScrim(
                backdrop = backdrop,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            FloatingLiquidGlassHeader(
                backdrop = backdrop,
                title = "Tasks",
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
                        modifier = Modifier.testTag("tasks_stats_button")
                    )
                    LiquidGlassIconButton(
                        backdrop = backdrop,
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("tasks_settings_button")
                    )
                }
            )
        }
    }
}

@Composable
private fun BucketHeader(title: String, count: Int, tint: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = tint
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TaskTimelineSectionRow(
    section: TaskTimelineDaySection,
    onToggleTask: (Long) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onQuickAdd: () -> Unit,
    hapticsEnabled: Boolean,
    animProgressCache: MutableMap<Long, Float>,
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY
) {
    val scheme = MaterialTheme.colorScheme
    val railColor = scheme.outlineVariant.copy(alpha = 0.7f)
    val accent = when {
        section.isOverdue -> scheme.error
        section.isToday -> scheme.primary
        else -> scheme.outline
    }
    val dowShort = section.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = when {
            section.isOverdue -> scheme.errorContainer.copy(alpha = 0.28f)
            section.isToday -> scheme.primaryContainer.copy(alpha = 0.22f)
            else -> scheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (section.isToday) 1.5.dp else 1.dp,
            color = when {
                section.isOverdue -> scheme.error.copy(alpha = 0.35f)
                section.isToday -> scheme.primary.copy(alpha = 0.45f)
                else -> scheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Timeline node dot + dashed rail indicator
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(20.dp).padding(top = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (section.isToday) 14.dp else 10.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (section.isToday) 0.26f else 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (section.isToday) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Canvas(modifier = Modifier.width(2.dp).height(24.dp)) {
                    drawLine(
                        color = railColor,
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(animationSpec = MotionTokens.spatialIntSize),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header row: Date + TODAY/OVERDUE badge + done/total + inline +
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${PlanAndTasksDomain.formatShortDate(section.date)} $dowShort",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (section.isOverdue) scheme.error else scheme.onSurface
                        )
                        if (section.isToday) {
                            Surface(
                                shape = CircleShape,
                                color = scheme.primary
                            ) {
                                Text(
                                    text = "TODAY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = scheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        } else if (section.isOverdue) {
                            Text(
                                text = "OVERDUE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = scheme.error
                            )
                        }
                        if (section.totalCount > 0) {
                            Text(
                                text = "${section.completedCount}/${section.totalCount}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onQuickAdd,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tasks_quick_add_${section.date.dayOfMonth}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = scheme.primary, modifier = Modifier.size(20.dp))
                    }
                }

                // Active tasks grouped by task list
                section.listGroups.forEach { group ->
                    if (section.listGroups.size > 1 || group.list.name != "My Tasks") {
                        Text(
                            text = group.list.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                        )
                    }
                    group.tasks.forEach { task ->
                        androidx.compose.runtime.key(task.id) {
                            TaskRowCard(
                                task = task,
                                showDateBadge = false,
                                today = section.date,
                                onToggle = onToggleTask,
                                onClick = { onEditTask(task) },
                                hapticsEnabled = hapticsEnabled,
                                animProgressCache = animProgressCache,
                                weekStartDay = weekStartDay
                            )
                        }
                    }
                }

                // Completed tasks stay directly visible inline right below active tasks
                section.completedTasks.forEach { task ->
                    androidx.compose.runtime.key(task.id) {
                        TaskRowCard(
                            task = task,
                            showDateBadge = false,
                            today = section.date,
                            onToggle = onToggleTask,
                            onClick = { onEditTask(task) },
                            hapticsEnabled = hapticsEnabled,
                            animProgressCache = animProgressCache,
                            weekStartDay = weekStartDay
                        )
                    }
                }

                // Inline "+ Add task" button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onQuickAdd)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Add task",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskRowCard(
    task: TaskEntity,
    showDateBadge: Boolean,
    today: LocalDate,
    onToggle: (Long) -> Unit,
    onClick: () -> Unit,
    hapticsEnabled: Boolean,
    animProgressCache: MutableMap<Long, Float>,
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val view = LocalView.current
    val context = LocalContext.current

    val customColor = task.colorArgb?.let { Color(it) }
    val checkAccent = customColor ?: scheme.primary

    // Smooth progressive strike-off progress (0f = active, 1f = completed)
    val initialProgress = remember(task.id) {
        animProgressCache[task.id] ?: if (task.isCompleted) 1f else 0f
    }
    val completionProgressAnim = remember(task.id) { Animatable(initialProgress) }
    val completionProgress = completionProgressAnim.value

    LaunchedEffect(task.id, task.isCompleted) {
        val target = if (task.isCompleted) 1f else 0f
        if (completionProgressAnim.value != target) {
            completionProgressAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
        }
        animProgressCache[task.id] = target
    }

    DisposableEffect(task.id) {
        onDispose {
            animProgressCache[task.id] = completionProgressAnim.value
        }
    }

    val targetTitleColor = if (task.isCompleted) scheme.onSurfaceVariant else scheme.onSurface
    val titleColor by animateColorAsState(
        targetValue = targetTitleColor,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "task_title_color_${task.id}"
    )
    val titleAlpha by animateFloatAsState(
        targetValue = when {
            task.isCompleted && highContrast -> 0.72f
            task.isCompleted -> 0.52f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "task_title_alpha_${task.id}"
    )
    val metaAlpha by animateFloatAsState(
        targetValue = if (task.isCompleted) (if (highContrast) 0.78f else 0.58f) else 1f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "task_meta_alpha_${task.id}"
    )
    val checkFillColor by animateColorAsState(
        targetValue = if (task.isCompleted) checkAccent else Color.Transparent,
        animationSpec = MotionTokens.snappyColor,
        label = "task_check_fill_${task.id}"
    )
    val checkBorderColor by animateColorAsState(
        targetValue = when {
            task.isCompleted -> checkAccent
            customColor != null -> customColor
            task.isPriority -> scheme.error
            else -> scheme.outline
        },
        animationSpec = MotionTokens.snappyColor,
        label = "task_check_border_${task.id}"
    )
    var togglePop by remember(task.id) { mutableStateOf(false) }
    LaunchedEffect(togglePop) {
        if (togglePop) {
            delay(130)
            togglePop = false
        }
    }
    val circleScale by animateFloatAsState(
        targetValue = when {
            togglePop -> 1.12f
            task.isCompleted -> 1f
            else -> 0.94f
        },
        animationSpec = MotionTokens.bouncyFloat,
        label = "task_circle_scale_${task.id}"
    )
    val circleCorner by animateDpAsState(
        targetValue = if (togglePop) 6.dp else 11.dp,
        animationSpec = MotionTokens.bouncyDp,
        label = "task_circle_corner_${task.id}"
    )
    val circleShape = RoundedCornerShape(circleCorner)
    val checkMarkProgress by animateFloatAsState(
        targetValue = if (task.isCompleted) 1f else 0f,
        animationSpec = MotionTokens.bouncyFloat,
        label = "task_check_mark_${task.id}"
    )
    val targetCardBg = when {
        customColor != null && !task.isCompleted -> androidx.compose.ui.graphics.lerp(
            scheme.surfaceContainer,
            customColor,
            if (highContrast) 0.14f else 0.08f
        )
        customColor != null && task.isCompleted -> androidx.compose.ui.graphics.lerp(
            scheme.surfaceContainer,
            customColor,
            0.05f
        )
        else -> scheme.surfaceContainer.copy(alpha = if (task.isCompleted) 0.72f else 0.92f)
    }
    val cardBg by animateColorAsState(
        targetValue = targetCardBg,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "task_card_bg_${task.id}"
    )
    val cardBorder = when {
        highContrast && customColor != null -> BorderStroke(1.5.dp, customColor.copy(alpha = if (task.isCompleted) 0.65f else 1f))
        highContrast -> BorderStroke(1.25.dp, scheme.outline)
        else -> null
    }
    val strikeStrokeWidth = if (highContrast) 1.9.dp else 1.5.dp
    val strikeColor = titleColor.copy(alpha = if (highContrast) 0.88f else 0.72f)
    val checkStrokeColor = if (customColor != null) Color.White else scheme.onPrimary

    var titleLayoutResult by remember(task.id, task.title) { mutableStateOf<TextLayoutResult?>(null) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = cardBorder,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("task_row_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (customColor != null) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp, end = 2.dp)
                        .width(if (highContrast) 4.5.dp else 3.5.dp)
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(customColor.copy(alpha = metaAlpha))
                )
            }
            val toggleInteraction = remember(task.id) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .pressBounce(toggleInteraction, pressedScale = 0.92f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = androidx.compose.material3.ripple(bounded = true)
                    ) {
                        // Snapshot current progress before state changes so moved Timeline rows animate seamlessly.
                        animProgressCache[task.id] = completionProgressAnim.value
                        togglePop = true
                        if (task.isCompleted) {
                            TaskHaptics.playTaskUndoPulse(context, view, hapticsEnabled)
                        } else {
                            TaskHaptics.playTaskCompleteRumble(context, view, hapticsEnabled)
                        }
                        onToggle(task.id)
                    }
                    .semantics {
                        contentDescription = if (task.isCompleted) "Mark ${task.title} incomplete" else "Complete ${task.title}"
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            scaleX = circleScale
                            scaleY = circleScale
                        }
                        .clip(circleShape)
                        .background(checkFillColor)
                        .border(
                            width = if (highContrast) 2.5.dp else 2.dp,
                            color = checkBorderColor,
                            shape = circleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val p = checkMarkProgress.coerceIn(0f, 1f)
                        if (p > 0.01f) {
                            val start = Offset(size.width * 0.14f, size.height * 0.52f)
                            val mid = Offset(size.width * 0.40f, size.height * 0.78f)
                            val end = Offset(size.width * 0.88f, size.height * 0.24f)
                            val firstSegFraction = 0.36f
                            val path = Path().apply {
                                moveTo(start.x, start.y)
                                if (p <= firstSegFraction) {
                                    val t = (p / firstSegFraction).coerceIn(0f, 1f)
                                    lineTo(
                                        start.x + (mid.x - start.x) * t,
                                        start.y + (mid.y - start.y) * t
                                    )
                                } else {
                                    lineTo(mid.x, mid.y)
                                    val t = ((p - firstSegFraction) / (1f - firstSegFraction)).coerceIn(0f, 1f)
                                    lineTo(
                                        mid.x + (end.x - mid.x) * t,
                                        mid.y + (end.y - mid.y) * t
                                    )
                                }
                            }
                            drawPath(
                                path = path,
                                color = checkStrokeColor.copy(alpha = (p * 1.4f).coerceIn(0f, 1f)),
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = titleColor.copy(alpha = titleAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { titleLayoutResult = it },
                    modifier = Modifier.drawWithContent {
                        drawContent()
                        val layout = titleLayoutResult ?: return@drawWithContent
                        val progress = completionProgress.coerceIn(0f, 1f)
                        if (progress <= 0.001f) return@drawWithContent
                        val lineCount = layout.lineCount
                        if (lineCount <= 0) return@drawWithContent
                        var totalWidth = 0f
                        for (line in 0 until lineCount) {
                            totalWidth += (layout.getLineRight(line) - layout.getLineLeft(line)).coerceAtLeast(0f)
                        }
                        if (totalWidth <= 0f) return@drawWithContent
                        var remaining = totalWidth * progress
                        val strokePx = strikeStrokeWidth.toPx()
                        for (line in 0 until lineCount) {
                            if (remaining <= 0f) break
                            val left = layout.getLineLeft(line)
                            val right = layout.getLineRight(line)
                            val lineWidth = (right - left).coerceAtLeast(0f)
                            if (lineWidth <= 0f) continue
                            val drawLen = min(lineWidth, remaining)
                            val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
                            drawLine(
                                color = strikeColor,
                                start = Offset(left, y),
                                end = Offset(left + drawLen, y),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                            remaining -= lineWidth
                        }
                    }
                )
                val noteLinks = remember(task.notes) { TaskNoteLinks.parseNoteLinks(task.notes) }
                val repeatBadge = remember(task.repeatType, task.repeatInterval, task.repeatDaysMask, weekStartDay) {
                    task.repeatBadgeLabel(weekStartDay)
                }
                val metaParts = buildList {
                    if (showDateBadge) {
                        task.dueLocalDate()?.let { due ->
                            add(if (due == today) "Today" else PlanAndTasksDomain.formatShortDate(due))
                        }
                    }
                    task.formattedDueTime()?.let { add(it) }
                }
                if (metaParts.isNotEmpty() || repeatBadge != null || task.notes.isNotBlank()) {
                    val noteMetaText = if (noteLinks.isEmpty()) {
                        (metaParts + listOfNotNull(task.notes.takeIf { it.isNotBlank() })).joinToString(" · ")
                    } else {
                        metaParts.joinToString(" · ")
                    }
                    if (noteMetaText.isNotEmpty() || repeatBadge != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (noteMetaText.isNotEmpty()) {
                                Text(
                                    text = noteMetaText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (showDateBadge && task.dueEpochDay != null && task.dueEpochDay < today.toEpochDay() && !task.isCompleted) scheme.error else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            if (repeatBadge != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Repeat,
                                        contentDescription = null,
                                        tint = (customColor ?: scheme.primary).copy(alpha = metaAlpha),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = repeatBadge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = (customColor ?: scheme.primary).copy(alpha = metaAlpha),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    if (noteLinks.isNotEmpty()) {
                        val annotated = remember(task.notes, noteLinks, scheme.primary, scheme.onSurfaceVariant) {
                            buildAnnotatedString {
                                var cursor = 0
                                for (link in noteLinks) {
                                    if (link.rawStart > cursor) {
                                        append(task.notes.substring(cursor, link.rawStart))
                                    }
                                    val safeUrl = link.url
                                    withLink(
                                        LinkAnnotation.Url(
                                            url = safeUrl,
                                            styles = TextLinkStyles(
                                                style = SpanStyle(
                                                    color = scheme.primary,
                                                    textDecoration = TextDecoration.Underline,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            ),
                                            linkInteractionListener = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                                    )
                                                }
                                            }
                                        )
                                    ) {
                                        append(link.label)
                                    }
                                    cursor = link.rawEnd
                                }
                                if (cursor < task.notes.length) {
                                    append(task.notes.substring(cursor))
                                }
                            }
                        }
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (TaskNoteLinks.hasLinks(task.notes)) {
                val firstLink = remember(task.notes) { TaskNoteLinks.parseNoteLinks(task.notes).firstOrNull() }
                val linkContext = LocalContext.current
                if (firstLink != null) {
                    Surface(
                        shape = CircleShape,
                        color = (customColor ?: scheme.primary).copy(alpha = if (highContrast) 0.22f else 0.12f),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(CircleShape)
                            .clickable {
                                runCatching {
                                    linkContext.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(firstLink.url))
                                    )
                                }
                            }
                            .testTag("task_link_pill_${task.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = "Open link ${firstLink.label}",
                                tint = customColor ?: scheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            if (task.isPriority && !task.isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "Priority",
                    tint = scheme.error,
                    modifier = Modifier.padding(end = 10.dp).size(16.dp)
                )
            }
        }
    }
}
