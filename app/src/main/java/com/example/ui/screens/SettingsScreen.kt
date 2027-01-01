package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLockTimeout
import com.example.data.local.SeedPalette
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.WeekStartDay
import com.example.ui.AiInsightUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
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
    alertCallbacks: com.example.ui.screens.AlertSettingsCallbacks = com.example.ui.screens.AlertSettingsCallbacks(),
    onGroupByTimeOfDayChange: (Boolean) -> Unit = {},
    onAutoAssignTimeOfDay: () -> Unit = {},
    hapticCallbacks: com.example.ui.components.HapticSettingsCallbacks = com.example.ui.components.HapticSettingsCallbacks(
        onEnabledChange = onHapticsChange
    )
) {
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Appearance & Settings",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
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
    com.example.ui.components.StatusBarProgressiveBlurScrim(
        backdrop = null,
        featherTail = 12.dp,
        modifier = Modifier.align(Alignment.TopCenter)
    )
    }
}
