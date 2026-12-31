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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clipToBounds
import com.example.data.local.PlanBlockEntity
import com.example.data.local.TaskEntity
import com.example.sync.PhoneCalendarSyncClient
import com.example.ui.components.AppTab
import com.example.ui.components.CalendarSourcesSheet
import com.example.ui.components.FloatingBottomNavigationOverlay
import com.example.ui.components.PlanBlockEditorSheet
import com.example.ui.components.SlotTaskPickerSheet
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.rememberLiquidGlassBackdrop
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WelcomeTourScreen
import com.example.ui.theme.HabitGridTheme
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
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

class MainActivity : FragmentActivity() {

    private val viewModel: HabitViewModel by viewModels {
        val container = AppContainer.get(applicationContext)
        HabitViewModel.Factory(
            repository = container.habitRepository,
            preferencesRepository = container.preferencesRepository
        )
    }

    private data class DeepLinkRequest(val habitId: Long, val openAsSheet: Boolean, val nonce: Long)
    private val pendingDeepLink = MutableStateFlow<DeepLinkRequest?>(null)
    private val foregroundEpoch = MutableStateFlow(0L)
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

    private fun dispatchDeepLinkIntent(intent: Intent?) {
        val habitId = intent?.getLongExtra(EXTRA_OPEN_HABIT_ID, -1L)?.takeIf { it > 0L } ?: return
        val openAsSheet = intent.getBooleanExtra(EXTRA_OPEN_DETAIL_SHEET, false)
        pendingDeepLink.value = DeepLinkRequest(
            habitId = habitId,
            openAsSheet = openAsSheet,
            nonce = System.nanoTime()
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        StreakExpiryNotifications.ensureChannel(applicationContext)
        WidgetMidnightScheduler.scheduleNextMidnight(applicationContext)
        dispatchDeepLinkIntent(intent)

        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val preferencesLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
            val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
            val aiInsightState by viewModel.aiInsightState.collectAsStateWithLifecycle()
            val upNextPrompt by viewModel.upNextPrompt.collectAsStateWithLifecycle()
            val planBlocks by viewModel.planBlocks.collectAsStateWithLifecycle()
            val taskLists by viewModel.taskLists.collectAsStateWithLifecycle()
            val tasks by viewModel.tasks.collectAsStateWithLifecycle()
            val isSyncingPhone by viewModel.isSyncingPhoneCalendar.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }

            val view = LocalView.current
            var activeTab by remember { mutableStateOf(AppTab.HABITS) }
            var selectedPlanDate by remember { mutableStateOf(LocalDate.now()) }
            var showPlanBlockSheet by remember { mutableStateOf(false) }
            var editingPlanBlock by remember { mutableStateOf<PlanBlockEntity?>(null) }
            var planSheetStartMinutes by remember { mutableIntStateOf(9 * 60) }
            var planSheetDurationMinutes by remember { mutableIntStateOf(30) }
            var slotTaskPickerTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
            var showTaskEditorSheet by remember { mutableStateOf(false) }
            var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
            var taskInitialDueEpoch by remember { mutableStateOf<Long?>(LocalDate.now().toEpochDay()) }
            var showEditorSheet by remember { mutableStateOf(false) }
            var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
            var showSettingsSheet by remember { mutableStateOf(false) }
            var showCalendarSourcesSheet by remember { mutableStateOf(false) }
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
            var didAutoSyncPhone by remember { mutableStateOf(false) }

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

            fun triggerAppUnlockPrompt() {
                appLockError = null
                AppLockManager.authenticate(
                    activity = this@MainActivity,
                    title = getString(R.string.app_lock_prompt_title),
                    subtitle = getString(R.string.app_lock_prompt_subtitle),
                    onSuccess = {
                        isAppLocked = false
                        appLockError = null
                    },
                    onError = { err ->
                        appLockError = err
                    }
                )
            }

            LaunchedEffect(isAppLocked, lockPromptSessionId) {
                if (isAppLocked && promptedSessionId != lockPromptSessionId) {
                    promptedSessionId = lockPromptSessionId
                    triggerAppUnlockPrompt()
                }
            }

            // Sync 1-hour expiry local alarms whenever habits, date, vacation mode, exceptions, week start, or notification toggle changes.
            LaunchedEffect(
                dashboardState.allHabits,
                dashboardState.exceptions,
                dashboardState.today,
                preferences.expiryNotificationsEnabled,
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
                    exceptions = dashboardState.exceptions
                )
            }

            // Sync scheduled full-screen habit reminder alarms whenever habits or vacation mode change.
            LaunchedEffect(dashboardState.allHabits, preferences.vacationModeEnabled) {
                HabitReminderScheduler.syncHabitReminders(
                    context = applicationContext,
                    habitsWithLogs = dashboardState.allHabits,
                    globalVacationEnabled = preferences.vacationModeEnabled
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
            // Silent Phone Local Calendar auto-pull on app open when enabled & permitted
            LaunchedEffect(preferencesLoaded, preferences.phoneCalendarEnabled) {
                if (preferencesLoaded &&
                    preferences.phoneCalendarEnabled &&
                    !didAutoSyncPhone &&
                    PhoneCalendarSyncClient.hasReadPermission(applicationContext)
                ) {
                    didAutoSyncPhone = true
                    viewModel.syncPhoneCalendarNow(applicationContext, silent = true)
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
            LaunchedEffect(deepLinkRequest) {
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

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                        enterTransition = {
                            slideIntoContainer(
                                towards = androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 220,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                )
                            )
                        },
                        exitTransition = {
                            slideOutOfContainer(
                                towards = androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 220,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                ),
                                targetOffset = { it / 4 }
                            )
                        },
                        popEnterTransition = {
                            slideIntoContainer(
                                towards = androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 220,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                ),
                                initialOffset = { it / 4 }
                            )
                        },
                        popExitTransition = {
                            slideOutOfContainer(
                                towards = androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 220,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                )
                            )
                        }
                    ) {
                        composable<DashboardRoute> {
                            val sharedBarBackdrop = rememberLiquidGlassBackdrop()
                            BackHandler(enabled = activeTab != AppTab.HABITS) {
                                activeTab = AppTab.HABITS
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                AnimatedContent(
                                    targetState = activeTab,
                                    transitionSpec = {
                                        fadeIn(animationSpec = tween(200)) togetherWith
                                            fadeOut(animationSpec = tween(160))
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds(),
                                    label = "main_tab_switch"
                                ) { tab ->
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
                                                dailyMotivationLine = dailyMotivationLine,
                                                returningHabitLines = returningHabitLines,
                                                showFab = false,
                                                sharedBackdrop = sharedBarBackdrop
                                            )
                                        }

                                        AppTab.PLAN -> {
                                            PlanScreen(
                                                backdrop = sharedBarBackdrop,
                                                today = dashboardState.today,
                                                selectedDate = selectedPlanDate,
                                                onSelectDate = { selectedPlanDate = it },
                                                habitsWithLogs = dashboardState.allHabits,
                                                planBlocks = planBlocks,
                                                exceptions = dashboardState.exceptions,
                                                preferences = preferences,
                                                coinBalance = dashboardState.coinBalance,
                                                isRefreshingCalendar = isSyncingPhone,
                                                snackbarHostState = snackbarHostState,
                                                onRefreshCalendar = {
                                                    if (preferences.phoneCalendarEnabled && PhoneCalendarSyncClient.hasReadPermission(applicationContext)) {
                                                        viewModel.syncPhoneCalendarNow(applicationContext, silent = false)
                                                    } else if (preferences.phoneCalendarEnabled) {
                                                        viewModel.postMessage("Grant Calendar permission to refresh phone events")
                                                    }
                                                },
                                                onOpenCalendarConnect = { showCalendarSourcesSheet = true },
                                                onOpenWallet = { showWalletSheet = true },
                                                onOpenStats = { navController.navigate(StatsRoute) },
                                                onOpenSettings = { showSettingsSheet = true },
                                                onToggleBlockCompleted = viewModel::togglePlanBlockCompleted,
                                                onToggleHabitCompleted = viewModel::toggleBinaryToday,
                                                onEditBlock = { block ->
                                                    editingPlanBlock = block
                                                    planSheetStartMinutes = block.startMinutes
                                                    planSheetDurationMinutes = block.durationMinutes
                                                    showPlanBlockSheet = true
                                                },
                                                onOpenHabitDetail = { habitId -> detailSheetHabitId = habitId },
                                                onPlanGapSlot = { startMin, durMin ->
                                                    editingPlanBlock = null
                                                    planSheetStartMinutes = startMin
                                                    planSheetDurationMinutes = durMin
                                                    showPlanBlockSheet = true
                                                },
                                                onDropTaskInGapSlot = { startMin, durMin ->
                                                    slotTaskPickerTarget = startMin to durMin
                                                },
                                                onEditWindDown = { showSettingsSheet = true }
                                            )
                                        }

                                        AppTab.TASKS -> {
                                            TasksScreen(
                                                backdrop = sharedBarBackdrop,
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
                                                    showTaskEditorSheet = true
                                                },
                                                onQuickAddTaskForDate = { epoch ->
                                                    editingTask = null
                                                    taskInitialDueEpoch = epoch
                                                    showTaskEditorSheet = true
                                                }
                                            )
                                        }
                                    }
                                }

                                FloatingBottomNavigationOverlay(
                                    activeTab = activeTab,
                                    backdrop = sharedBarBackdrop,
                                    onSelectTab = { activeTab = it },
                                    onFabClick = {
                                        when (activeTab) {
                                            AppTab.HABITS -> {
                                                editingHabit = null
                                                showEditorSheet = true
                                            }
                                            AppTab.PLAN -> {
                                                editingPlanBlock = null
                                                planSheetStartMinutes = 9 * 60
                                                planSheetDurationMinutes = 30
                                                showPlanBlockSheet = true
                                            }
                                            AppTab.TASKS -> {
                                                editingTask = null
                                                taskInitialDueEpoch = dashboardState.today.toEpochDay()
                                                showTaskEditorSheet = true
                                            }
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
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
                                motivationLine = dailyMotivationLine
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
                                isSyncingPhone = isSyncingPhone,
                                onWindDownConfigChange = viewModel::setWindDownConfig,
                                onTogglePhoneCalendar = { enabled -> viewModel.setPhoneCalendarEnabled(applicationContext, enabled) },
                                onTogglePhoneTwoWayWrite = viewModel::setPhoneCalendarTwoWayWriteEnabled,
                                onSelectedPhoneCalendarsChange = { ids -> viewModel.setPhoneSelectedCalendarIds(applicationContext, ids) },
                                onSyncPhoneNow = { viewModel.syncPhoneCalendarNow(applicationContext, silent = false) }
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
                        !showCalendarSourcesSheet &&
                        !showWalletSheet &&
                        !showExceptionsSheet &&
                        !showPlanBlockSheet &&
                        !showTaskEditorSheet &&
                        slotTaskPickerTarget == null &&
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
                            onUnlockClick = { triggerAppUnlockPrompt() }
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
                                    if (preferences.hapticsEnabled) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    }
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
                        isSyncingPhone = isSyncingPhone,
                        onWindDownConfigChange = viewModel::setWindDownConfig,
                        onTogglePhoneCalendar = { enabled -> viewModel.setPhoneCalendarEnabled(applicationContext, enabled) },
                        onTogglePhoneTwoWayWrite = viewModel::setPhoneCalendarTwoWayWriteEnabled,
                        onSelectedPhoneCalendarsChange = { ids -> viewModel.setPhoneSelectedCalendarIds(applicationContext, ids) },
                        onSyncPhoneNow = { viewModel.syncPhoneCalendarNow(applicationContext, silent = false) }
                    )
                }

                // Plan -> Import Calendar (Zero-Login Phone Local Calendar) Sheet
                if (allowModals && showCalendarSourcesSheet) {
                    CalendarSourcesSheet(
                        preferences = preferences,
                        isSyncingPhone = isSyncingPhone,
                        onDismiss = { showCalendarSourcesSheet = false },
                        onTogglePhoneCalendar = { enabled -> viewModel.setPhoneCalendarEnabled(applicationContext, enabled) },
                        onTogglePhoneTwoWayWrite = viewModel::setPhoneCalendarTwoWayWriteEnabled,
                        onSelectedPhoneCalendarsChange = { ids -> viewModel.setPhoneSelectedCalendarIds(applicationContext, ids) },
                        onSyncPhoneNow = { viewModel.syncPhoneCalendarNow(applicationContext, silent = false) },
                        onMessage = viewModel::postMessage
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
                        },
                        onCreate = viewModel::createHabit,
                        onUpdate = viewModel::updateHabit,
                        onToggleArchive = viewModel::setArchived,
                        onDelete = { habitId ->
                            viewModel.deleteHabit(habitId) {
                                detailSheetHabitId = null
                                navController.popBackStack(DashboardRoute, inclusive = false)
                            }
                        }
                    )
                }

                // Create / Edit Plan Time Block Modal Bottom Sheet
                if (allowModals && showPlanBlockSheet) {
                    PlanBlockEditorSheet(
                        existingBlock = editingPlanBlock,
                        initialDate = selectedPlanDate,
                        initialStartMinutes = planSheetStartMinutes,
                        initialDurationMinutes = planSheetDurationMinutes,
                        onDismiss = {
                            showPlanBlockSheet = false
                            editingPlanBlock = null
                        },
                        onSave = viewModel::savePlanBlock,
                        onDelete = viewModel::deletePlanBlock
                    )
                }

                // Drop a Task into an Open Gap Slot Picker Sheet
                if (allowModals) slotTaskPickerTarget?.let { (startMin, durMin) ->
                    SlotTaskPickerSheet(
                        tasks = tasks,
                        date = selectedPlanDate,
                        startMinutes = startMin,
                        durationMinutes = durMin,
                        onDismiss = { slotTaskPickerTarget = null },
                        onPickTask = { picked ->
                            viewModel.scheduleTaskOnPlan(picked, selectedPlanDate.toEpochDay(), startMin, durMin)
                        },
                        onCreateNewTask = {
                            editingTask = null
                            taskInitialDueEpoch = selectedPlanDate.toEpochDay()
                            showTaskEditorSheet = true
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
                        onDismiss = {
                            showTaskEditorSheet = false
                            editingTask = null
                        },
                        onSave = viewModel::saveTask,
                        onDelete = viewModel::deleteTask,
                        onScheduleOnPlan = { task ->
                            val targetDate = task.dueLocalDate() ?: dashboardState.today
                            selectedPlanDate = targetDate
                            viewModel.scheduleTaskOnPlan(task, targetDate.toEpochDay(), task.dueMinutes ?: 9 * 60, 30)
                            activeTab = AppTab.PLAN
                        }
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_HABIT_ID = "extra_open_habit_id"
        const val EXTRA_OPEN_DETAIL_SHEET = "extra_open_detail_sheet"
    }
}
