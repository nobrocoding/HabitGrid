package com.example

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.example.haptics.HapticsEngine
import com.example.haptics.LocalHapticSettings
import kotlin.math.abs
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.di.AppContainer
import com.example.domain.ExpiredStreakInfo
import com.example.domain.MotivationEngine
import com.example.notifications.HabitReminderScheduler
import com.example.notifications.StreakExpiryNotifications
import com.example.ui.HabitViewModel
import com.example.ui.components.CelebrationFeedback
import com.example.ui.components.ConfettiOverlay
import com.example.ui.components.ExceptionsSheet
import com.example.ui.screens.BackupTransferScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HabitDetailScreen
import com.example.ui.screens.HabitDetailSheet
import com.example.ui.screens.HabitEditorSheet
import com.example.ui.screens.ReviveStreakDialog
import com.example.ui.screens.ReviveWalletSheet
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.security.AppLockManager
import com.example.security.AppLockOverlay
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clipToBounds
import com.example.data.local.TaskEntity
import com.example.navigation.AppActionRouter
import com.example.navigation.AppActionTarget
import com.example.navigation.AppIntegrationManager
import com.example.ui.components.AppTab
import com.example.ui.components.FloatingBottomNavigationOverlay
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.liquidGlassSource
import com.example.ui.components.rememberLiquidGlassBackdrop
import com.example.ui.screens.PrivateVaultScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WelcomeTourScreen
import com.example.ui.theme.HabitGridTheme
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MotionTokens
import com.example.widget.WidgetMidnightScheduler
import java.time.LocalDate
import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data class HabitDetailRoute(val habitId: Long)

@Serializable
data object SettingsRoute

@Serializable
data object BackupTransferRoute

@Serializable
data object StatsRoute

@Serializable
data object PrivateVaultRoute

class MainActivity : FragmentActivity() {

    private val viewModel: HabitViewModel by viewModels {
        val container = AppContainer.get(applicationContext)
        HabitViewModel.Factory(
            repository = container.habitRepository,
            preferencesRepository = container.preferencesRepository
        )
    }

    private data class DeepLinkRequest(val habitId: Long, val openAsSheet: Boolean, val nonce: Long)
    private data class PendingAppAction(val target: AppActionTarget, val nonce: Long)
    private val pendingDeepLink = MutableStateFlow<DeepLinkRequest?>(null)
    private val pendingAppAction = MutableStateFlow<PendingAppAction?>(null)
    private val foregroundEpoch = MutableStateFlow(0L)
    private val vaultLockSignal = MutableStateFlow(0L)
    private var lastBackgroundedElapsedMs: Long = 0L
    private var isColdStartLockPending: Boolean = true

    override fun onStart() {
        super.onStart()
        if (lastBackgroundedElapsedMs > 0L) {
            foregroundEpoch.value = SystemClock.elapsedRealtime()
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            lastBackgroundedElapsedMs = SystemClock.elapsedRealtime()
            vaultLockSignal.value = SystemClock.elapsedRealtime()
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
        WidgetMidnightScheduler.scheduleNextMidnight(applicationContext)
        lifecycleScope.launch {
            com.example.data.local.DailyHistoryLogger.catchUpFinishedDays(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchDeepLinkIntent(intent)
    }

    /**
     * Parses widget habit links, `habitgrid://` deep links, App Actions (BIIs), launcher shortcuts,
     * and Android Share Sheet (`ACTION_SEND` `text/plain`) payloads.
     *
     * Quick adb test commands:
     * - adb shell am start -a android.intent.action.VIEW -d "habitgrid://tasks/add?title=Buy%20milk&time=18:00"
     * - adb shell am start -a android.intent.action.VIEW -d "habitgrid://tasks"
     * - adb shell am start -a android.intent.action.VIEW -d "habitgrid://habits/new"
     * - adb shell am start -a android.intent.action.VIEW -d "habitgrid://stats"
     */
    private fun dispatchDeepLinkIntent(intent: Intent?) {
        if (intent == null) return

        // 1. Existing widget / notification habit detail extra
        val habitId = intent.getLongExtra(EXTRA_OPEN_HABIT_ID, -1L).takeIf { it > 0L }
        if (habitId != null) {
            val openAsSheet = intent.getBooleanExtra(EXTRA_OPEN_DETAIL_SHEET, false)
            pendingDeepLink.value = DeepLinkRequest(
                habitId = habitId,
                openAsSheet = openAsSheet,
                nonce = System.nanoTime()
            )
            return
        }

        // Prevent duplicate execution across rotation / configuration changes
        if (intent.getBooleanExtra(EXTRA_APP_ACTION_CONSUMED, false)) return

        // 2. Android Share Sheet -> "Add to HabitGrid Task"
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val target = AppActionRouter.parseSharedText(sharedText, sharedSubject) ?: return
            intent.putExtra(EXTRA_APP_ACTION_CONSUMED, true)
            pendingAppAction.value = PendingAppAction(target = target, nonce = System.nanoTime())
            return
        }

        // 3. Custom scheme deep links / App Actions / Launcher shortcuts (`habitgrid://`)
        val data = intent.data ?: return
        if (intent.action == Intent.ACTION_VIEW && data.scheme.equals(AppActionRouter.SCHEME, ignoreCase = true)) {
            val queryParams = runCatching {
                data.queryParameterNames.associateWith { key -> data.getQueryParameter(key).orEmpty() }
            }.getOrDefault(emptyMap())
            val target = AppActionRouter.parseHabitGridUri(
                scheme = data.scheme,
                host = data.host,
                path = data.path,
                queryParams = queryParams
            ) ?: return
            intent.putExtra(EXTRA_APP_ACTION_CONSUMED, true)
            pendingAppAction.value = PendingAppAction(target = target, nonce = System.nanoTime())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        StreakExpiryNotifications.ensureChannel(applicationContext)
        WidgetMidnightScheduler.scheduleNextMidnight(applicationContext)
        com.example.haptics.HapticsEngine.ensureInitialized(applicationContext)
        dispatchDeepLinkIntent(intent)

        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val preferencesLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
            val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
            val aiInsightState by viewModel.aiInsightState.collectAsStateWithLifecycle()
            val upNextPrompt by viewModel.upNextPrompt.collectAsStateWithLifecycle()
            val taskLists by viewModel.taskLists.collectAsStateWithLifecycle()
            val tasks by viewModel.tasks.collectAsStateWithLifecycle()
            val hiddenHabits by viewModel.hiddenHabits.collectAsStateWithLifecycle()
            val hiddenTasks by viewModel.hiddenTasks.collectAsStateWithLifecycle()
            val vaultLockTick by vaultLockSignal.collectAsStateWithLifecycle()
            var isVaultUnlocked by remember { mutableStateOf(false) }
            var creatingHiddenHabit by remember { mutableStateOf(false) }
            var creatingHiddenTask by remember { mutableStateOf(false) }
            LaunchedEffect(vaultLockTick) {
                if (vaultLockTick > 0L) isVaultUnlocked = false
            }
            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }

            val view = LocalView.current
            var activeTab by remember { mutableStateOf(AppTab.HABITS) }
            var showTaskEditorSheet by remember { mutableStateOf(false) }
            var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
            var taskInitialDueEpoch by remember { mutableStateOf<Long?>(LocalDate.now().toEpochDay()) }
            var taskInitialDueMinutes by remember { mutableStateOf<Int?>(null) }
            var taskInitialListId by remember { mutableStateOf<Long?>(null) }
            var taskInitialTitle by remember { mutableStateOf("") }
            var taskInitialNotes by remember { mutableStateOf("") }
            var showEditorSheet by remember { mutableStateOf(false) }
            var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
            var showSettingsSheet by remember { mutableStateOf(false) }
            var showWalletSheet by remember { mutableStateOf(false) }
            var showExceptionsSheet by remember { mutableStateOf(false) }
            var editingExceptionTarget by remember { mutableStateOf<HabitExceptionEntity?>(null) }
            var detailSheetHabitId by remember { mutableStateOf<Long?>(null) }
            var reviveDialogTarget by remember { mutableStateOf<Pair<HabitEntity, ExpiredStreakInfo>?>(null) }
            var confettiTrigger by remember { mutableIntStateOf(0) }
            var activeWrappedSummary by remember { mutableStateOf<com.example.domain.WrappedSummary?>(null) }
            var activeWrappedPrompt by remember { mutableStateOf<com.example.domain.PendingWrappedPrompt?>(null) }
            var dismissedWrappedPromptKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
            var activeMilestoneCard by remember { mutableStateOf<com.example.domain.MilestoneCardData?>(null) }
            var isReplayingWelcomeTour by remember { mutableStateOf(false) }
            var isAppLocked by remember { mutableStateOf(false) }
            var appLockError by remember { mutableStateOf<String?>(null) }
            var lockPromptSessionId by remember { mutableIntStateOf(0) }
            var promptedSessionId by remember { mutableIntStateOf(-1) }

            val fgEpoch by foregroundEpoch.collectAsStateWithLifecycle()

            // Dynamically mask/unmask recents preview (FLAG_SECURE).
            LaunchedEffect(preferences.hideRecentsPreview) {
                if (preferences.hideRecentsPreview) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Lock on cold start if App Lock is enabled and device credential exists.
            LaunchedEffect(preferencesLoaded, preferences.appLockEnabled) {
                if (!preferencesLoaded) return@LaunchedEffect
                if (!preferences.appLockEnabled || !AppLockManager.canAuthenticate(this@MainActivity)) {
                    isAppLocked = false
                    appLockError = null
                    isColdStartLockPending = false
                } else if (isColdStartLockPending) {
                    isColdStartLockPending = false
                    isAppLocked = true
                    appLockError = null
                    lockPromptSessionId++
                }
            }

            // Lock on resume from background if elapsed time exceeds the configured Lock Timing.
            LaunchedEffect(fgEpoch) {
                if (fgEpoch <= 0L || lastBackgroundedElapsedMs <= 0L) return@LaunchedEffect
                if (!preferences.appLockEnabled || !AppLockManager.canAuthenticate(this@MainActivity)) {
                    isAppLocked = false
                    return@LaunchedEffect
                }
                val elapsed = fgEpoch - lastBackgroundedElapsedMs
                if (elapsed >= preferences.appLockTimeout.timeoutMillis && !isAppLocked) {
                    isAppLocked = true
                    appLockError = null
                    lockPromptSessionId++
                }
            }

            fun triggerAppUnlockPrompt(deviceCredentialOnly: Boolean = false) {
                appLockError = null
                AppLockManager.authenticate(
                    activity = this@MainActivity,
                    title = getString(R.string.app_lock_prompt_title),
                    subtitle = if (deviceCredentialOnly) {
                        "Enter your phone PIN, pattern, or password"
                    } else {
                        getString(R.string.app_lock_prompt_subtitle)
                    },
                    deviceCredentialOnly = deviceCredentialOnly,
                    onSuccess = {
                        isAppLocked = false
                        appLockError = null
                    },
                    onError = { err ->
                        appLockError = err
                    }
                )
            }

            val windowInfo = LocalWindowInfo.current
            LaunchedEffect(isAppLocked, lockPromptSessionId, windowInfo.isWindowFocused) {
                if (isAppLocked && windowInfo.isWindowFocused && promptedSessionId != lockPromptSessionId) {
                    promptedSessionId = lockPromptSessionId
                    kotlinx.coroutines.delay(120L)
                    triggerAppUnlockPrompt(deviceCredentialOnly = false)
                }
            }

            // Sync expiry local alarms whenever habits, date, vacation mode, exceptions, week start, notification toggle, lead time, or style changes.
            LaunchedEffect(
                dashboardState.allHabits,
                dashboardState.exceptions,
                dashboardState.today,
                preferences.expiryNotificationsEnabled,
                preferences.expiryLeadMinutes,
                preferences.expiryAlertStyleName,
                preferences.weekStartDay,
                preferences.vacationModeEnabled,
                preferences.vacationSinceEpochDay
            ) {
                StreakExpiryNotifications.syncAlarms(
                    context = applicationContext,
                    habitsWithLogs = dashboardState.allHabits,
                    enabled = preferences.expiryNotificationsEnabled,
                    today = dashboardState.today,
                    weekStartDay = preferences.weekStartDay.dayOfWeek,
                    globalVacationEnabled = preferences.vacationModeEnabled,
                    globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                    exceptions = dashboardState.exceptions,
                    leadMinutes = preferences.expiryLeadMinutes,
                    globalStyle = com.example.notifications.AlertDeliveryStyle.fromName(preferences.expiryAlertStyleName)
                )
            }

            // Sync scheduled habit reminder alarms whenever habits, vacation mode, week start, or style change.
            LaunchedEffect(
                dashboardState.allHabits,
                preferences.vacationModeEnabled,
                preferences.weekStartDay,
                preferences.habitReminderStyleName
            ) {
                HabitReminderScheduler.syncHabitReminders(
                    context = applicationContext,
                    habitsWithLogs = dashboardState.allHabits,
                    globalVacationEnabled = preferences.vacationModeEnabled,
                    weekStartDay = preferences.weekStartDay.dayOfWeek,
                    globalStyle = com.example.notifications.AlertDeliveryStyle.fromName(preferences.habitReminderStyleName)
                )
            }

            // Sync task reminders (including repeating task occurrences) whenever tasks or task alert style update.
            LaunchedEffect(tasks, preferences.taskReminderStyleName) {
                com.example.notifications.TaskReminderScheduler.syncAllTasks(
                    context = applicationContext,
                    tasks = tasks,
                    globalStyle = com.example.notifications.AlertDeliveryStyle.fromName(preferences.taskReminderStyleName)
                )
            }

            val hapticSettings = remember(preferences) { preferences.toHapticSettings() }
            LaunchedEffect(hapticSettings) {
                com.example.haptics.HapticsEngine.updateSettings(hapticSettings)
            }
            val hapticSettingsCallbacks = remember(viewModel) {
                com.example.ui.components.HapticSettingsCallbacks(
                    onEnabledChange = viewModel::setHapticsEnabled,
                    onProfileChange = viewModel::setHapticProfile,
                    onIntensityChange = viewModel::setHapticIntensity,
                    onPulseLengthChange = viewModel::setHapticPulseLength,
                    onDoublePulseConfirmChange = viewModel::setHapticDoublePulseConfirm,
                    onActionEnabledChange = viewModel::setHapticActionEnabled
                )
            }
            val alertSettingsCallbacks = remember(viewModel) {
                com.example.ui.screens.AlertSettingsCallbacks(
                    onHabitStyleChange = viewModel::setHabitReminderStyle,
                    onExpiryStyleChange = viewModel::setExpiryAlertStyle,
                    onExpiryLeadMinutesChange = viewModel::setExpiryLeadMinutes,
                    onTaskStyleChange = viewModel::setTaskReminderStyle,
                    onRingInSilentChange = viewModel::setRingAlarmInSilentMode,
                    onVibrateWithAlarmChange = viewModel::setVibrateWithAlarm,
                    onAlarmThemeChange = viewModel::setAlarmVisualTheme,
                    onShowStreakChange = viewModel::setAlarmShowStreak,
                    onShowCoinProgressChange = viewModel::setAlarmShowReviveCoinProgress,
                    onShowAmbientGlowChange = viewModel::setAlarmShowAmbientGlow,
                    onRemindLaterMinutesChange = viewModel::setAlarmRemindLaterMinutes,
                    onSnoozeMinutesChange = viewModel::setAlarmSnoozeMinutes
                )
            }
            val returningHabitLines by viewModel.returningHabitLines.collectAsStateWithLifecycle()
            val habitDetailMotivationLines by viewModel.habitDetailMotivationLines.collectAsStateWithLifecycle()
            val canShowGeminiMotivation = preferences.subtleMotivationEnabled &&
                preferences.aiHasApiKey &&
                !preferences.aiLocalOnlyMode
            LaunchedEffect(Unit) {
                viewModel.bindAppContext(applicationContext)
            }
            // Keep Share Sheet alias and dynamic launcher shortcuts synced with Settings -> Features
            LaunchedEffect(
                preferencesLoaded,
                preferences.tasksFeatureEnabled,
                preferences.assistantShortcutsEnabled
            ) {
                if (!preferencesLoaded) return@LaunchedEffect
                AppIntegrationManager.sync(
                    context = applicationContext,
                    tasksEnabled = preferences.tasksFeatureEnabled,
                    assistantEnabled = preferences.assistantShortcutsEnabled
                )
                if (!preferences.tasksFeatureEnabled && activeTab == AppTab.TASKS) {
                    activeTab = AppTab.HABITS
                }
            }
            val globalMotivationAssessment = remember(
                dashboardState.allHabits,
                dashboardState.today,
                dashboardState.exceptions,
                preferences.vacationModeEnabled,
                preferences.vacationSinceEpochDay
            ) {
                MotivationEngine.assessGlobalState(
                    habitsWithLogs = dashboardState.allHabits,
                    today = dashboardState.today,
                    exceptions = dashboardState.exceptions,
                    vacationModeEnabled = preferences.vacationModeEnabled,
                    vacationSinceEpochDay = preferences.vacationSinceEpochDay
                )
            }
            val dailyMotivationLine = remember(
                canShowGeminiMotivation,
                preferences.cachedDailyMotivationEpochDay,
                preferences.cachedDailyMotivationContext,
                preferences.cachedDailyMotivationLine,
                dashboardState.today,
                globalMotivationAssessment.context
            ) {
                if (!canShowGeminiMotivation) {
                    null
                } else {
                    val todayEpoch = dashboardState.today.toEpochDay()
                    val isCachedValid = preferences.cachedDailyMotivationEpochDay == todayEpoch &&
                        preferences.cachedDailyMotivationContext == globalMotivationAssessment.context.name &&
                        !preferences.cachedDailyMotivationLine.isNullOrBlank()
                    if (isCachedValid) preferences.cachedDailyMotivationLine else null
                }
            }
            LaunchedEffect(
                preferencesLoaded,
                dashboardState.isLoading,
                dashboardState.today,
                globalMotivationAssessment.context,
                canShowGeminiMotivation,
                preferences.aiSelectedModelId
            ) {
                if (preferencesLoaded && !dashboardState.isLoading && canShowGeminiMotivation) {
                    viewModel.refreshDailyMotivationIfNeeded(
                        context = applicationContext,
                        assessment = globalMotivationAssessment
                    )
                }
            }

            LaunchedEffect(Unit) {
                viewModel.snackbarEvents.collect { message ->
                    snackbarHostState.showSnackbar(message)
                }
            }

            LaunchedEffect(Unit) {
                viewModel.taskDeletedUndoEvents.collect { taskId ->
                    val result = snackbarHostState.showSnackbar(
                        message = "Task deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreTask(taskId)
                    }
                }
            }

            LaunchedEffect(Unit) {
                viewModel.timeOfDayAutoSortPromptEvents.collect { count ->
                    val label = if (count == 1) "1 habit has" else "$count habits have"
                    val result = snackbarHostState.showSnackbar(
                        message = "$label a reminder time. Auto-assign to Time of Day groups?",
                        actionLabel = "Auto-Assign",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.autoAssignTimeOfDayFromReminders()
                    }
                }
            }

            LaunchedEffect(Unit) {
                viewModel.milestoneCardEvents.collect { data ->
                    activeMilestoneCard = data
                }
            }

            LaunchedEffect(preferences.celebrationSoundEnabled, preferences.confettiEnabled, preferences.hapticsEnabled) {
                viewModel.celebrationEvents.collect { type ->
                    if (preferences.confettiEnabled) {
                        confettiTrigger++
                    }
                    CelebrationFeedback.triggerFeedback(
                        context = applicationContext,
                        view = view,
                        preferences = preferences,
                        type = type
                    )
                }
            }

            val deepLinkRequest by pendingDeepLink.collectAsStateWithLifecycle()
            LaunchedEffect(deepLinkRequest, preferencesLoaded, isAppLocked) {
                if (!preferencesLoaded || isAppLocked) return@LaunchedEffect
                val request = deepLinkRequest ?: return@LaunchedEffect
                if (request.openAsSheet) {
                    navController.popBackStack(DashboardRoute, inclusive = false)
                    detailSheetHabitId = request.habitId
                } else {
                    detailSheetHabitId = null
                    navController.navigate(HabitDetailRoute(request.habitId)) {
                        launchSingleTop = true
                    }
                }
                pendingDeepLink.value = null
            }

            val appActionRequest by pendingAppAction.collectAsStateWithLifecycle()
            LaunchedEffect(appActionRequest, preferencesLoaded, isAppLocked) {
                if (!preferencesLoaded || isAppLocked) return@LaunchedEffect
                val request = appActionRequest ?: return@LaunchedEffect
                pendingAppAction.value = null

                when (val target = request.target) {
                    AppActionTarget.OpenHabits -> {
                        navController.popBackStack(DashboardRoute, inclusive = false)
                        activeTab = AppTab.HABITS
                    }
                    AppActionTarget.OpenNewHabit -> {
                        navController.popBackStack(DashboardRoute, inclusive = false)
                        activeTab = AppTab.HABITS
                        editingHabit = null
                        showEditorSheet = true
                    }
                    AppActionTarget.OpenTasks -> {
                        navController.popBackStack(DashboardRoute, inclusive = false)
                        if (!preferences.tasksFeatureEnabled) {
                            activeTab = AppTab.HABITS
                            snackbarHostState.showSnackbar("Tasks is turned off in Settings")
                        } else {
                            activeTab = AppTab.TASKS
                        }
                    }
                    AppActionTarget.OpenStats -> {
                        navController.navigate(StatsRoute) {
                            launchSingleTop = true
                        }
                    }
                    AppActionTarget.OpenSettings -> {
                        navController.navigate(SettingsRoute) {
                            launchSingleTop = true
                        }
                    }
                    is AppActionTarget.AddTask -> {
                        if (!preferences.assistantShortcutsEnabled) {
                            snackbarHostState.showSnackbar("Assistant integration is turned off in Settings")
                            return@LaunchedEffect
                        }
                        if (!preferences.tasksFeatureEnabled) {
                            navController.popBackStack(DashboardRoute, inclusive = false)
                            activeTab = AppTab.HABITS
                            snackbarHostState.showSnackbar("Tasks is turned off in Settings")
                            return@LaunchedEffect
                        }
                        navController.popBackStack(DashboardRoute, inclusive = false)
                        activeTab = AppTab.TASKS
                        if (target.autoCreate && target.title.isNotBlank()) {
                            val createdId = viewModel.createQuickTask(
                                title = target.title,
                                notes = target.notes,
                                dueEpochDay = target.dueEpochDay,
                                dueMinutes = target.dueMinutes
                            )
                            val res = snackbarHostState.showSnackbar(
                                message = "Added '${target.title}' to Tasks",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                viewModel.deleteTaskSilently(createdId)
                            }
                        } else {
                            editingTask = null
                            taskInitialTitle = target.title
                            taskInitialNotes = target.notes
                            taskInitialDueEpoch = target.dueEpochDay ?: dashboardState.today.toEpochDay()
                            taskInitialDueMinutes = target.dueMinutes
                            showTaskEditorSheet = true
                        }
                    }
                }
            }

            androidx.compose.runtime.CompositionLocalProvider(
                com.example.haptics.LocalHapticSettings provides hapticSettings
            ) {
            HabitGridTheme(
                themeMode = preferences.themeMode,
                dynamicColor = preferences.useDynamicColor,
                seedPalette = preferences.seedPalette,
                highContrast = preferences.highContrastEnabled
            ) {
                val isDark = LocalIsDarkTheme.current
                val hc = LocalHighContrast.current
                val coinTokens = remember(isDark, hc) { HabitPalettes.coinTokens(isDark, hc) }
                val confettiPalette = listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.tertiary,
                    coinTokens.accent,
                    MaterialTheme.colorScheme.secondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                        enterTransition = {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = MotionTokens.spatialIntOffset
                            )
                        },
                        exitTransition = {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = MotionTokens.spatialIntOffset,
                                targetOffset = { it / 4 }
                            )
                        },
                        popEnterTransition = {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = MotionTokens.spatialIntOffset,
                                initialOffset = { it / 4 }
                            )
                        },
                        popExitTransition = {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = MotionTokens.spatialIntOffset
                            )
                        }
                    ) {
                        composable<DashboardRoute> {
                            // Single persistent backdrop captured over the sliding AnimatedContent wrapper
                            // so the floating bottom bar blur never snaps or flashes on frame 1 of tab switches.
                            val dockBackdrop = rememberLiquidGlassBackdrop()
                            val habitsBackdrop = rememberLiquidGlassBackdrop()
                            val tasksBackdrop = rememberLiquidGlassBackdrop()
                            habitsBackdrop.parentBackdrop = dockBackdrop
                            tasksBackdrop.parentBackdrop = dockBackdrop
                            BackHandler(enabled = activeTab != AppTab.HABITS) {
                                activeTab = AppTab.HABITS
                            }

                            val paneSwipeScope = rememberCoroutineScope()
                            val paneSwipeOffset = remember { Animatable(0f) }
                            val paneDensity = LocalDensity.current
                            val paneHaptics = LocalHapticSettings.current
                            val paneSwitchThresholdPx = with(paneDensity) { 64.dp.toPx() }
                            val paneVelocityThresholdPx = with(paneDensity) { 550.dp.toPx() }
                            val paneMaxNudgePx = with(paneDensity) { 28.dp.toPx() }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.background)
                                        .liquidGlassSource(dockBackdrop)
                                        .pointerInput(preferences.tasksFeatureEnabled, activeTab) {
                                            if (!preferences.tasksFeatureEnabled) return@pointerInput
                                            var totalDx = 0f
                                            var velocityTracker = VelocityTracker()
                                            var crossed = false
                                            detectHorizontalDragGestures(
                                                onDragStart = {
                                                    totalDx = 0f
                                                    crossed = false
                                                    velocityTracker = VelocityTracker()
                                                },
                                                onDragEnd = {
                                                    val vx = velocityTracker.calculateVelocity().x
                                                    val dx = totalDx
                                                    val targetTab = when (activeTab) {
                                                        AppTab.HABITS ->
                                                            if (dx <= -paneSwitchThresholdPx || (dx < -paneSwitchThresholdPx * 0.35f && vx <= -paneVelocityThresholdPx)) {
                                                                AppTab.TASKS
                                                            } else null
                                                        AppTab.TASKS ->
                                                            if (dx >= paneSwitchThresholdPx || (dx > paneSwitchThresholdPx * 0.35f && vx >= paneVelocityThresholdPx)) {
                                                                AppTab.HABITS
                                                            } else null
                                                    }
                                                    totalDx = 0f
                                                    crossed = false
                                                    if (targetTab != null) {
                                                        HapticsEngine.playTick(this@MainActivity, view, paneHaptics)
                                                        activeTab = targetTab
                                                        paneSwipeScope.launch { paneSwipeOffset.snapTo(0f) }
                                                    } else {
                                                        paneSwipeScope.launch { paneSwipeOffset.animateTo(0f, MotionTokens.bouncyFloat) }
                                                    }
                                                },
                                                onDragCancel = {
                                                    totalDx = 0f
                                                    crossed = false
                                                    paneSwipeScope.launch { paneSwipeOffset.animateTo(0f, MotionTokens.bouncyFloat) }
                                                },
                                                onHorizontalDrag = { change, dragAmount ->
                                                    val candidate = totalDx + dragAmount
                                                    val isValidDirection = when (activeTab) {
                                                        AppTab.HABITS -> candidate < 0f
                                                        AppTab.TASKS -> candidate > 0f
                                                    }
                                                    if (!isValidDirection) return@detectHorizontalDragGestures
                                                    change.consume()
                                                    totalDx = candidate
                                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                                    val nowCrossed = abs(totalDx) >= paneSwitchThresholdPx
                                                    if (nowCrossed && !crossed) {
                                                        crossed = true
                                                        HapticsEngine.playTick(this@MainActivity, view, paneHaptics)
                                                    } else if (!nowCrossed && crossed) {
                                                        crossed = false
                                                    }
                                                    val damped = (totalDx * 0.22f).coerceIn(-paneMaxNudgePx, paneMaxNudgePx)
                                                    paneSwipeScope.launch { paneSwipeOffset.snapTo(damped) }
                                                }
                                            )
                                        }
                                ) {
                                    AnimatedContent(
                                        targetState = activeTab,
                                        transitionSpec = {
                                            val forward = targetState.ordinal > initialState.ordinal
                                            val transform = if (forward) {
                                                slideInHorizontally(animationSpec = MotionTokens.tabSlideOffset) { it } togetherWith
                                                    slideOutHorizontally(animationSpec = MotionTokens.tabSlideOffset) { -it / 4 }
                                            } else {
                                                slideInHorizontally(animationSpec = MotionTokens.tabSlideOffset) { -it } togetherWith
                                                    slideOutHorizontally(animationSpec = MotionTokens.tabSlideOffset) { it / 4 }
                                            }
                                            transform.apply {
                                                targetContentZIndex = 1f
                                            }.using(SizeTransform(clip = false))
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { translationX = paneSwipeOffset.value }
                                            .background(MaterialTheme.colorScheme.background)
                                            .clipToBounds(),
                                        label = "main_tab_switch"
                                    ) { tab ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.background)
                                        ) {
                                    when (tab) {
                                        AppTab.HABITS -> {
                                            DashboardScreen(
                                                uiState = dashboardState,
                                                gridDensity = preferences.gridDensity,
                                                weekStartDay = preferences.weekStartDay,
                                                snackbarHostState = snackbarHostState,
                                                onSelectFilter = viewModel::setFilter,
                                                onSelectGridDensity = viewModel::setGridDensity,
                                                onOpenWallet = { showWalletSheet = true },
                                                onOpenStats = { navController.navigate(StatsRoute) },
                                                onReviveClick = { habit, expired ->
                                                    reviveDialogTarget = habit to expired
                                                },
                                                onHabitClick = { habitId ->
                                                    detailSheetHabitId = habitId
                                                },
                                                onOpenSettings = {
                                                    showSettingsSheet = true
                                                },
                                                onCreateHabitClick = {
                                                    editingHabit = null
                                                    showEditorSheet = true
                                                },
                                                onToggleBinaryToday = viewModel::toggleBinaryToday,
                                                onIncrementToday = viewModel::incrementToday,
                                                onDecrementToday = viewModel::decrementToday,
                                                onSaveDayCount = viewModel::setCountForDay,
                                                onSaveDayCountDecimal = viewModel::setCountForDayDecimal,
                                                onResumeHabit = { habitId -> viewModel.setHabitPaused(habitId, false) },
                                                onResumeVacation = { viewModel.setVacationMode(false) },
                                                onToggleSickToday = viewModel::toggleSickToday,
                                                onOpenExceptions = {
                                                    editingExceptionTarget = null
                                                    showExceptionsSheet = true
                                                },
                                                onManageException = { ex ->
                                                    editingExceptionTarget = ex
                                                    showExceptionsSheet = true
                                                },
                                                upNextPrompt = upNextPrompt,
                                                onUpNextDone = viewModel::completeUpNextHabit,
                                                onUpNextDismiss = viewModel::dismissUpNextPrompt,
                                                onSaveDayNote = viewModel::saveNoteForDay,
                                                onSaveQuitCleanStatus = viewModel::setQuitCleanStatus,
                                                dailyMotivationLine = dailyMotivationLine,
                                                returningHabitLines = returningHabitLines,
                                                showFab = !preferences.tasksFeatureEnabled,
                                                sharedBackdrop = habitsBackdrop,
                                                onReorderHabits = viewModel::reorderHabits,
                                                groupByTimeOfDay = preferences.groupHabitsByTimeOfDay,
                                                collapsedTimeOfDaySections = preferences.collapsedTimeOfDaySections,
                                                onToggleTimeOfDaySection = viewModel::toggleTimeOfDaySectionCollapsed
                                            )
                                        }

                                        AppTab.TASKS -> {
                                            TasksScreen(
                                                backdrop = tasksBackdrop,
                                                today = dashboardState.today,
                                                tasks = tasks,
                                                taskLists = taskLists,
                                                coinBalance = dashboardState.coinBalance,
                                                snackbarHostState = snackbarHostState,
                                                onOpenWallet = { showWalletSheet = true },
                                                onOpenStats = { navController.navigate(StatsRoute) },
                                                onOpenSettings = { showSettingsSheet = true },
                                                onToggleTaskCompleted = viewModel::toggleTaskCompleted,
                                                onEditTask = { task ->
                                                    editingTask = task
                                                    taskInitialDueEpoch = task.dueEpochDay
                                                    taskInitialListId = task.listId
                                                    showTaskEditorSheet = true
                                                },
                                                onQuickAddTaskForDate = { epoch ->
                                                    editingTask = null
                                                    taskInitialDueEpoch = epoch
                                                    taskInitialListId = null
                                                    showTaskEditorSheet = true
                                                },
                                                onQuickAddTaskForGroup = { groupListId ->
                                                    editingTask = null
                                                    taskInitialDueEpoch = dashboardState.today.toEpochDay()
                                                    taskInitialListId = groupListId
                                                    showTaskEditorSheet = true
                                                },
                                                onDeleteTask = viewModel::deleteTaskWithUndo,
                                                onToggleSubtask = viewModel::toggleSubtaskCompleted,
                                                onAddSubtask = viewModel::addSubtaskToTask,
                                                onSaveTaskGroup = { name, colorArgb, existingId ->
                                                    viewModel.saveTaskGroup(name, colorArgb, existingId)
                                                },
                                                onDeleteTaskGroup = viewModel::deleteTaskGroup,
                                                hapticsEnabled = preferences.hapticsEnabled,
                                                weekStartDay = preferences.weekStartDay.dayOfWeek
                                            )
                                        }
                                    }
                                    }
                                    }
                                }

                                if (preferences.tasksFeatureEnabled) {
                                    FloatingBottomNavigationOverlay(
                                        activeTab = activeTab,
                                        backdrop = dockBackdrop,
                                        onSelectTab = { activeTab = it },
                                        onFabClick = {
                                            when (activeTab) {
                                                AppTab.HABITS -> {
                                                    editingHabit = null
                                                    showEditorSheet = true
                                                }
                                                AppTab.TASKS -> {
                                                    editingTask = null
                                                    taskInitialDueEpoch = dashboardState.today.toEpochDay()
                                                    taskInitialListId = null
                                                    showTaskEditorSheet = true
                                                }
                                            }
                                        },
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                        }

                        composable<StatsRoute> {
                            StatsScreen(
                                habitsWithLogs = dashboardState.allHabits,
                                today = dashboardState.today,
                                preferences = preferences,
                                weekStartDay = preferences.weekStartDay,
                                coinBalance = dashboardState.coinBalance,
                                aiInsightState = aiInsightState,
                                snackbarHostState = snackbarHostState,
                                onBack = { navController.popBackStack() },
                                onHabitClick = { habitId ->
                                    detailSheetHabitId = habitId
                                },
                                onOpenWallet = { showWalletSheet = true },
                                onOpenSettings = { showSettingsSheet = true },
                                onAskGemini = { snapshot, question ->
                                    viewModel.analyzeWithGemini(snapshot, question)
                                },
                                exceptions = dashboardState.exceptions,
                                coinTransactions = dashboardState.coinTransactions,
                                onOpenWrapped = { summary ->
                                    activeWrappedSummary = summary
                                },
                                motivationLine = dailyMotivationLine,
                                onSaveQuitCleanStatus = viewModel::setQuitCleanStatus,
                                onSaveDayCountDecimal = viewModel::setCountForDayDecimal,
                                onSaveDayNote = viewModel::saveNoteForDay
                            )
                        }

                        composable<HabitDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<HabitDetailRoute>()
                            val habitWithLogs by remember(route.habitId) {
                                viewModel.observeHabit(route.habitId)
                            }.collectAsStateWithLifecycle(initialValue = null)

                            val detailScreenAssessment = remember(
                                habitWithLogs,
                                dashboardState.today,
                                dashboardState.exceptions,
                                preferences.vacationModeEnabled,
                                preferences.vacationSinceEpochDay
                            ) {
                                habitWithLogs?.let {
                                    MotivationEngine.assessHabitState(
                                        habitWithLogs = it,
                                        today = dashboardState.today,
                                        exceptions = dashboardState.exceptions,
                                        vacationModeEnabled = preferences.vacationModeEnabled,
                                        vacationSinceEpochDay = preferences.vacationSinceEpochDay
                                    )
                                }
                            }
                            LaunchedEffect(
                                route.habitId,
                                detailScreenAssessment?.context,
                                canShowGeminiMotivation,
                                preferences.aiSelectedModelId
                            ) {
                                val assessment = detailScreenAssessment
                                if (canShowGeminiMotivation && assessment != null) {
                                    viewModel.refreshHabitDetailMotivationIfNeeded(
                                        context = applicationContext,
                                        habitId = route.habitId,
                                        assessment = assessment
                                    )
                                }
                            }

                            HabitDetailScreen(
                                habitWithLogs = habitWithLogs,
                                today = dashboardState.today,
                                coinBalance = dashboardState.coinBalance,
                                weekStartDay = preferences.weekStartDay.dayOfWeek,
                                onBack = { navController.popBackStack() },
                                onEditClick = { habit ->
                                    editingHabit = habit
                                    showEditorSheet = true
                                },
                                onReviveClick = { habit, expired ->
                                    reviveDialogTarget = habit to expired
                                },
                                onToggleBinaryToday = viewModel::toggleBinaryToday,
                                onIncrementToday = viewModel::incrementToday,
                                onDecrementToday = viewModel::decrementToday,
                                onSaveDayCount = viewModel::setCountForDay,
                                onSaveDayCountDecimal = viewModel::setCountForDayDecimal,
                                globalVacationEnabled = preferences.vacationModeEnabled,
                                globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                                exceptions = dashboardState.exceptions,
                                allHabits = remember(dashboardState.allHabits) { dashboardState.allHabits.map { it.habit } },
                                onNavigateToHabit = { targetId ->
                                    navController.navigate(HabitDetailRoute(targetId)) {
                                        launchSingleTop = true
                                    }
                                },
                                onTogglePause = { habitId, paused -> viewModel.setHabitPaused(habitId, paused) },
                                onOpenMilestoneCard = { data -> activeMilestoneCard = data },
                                onSaveDayNote = viewModel::saveNoteForDay,
                                onSaveQuitCleanStatus = viewModel::setQuitCleanStatus,
                                motivationLine = if (canShowGeminiMotivation) habitDetailMotivationLines[route.habitId] else null
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                preferences = preferences,
                                snackbarHostState = snackbarHostState,
                                onBack = { navController.popBackStack() },
                                onThemeModeChange = viewModel::setThemeMode,
                                onDynamicColorChange = viewModel::setUseDynamicColor,
                                onSeedPaletteChange = viewModel::setSeedPalette,
                                onHighContrastChange = viewModel::setHighContrast,
                                onWeekStartDayChange = viewModel::setWeekStartDay,
                                onExpiryNotificationsChange = viewModel::setExpiryNotificationsEnabled,
                                onCelebrationSoundChange = viewModel::setCelebrationSoundEnabled,
                                onConfettiChange = viewModel::setConfettiEnabled,
                                onHapticsChange = viewModel::setHapticsEnabled,
                                onSaveApiKey = viewModel::saveGeminiApiKey,
                                onClearApiKey = viewModel::clearGeminiApiKey,
                                onAiLocalOnlyChange = viewModel::setAiLocalOnlyMode,
                                onAiDailyTokenLimitChange = viewModel::setAiDailyTokenLimit,
                                onAiMonthlyTokenLimitChange = viewModel::setAiMonthlyTokenLimit,
                                onAiRpmLimitChange = viewModel::setAiRpmLimit,
                                onResetAiUsageCounters = viewModel::resetAiUsageCounters,
                                onOpenTransferScreen = {
                                    navController.navigate(BackupTransferRoute)
                                },
                                onExportJsonProvider = { viewModel.exportBackupJson(includeGeminiApiKey = false) },
                                onImportJson = { raw -> viewModel.importBackupJson(raw) },
                                onClearSampleData = viewModel::clearSampleData,
                                onResetAllData = viewModel::resetAllData,
                                onMessage = viewModel::postMessage,
                                onVacationModeChange = viewModel::setVacationMode,
                                aiState = aiInsightState,
                                onSelectAiModel = viewModel::setAiSelectedModel,
                                onRefreshAiModels = viewModel::refreshGeminiModels,
                                onTestAiModel = viewModel::testGeminiModel,
                                onAppLockEnabledChange = viewModel::setAppLockEnabled,
                                onAppLockTimeoutChange = viewModel::setAppLockTimeout,
                                onHideRecentsPreviewChange = viewModel::setHideRecentsPreview,
                                onReplayWelcomeTour = { isReplayingWelcomeTour = true },
                                onSubtleMotivationChange = viewModel::setSubtleMotivationEnabled,
                                onTasksFeatureEnabledChange = viewModel::setTasksFeatureEnabled,
                                onAssistantShortcutsEnabledChange = viewModel::setAssistantShortcutsEnabled,
                                onOpenPrivateVault = {
                                    isVaultUnlocked = false
                                    navController.navigate(PrivateVaultRoute)
                                },
                                alertCallbacks = alertSettingsCallbacks,
                                onGroupByTimeOfDayChange = viewModel::setGroupHabitsByTimeOfDay,
                                onAutoAssignTimeOfDay = viewModel::autoAssignTimeOfDayFromReminders,
                                hapticCallbacks = hapticSettingsCallbacks
                            )
                        }

                        composable<BackupTransferRoute> {
                            BackupTransferScreen(
                                habitCount = dashboardState.allHabits.size,
                                coinBalance = dashboardState.coinBalance,
                                hasGeminiApiKey = preferences.aiHasApiKey,
                                snackbarHostState = snackbarHostState,
                                onBack = { navController.popBackStack() },
                                onExportJsonProvider = { includeKey -> viewModel.exportBackupJson(includeKey) },
                                onParsePreview = { raw -> viewModel.parseBackupPreview(raw) },
                                onConfirmImport = { raw, mode -> viewModel.importBackupJson(raw, mode) },
                                onMessage = viewModel::postMessage
                            )
                        }

                        composable<PrivateVaultRoute> {
                            PrivateVaultScreen(
                                isUnlocked = isVaultUnlocked,
                                onUnlockSuccess = { isVaultUnlocked = true },
                                onBack = {
                                    isVaultUnlocked = false
                                    navController.popBackStack()
                                },
                                preferences = preferences,
                                today = dashboardState.today,
                                exceptions = dashboardState.exceptions,
                                hiddenHabits = hiddenHabits,
                                hiddenTasks = hiddenTasks,
                                onVerifyPin = viewModel::verifyVaultPin,
                                onSaveCustomPin = viewModel::saveVaultCustomPin,
                                onRemoveCustomPin = viewModel::removeVaultCustomPin,
                                onSetUnlockMethod = viewModel::setVaultUnlockMethod,
                                onToggleHabitToday = viewModel::toggleBinaryToday,
                                onIncrementHabitToday = viewModel::incrementToday,
                                onDecrementHabitToday = viewModel::decrementToday,
                                onUnhideHabit = { habitId -> viewModel.setHabitHidden(habitId, false) },
                                onToggleTaskCompleted = viewModel::toggleTaskCompleted,
                                onUnhideTask = { taskId -> viewModel.setTaskHidden(taskId, false) },
                                onEditTask = { task ->
                                    creatingHiddenTask = true
                                    editingTask = task
                                    taskInitialDueEpoch = task.dueEpochDay
                                    showTaskEditorSheet = true
                                },
                                onCreateHiddenHabit = {
                                    creatingHiddenHabit = true
                                    editingHabit = null
                                    showEditorSheet = true
                                },
                                onCreateHiddenTask = {
                                    creatingHiddenTask = true
                                    editingTask = null
                                    taskInitialDueEpoch = dashboardState.today.toEpochDay()
                                    showTaskEditorSheet = true
                                }
                            )
                        }
                    }

                    // Global Confetti Burst Overlay
                    if (confettiTrigger > 0) {
                        ConfettiOverlay(
                            triggerKey = confettiTrigger,
                            colors = confettiPalette,
                            onFinished = { confettiTrigger = 0 }
                        )
                    }

                    // HabitGrid Wrapped 9:16 Animated Story Deck
                    activeWrappedSummary?.let { summary ->
                        com.example.ui.wrapped.WrappedStoryOverlay(
                            summary = summary,
                            preferences = preferences,
                            onDismiss = { activeWrappedSummary = null },
                            onShareMessage = { msg -> viewModel.postMessage(msg) }
                        )
                    }

                    // Major Streak Milestone Mini Card (30, 60, 90, 100, 365 days)
                    activeMilestoneCard?.let { cardData ->
                        com.example.ui.wrapped.MilestoneCardOverlay(
                            data = cardData,
                            preferences = preferences,
                            onDismiss = { activeMilestoneCard = null },
                            onShareMessage = { msg -> viewModel.postMessage(msg) }
                        )
                    }

                    val showWelcomeTour = (preferencesLoaded && !preferences.hasCompletedWelcomeTour) || isReplayingWelcomeTour
                    val noOtherOverlayOpen = !isAppLocked &&
                        !showWelcomeTour &&
                        activeWrappedSummary == null &&
                        activeMilestoneCard == null &&
                        detailSheetHabitId == null &&
                        !showEditorSheet &&
                        !showSettingsSheet &&
                        !showWalletSheet &&
                        !showExceptionsSheet &&
                        !showTaskEditorSheet &&
                        reviveDialogTarget == null

                    LaunchedEffect(
                        preferencesLoaded,
                        dashboardState.isLoading,
                        dashboardState.allHabits,
                        dashboardState.today,
                        preferences.seenMonthlyWrappedPrompts,
                        preferences.seenYearlyWrappedPrompts,
                        preferences.weekStartDay,
                        preferences.vacationModeEnabled,
                        preferences.vacationSinceEpochDay,
                        dashboardState.exceptions,
                        dashboardState.coinTransactions,
                        dismissedWrappedPromptKeys,
                        noOtherOverlayOpen
                    ) {
                        if (!preferencesLoaded || dashboardState.isLoading || !noOtherOverlayOpen || activeWrappedPrompt != null) {
                            return@LaunchedEffect
                        }
                        val evaluated = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            com.example.domain.WrappedAutoPromptEvaluator.evaluatePendingPrompt(
                                habitsWithLogs = dashboardState.allHabits,
                                coinTransactions = dashboardState.coinTransactions,
                                seenMonthlyKeys = preferences.seenMonthlyWrappedPrompts,
                                seenYearlyKeys = preferences.seenYearlyWrappedPrompts,
                                today = dashboardState.today,
                                weekStartDay = preferences.weekStartDay.dayOfWeek,
                                exceptions = dashboardState.exceptions,
                                globalVacationEnabled = preferences.vacationModeEnabled,
                                globalVacationSinceEpochDay = preferences.vacationSinceEpochDay
                            )
                        }
                        if (evaluated != null && evaluated.period.storageKey !in dismissedWrappedPromptKeys) {
                            activeWrappedPrompt = evaluated
                        }
                    }

                    // Automatic Monthly / Yearly Wrapped Frosted Prompt Dialog
                    val promptToShow = activeWrappedPrompt
                    if (promptToShow != null && !isAppLocked && !showWelcomeTour && activeWrappedSummary == null) {
                        com.example.ui.wrapped.WrappedPromptDialog(
                            prompt = promptToShow,
                            onOpenWrapped = {
                                dismissedWrappedPromptKeys = dismissedWrappedPromptKeys + promptToShow.period.storageKey
                                viewModel.markWrappedPromptSeen(promptToShow)
                                activeWrappedPrompt = null
                                activeWrappedSummary = promptToShow.summary
                            },
                            onSkip = {
                                dismissedWrappedPromptKeys = dismissedWrappedPromptKeys + promptToShow.period.storageKey
                                viewModel.markWrappedPromptSeen(promptToShow)
                                activeWrappedPrompt = null
                            }
                        )
                    }

                    // First-launch / Replay Welcome Tour (4-slide strictly clipped onboarding)
                    if (showWelcomeTour) {
                        WelcomeTourScreen(
                            selectedThemeMode = preferences.themeMode,
                            selectedSeedPalette = preferences.seedPalette,
                            isReplay = isReplayingWelcomeTour,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onSelectSeedPalette = viewModel::setSeedPalette,
                            onComplete = { selectedTemplates ->
                                viewModel.completeWelcomeTour(selectedTemplates)
                                isReplayingWelcomeTour = false
                            },
                            onSkip = {
                                viewModel.completeWelcomeTour(emptyList())
                                isReplayingWelcomeTour = false
                            }
                        )
                    }

                    // Biometric / PIN App Lock Overlay (blocks all habit content & modals)
                    if (isAppLocked) {
                        AppLockOverlay(
                            errorMessage = appLockError,
                            onUnlockClick = { triggerAppUnlockPrompt(deviceCredentialOnly = false) },
                            onUseDevicePinClick = { triggerAppUnlockPrompt(deviceCredentialOnly = true) }
                        )
                    }
                }

                val showWelcomeTour = (preferencesLoaded && !preferences.hasCompletedWelcomeTour) || isReplayingWelcomeTour
                val allowModals = !isAppLocked && !showWelcomeTour && activeWrappedPrompt == null

                // Detail Modal Bottom Sheet
                val activeDetailId = detailSheetHabitId
                if (allowModals && activeDetailId != null) {
                    val detailHabitWithLogs = dashboardState.allHabits.firstOrNull { it.habit.id == activeDetailId }
                    if (detailHabitWithLogs != null) {
                        val sheetAssessment = remember(
                            detailHabitWithLogs,
                            dashboardState.today,
                            dashboardState.exceptions,
                            preferences.vacationModeEnabled,
                            preferences.vacationSinceEpochDay
                        ) {
                            MotivationEngine.assessHabitState(
                                habitWithLogs = detailHabitWithLogs,
                                today = dashboardState.today,
                                exceptions = dashboardState.exceptions,
                                vacationModeEnabled = preferences.vacationModeEnabled,
                                vacationSinceEpochDay = preferences.vacationSinceEpochDay
                            )
                        }
                        LaunchedEffect(
                            detailHabitWithLogs.habit.id,
                            sheetAssessment.context,
                            canShowGeminiMotivation,
                            preferences.aiSelectedModelId
                        ) {
                            if (canShowGeminiMotivation) {
                                viewModel.refreshHabitDetailMotivationIfNeeded(
                                    context = applicationContext,
                                    habitId = detailHabitWithLogs.habit.id,
                                    assessment = sheetAssessment
                                )
                            }
                        }

                        HabitDetailSheet(
                            habitWithLogs = detailHabitWithLogs,
                            today = dashboardState.today,
                            coinBalance = dashboardState.coinBalance,
                            weekStartDay = preferences.weekStartDay.dayOfWeek,
                            onDismiss = { detailSheetHabitId = null },
                            onExpandFullScreen = {
                                detailSheetHabitId = null
                                navController.navigate(HabitDetailRoute(activeDetailId))
                            },
                            onEditClick = { habit ->
                                detailSheetHabitId = null
                                editingHabit = habit
                                showEditorSheet = true
                            },
                            onReviveClick = { expired ->
                                reviveDialogTarget = detailHabitWithLogs.habit to expired
                            },
                            onToggleBinaryToday = viewModel::toggleBinaryToday,
                            onIncrementToday = viewModel::incrementToday,
                            onDecrementToday = viewModel::decrementToday,
                            onSaveDayCount = viewModel::setCountForDay,
                            onSaveDayCountDecimal = viewModel::setCountForDayDecimal,
                            globalVacationEnabled = preferences.vacationModeEnabled,
                            globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                            exceptions = dashboardState.exceptions,
                            allHabits = remember(dashboardState.allHabits) { dashboardState.allHabits.map { it.habit } },
                            onNavigateToHabit = { targetId ->
                                detailSheetHabitId = targetId
                            },
                            onTogglePause = { habitId, paused -> viewModel.setHabitPaused(habitId, paused) },
                            onOpenMilestoneCard = { data ->
                                detailSheetHabitId = null
                                activeMilestoneCard = data
                            },
                            onSaveDayNote = viewModel::saveNoteForDay,
                            onSaveQuitCleanStatus = viewModel::setQuitCleanStatus,
                            motivationLine = if (canShowGeminiMotivation) habitDetailMotivationLines[detailHabitWithLogs.habit.id] else null
                        )
                    }
                }

                // Exceptions Management Modal Bottom Sheet
                if (allowModals && showExceptionsSheet) {
                    val activeHabitEntities = remember(dashboardState.allHabits) {
                        dashboardState.allHabits.filter { !it.habit.isArchived }.map { it.habit }
                    }
                    ExceptionsSheet(
                        exceptions = dashboardState.exceptions,
                        activeHabits = activeHabitEntities,
                        today = dashboardState.today,
                        initialEditingException = editingExceptionTarget,
                        onDismiss = {
                            showExceptionsSheet = false
                            editingExceptionTarget = null
                        },
                        onToggleSickToday = viewModel::toggleSickToday,
                        onSaveNewException = { tag, customLabel, startEpoch, endEpoch, allActive, selectedIds ->
                            viewModel.addException(tag, customLabel, startEpoch, endEpoch, allActive, selectedIds)
                        },
                        onUpdateException = viewModel::updateException,
                        onEndExceptionEarly = viewModel::endExceptionEarly,
                        onDeleteException = viewModel::deleteException
                    )
                }

                // Revive Wallet Modal Bottom Sheet
                if (allowModals && showWalletSheet) {
                    ReviveWalletSheet(
                        balance = dashboardState.coinBalance,
                        transactions = dashboardState.coinTransactions,
                        closestMilestone = dashboardState.closestMilestone,
                        onDismiss = { showWalletSheet = false }
                    )
                }

                // Revive Streak Confirmation Dialog
                if (allowModals) reviveDialogTarget?.let { (habit, expiredInfo) ->
                    ReviveStreakDialog(
                        habit = habit,
                        expiredInfo = expiredInfo,
                        coinBalance = dashboardState.coinBalance,
                        closestMilestone = dashboardState.closestMilestone,
                        onDismiss = { reviveDialogTarget = null },
                        onConfirmRevive = {
                            viewModel.reviveStreak(habit.id, expiredInfo) { success ->
                                if (success) {
                                    com.example.haptics.HapticsEngine.playMilestone(
                                        context = applicationContext,
                                        view = view,
                                        settings = hapticSettings
                                    )
                                    reviveDialogTarget = null
                                }
                            }
                        }
                    )
                }

                // Settings & Appearance Modal Bottom Sheet
                if (allowModals && showSettingsSheet) {
                    SettingsBottomSheet(
                        preferences = preferences,
                        onDismiss = { showSettingsSheet = false },
                        onThemeModeChange = viewModel::setThemeMode,
                        onDynamicColorChange = viewModel::setUseDynamicColor,
                        onSeedPaletteChange = viewModel::setSeedPalette,
                        onHighContrastChange = viewModel::setHighContrast,
                        onWeekStartDayChange = viewModel::setWeekStartDay,
                        onExpiryNotificationsChange = viewModel::setExpiryNotificationsEnabled,
                        onCelebrationSoundChange = viewModel::setCelebrationSoundEnabled,
                        onConfettiChange = viewModel::setConfettiEnabled,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onSaveApiKey = viewModel::saveGeminiApiKey,
                        onClearApiKey = viewModel::clearGeminiApiKey,
                        onAiLocalOnlyChange = viewModel::setAiLocalOnlyMode,
                        onAiDailyTokenLimitChange = viewModel::setAiDailyTokenLimit,
                        onAiMonthlyTokenLimitChange = viewModel::setAiMonthlyTokenLimit,
                        onAiRpmLimitChange = viewModel::setAiRpmLimit,
                        onResetAiUsageCounters = viewModel::resetAiUsageCounters,
                        onOpenTransferScreen = {
                            showSettingsSheet = false
                            navController.navigate(BackupTransferRoute)
                        },
                        onExportJsonProvider = { viewModel.exportBackupJson(includeGeminiApiKey = false) },
                        onImportJson = { raw -> viewModel.importBackupJson(raw) },
                        onClearSampleData = viewModel::clearSampleData,
                        onResetAllData = viewModel::resetAllData,
                        onMessage = viewModel::postMessage,
                        onVacationModeChange = viewModel::setVacationMode,
                        aiState = aiInsightState,
                        onSelectAiModel = viewModel::setAiSelectedModel,
                        onRefreshAiModels = viewModel::refreshGeminiModels,
                        onTestAiModel = viewModel::testGeminiModel,
                        onAppLockEnabledChange = viewModel::setAppLockEnabled,
                        onAppLockTimeoutChange = viewModel::setAppLockTimeout,
                        onHideRecentsPreviewChange = viewModel::setHideRecentsPreview,
                        onReplayWelcomeTour = {
                            showSettingsSheet = false
                            isReplayingWelcomeTour = true
                        },
                        onSubtleMotivationChange = viewModel::setSubtleMotivationEnabled,
                        onTasksFeatureEnabledChange = viewModel::setTasksFeatureEnabled,
                        onAssistantShortcutsEnabledChange = viewModel::setAssistantShortcutsEnabled,
                        onOpenPrivateVault = {
                            showSettingsSheet = false
                            isVaultUnlocked = false
                            navController.navigate(PrivateVaultRoute)
                        },
                        alertCallbacks = alertSettingsCallbacks,
                        onGroupByTimeOfDayChange = viewModel::setGroupHabitsByTimeOfDay,
                        onAutoAssignTimeOfDay = viewModel::autoAssignTimeOfDayFromReminders,
                        hapticCallbacks = hapticSettingsCallbacks
                    )
                }

                // Create / Edit Habit Modal Bottom Sheet
                if (allowModals && showEditorSheet) {
                    HabitEditorSheet(
                        existingHabit = editingHabit,
                        allHabits = remember(dashboardState.allHabits) { dashboardState.allHabits.map { it.habit } },
                        weekStartDay = preferences.weekStartDay.dayOfWeek,
                        customUnits = preferences.customUnits,
                        onAddCustomUnit = viewModel::addCustomUnit,
                        onDismiss = {
                            showEditorSheet = false
                            editingHabit = null
                            creatingHiddenHabit = false
                        },
                        onCreate = { name, desc, iconKey, colorArgb, trackingType, dailyTarget, unit, hour, min, mask, reminder, schedType, schedCount, polarity, stackId, step, decTarget, timeOfDay, scheduleStartEpochDay ->
                            viewModel.createHabit(
                                name = name,
                                description = desc,
                                iconKey = iconKey,
                                colorArgb = colorArgb,
                                trackingType = trackingType,
                                dailyTarget = dailyTarget,
                                unit = unit,
                                scheduledHour = hour,
                                scheduledMinute = min,
                                scheduledDaysMask = mask,
                                reminderEnabled = reminder,
                                scheduleType = schedType,
                                scheduleTargetCount = schedCount,
                                polarity = polarity,
                                stackedAfterHabitId = stackId,
                                quickStep = step,
                                dailyTargetDecimal = decTarget,
                                isHidden = creatingHiddenHabit,
                                timeOfDay = timeOfDay,
                                scheduleStartEpochDay = scheduleStartEpochDay
                            )
                            creatingHiddenHabit = false
                        },
                        onUpdate = viewModel::updateHabit,
                        onToggleArchive = viewModel::setArchived,
                        onToggleHidden = { habitId, hide ->
                            viewModel.setHabitHidden(habitId, hide)
                            if (hide) {
                                detailSheetHabitId = null
                            }
                        },
                        onDelete = { habitId ->
                            viewModel.deleteHabit(habitId) {
                                detailSheetHabitId = null
                                navController.popBackStack(DashboardRoute, inclusive = false)
                            }
                        }
                    )
                }

                // Create / Edit Task Modal Bottom Sheet
                if (allowModals && showTaskEditorSheet) {
                    TaskEditorSheet(
                        existingTask = editingTask,
                        taskLists = taskLists,
                        today = dashboardState.today,
                        initialDueEpochDay = taskInitialDueEpoch,
                        initialDueMinutes = taskInitialDueMinutes,
                        initialListId = taskInitialListId,
                        initialTitle = taskInitialTitle,
                        initialNotes = taskInitialNotes,
                        initialHidden = creatingHiddenTask,
                        onDismiss = {
                            showTaskEditorSheet = false
                            editingTask = null
                            taskInitialTitle = ""
                            taskInitialNotes = ""
                            taskInitialDueMinutes = null
                            taskInitialListId = null
                            creatingHiddenTask = false
                        },
                        onSave = viewModel::saveTask,
                        onDelete = viewModel::deleteTask,
                        onToggleHidden = viewModel::setTaskHidden,
                        onCreateGroup = { name, colorArgb, onCreated ->
                            viewModel.saveTaskGroup(name, colorArgb, existingId = 0L, onCreated = onCreated)
                        },
                        weekStartDay = preferences.weekStartDay.dayOfWeek
                    )
                }
            }
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_HABIT_ID = "extra_open_habit_id"
        const val EXTRA_OPEN_DETAIL_SHEET = "extra_open_detail_sheet"
        private const val EXTRA_APP_ACTION_CONSUMED = "extra_app_action_consumed"
    }
}
