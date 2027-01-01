package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import android.Manifest
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VolumeUp
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.OutlinedButton
import com.example.BuildConfig
import com.example.data.local.AppLockTimeout
import com.example.data.local.WeekStartDay
import com.example.notifications.StreakExpiryNotifications
import com.example.security.AppLockManager
import com.example.security.AuthAvailability
import com.example.security.findFragmentActivity
import com.example.tile.TileConfigActivity
import com.example.ui.AiInsightUiState
import com.example.widget.HabitWidgetReceiver
import com.example.widget.WidgetConfigActivity
import com.example.widget.WidgetKind
import com.example.widget.WidgetRefreshHelper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SeedPalette
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.ui.components.AdvancedHapticsCard
import com.example.ui.components.AiSettingsSection
import com.example.ui.components.HapticSettingsCallbacks
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class AlertSettingsCallbacks(
    val onHabitStyleChange: (String) -> Unit = {},
    val onExpiryStyleChange: (String) -> Unit = {},
    val onExpiryLeadMinutesChange: (Int) -> Unit = {},
    val onTaskStyleChange: (String) -> Unit = {},
    val onRingInSilentChange: (Boolean) -> Unit = {},
    val onVibrateWithAlarmChange: (Boolean) -> Unit = {},
    val onAlarmThemeChange: (String) -> Unit = {},
    val onShowStreakChange: (Boolean) -> Unit = {},
    val onShowCoinProgressChange: (Boolean) -> Unit = {},
    val onShowAmbientGlowChange: (Boolean) -> Unit = {},
    val onRemindLaterMinutesChange: (Int) -> Unit = {},
    val onSnoozeMinutesChange: (Int) -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onSeedPaletteChange: (SeedPalette) -> Unit,
    onHighContrastChange: (Boolean) -> Unit,
    onWeekStartDayChange: (WeekStartDay) -> Unit,
    onExpiryNotificationsChange: (Boolean) -> Unit,
    onCelebrationSoundChange: (Boolean) -> Unit,
    onConfettiChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onAiLocalOnlyChange: (Boolean) -> Unit,
    onAiDailyTokenLimitChange: (Int) -> Unit,
    onAiMonthlyTokenLimitChange: (Int) -> Unit,
    onAiRpmLimitChange: (Int) -> Unit,
    onResetAiUsageCounters: () -> Unit,
    onOpenTransferScreen: () -> Unit,
    onExportJsonProvider: suspend () -> String,
    onImportJson: (String) -> Unit,
    onClearSampleData: () -> Unit,
    onResetAllData: () -> Unit,
    onMessage: (String) -> Unit,
    onVacationModeChange: (Boolean) -> Unit = {},
    aiState: AiInsightUiState = AiInsightUiState(),
    onSelectAiModel: (modelId: String, displayName: String) -> Unit = { _, _ -> },
    onRefreshAiModels: () -> Unit = {},
    onTestAiModel: (modelId: String) -> Unit = {},
    onAppLockEnabledChange: (Boolean) -> Unit = {},
    onAppLockTimeoutChange: (AppLockTimeout) -> Unit = {},
    onHideRecentsPreviewChange: (Boolean) -> Unit = {},
    onReplayWelcomeTour: () -> Unit = {},
    onSubtleMotivationChange: (Boolean) -> Unit = {},
    onTasksFeatureEnabledChange: (Boolean) -> Unit = {},
    onAssistantShortcutsEnabledChange: (Boolean) -> Unit = {},
    onOpenPrivateVault: () -> Unit = {},
    alertCallbacks: AlertSettingsCallbacks = AlertSettingsCallbacks(),
    onGroupByTimeOfDayChange: (Boolean) -> Unit = {},
    onAutoAssignTimeOfDay: () -> Unit = {},
    hapticCallbacks: HapticSettingsCallbacks = HapticSettingsCallbacks(onEnabledChange = onHapticsChange)
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val highContrast = LocalHighContrast.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (highContrast) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_mark),
                        contentDescription = "HabitGrid icon",
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = "Appearance & Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Themes, layout & preferences",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_sheet_close")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close settings")
                }
            }

            SettingsContentSections(
                preferences = preferences,
                onThemeModeChange = onThemeModeChange,
                onDynamicColorChange = onDynamicColorChange,
                onSeedPaletteChange = onSeedPaletteChange,
                onHighContrastChange = onHighContrastChange,
                onWeekStartDayChange = onWeekStartDayChange,
                onExpiryNotificationsChange = onExpiryNotificationsChange,
                onCelebrationSoundChange = onCelebrationSoundChange,
                onConfettiChange = onConfettiChange,
                onHapticsChange = onHapticsChange,
                onSaveApiKey = onSaveApiKey,
                onClearApiKey = onClearApiKey,
                onAiLocalOnlyChange = onAiLocalOnlyChange,
                onAiDailyTokenLimitChange = onAiDailyTokenLimitChange,
                onAiMonthlyTokenLimitChange = onAiMonthlyTokenLimitChange,
                onAiRpmLimitChange = onAiRpmLimitChange,
                onResetAiUsageCounters = onResetAiUsageCounters,
                onOpenTransferScreen = onOpenTransferScreen,
                onExportJsonProvider = onExportJsonProvider,
                onImportJson = onImportJson,
                onClearSampleData = onClearSampleData,
                onResetAllData = onResetAllData,
                onMessage = onMessage,
                onVacationModeChange = onVacationModeChange,
                aiState = aiState,
                onSelectAiModel = onSelectAiModel,
                onRefreshAiModels = onRefreshAiModels,
                onTestAiModel = onTestAiModel,
                onAppLockEnabledChange = onAppLockEnabledChange,
                onAppLockTimeoutChange = onAppLockTimeoutChange,
                onHideRecentsPreviewChange = onHideRecentsPreviewChange,
                onReplayWelcomeTour = onReplayWelcomeTour,
                onSubtleMotivationChange = onSubtleMotivationChange,
                onTasksFeatureEnabledChange = onTasksFeatureEnabledChange,
                onAssistantShortcutsEnabledChange = onAssistantShortcutsEnabledChange,
                onOpenPrivateVault = onOpenPrivateVault,
                alertCallbacks = alertCallbacks,
                onGroupByTimeOfDayChange = onGroupByTimeOfDayChange,
                onAutoAssignTimeOfDay = onAutoAssignTimeOfDay,
                hapticCallbacks = hapticCallbacks
            )
        }
    }
}

@Composable
fun SettingsContentSections(
    preferences: UserPreferences,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onSeedPaletteChange: (SeedPalette) -> Unit,
    onHighContrastChange: (Boolean) -> Unit,
    onWeekStartDayChange: (WeekStartDay) -> Unit,
    onExpiryNotificationsChange: (Boolean) -> Unit,
    onCelebrationSoundChange: (Boolean) -> Unit,
    onConfettiChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onAiLocalOnlyChange: (Boolean) -> Unit,
    onAiDailyTokenLimitChange: (Int) -> Unit,
    onAiMonthlyTokenLimitChange: (Int) -> Unit,
    onAiRpmLimitChange: (Int) -> Unit,
    onResetAiUsageCounters: () -> Unit,
    onOpenTransferScreen: () -> Unit,
    onExportJsonProvider: suspend () -> String,
    onImportJson: (String) -> Unit,
    onClearSampleData: () -> Unit,
    onResetAllData: () -> Unit,
    onMessage: (String) -> Unit,
    onVacationModeChange: (Boolean) -> Unit = {},
    aiState: AiInsightUiState = AiInsightUiState(),
    onSelectAiModel: (modelId: String, displayName: String) -> Unit = { _, _ -> },
    onRefreshAiModels: () -> Unit = {},
    onTestAiModel: (modelId: String) -> Unit = {},
    onAppLockEnabledChange: (Boolean) -> Unit = {},
    onAppLockTimeoutChange: (AppLockTimeout) -> Unit = {},
    onHideRecentsPreviewChange: (Boolean) -> Unit = {},
    onReplayWelcomeTour: () -> Unit = {},
    onSubtleMotivationChange: (Boolean) -> Unit = {},
    onTasksFeatureEnabledChange: (Boolean) -> Unit = {},
    onAssistantShortcutsEnabledChange: (Boolean) -> Unit = {},
    onOpenPrivateVault: () -> Unit = {},
    alertCallbacks: AlertSettingsCallbacks = AlertSettingsCallbacks(),
    onGroupByTimeOfDayChange: (Boolean) -> Unit = {},
    onAutoAssignTimeOfDay: () -> Unit = {},
    hapticCallbacks: HapticSettingsCallbacks = HapticSettingsCallbacks(onEnabledChange = onHapticsChange)
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current

    var showClearSampleDialog by remember { mutableStateOf(false) }
    var showResetAllDialog by remember { mutableStateOf(false) }
    var showNotifRationaleDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onExpiryNotificationsChange(true)
            onMessage("1-hour streak expiry alerts enabled")
        } else {
            onExpiryNotificationsChange(false)
            onMessage("Notification permission denied")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = onExportJsonProvider()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file")
                    }
                }
                result.onSuccess {
                    onMessage("Backup exported successfully")
                }.onFailure { err ->
                    onMessage("Export failed: ${err.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Unable to read selected file")
                    }
                }
                result.onSuccess { rawJson ->
                    onImportJson(rawJson)
                }.onFailure { err ->
                    onMessage("Import failed: ${err.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    val sectionBorder = BorderStroke(
        width = if (highContrast) 1.5.dp else 0.75.dp,
        color = if (highContrast) MaterialTheme.colorScheme.outline
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    )

    // Appearance section
    SettingsSectionLabel("Appearance")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Mode",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = preferences.themeMode == mode,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onThemeModeChange(mode)
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ThemeMode.entries.size
                        ),
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (preferences.themeMode == mode) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(
                color = if (highContrast) MaterialTheme.colorScheme.outlineVariant
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            Spacer(modifier = Modifier.height(12.dp))

            // High Contrast toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onHighContrastChange(!preferences.highContrastEnabled)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Contrast,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "High Contrast",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Stronger borders, text & grid steps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = preferences.highContrastEnabled,
                    onCheckedChange = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onHighContrastChange(it)
                    },
                    modifier = Modifier.testTag("high_contrast_switch")
                )
            }

            if (supportsDynamicColor) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !preferences.highContrastEnabled) {
                            onDynamicColorChange(!preferences.useDynamicColor)
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wallpaper Dynamic Color",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (preferences.highContrastEnabled) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Text(
                            text = if (preferences.highContrastEnabled) {
                                "Disabled while High Contrast is on"
                            } else {
                                "Use Android wallpaper tones"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.useDynamicColor && !preferences.highContrastEnabled,
                        enabled = !preferences.highContrastEnabled,
                        onCheckedChange = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onDynamicColorChange(it)
                        },
                        modifier = Modifier.testTag("dynamic_color_switch")
                    )
                }
            }

            AnimatedVisibility(visible = !supportsDynamicColor || !preferences.useDynamicColor || preferences.highContrastEnabled) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Text(
                        text = "Color Palette",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val palettePairs = SeedPalette.entries.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        palettePairs.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { palette ->
                                    val selected = preferences.seedPalette == palette
                                    val preview = remember(palette, isDark) {
                                        HabitPalettes.swatchPreview(palette, dark = isDark)
                                    }
                                    PaletteSwatchCard(
                                        palette = palette,
                                        primary = preview.primary,
                                        container = preview.container,
                                        tertiary = preview.tertiary,
                                        selected = selected,
                                        highContrast = highContrast,
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            onSeedPaletteChange(palette)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(
                color = if (highContrast) MaterialTheme.colorScheme.outlineVariant
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Optional Time-of-Day Grouping toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onGroupByTimeOfDayChange(!preferences.groupHabitsByTimeOfDay)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Group habits by time of day",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Morning, Afternoon, Evening, Night, Midnight & Anytime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = preferences.groupHabitsByTimeOfDay,
                    onCheckedChange = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onGroupByTimeOfDayChange(it)
                    },
                    modifier = Modifier.testTag("group_time_of_day_switch")
                )
            }

            AnimatedVisibility(visible = preferences.groupHabitsByTimeOfDay) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onAutoAssignTimeOfDay()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("auto_assign_time_of_day_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Auto-assign from reminder times")
                    }
                    Text(
                        text = "Only updates Anytime habits with a reminder set",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }

    // Calendar & Reminders section
    SettingsSectionLabel("Calendar & Reminders")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Week Starts On",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("week_start_segmented_row")
            ) {
                WeekStartDay.entries.forEachIndexed { index, day ->
                    SegmentedButton(
                        selected = preferences.weekStartDay == day,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onWeekStartDayChange(day)
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = WeekStartDay.entries.size
                        ),
                        modifier = Modifier.testTag("week_start_${day.name.lowercase()}")
                    ) {
                        Text(
                            text = day.shortLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (preferences.weekStartDay == day) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingsToggleRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "1-Hour Expiry Warnings",
                subtitle = "Alert before an active streak resets at midnight",
                checked = preferences.expiryNotificationsEnabled,
                onCheckedChange = { enable ->
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    if (!enable) {
                        onExpiryNotificationsChange(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !StreakExpiryNotifications.hasNotificationPermission(context)
                    ) {
                        showNotifRationaleDialog = true
                    } else {
                        onExpiryNotificationsChange(true)
                        onMessage("1-hour streak expiry alerts enabled")
                    }
                },
                testTag = "expiry_notifications_switch"
            )
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsToggleRow(
                icon = Icons.Rounded.Luggage,
                title = "Vacation Mode",
                subtitle = "Freeze all streaks & silence alerts while away",
                checked = preferences.vacationModeEnabled,
                onCheckedChange = { enable ->
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onVacationModeChange(enable)
                },
                testTag = "vacation_mode_switch"
            )
        }
    }

    // Home Screen Widgets section
    SettingsSectionLabel("Home Screen Widgets")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }
        val placedWidgets = remember(context, preferences) {
            WidgetRefreshHelper.allPlacedWidgets(context)
        }
        val canPin = remember(appWidgetManager) {
            appWidgetManager?.isRequestPinAppWidgetSupported == true
        }
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (placedWidgets.isEmpty()) "5 Expressive Widgets" else "${placedWidgets.size} active widget${if (placedWidgets.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Long-press your home screen → Widgets → HabitGrid to add any style",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "Habit Focus · Today Progress · Heatmap · Single-Habit · Today Stack",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (placedWidgets.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
                )
                placedWidgets.forEachIndexed { idx, info ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val editIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, info.appWidgetId)
                                }
                                context.startActivity(editIntent)
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("settings_edit_widget_${info.appWidgetId}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${info.kind.shortTitle} #${idx + 1} · Edit theme & habit",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit widget",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canPin) {
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            val provider = ComponentName(context, HabitWidgetReceiver::class.java)
                            val pinned = appWidgetManager?.requestPinAppWidget(provider, null, null) == true
                            if (!pinned) {
                                onMessage("Long-press your home screen to add HabitGrid widgets")
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_pin_widget_button")
                    ) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Widget", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scope.launch {
                            WidgetRefreshHelper.refreshAllWidgets(context)
                            onMessage("Home screen widgets refreshed")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .let { if (canPin) it else it.fillMaxWidth() }
                        .testTag("settings_refresh_widgets_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh Widgets", maxLines = 1)
                }
            }
        }
    }

    // Quick Settings Tile section
    SettingsSectionLabel("Quick Settings Tile")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        val pinnedCount = preferences.quickTileHabitIds.size
        SettingsActionItem(
            icon = Icons.Rounded.GridView,
            title = "Configure Quick Settings Tile",
            subtitle = if (pinnedCount == 0) {
                "Pin up to 3 habits for 1-tap logging from your shade"
            } else {
                "$pinnedCount habit${if (pinnedCount == 1) "" else "s"} pinned · Long-press tile anytime"
            },
            onClick = {
                context.startActivity(Intent(context, TileConfigActivity::class.java))
            },
            modifier = Modifier.testTag("settings_quick_tile_row")
        )
    }

    // Privacy & Security section (App Lock + FLAG_SECURE)
    SettingsSectionLabel("Privacy & Security")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingsToggleRow(
                icon = Icons.Rounded.Lock,
                title = "App Lock",
                subtitle = "Require biometrics or device PIN to open HabitGrid",
                checked = preferences.appLockEnabled,
                onCheckedChange = { enable ->
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    if (!enable) {
                        onAppLockEnabledChange(false)
                    } else {
                        val authContext = context.findFragmentActivity() ?: context
                        when (AppLockManager.checkAvailability(authContext)) {
                            AuthAvailability.Available -> onAppLockEnabledChange(true)
                            AuthAvailability.NoDeviceLock -> onMessage("Set up a screen lock (PIN, pattern, or biometric) in Android Settings first")
                            AuthAvailability.HardwareUnavailable -> onMessage("Biometric or device credential lock isn't available on this device")
                        }
                    }
                },
                testTag = "app_lock_switch"
            )
            AnimatedVisibility(visible = preferences.appLockEnabled) {
                Column(modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                    Text(
                        text = "Lock Timing",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_lock_timeout_row")
                    ) {
                        AppLockTimeout.entries.forEachIndexed { index, timeout ->
                            SegmentedButton(
                                selected = preferences.appLockTimeout == timeout,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onAppLockTimeoutChange(timeout)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AppLockTimeout.entries.size
                                ),
                                modifier = Modifier.testTag("app_lock_timeout_${timeout.name.lowercase()}")
                            ) {
                                Text(timeout.shortLabel, maxLines = 1)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsToggleRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Hide in Recents",
                subtitle = "Mask habit preview in the app switcher (FLAG_SECURE)",
                checked = preferences.hideRecentsPreview,
                onCheckedChange = { hide ->
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onHideRecentsPreviewChange(hide)
                },
                testTag = "hide_recents_switch"
            )
            // Discreet Private Vault entry — completely independent of App Lock
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenPrivateVault)
                    .padding(vertical = 10.dp, horizontal = 2.dp)
                    .testTag("open_private_vault_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Private Vault",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Own lock (fingerprint or custom PIN) · works with App Lock off",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }

    // Celebrations & Feedback section
    SettingsSectionLabel("Celebrations & Feedback")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            SettingsToggleRow(
                icon = Icons.Rounded.Celebration,
                title = "Confetti Effects",
                subtitle = "Visual burst on daily completion & milestones",
                checked = preferences.confettiEnabled,
                onCheckedChange = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onConfettiChange(it)
                },
                testTag = "confetti_switch"
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            SettingsToggleRow(
                icon = Icons.Rounded.VolumeUp,
                title = "Celebration Sound",
                subtitle = "Automatically muted in Vibrate & Silent modes",
                checked = preferences.celebrationSoundEnabled,
                onCheckedChange = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onCelebrationSoundChange(it)
                },
                testTag = "celebration_sound_switch"
            )
        }
    }

    AdvancedHapticsCard(
        settings = preferences.toHapticSettings(),
        callbacks = hapticCallbacks,
        sectionBorder = sectionBorder
    )

    // Features section (Tasks & Assistant / Quick Add toggles)
    SettingsSectionLabel("Features")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Tasks",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (preferences.tasksFeatureEnabled) {
                                "Shows Habits | Tasks floating bar"
                            } else {
                                "Hidden · saved tasks are kept safe"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = preferences.tasksFeatureEnabled,
                    onCheckedChange = onTasksFeatureEnabledChange,
                    modifier = Modifier.testTag("settings_tasks_feature_toggle")
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Assistant & Quick Add",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (preferences.assistantShortcutsEnabled) {
                                "App Actions, Share Sheet & shortcuts on"
                            } else {
                                "Shortcuts & quick-add links paused"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = preferences.assistantShortcutsEnabled,
                    onCheckedChange = onAssistantShortcutsEnabledChange,
                    modifier = Modifier.testTag("settings_assistant_shortcuts_toggle")
                )
            }
        }
    }

    // Notifications & Alarms customization with safe live previews
    com.example.ui.components.NotificationsAndAlarmsSection(
        preferences = preferences,
        onHabitStyleChange = alertCallbacks.onHabitStyleChange,
        onExpiryStyleChange = alertCallbacks.onExpiryStyleChange,
        onExpiryLeadMinutesChange = alertCallbacks.onExpiryLeadMinutesChange,
        onTaskStyleChange = alertCallbacks.onTaskStyleChange,
        onRingInSilentChange = alertCallbacks.onRingInSilentChange,
        onVibrateWithAlarmChange = alertCallbacks.onVibrateWithAlarmChange,
        onAlarmThemeChange = alertCallbacks.onAlarmThemeChange,
        onShowStreakChange = alertCallbacks.onShowStreakChange,
        onShowCoinProgressChange = alertCallbacks.onShowCoinProgressChange,
        onShowAmbientGlowChange = alertCallbacks.onShowAmbientGlowChange,
        onRemindLaterMinutesChange = alertCallbacks.onRemindLaterMinutesChange,
        onSnoozeMinutesChange = alertCallbacks.onSnoozeMinutesChange,
        onMessage = onMessage
    )

    // Optional AI Insights section
    SettingsSectionLabel("AI Insights (Optional)")
    AiSettingsSection(
        preferences = preferences,
        onSaveApiKey = onSaveApiKey,
        onClearApiKey = onClearApiKey,
        onLocalOnlyChange = onAiLocalOnlyChange,
        onDailyTokenLimitChange = onAiDailyTokenLimitChange,
        onMonthlyTokenLimitChange = onAiMonthlyTokenLimitChange,
        onRpmLimitChange = onAiRpmLimitChange,
        onResetUsageCounters = onResetAiUsageCounters,
        aiState = aiState,
        onSelectModel = onSelectAiModel,
        onRefreshModels = onRefreshAiModels,
        onTestModel = onTestAiModel,
        onSubtleMotivationChange = onSubtleMotivationChange
    )

    // Backup & Transfer section
    SettingsSectionLabel("Backup & Transfer")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            SettingsActionItem(
                icon = Icons.Rounded.Share,
                title = "Share & Transfer to Another Device",
                subtitle = "Preview restore (Merge/Replace) & Quick Share",
                onClick = onOpenTransferScreen,
                modifier = Modifier.testTag("open_transfer_row")
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            SettingsActionItem(
                icon = Icons.Rounded.Upload,
                title = "Quick Export (JSON)",
                subtitle = "Save all habits, logs & coins locally",
                onClick = {
                    exportLauncher.launch("habitgrid-backup-${LocalDate.now()}.json")
                },
                modifier = Modifier.testTag("export_backup_row")
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            SettingsActionItem(
                icon = Icons.Rounded.Download,
                title = "Quick Import (JSON)",
                subtitle = "Restore directly from a saved backup file",
                onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                },
                modifier = Modifier.testTag("import_backup_row")
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            SettingsActionItem(
                icon = Icons.Rounded.CleaningServices,
                title = "Clear Sample Data",
                subtitle = "Remove starter habits only",
                onClick = { showClearSampleDialog = true },
                modifier = Modifier.testTag("clear_sample_row")
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            SettingsActionItem(
                icon = Icons.Rounded.DeleteForever,
                title = "Reset All Data",
                subtitle = "Delete every habit and log",
                iconTint = MaterialTheme.colorScheme.error,
                titleColor = MaterialTheme.colorScheme.error,
                onClick = { showResetAllDialog = true },
                modifier = Modifier.testTag("reset_all_row")
            )
        }
    }

    // Replay Welcome Tour
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        SettingsActionItem(
            icon = Icons.Rounded.PlayCircleOutline,
            title = "Replay Welcome Tour",
            subtitle = "Revisit the quick HabitGrid intro & starter templates",
            onClick = onReplayWelcomeTour,
            modifier = Modifier.testTag("replay_welcome_tour_row")
        )
    }

    if (showNotifRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showNotifRationaleDialog = false },
            title = { Text("Enable Streak Alerts?") },
            text = {
                Text("HabitGrid sends a single local alert 1 hour before midnight if an active streak is still incomplete today. Alerts stay 100% offline on this device and cancel automatically once you complete the habit.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotifRationaleDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            runCatching {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }.onFailure {
                                onExpiryNotificationsChange(false)
                                onMessage("Enable notifications in Android Settings")
                                runCatching {
                                    context.startActivity(
                                        Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                    )
                                }
                            }
                        } else {
                            onExpiryNotificationsChange(true)
                        }
                    },
                    modifier = Modifier.testTag("confirm_notif_rationale")
                ) { Text("Allow Alerts") }
            },
            dismissButton = {
                TextButton(onClick = { showNotifRationaleDialog = false }) { Text("Not Now") }
            }
        )
    }

    // Privacy badge
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.6f),
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Offline-First & Private",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "All habits stay on this device. Optional Gemini key stays encrypted locally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }

    // Centered About / Credits footer
    val appVersionLabel = remember(context) {
        val raw = runCatching {
            BuildConfig.VERSION_NAME
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "1.0"
        if (raw.startsWith("v", ignoreCase = true)) raw else "v$raw"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 24.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_brand_mark),
                contentDescription = "HabitGrid icon",
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
            )
            Text(
                text = "Built with \u2764\uFE0F in India",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = "Fully Open Source",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Made by @nobrocoding",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/nobrocoding/HabitGrid"))
                        )
                    }
                }
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(
                width = if (highContrast) 1.5.dp else 1.dp,
                color = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Text(
                text = appVersionLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }

    if (showClearSampleDialog) {
        AlertDialog(
            onDismissRequest = { showClearSampleDialog = false },
            title = { Text("Clear Sample Data?") },
            text = { Text("Removes Read 20 Pages, Workout, and Drink Water starter habits while keeping any custom habits you created.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearSampleDialog = false
                        onClearSampleData()
                    },
                    modifier = Modifier.testTag("confirm_clear_sample")
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearSampleDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetAllDialog) {
        AlertDialog(
            onDismissRequest = { showResetAllDialog = false },
            title = { Text("Reset All Data?") },
            text = { Text("This permanently erases every habit and completion log. Consider exporting a JSON backup first.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetAllDialog = false
                        onResetAllData()
                    },
                    modifier = Modifier.testTag("confirm_reset_all")
                ) { Text("Reset Everything", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PaletteSwatchCard(
    palette: SeedPalette,
    primary: Color,
    container: Color,
    tertiary: Color,
    selected: Boolean,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 2.dp else if (highContrast) 1.25.dp else 0.75.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else if (highContrast) MaterialTheme.colorScheme.outline
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("palette_${palette.key}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Clean, evenly spaced 3-circle tonal swatch preview (visible on both selected and unselected cards)
                val dotBorderColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.28f)
                } else if (highContrast) {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(primary)
                            .border(1.dp, dotBorderColor, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(container)
                            .border(1.dp, dotBorderColor, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(tertiary)
                            .border(1.dp, dotBorderColor, CircleShape)
                    )
                }
                if (selected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected palette",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = palette.label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = palette.description,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f)
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
    )
}

@Composable
private fun SettingsActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    titleColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
