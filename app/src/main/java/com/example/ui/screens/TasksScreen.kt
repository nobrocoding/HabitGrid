package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.StatusBarProgressiveBlurScrim
import com.example.ui.components.bindToScroll
import com.example.ui.components.liquidGlassSource
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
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
    onQuickAddTaskForDate: (epochDay: Long?) -> Unit
) {
    var subTab by remember { mutableStateOf(TasksSubTab.TIMELINE) }
    var filterMode by remember { mutableStateOf(TaskTimelineFilter.ALL) }
    var selectedListFilterId by remember { mutableStateOf<Long?>(null) }
    var showFilterDropdown by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val expandedCompletedDays = remember { mutableStateMapOf<Long, Boolean>() }
    var allTasksCompletedExpanded by remember { mutableStateOf(false) }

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
                                    Row(
                                        modifier = Modifier.padding(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Timeline tab with inline dropdown filter
                                        Box(modifier = Modifier.weight(1f)) {
                                            val isSelected = subTab == TasksSubTab.TIMELINE
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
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
                                        Surface(
                                            shape = CircleShape,
                                            color = if (allSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .clip(CircleShape)
                                                .clickable { subTab = TasksSubTab.ALL_TASKS }
                                                .testTag("tasks_subtab_all")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "All Tasks",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = if (allSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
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

                            AnimatedVisibility(visible = searchVisible) {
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
                                val completedExpanded = expandedCompletedDays[epoch] == true
                                TaskTimelineSectionRow(
                                    section = section,
                                    completedExpanded = completedExpanded,
                                    onToggleCompletedExpanded = { expandedCompletedDays[epoch] = !completedExpanded },
                                    onToggleTask = onToggleTaskCompleted,
                                    onEditTask = onEditTask,
                                    onQuickAdd = { onQuickAddTaskForDate(epoch) }
                                )
                            }
                        } else {
                            // All Tasks searchable buckets
                            if (allBuckets.today.isNotEmpty()) {
                                item(key = "hdr_today") { BucketHeader("Today", allBuckets.today.size, MaterialTheme.colorScheme.primary) }
                                items(allBuckets.today, key = { "all_t_${it.id}" }) { task ->
                                    TaskRowCard(task = task, showDateBadge = true, today = today, onToggle = onToggleTaskCompleted, onClick = { onEditTask(task) })
                                }
                            }
                            if (allBuckets.upcoming.isNotEmpty()) {
                                item(key = "hdr_upcoming") { BucketHeader("Upcoming", allBuckets.upcoming.size, MaterialTheme.colorScheme.onSurface) }
                                items(allBuckets.upcoming, key = { "all_u_${it.id}" }) { task ->
                                    TaskRowCard(task = task, showDateBadge = true, today = today, onToggle = onToggleTaskCompleted, onClick = { onEditTask(task) })
                                }
                            }
                            if (allBuckets.anytime.isNotEmpty()) {
                                item(key = "hdr_anytime") { BucketHeader("Anytime", allBuckets.anytime.size, MaterialTheme.colorScheme.onSurfaceVariant) }
                                items(allBuckets.anytime, key = { "all_a_${it.id}" }) { task ->
                                    TaskRowCard(task = task, showDateBadge = false, today = today, onToggle = onToggleTaskCompleted, onClick = { onEditTask(task) })
                                }
                            }
                            if (allBuckets.completed.isNotEmpty()) {
                                item(key = "hdr_completed") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { allTasksCompletedExpanded = !allTasksCompletedExpanded }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Completed (${allBuckets.completed.size})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Icon(
                                            imageVector = if (allTasksCompletedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (allTasksCompletedExpanded) {
                                    items(allBuckets.completed, key = { "all_c_${it.id}" }) { task ->
                                        TaskRowCard(task = task, showDateBadge = true, today = today, onToggle = onToggleTaskCompleted, onClick = { onEditTask(task) })
                                    }
                                }
                            }
                            if (allBuckets.today.isEmpty() && allBuckets.upcoming.isEmpty() && allBuckets.anytime.isEmpty() && allBuckets.completed.isEmpty()) {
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
    completedExpanded: Boolean,
    onToggleCompletedExpanded: () -> Unit,
    onToggleTask: (Long) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onQuickAdd: () -> Unit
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

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        TaskRowCard(
                            task = task,
                            showDateBadge = false,
                            today = section.date,
                            onToggle = onToggleTask,
                            onClick = { onEditTask(task) }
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

                // Collapsible Completed section
                if (section.completedTasks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleCompletedExpanded)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Completed (${section.completedTasks.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (completedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (completedExpanded) {
                        section.completedTasks.forEach { task ->
                            TaskRowCard(
                                task = task,
                                showDateBadge = false,
                                today = section.date,
                                onToggle = onToggleTask,
                                onClick = { onEditTask(task) }
                            )
                        }
                    }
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
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainer.copy(alpha = if (task.isCompleted) 0.5f else 0.92f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("task_row_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
                        .clip(CircleShape)
                        .background(if (task.isCompleted) scheme.primary else Color.Transparent)
                        .border(
                            width = 2.dp,
                            color = when {
                                task.isCompleted -> scheme.primary
                                task.isPriority -> scheme.error
                                else -> scheme.outline
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.isCompleted) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(14.dp))
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.isCompleted) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    if (showDateBadge) {
                        task.dueLocalDate()?.let { due ->
                            add(if (due == today) "Today" else PlanAndTasksDomain.formatShortDate(due))
                        }
                    }
                    task.formattedDueTime()?.let { add(it) }
                    if (task.notes.isNotBlank()) add(task.notes)
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showDateBadge && task.dueEpochDay != null && task.dueEpochDay < today.toEpochDay() && !task.isCompleted) scheme.error else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
