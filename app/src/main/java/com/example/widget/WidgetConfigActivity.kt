package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.HabitWithLogs
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferences
import com.example.di.AppContainer
import com.example.ui.components.IconRegistry
import com.example.ui.theme.HabitGridTheme
import com.example.ui.theme.LocalHighContrast
import kotlinx.coroutines.launch
import java.time.LocalDate

class WidgetConfigActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val container = AppContainer.get(this)
        val widgetKind = WidgetRefreshHelper.widgetKindFor(this, appWidgetId)
        val defaultStackVariant = if (widgetKind == WidgetKind.TODAY_TASKS_STACK) {
            TodayStackVariant.TASKS
        } else {
            TodayStackVariant.HABITS
        }

        setContent {
            val prefs by container.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            var habitsWithLogs by remember { mutableStateOf<List<HabitWithLogs>>(emptyList()) }
            var todayTasks by remember { mutableStateOf<List<TaskEntity>>(emptyList()) }
            var progressSummary by remember { mutableStateOf(TodayProgressSummary(0, 0, 0, 0)) }
            var heatmapData by remember {
                mutableStateOf(
                    ExpressiveHeatmapData(
                        title = "All Habits",
                        subtitle = "Last 8 weeks",
                        activeDaysLast31 = 0,
                        totalDaysWindow = 31,
                        accentArgb = null,
                        intensityByIndex = IntArray(56)
                    )
                )
            }
            var loaded by remember { mutableStateOf(false) }
            var isEditingExisting by remember { mutableStateOf(false) }
            var config by remember { mutableStateOf(WidgetConfig(habitId = -1L)) }
            var previewCompactFiveRow by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val today = remember { LocalDate.now() }

            LaunchedEffect(Unit) {
                runCatching {
                    container.habitRepository.seedInitialDataIfNeeded()
                    val dao = container.database.habitDao()
                    val activeHabits = WidgetDataLoader.loadVisibleActiveHabitsWithLogs(dao)
                    habitsWithLogs = activeHabits
                    todayTasks = WidgetDataLoader.loadTodayDueTasks(dao, today)
                    progressSummary = WidgetDataLoader.loadTodayProgressSummary(dao, prefs, today)

                    val existing = container.preferencesRepository.getWidgetConfig(appWidgetId)
                    isEditingExisting = existing != null
                    val validExistingHabitId = existing?.habitId?.takeIf { id ->
                        activeHabits.any { it.habit.id == id }
                    }
                    val validTargetId = existing?.targetHabitId?.takeIf { id ->
                        activeHabits.any { it.habit.id == id }
                    }
                    val initialHabitId = validExistingHabitId ?: activeHabits.firstOrNull()?.habit?.id ?: -1L
                    config = if (existing != null) {
                        existing.copy(
                            habitId = initialHabitId,
                            targetHabitId = if (widgetKind == WidgetKind.CONTRIBUTION_HEATMAP) {
                                validTargetId
                            } else {
                                initialHabitId.takeIf { it > 0L }
                            },
                            backgroundStyle = existing.effectiveBackgroundStyle
                        )
                    } else {
                        WidgetConfig(
                            habitId = initialHabitId,
                            targetHabitId = if (widgetKind == WidgetKind.CONTRIBUTION_HEATMAP) {
                                null
                            } else {
                                initialHabitId.takeIf { it > 0L }
                            },
                            stackVariant = if (widgetKind.supportsStackVariant) defaultStackVariant else null
                        )
                    }
                    if (widgetKind == WidgetKind.CONTRIBUTION_HEATMAP) {
                        heatmapData = WidgetDataLoader.loadExpressiveHeatmapData(
                            dao = dao,
                            targetHabitId = config.resolvedHeatmapHabitId(),
                            today = today
                        )
                    }
                }
                loaded = true
            }

            LaunchedEffect(config.targetHabitId, loaded) {
                if (loaded && widgetKind == WidgetKind.CONTRIBUTION_HEATMAP) {
                    heatmapData = WidgetDataLoader.loadExpressiveHeatmapData(
                        dao = container.database.habitDao(),
                        targetHabitId = config.resolvedHeatmapHabitId(),
                        today = today
                    )
                }
            }

            HabitGridTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.useDynamicColor,
                seedPalette = prefs.seedPalette,
                highContrast = prefs.highContrastEnabled
            ) {
                val context = LocalContext.current
                val view = LocalView.current
                val highContrast = LocalHighContrast.current

                val resolvedWidgetColors = remember(prefs, config.backgroundStyle) {
                    WidgetThemeResolver.resolve(
                        context = context,
                        preferences = prefs,
                        backgroundStyle = config.effectiveBackgroundStyle
                    )
                }

                val selectedHabitWithLogs = remember(habitsWithLogs, config.habitId) {
                    habitsWithLogs.firstOrNull { it.habit.id == config.habitId }
                }

                val canSave = when (widgetKind) {
                    WidgetKind.HABIT_FOCUS,
                    WidgetKind.SINGLE_HABIT_GITHUB_HEATMAP -> habitsWithLogs.isNotEmpty() && config.habitId > 0L
                    WidgetKind.TODAY_PROGRESS,
                    WidgetKind.CONTRIBUTION_HEATMAP,
                    WidgetKind.TODAY_HABITS_STACK,
                    WidgetKind.TODAY_TASKS_STACK -> true
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = widgetKind.displayTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = widgetKind.defaultSizeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { finish() },
                                    modifier = Modifier.testTag("widget_config_cancel")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Cancel"
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    },
                    bottomBar = {
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            tonalElevation = 2.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (!canSave) return@Button
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                        scope.launch {
                                            runCatching {
                                                container.preferencesRepository.setWidgetConfig(
                                                    appWidgetId,
                                                    config.copy(backgroundStyle = config.effectiveBackgroundStyle)
                                                )
                                                WidgetRefreshHelper.updateWidgetById(context, appWidgetId)
                                            }
                                            setResult(
                                                RESULT_OK,
                                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                            )
                                            finish()
                                        }
                                    },
                                    enabled = canSave && loaded,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("widget_config_save")
                                ) {
                                    Text(
                                        text = if (isEditingExisting) "Save Changes" else "Add Widget",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            WidgetLivePreviewStage(
                                widgetKind = widgetKind,
                                colors = resolvedWidgetColors,
                                config = config,
                                selectedHabitWithLogs = selectedHabitWithLogs,
                                allHabitsWithLogs = habitsWithLogs,
                                todayTasks = todayTasks,
                                progressSummary = progressSummary,
                                heatmapData = heatmapData,
                                tasksFeatureEnabled = prefs.tasksFeatureEnabled,
                                today = today,
                                weekStartDay = prefs.weekStartDay.dayOfWeek,
                                previewCompactFiveRow = previewCompactFiveRow
                            )
                        }

                        // Grid size preview toggle for the resizable Single-Habit GitHub Heatmap widget
                        if (widgetKind == WidgetKind.SINGLE_HABIT_GITHUB_HEATMAP) {
                            item {
                                ConfigSectionCard(title = "Preview Size") {
                                    SingleChoiceSegmentedButtonRow(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        SegmentedButton(
                                            selected = previewCompactFiveRow,
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                previewCompactFiveRow = true
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                            modifier = Modifier.testTag("widget_preview_compact_4x2")
                                        ) {
                                            Text("Compact 4×2", maxLines = 1)
                                        }
                                        SegmentedButton(
                                            selected = !previewCompactFiveRow,
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                previewCompactFiveRow = false
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                            modifier = Modifier.testTag("widget_preview_full_4x3")
                                        ) {
                                            Text("Full 4×3", maxLines = 1)
                                        }
                                    }
                                    Text(
                                        text = "Resize the widget on your home screen anytime to switch between 5-row compact and full 7-row views.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Today Stack variant switcher (Habits / Tasks)
                        if (widgetKind.supportsStackVariant) {
                            item {
                                val currentVariant = config.resolvedStackVariant(defaultStackVariant)
                                ConfigSectionCard(title = "Show on Widget") {
                                    SingleChoiceSegmentedButtonRow(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        TodayStackVariant.entries.forEachIndexed { index, variant ->
                                            SegmentedButton(
                                                selected = currentVariant == variant,
                                                onClick = {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    config = config.copy(stackVariant = variant)
                                                },
                                                shape = SegmentedButtonDefaults.itemShape(
                                                    index = index,
                                                    count = TodayStackVariant.entries.size
                                                ),
                                                modifier = Modifier.testTag("widget_variant_${variant.name.lowercase()}")
                                            ) {
                                                Text(
                                                    text = variant.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    if (currentVariant == TodayStackVariant.TASKS && !prefs.tasksFeatureEnabled) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Tasks is turned off in Settings. This widget will show a shortcut to re-enable it.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Theme Style selector (Match App Theme / Light / Dark / Translucent)
                        item {
                            val styles = WidgetBackgroundStyle.selectableEntries
                            ConfigSectionCard(title = "Theme Style") {
                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    styles.forEachIndexed { index, style ->
                                        SegmentedButton(
                                            selected = config.effectiveBackgroundStyle == style,
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                config = config.copy(backgroundStyle = style)
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = styles.size
                                            ),
                                            modifier = Modifier.testTag("widget_style_${style.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = if (style == WidgetBackgroundStyle.MATCH_APP_THEME) "App" else style.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Automatically follows your active HabitGrid palette and high-contrast mode.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Habit picker (Habit Focus requires 1 habit; Contribution Heatmap allows All Habits)
                        if (widgetKind.supportsHabitPicker) {
                            item {
                                ConfigSectionCard(
                                    title = if (widgetKind.supportsAllHabitsOption) {
                                        "Heatmap Source"
                                    } else {
                                        "Choose Habit"
                                    }
                                ) {
                                    if (widgetKind.supportsAllHabitsOption) {
                                        val isAllSelected = config.resolvedHeatmapHabitId() == null
                                        HabitPickerOptionRow(
                                            label = "All Habits",
                                            subtitle = "Combined daily consistency",
                                            icon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AllInclusive,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            },
                                            selected = isAllSelected,
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                config = config.copy(targetHabitId = null)
                                            },
                                            modifier = Modifier.testTag("widget_pick_all_habits")
                                        )
                                        if (habitsWithLogs.isNotEmpty()) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(
                                                    alpha = if (highContrast) 1f else 0.45f
                                                )
                                            )
                                        }
                                    }

                                    if (habitsWithLogs.isEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.GridView,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Create an active habit in HabitGrid first.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        habitsWithLogs.forEachIndexed { idx, hwl ->
                                            val habit = hwl.habit
                                            val selected = if (widgetKind.supportsAllHabitsOption) {
                                                config.resolvedHeatmapHabitId() == habit.id
                                            } else {
                                                config.habitId == habit.id
                                            }
                                            val accent = Color(habit.colorArgb)
                                            HabitPickerOptionRow(
                                                label = habit.name,
                                                subtitle = habit.trackingType.name.lowercase()
                                                    .replaceFirstChar { it.uppercase() },
                                                icon = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(accent.copy(alpha = 0.16f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = IconRegistry.iconFor(habit.iconKey),
                                                            contentDescription = null,
                                                            tint = accent,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                },
                                                selected = selected,
                                                onClick = {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    config = if (widgetKind.supportsAllHabitsOption) {
                                                        config.copy(targetHabitId = habit.id)
                                                    } else {
                                                        config.copy(habitId = habit.id, targetHabitId = habit.id)
                                                    }
                                                },
                                                modifier = Modifier.testTag("widget_pick_habit_${habit.id}")
                                            )
                                            if (idx < habitsWithLogs.lastIndex) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                                                        alpha = if (highContrast) 1f else 0.35f
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Private Vault habits and tasks are always excluded from widgets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun HabitPickerOptionRow(
    label: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
