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
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Widgets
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.HabitWithLogs
import com.example.data.local.SeedPalette
import com.example.data.local.ThemeMode
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.di.AppContainer
import com.example.domain.StreakCalculator
import com.example.ui.components.IconRegistry
import com.example.ui.theme.HabitGridTheme
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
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

        setContent {
            val prefs by container.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            var habitsWithLogs by remember { mutableStateOf<List<HabitWithLogs>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }
            var isEditingExisting by remember { mutableStateOf(false) }
            var config by remember { mutableStateOf(WidgetConfig(habitId = -1L)) }
            var previewSize by remember { mutableStateOf(WidgetPreviewSize.WIDE) }
            val scope = rememberCoroutineScope()
            val today = remember { LocalDate.now() }

            LaunchedEffect(Unit) {
                container.habitRepository.seedInitialDataIfNeeded()
                val activeHabits = container.habitRepository.getAllHabits()
                    .filter { !it.isArchived && !it.isHidden }
                    .mapNotNull { container.habitRepository.getHabitWithLogs(it.id) }
                habitsWithLogs = activeHabits

                val existing = container.preferencesRepository.getWidgetConfig(appWidgetId)
                isEditingExisting = existing != null
                val validExistingHabitId = existing?.habitId?.takeIf { id ->
                    activeHabits.any { it.habit.id == id }
                }
                val initialHabitId = validExistingHabitId ?: activeHabits.firstOrNull()?.habit?.id ?: -1L
                config = if (existing != null) {
                    existing.copy(habitId = initialHabitId)
                } else {
                    WidgetConfig(habitId = initialHabitId)
                }
                loaded = true
            }

            HabitGridTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.useDynamicColor,
                seedPalette = prefs.seedPalette,
                highContrast = prefs.highContrastEnabled
            ) {
                val systemDark = isSystemInDarkTheme()
                val isDark = LocalIsDarkTheme.current
                val highContrast = LocalHighContrast.current
                val view = LocalView.current
                val context = LocalContext.current
                val activeScheme = MaterialTheme.colorScheme

                val resolvedWidgetColors = remember(activeScheme, isDark, highContrast, config.backgroundStyle, systemDark) {
                    WidgetThemeResolver.fromColorScheme(
                        scheme = activeScheme,
                        isDark = isDark,
                        highContrast = highContrast,
                        backgroundStyle = config.backgroundStyle
                    )
                }

                val selectedHabitWithLogs = remember(habitsWithLogs, config.habitId) {
                    habitsWithLogs.firstOrNull { it.habit.id == config.habitId }
                }

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.surface,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = if (isEditingExisting) "Customize Widget" else "Add Habit Widget",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { finish() },
                                    modifier = Modifier.testTag("widget_config_close")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        if (habitsWithLogs.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 2.dp,
                                border = if (highContrast) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                } else null
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (config.habitId <= 0L) return@Button
                                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            scope.launch {
                                                container.preferencesRepository.setWidgetConfig(appWidgetId, config)
                                                val manager = GlanceAppWidgetManager(context)
                                                runCatching {
                                                    val glanceId = manager.getGlanceIdBy(appWidgetId)
                                                    HabitHeatmapWidget().update(context, glanceId)
                                                }
                                                WidgetMidnightScheduler.scheduleNextMidnight(context)
                                                val resultValue = Intent().apply {
                                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                                }
                                                setResult(RESULT_OK, resultValue)
                                                finish()
                                            }
                                        },
                                        enabled = config.habitId > 0L,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("widget_config_save")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Widgets,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isEditingExisting) "Save Widget" else "Place Widget",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    if (loaded && habitsWithLogs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Widgets,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "No Active Habits",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Create an active habit in HabitGrid first, then add this widget to track it.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            // Pinned live widget preview at the top
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                WidgetLivePreviewStage(
                                    habitWithLogs = selectedHabitWithLogs,
                                    config = config,
                                    colors = resolvedWidgetColors,
                                    previewSize = previewSize,
                                    onPreviewSizeChange = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        previewSize = it
                                    },
                                    weekStartDay = prefs.weekStartDay.dayOfWeek,
                                    today = today
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // 1. Layout Preset Picker
                                item {
                                    ConfigSectionCard(title = "Layout Preset") {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                PresetCard(
                                                    preset = WidgetPreset.GRID_ONLY,
                                                    selected = config.preset == WidgetPreset.GRID_ONLY,
                                                    icon = Icons.Rounded.GridView,
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        config = config.applyPreset(WidgetPreset.GRID_ONLY)
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                PresetCard(
                                                    preset = WidgetPreset.GRID_NAME,
                                                    selected = config.preset == WidgetPreset.GRID_NAME,
                                                    icon = Icons.Rounded.Title,
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        config = config.applyPreset(WidgetPreset.GRID_NAME)
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                PresetCard(
                                                    preset = WidgetPreset.GRID_STREAK,
                                                    selected = config.preset == WidgetPreset.GRID_STREAK,
                                                    icon = Icons.Rounded.LocalFireDepartment,
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        config = config.applyPreset(WidgetPreset.GRID_STREAK)
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                PresetCard(
                                                    preset = WidgetPreset.FULL_CARD,
                                                    selected = config.preset == WidgetPreset.FULL_CARD,
                                                    icon = Icons.Rounded.Apps,
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        config = config.applyPreset(WidgetPreset.FULL_CARD)
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }

                                // 2. Select Habit
                                item {
                                    ConfigSectionCard(title = "Select Habit") {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            habitsWithLogs.forEach { hwl ->
                                                val habit = hwl.habit
                                                val logsMap = remember(hwl.logs) {
                                                    StreakCalculator.logEntitiesByEpochDay(hwl.logs)
                                                }
                                                val streak = remember(habit, logsMap, today) {
                                                    StreakCalculator.calculateCurrentStreakFromLogs(habit, logsMap, today)
                                                }
                                                HabitPickerRow(
                                                    habitWithLogs = hwl,
                                                    streak = streak,
                                                    selected = habit.id == config.habitId,
                                                    highContrast = highContrast,
                                                    isDark = isDark,
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        config = config.copy(habitId = habit.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // 3. Visible Element Toggles
                                item {
                                    ConfigSectionCard(title = "Visible Elements") {
                                        Column {
                                            ConfigToggleRow(
                                                title = "Habit Name",
                                                subtitle = "Show the title at the top of the card",
                                                checked = config.showName,
                                                tag = "widget_toggle_name",
                                                onCheckedChange = {
                                                    config = config.copy(showName = it).withSyncedPreset()
                                                }
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                            ConfigToggleRow(
                                                title = "Habit Icon",
                                                subtitle = "Show the tinted circular icon badge",
                                                checked = config.showIcon,
                                                tag = "widget_toggle_icon",
                                                onCheckedChange = {
                                                    config = config.copy(showIcon = it).withSyncedPreset()
                                                }
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                            ConfigToggleRow(
                                                title = "Current Streak",
                                                subtitle = "Display the flame badge (e.g. 13d)",
                                                checked = config.showStreak,
                                                tag = "widget_toggle_streak",
                                                onCheckedChange = {
                                                    config = config.copy(showStreak = it).withSyncedPreset()
                                                }
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                            ConfigToggleRow(
                                                title = "Quick-Log Button",
                                                subtitle = "Complete or increment today from home screen",
                                                checked = config.showQuickLog,
                                                tag = "widget_toggle_quick_log",
                                                onCheckedChange = {
                                                    config = config.copy(showQuickLog = it).withSyncedPreset()
                                                }
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                            ConfigToggleRow(
                                                title = "Today Outline",
                                                subtitle = "Highlight today's tile with a crisp ring",
                                                checked = config.showTodayOutline,
                                                tag = "widget_toggle_today_outline",
                                                onCheckedChange = {
                                                    config = config.copy(showTodayOutline = it)
                                                }
                                            )
                                        }
                                    }
                                }

                                // 4. Grid Range / Density
                                item {
                                    ConfigSectionCard(title = "Grid Range & Density") {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                                WidgetGridRange.entries.forEachIndexed { index, range ->
                                                    SegmentedButton(
                                                        selected = config.gridRange == range,
                                                        onClick = {
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            config = config.copy(gridRange = range)
                                                        },
                                                        shape = SegmentedButtonDefaults.itemShape(
                                                            index = index,
                                                            count = WidgetGridRange.entries.size
                                                        ),
                                                        modifier = Modifier.testTag("widget_range_${range.name.lowercase()}")
                                                    ) {
                                                        Text(range.label)
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (config.gridRange == WidgetGridRange.AUTO) {
                                                    "Auto-fits evenly rounded square tiles as you resize the widget."
                                                } else {
                                                    "Always shows the last ${config.gridRange.weekCount} weeks scaled to fit."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                // 5. Appearance & Background (synced with active app theme)
                                item {
                                    ConfigSectionCard(title = "Appearance & Background") {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.BlurOn,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Card Style",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }

                                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                                WidgetBackgroundStyle.entries.forEachIndexed { index, style ->
                                                    SegmentedButton(
                                                        selected = config.backgroundStyle == style,
                                                        onClick = {
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            config = config.copy(backgroundStyle = style)
                                                        },
                                                        shape = SegmentedButtonDefaults.itemShape(
                                                            index = index,
                                                            count = WidgetBackgroundStyle.entries.size
                                                        ),
                                                        modifier = Modifier.testTag("widget_bg_${style.name.lowercase()}")
                                                    ) {
                                                        Text(style.label)
                                                    }
                                                }
                                            }

                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Palette,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "App Theme (${prefs.seedPalette.label} · ${prefs.themeMode.label})",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }

                                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                                ThemeMode.entries.forEachIndexed { index, mode ->
                                                    SegmentedButton(
                                                        selected = prefs.themeMode == mode,
                                                        onClick = {
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            scope.launch { container.preferencesRepository.setThemeMode(mode) }
                                                        },
                                                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                                                        modifier = Modifier.testTag("widget_theme_mode_${mode.name.lowercase()}")
                                                    ) {
                                                        Text(mode.label)
                                                    }
                                                }
                                            }

                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                contentPadding = PaddingValues(vertical = 2.dp)
                                            ) {
                                                items(SeedPalette.entries) { palette ->
                                                    val swatch = HabitPalettes.seedSwatch(palette)
                                                    val selected = prefs.seedPalette == palette
                                                    Box(
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(CircleShape)
                                                            .background(swatch.copy(alpha = if (selected) 0.18f else 0.08f))
                                                            .clickable {
                                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                                scope.launch {
                                                                    container.preferencesRepository.setSeedPalette(palette)
                                                                }
                                                            }
                                                            .testTag("widget_palette_${palette.key}"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = swatch,
                                                            border = if (selected) {
                                                                BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface)
                                                            } else null,
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            if (selected) {
                                                                Box(contentAlignment = Alignment.Center) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Check,
                                                                        contentDescription = palette.label,
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(16.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        scope.launch {
                                                            container.preferencesRepository.setHighContrastEnabled(!prefs.highContrastEnabled)
                                                        }
                                                    }
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Contrast,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Column {
                                                        Text(
                                                            text = "High Contrast",
                                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "Stronger borders & grid steps on widgets & app",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Switch(
                                                    checked = prefs.highContrastEnabled,
                                                    onCheckedChange = {
                                                        scope.launch {
                                                            container.preferencesRepository.setHighContrastEnabled(it)
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("widget_toggle_high_contrast")
                                                )
                                            }
                                        }
                                    }
                                }

                                item { Spacer(modifier = Modifier.height(16.dp)) }
                            }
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
    val highContrast = LocalHighContrast.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (highContrast) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun PresetCard(
    preset: WidgetPreset,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val border = when {
        selected -> BorderStroke(if (highContrast) 2.dp else 1.5.dp, MaterialTheme.colorScheme.primary)
        highContrast -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        else -> null
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = border,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("widget_preset_${preset.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = fg
                )
                Text(
                    text = preset.description,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
private fun HabitPickerRow(
    habitWithLogs: HabitWithLogs,
    streak: Int,
    selected: Boolean,
    highContrast: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val habit = habitWithLogs.habit
    val accent = Color(habit.colorArgb)
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = when {
            selected -> BorderStroke(if (highContrast) 2.dp else 1.5.dp, MaterialTheme.colorScheme.primary)
            highContrast -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            else -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("widget_pick_habit_${habit.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.24f else 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = IconRegistry.iconFor(habit.iconKey),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                val goalText = if (habit.trackingType == TrackingType.BINARY) {
                    "Yes / No daily"
                } else {
                    "Goal: ${com.example.domain.UnitCatalog.formatAmount(habit.effectiveDailyTarget(), habit.unit, maxChars = 14)}"
                }
                Text(
                    text = goalText,
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(coinTokens.container.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = coinTokens.accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${streak}d",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = coinTokens.onContainer
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
