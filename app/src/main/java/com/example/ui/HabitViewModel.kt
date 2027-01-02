package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiInsightResult
import com.example.ai.GeminiInsightsClient
import com.example.ai.GeminiModelOption
import com.example.ai.SecureKeyStore
import com.example.ai.TestModelResult
import com.example.data.BackupPreview
import com.example.data.CoinRewardEvent
import com.example.data.HabitRepository
import com.example.data.ImportMode
import com.example.data.local.DailyHistoryLogger
import com.example.data.local.ExceptionTag
import com.example.data.local.GridDensity
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.HabitWithLogs
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReviveCoinTransactionEntity
import com.example.data.local.ScheduleType
import com.example.data.local.SeedPalette
import com.example.data.local.ThemeMode
import com.example.data.local.TrackingType
import com.example.data.local.AppLockTimeout
import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import com.example.data.local.UserPreferences
import com.example.data.local.WeekStartDay
import com.example.ui.screens.WelcomeHabitTemplate
import com.example.domain.ExceptionResolver
import com.example.domain.ExpiredStreakInfo
import com.example.domain.HabitStackResolver
import com.example.domain.MilestoneCardData
import com.example.domain.MilestoneProgress
import com.example.domain.MotivationAssessment
import com.example.domain.MotivationEngine
import com.example.domain.PendingWrappedPrompt
import com.example.domain.StatsSnapshot
import com.example.domain.StreakCalculator
import com.example.domain.WrappedCalculator
import com.example.domain.WrappedMilestones
import com.example.ui.components.CelebrationType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class HabitFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    QUIT("Quit"),
    ARCHIVED("Archived")
}

data class ClosestMilestoneHint(
    val habitName: String,
    val progress: MilestoneProgress
)

data class UpNextPrompt(
    val completedHabitId: Long,
    val completedHabitName: String,
    val nextHabit: HabitEntity,
    val nonce: Long = System.nanoTime()
)

data class DashboardUiState(
    val isLoading: Boolean = true,
    val allHabits: List<HabitWithLogs> = emptyList(),
    val filteredHabits: List<HabitWithLogs> = emptyList(),
    val filter: HabitFilter = HabitFilter.ACTIVE,
    val activeCount: Int = 0,
    val quitCount: Int = 0,
    val dueTodayCount: Int = 0,
    val completedTodayCount: Int = 0,
    val archivedCount: Int = 0,
    val coinBalance: Int = 0,
    val coinTransactions: List<ReviveCoinTransactionEntity> = emptyList(),
    val closestMilestone: ClosestMilestoneHint? = null,
    val vacationModeEnabled: Boolean = false,
    val vacationSinceEpochDay: Long? = null,
    val exceptions: List<HabitExceptionEntity> = emptyList(),
    val isSickToday: Boolean = false,
    val today: LocalDate = LocalDate.now()
)

data class AiInsightUiState(
    val isLoading: Boolean = false,
    val lastResult: AiInsightResult? = null,
    val availableModels: List<GeminiModelOption> = emptyList(),
    val isFetchingModels: Boolean = false,
    val modelsFetchMessage: String? = null,
    val isTestingModel: Boolean = false,
    val testModelResult: TestModelResult? = null
)

private data class CoreDashboardInputs(
    val habits: List<HabitWithLogs>,
    val filter: HabitFilter,
    val today: LocalDate,
    val balance: Int,
    val transactions: List<ReviveCoinTransactionEntity>
)

class HabitViewModel(
    private val repository: HabitRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(HabitFilter.ACTIVE)
    private val _today = MutableStateFlow(LocalDate.now())
    private val _aiInsightState = MutableStateFlow(AiInsightUiState())
    val aiInsightState: StateFlow<AiInsightUiState> = _aiInsightState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _taskDeletedUndoEvents = MutableSharedFlow<Long>()
    val taskDeletedUndoEvents = _taskDeletedUndoEvents.asSharedFlow()

    private val _timeOfDayAutoSortPromptEvents = MutableSharedFlow<Int>()
    val timeOfDayAutoSortPromptEvents = _timeOfDayAutoSortPromptEvents.asSharedFlow()

    private val _coinEarnedEvents = MutableSharedFlow<CoinRewardEvent>()
    val coinEarnedEvents = _coinEarnedEvents.asSharedFlow()

    private val _celebrationEvents = MutableSharedFlow<CelebrationType>()
    val celebrationEvents = _celebrationEvents.asSharedFlow()

    private val _milestoneCardEvents = MutableSharedFlow<MilestoneCardData>()
    val milestoneCardEvents = _milestoneCardEvents.asSharedFlow()

    private val _upNextPrompt = MutableStateFlow<UpNextPrompt?>(null)
    val upNextPrompt: StateFlow<UpNextPrompt?> = _upNextPrompt.asStateFlow()

    private val _returningHabitLines = MutableStateFlow<Map<Long, String>>(emptyMap())
    val returningHabitLines: StateFlow<Map<Long, String>> = _returningHabitLines.asStateFlow()
    private val returningClearJobs = mutableMapOf<Long, Job>()
    private val returningHabitLineCache = mutableMapOf<Pair<Long, Long>, String>()

    private val _habitDetailMotivationLines = MutableStateFlow<Map<Long, String>>(emptyMap())
    val habitDetailMotivationLines: StateFlow<Map<Long, String>> = _habitDetailMotivationLines.asStateFlow()
    private val habitDetailCacheKeys = mutableMapOf<Long, String>()
    private val habitDetailInFlightKeys = mutableSetOf<String>()
    private var dailyMotivationInFlightKey: String? = null
    private var appContextRef: Context? = null

    private var lastCompletedAllDate: LocalDate? = null

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    private val coreInputs = combine(
        repository.habitsWithLogs,
        _filter,
        _today,
        repository.coinBalance,
        repository.coinTransactions
    ) { habits, filter, today, balance, transactions ->
        CoreDashboardInputs(habits, filter, today, balance, transactions)
    }

    val dashboardState: StateFlow<DashboardUiState> = combine(
        coreInputs,
        preferences,
        repository.exceptions
    ) { core, prefs, exceptionsList ->
        val habits = core.habits.filter { !it.habit.isHidden }
        val filter = core.filter
        val today = core.today
        val weekStart = prefs.weekStartDay.dayOfWeek
        val vacation = prefs.vacationModeEnabled
        val vacationSince = prefs.vacationSinceEpochDay

        val activeHabits = habits.filter { !it.habit.isArchived }
        val quitHabits = activeHabits.filter { it.habit.isQuitHabit }
        val archivedHabits = habits.filter { it.habit.isArchived }

        val dueTodayHabits = activeHabits.filter { hwl ->
            val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
            StreakCalculator.isDueToday(
                habit = hwl.habit,
                logsByDay = logsMap,
                today = today,
                weekStartDay = weekStart,
                globalVacationEnabled = vacation,
                globalVacationSinceEpochDay = vacationSince,
                exceptions = exceptionsList
            )
        }
        val completedToday = dueTodayHabits.count { hwl ->
            val log = hwl.logs.firstOrNull { it.epochDay == today.toEpochDay() }
            StreakCalculator.isSatisfiedOnDate(hwl.habit, today, log, today)
        }

        val filtered = when (filter) {
            HabitFilter.ALL -> habits
            HabitFilter.ACTIVE -> activeHabits
            HabitFilter.QUIT -> quitHabits
            HabitFilter.ARCHIVED -> archivedHabits
        }

        val closest = activeHabits
            .filter {
                !it.habit.isCurrentlyPaused(today, vacation) &&
                    !ExceptionResolver.isCoveredByException(it.habit, today, exceptionsList)
            }
            .map { hwl ->
                val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
                val streak = StreakCalculator.calculateCurrentStreakFromLogs(
                    habit = hwl.habit,
                    logsByDay = logsMap,
                    today = today,
                    weekStartDay = weekStart,
                    globalVacationEnabled = vacation,
                    globalVacationSinceEpochDay = vacationSince,
                    exceptions = exceptionsList
                )
                ClosestMilestoneHint(
                    habitName = hwl.habit.name,
                    progress = StreakCalculator.computeMilestoneProgress(streak)
                )
            }
            .minByOrNull { it.progress.daysRemaining }

        DashboardUiState(
            isLoading = false,
            allHabits = habits,
            filteredHabits = filtered,
            filter = filter,
            activeCount = activeHabits.size,
            quitCount = quitHabits.size,
            dueTodayCount = dueTodayHabits.size,
            completedTodayCount = completedToday,
            archivedCount = archivedHabits.size,
            coinBalance = core.balance.coerceAtLeast(0),
            coinTransactions = core.transactions,
            closestMilestone = closest,
            vacationModeEnabled = vacation,
            vacationSinceEpochDay = vacationSince,
            exceptions = exceptionsList,
            isSickToday = ExceptionResolver.isSickToday(exceptionsList, today),
            today = today
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(isLoading = true)
    )

    init {
        viewModelScope.launch {
            repository.seedInitialDataIfNeeded()
        }
        viewModelScope.launch {
            preferencesRepository.getPreferences()
            _preferencesLoaded.value = true
        }
    }

    fun refreshToday() {
        val current = LocalDate.now()
        if (_today.value != current) {
            _today.value = current
        }
    }

    fun setFilter(filter: HabitFilter) {
        _filter.value = filter
    }

    fun toggleSickToday() {
        viewModelScope.launch {
            val active = repository.toggleSickToday(_today.value)
            _snackbarEvents.emit(
                if (active) "Sick today on · streaks protected & reminders muted"
                else "Sick today turned off"
            )
        }
    }

    fun addException(
        tag: ExceptionTag,
        customLabel: String,
        startEpochDay: Long,
        endEpochDay: Long,
        appliesToAllActive: Boolean,
        selectedHabitIds: Set<Long>
    ) {
        viewModelScope.launch {
            repository.addException(
                tag = tag,
                customLabel = customLabel,
                startEpochDay = startEpochDay,
                endEpochDay = endEpochDay,
                appliesToAllActive = appliesToAllActive,
                selectedHabitIds = selectedHabitIds
            )
            val label = if (tag == ExceptionTag.CUSTOM && customLabel.isNotBlank()) customLabel.trim() else tag.label
            _snackbarEvents.emit("Saved exception: $label")
        }
    }

    fun updateException(exception: HabitExceptionEntity) {
        viewModelScope.launch {
            repository.updateException(exception)
            _snackbarEvents.emit("Updated exception: ${exception.displayLabel()}")
        }
    }

    fun endExceptionEarly(exceptionId: Long) {
        viewModelScope.launch {
            repository.endExceptionEarly(exceptionId, _today.value)
            _snackbarEvents.emit("Exception ended")
        }
    }

    fun deleteException(exceptionId: Long) {
        viewModelScope.launch {
            repository.deleteException(exceptionId)
            _snackbarEvents.emit("Exception removed")
        }
    }

    fun observeHabit(habitId: Long) = repository.observeHabitWithLogs(habitId)

    fun toggleBinaryToday(habitId: Long) {
        viewModelScope.launch {
            val today = _today.value
            val todayEpoch = today.toEpochDay()
            val before = repository.getHabitWithLogs(habitId)
            val wasDone = before?.let {
                StreakCalculator.isSatisfiedOnDate(it.habit, today, it.logs.firstOrNull { l -> l.epochDay == todayEpoch }, today)
            } ?: false
            val previousStreak = before?.let {
                val prefs = preferencesRepository.getPreferences()
                val ex = repository.getAllExceptions()
                StreakCalculator.calculateCurrentStreakFromLogs(
                    it.habit, StreakCalculator.logEntitiesByEpochDay(it.logs), today,
                    prefs.weekStartDay.dayOfWeek, prefs.vacationModeEnabled, prefs.vacationSinceEpochDay, ex
                )
            } ?: 0
            val wasAllDone = isCurrentlyAllDone()
            val reward = repository.toggleBinaryDay(habitId, todayEpoch)
            handleCoinReward(reward)
            emitMilestoneIfCrossed(habitId, previousStreak)
            checkAllCompletedCelebration(wasAllDone)
            if (before != null && !before.habit.isQuitHabit && !wasDone) {
                emitReturningMotivationIfApplicable(habitId, before, today)
                emitUpNextIfAny(before.habit)
            } else if (_upNextPrompt.value?.nextHabit?.id == habitId) {
                _upNextPrompt.value = null
            }
        }
    }

    fun incrementToday(habitId: Long) {
        viewModelScope.launch {
            val today = _today.value
            val todayEpoch = today.toEpochDay()
            val before = repository.getHabitWithLogs(habitId)
            val step = before?.habit?.effectiveQuickStep() ?: 1.0
            val wasDone = before?.let {
                StreakCalculator.isSatisfiedOnDate(it.habit, today, it.logs.firstOrNull { l -> l.epochDay == todayEpoch }, today)
            } ?: false
            val previousStreak = before?.let {
                val prefs = preferencesRepository.getPreferences()
                val ex = repository.getAllExceptions()
                StreakCalculator.calculateCurrentStreakFromLogs(
                    it.habit, StreakCalculator.logEntitiesByEpochDay(it.logs), today,
                    prefs.weekStartDay.dayOfWeek, prefs.vacationModeEnabled, prefs.vacationSinceEpochDay, ex
                )
            } ?: 0
            val wasAllDone = isCurrentlyAllDone()
            val reward = repository.incrementDayDecimal(habitId, todayEpoch, delta = step)
            handleCoinReward(reward)
            emitMilestoneIfCrossed(habitId, previousStreak)
            checkAllCompletedCelebration(wasAllDone)
            if (before != null && !before.habit.isQuitHabit && !wasDone) {
                val after = repository.getHabitWithLogs(habitId)
                val nowDone = after?.let {
                    StreakCalculator.isSatisfiedOnDate(it.habit, today, it.logs.firstOrNull { l -> l.epochDay == todayEpoch }, today)
                } ?: false
                if (nowDone) {
                    emitReturningMotivationIfApplicable(habitId, before, today)
                    emitUpNextIfAny(before.habit)
                }
            }
        }
    }

    fun decrementToday(habitId: Long) {
        viewModelScope.launch {
            val before = repository.getHabitWithLogs(habitId)
            val step = before?.habit?.effectiveQuickStep() ?: 1.0
            repository.incrementDayDecimal(habitId, _today.value.toEpochDay(), delta = -step)
        }
    }

    fun setCountForDay(habitId: Long, epochDay: Long, count: Int) {
        setCountForDayDecimal(habitId, epochDay, count.toDouble())
    }

    fun setCountForDayDecimal(habitId: Long, epochDay: Long, value: Double) {
        viewModelScope.launch {
            val today = _today.value
            val isToday = epochDay == today.toEpochDay()
            val before = if (isToday) repository.getHabitWithLogs(habitId) else null
            val wasDone = before?.let {
                StreakCalculator.isSatisfiedOnDate(it.habit, today, it.logs.firstOrNull { l -> l.epochDay == epochDay }, today)
            } ?: false
            val wasAllDone = isCurrentlyAllDone()
            val reward = repository.setCountForDayDecimal(habitId, epochDay, value)
            handleCoinReward(reward)
            if (isToday) {
                checkAllCompletedCelebration(wasAllDone)
                if (before != null && !before.habit.isQuitHabit && !wasDone) {
                    val after = repository.getHabitWithLogs(habitId)
                    val nowDone = after?.let {
                        StreakCalculator.isSatisfiedOnDate(it.habit, today, it.logs.firstOrNull { l -> l.epochDay == epochDay }, today)
                    } ?: false
                    if (nowDone) {
                        emitUpNextIfAny(before.habit)
                    }
                }
            }
        }
    }

    fun saveNoteForDay(habitId: Long, epochDay: Long, note: String?) {
        viewModelScope.launch {
            repository.saveNoteForDay(habitId, epochDay, note)
            val cleaned = note?.trim()?.takeIf { it.isNotEmpty() }
            _snackbarEvents.emit(if (cleaned != null) "Note saved" else "Note cleared")
        }
    }

    fun setQuitCleanStatus(habitId: Long, epochDay: Long, cleanStatus: Int, note: String? = null) {
        viewModelScope.launch {
            val today = _today.value
            val before = repository.getHabitWithLogs(habitId)
            val previousStreak = before?.let {
                val prefs = preferencesRepository.getPreferences()
                val ex = repository.getAllExceptions()
                StreakCalculator.calculateCurrentStreakFromLogs(
                    it.habit, StreakCalculator.logEntitiesByEpochDay(it.logs), today,
                    prefs.weekStartDay.dayOfWeek, prefs.vacationModeEnabled, prefs.vacationSinceEpochDay, ex
                )
            } ?: 0
            val reward = repository.setQuitCleanStatus(habitId, epochDay, cleanStatus, note)
            handleCoinReward(reward)
            if (cleanStatus >= com.example.data.local.QuitCleanStatus.PARTIAL) {
                emitMilestoneIfCrossed(habitId, previousStreak)
            }
            if (cleanStatus == com.example.data.local.QuitCleanStatus.SLIP) {
                _snackbarEvents.emit("Logged slip · Fresh start tomorrow")
            }
        }
    }

    fun dismissUpNextPrompt() {
        _upNextPrompt.value = null
    }

    fun completeUpNextHabit(habitId: Long) {
        viewModelScope.launch {
            val today = _today.value
            val todayEpoch = today.toEpochDay()
            val habit = repository.getHabitWithLogs(habitId)?.habit ?: run {
                _upNextPrompt.value = null
                return@launch
            }
            val wasAllDone = isCurrentlyAllDone()
            val reward = repository.markCompletedToday(habitId, todayEpoch)
            handleCoinReward(reward)
            checkAllCompletedCelebration(wasAllDone)
            emitUpNextIfAny(habit)
        }
    }

    private suspend fun emitUpNextIfAny(completedHabit: HabitEntity) {
        val today = _today.value
        val prefs = preferencesRepository.getPreferences()
        val allHabits = repository.getAllHabits().filter { !it.isHidden }
        val logsByHabitId = dashboardState.value.allHabits.associate { it.habit.id to it.logs }.toMutableMap()
        // Ensure freshly updated habit log is accurate
        repository.getHabitWithLogs(completedHabit.id)?.let { logsByHabitId[it.habit.id] = it.logs }
        val next = HabitStackResolver.resolveNextDueHabitInChain(
            completedHabitId = completedHabit.id,
            habits = allHabits,
            logsByHabitId = logsByHabitId,
            today = today,
            weekStartDay = prefs.weekStartDay.dayOfWeek,
            globalVacationEnabled = prefs.vacationModeEnabled,
            globalVacationSinceEpochDay = prefs.vacationSinceEpochDay
        )
        _upNextPrompt.value = next?.let {
            UpNextPrompt(
                completedHabitId = completedHabit.id,
                completedHabitName = completedHabit.name,
                nextHabit = it
            )
        }
    }

    private fun isCurrentlyAllDone(): Boolean {
        val state = dashboardState.value
        return state.dueTodayCount > 0 && state.completedTodayCount >= state.dueTodayCount
    }

    private suspend fun checkAllCompletedCelebration(wasAllDoneBefore: Boolean) {
        val today = _today.value
        val prefs = preferencesRepository.getPreferences()
        val active = repository.getAllHabits().filter { !it.isArchived && !it.isHidden }
        if (active.isEmpty() || wasAllDoneBefore || lastCompletedAllDate == today) return
        val todayEpoch = today.toEpochDay()
        val exceptionsList = repository.getAllExceptions()
        val dueToday = active.filter { habit ->
            val logsMap = StreakCalculator.logEntitiesByEpochDay(repository.getHabitWithLogs(habit.id)?.logs.orEmpty())
            StreakCalculator.isDueToday(
                habit = habit,
                logsByDay = logsMap,
                today = today,
                weekStartDay = prefs.weekStartDay.dayOfWeek,
                globalVacationEnabled = prefs.vacationModeEnabled,
                globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
                exceptions = exceptionsList
            )
        }
        if (dueToday.isEmpty()) return
        val allDone = dueToday.all { habit ->
            val logs = repository.getHabitWithLogs(habit.id)?.logs.orEmpty()
            val log = logs.firstOrNull { it.epochDay == todayEpoch }
            StreakCalculator.isSatisfiedOnDate(habit, today, log, today)
        }
        if (allDone) {
            lastCompletedAllDate = today
            _celebrationEvents.emit(CelebrationType.ALL_COMPLETE_TODAY)
            _snackbarEvents.emit("All scheduled habits completed today!")
        }
    }

    fun reviveStreak(habitId: Long, expiredInfo: ExpiredStreakInfo, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val success = repository.reviveExpiredStreak(
                habitId = habitId,
                missedEpochDays = expiredInfo.missedEpochDays,
                previousStreak = expiredInfo.previousStreak,
                today = _today.value
            )
            if (success) {
                _celebrationEvents.emit(CelebrationType.STREAK_REVIVED)
                _snackbarEvents.emit("Restored ${expiredInfo.previousStreak}-day streak!")
            } else {
                _snackbarEvents.emit("Not enough Revive Coins")
            }
            onResult(success)
        }
    }

    private suspend fun handleCoinReward(reward: CoinRewardEvent?) {
        if (reward != null) {
            _coinEarnedEvents.emit(reward)
            _celebrationEvents.emit(CelebrationType.MILESTONE_COIN_EARNED)
            _snackbarEvents.emit("+1 Revive Coin earned for ${reward.milestoneDays}-day streak on ${reward.habitName}!")
        }
    }

    private suspend fun emitMilestoneIfCrossed(habitId: Long, previousStreak: Int) {
        val after = repository.getHabitWithLogs(habitId) ?: return
        val today = _today.value
        val prefs = preferencesRepository.getPreferences()
        val exceptionsList = repository.getAllExceptions()
        val newStreak = StreakCalculator.calculateCurrentStreakFromLogs(
            after.habit,
            StreakCalculator.logEntitiesByEpochDay(after.logs),
            today,
            prefs.weekStartDay.dayOfWeek,
            prefs.vacationModeEnabled,
            prefs.vacationSinceEpochDay,
            exceptionsList
        )
        val milestone = WrappedMilestones.reachedOnTransition(previousStreak, newStreak) ?: return
        val cardData = WrappedCalculator.buildMilestoneCard(
            habit = after.habit,
            logs = after.logs,
            milestoneDays = milestone,
            today = today,
            weekStartDay = prefs.weekStartDay.dayOfWeek,
            exceptions = exceptionsList,
            globalVacationEnabled = prefs.vacationModeEnabled,
            globalVacationSinceEpochDay = prefs.vacationSinceEpochDay
        )
        _milestoneCardEvents.emit(cardData)
    }

    fun createHabit(
        name: String,
        description: String,
        iconKey: String,
        colorArgb: Long,
        trackingType: TrackingType,
        dailyTarget: Int,
        unit: String,
        scheduledHour: Int? = null,
        scheduledMinute: Int? = null,
        scheduledDaysMask: Int = HabitEntity.ALL_DAYS_MASK,
        reminderEnabled: Boolean = false,
        scheduleType: ScheduleType = ScheduleType.DAILY,
        scheduleTargetCount: Int = 3,
        polarity: HabitPolarity = HabitPolarity.BUILD,
        stackedAfterHabitId: Long? = null,
        quickStep: Double = 1.0,
        dailyTargetDecimal: Double? = null,
        isHidden: Boolean = false,
        timeOfDay: String = com.example.data.local.HabitTimeOfDay.ANYTIME.name,
        scheduleStartEpochDay: Long? = null
    ) {
        viewModelScope.launch {
            repository.createHabit(
                name = name,
                description = description,
                iconKey = iconKey,
                colorArgb = colorArgb,
                trackingType = trackingType,
                dailyTarget = dailyTarget,
                unit = unit,
                scheduledHour = scheduledHour,
                scheduledMinute = scheduledMinute,
                scheduledDaysMask = scheduledDaysMask,
                reminderEnabled = reminderEnabled,
                scheduleType = scheduleType,
                scheduleTargetCount = scheduleTargetCount,
                polarity = polarity,
                stackedAfterHabitId = stackedAfterHabitId,
                quickStep = quickStep,
                dailyTargetDecimal = dailyTargetDecimal,
                isHidden = isHidden,
                timeOfDay = timeOfDay,
                scheduleStartEpochDay = scheduleStartEpochDay
            )
            _snackbarEvents.emit(if (isHidden) "Hidden habit created" else "Habit created")
        }
    }

    fun addCustomUnit(unit: String) {
        viewModelScope.launch {
            preferencesRepository.addCustomUnit(unit)
        }
    }

    fun removeCustomUnit(unit: String) {
        viewModelScope.launch {
            preferencesRepository.removeCustomUnit(unit)
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.updateHabit(habit)
            _snackbarEvents.emit("Habit updated")
        }
    }

    fun setHabitPaused(habitId: Long, paused: Boolean, pauseUntilEpochDay: Long? = null) {
        viewModelScope.launch {
            if (paused && _upNextPrompt.value?.nextHabit?.id == habitId) {
                _upNextPrompt.value = null
            }
            repository.setHabitPaused(
                habitId = habitId,
                paused = paused,
                pauseUntilEpochDay = pauseUntilEpochDay,
                todayEpochDay = _today.value.toEpochDay()
            )
            _snackbarEvents.emit(if (paused) "Habit paused · streak frozen" else "Habit resumed")
        }
    }

    fun setArchived(habitId: Long, archived: Boolean) {
        viewModelScope.launch {
            if (archived && _upNextPrompt.value?.nextHabit?.id == habitId) {
                _upNextPrompt.value = null
            }
            repository.setArchived(habitId, archived)
            _snackbarEvents.emit(if (archived) "Habit archived" else "Habit restored")
        }
    }

    fun deleteHabit(habitId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            if (_upNextPrompt.value?.nextHabit?.id == habitId || _upNextPrompt.value?.completedHabitId == habitId) {
                _upNextPrompt.value = null
            }
            repository.deleteHabit(habitId)
            onDeleted()
            _snackbarEvents.emit("Habit deleted")
        }
    }

    // Theme & App Preferences
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseDynamicColor(enabled) }
    }

    fun setSeedPalette(palette: SeedPalette) {
        viewModelScope.launch { preferencesRepository.setSeedPalette(palette) }
    }

    fun setHighContrast(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHighContrastEnabled(enabled) }
    }

    fun setGridDensity(density: GridDensity) {
        viewModelScope.launch { preferencesRepository.setGridDensity(density) }
    }

    fun setWeekStartDay(day: WeekStartDay) {
        viewModelScope.launch { preferencesRepository.setWeekStartDay(day) }
    }

    fun setExpiryNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setExpiryNotificationsEnabled(enabled) }
    }

    fun setCelebrationSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCelebrationSoundEnabled(enabled) }
    }

    fun setConfettiEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setConfettiEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setHapticProfile(profile: com.example.haptics.HapticProfile) {
        viewModelScope.launch { preferencesRepository.setHapticProfile(profile) }
    }

    fun setHapticIntensity(intensity: Float) {
        viewModelScope.launch { preferencesRepository.setHapticIntensity(intensity) }
    }

    fun setHapticPulseLength(length: com.example.haptics.HapticPulseLength) {
        viewModelScope.launch { preferencesRepository.setHapticPulseLength(length) }
    }

    fun setHapticDoublePulseConfirm(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticDoublePulseConfirm(enabled) }
    }

    fun setHapticActionEnabled(action: com.example.haptics.HapticAction, enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticActionEnabled(action, enabled) }
    }

    fun bindAppContext(context: Context) {
        if (appContextRef == null) {
            appContextRef = context.applicationContext
        }
    }

    fun setSubtleMotivationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSubtleMotivationEnabled(enabled)
            if (!enabled) {
                clearAllMotivationStateAndCache()
            } else {
                dailyMotivationInFlightKey = null
            }
        }
    }

    private suspend fun clearAllMotivationStateAndCache() {
        preferencesRepository.clearDailyMotivationCache()
        _returningHabitLines.value = emptyMap()
        _habitDetailMotivationLines.value = emptyMap()
        returningHabitLineCache.clear()
        habitDetailCacheKeys.clear()
        habitDetailInFlightKeys.clear()
        dailyMotivationInFlightKey = null
    }

    private suspend fun readTailPattern(context: Context?): String? {
        val ctx = context?.applicationContext ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val file = DailyHistoryLogger.logFile(ctx)
                if (file.exists()) {
                    val hiddenNames = repository.getAllHabits()
                        .filter { it.isHidden }
                        .mapNotNull { h ->
                            DailyHistoryLogger.sanitizeHabitName(h.name)
                                .takeIf { it.isNotEmpty() }
                                ?.lowercase()
                        }
                        .toSet()
                    val visibleLines = file.readLines(Charsets.UTF_8).filterNot { line ->
                        val habitName = line.split("|").getOrNull(2)?.trim()?.lowercase()
                        habitName != null && habitName in hiddenNames
                    }
                    MotivationEngine.compactTailPattern(visibleLines)
                } else null
            }.getOrNull()
        }
    }

    private suspend fun emitReturningMotivationIfApplicable(
        habitId: Long,
        before: HabitWithLogs,
        today: LocalDate
    ) {
        val prefs = preferencesRepository.getPreferences()
        if (!prefs.subtleMotivationEnabled || !prefs.aiHasApiKey || prefs.aiLocalOnlyMode) return
        if (!MotivationEngine.isReturningHabitBeforeCheckIn(before, today)) return

        val cacheKey = habitId to today.toEpochDay()
        val line = returningHabitLineCache[cacheKey] ?: run {
            val tailPattern = readTailPattern(appContextRef)
            val generated = GeminiInsightsClient.generateDailyMotivationLine(
                preferencesRepository = preferencesRepository,
                contextSummary = MotivationEngine.buildReturningContextSummary(before, today, tailPattern),
                previousLine = prefs.lastMotivationLine,
                isReturningWhisper = true
            ) ?: return
            returningHabitLineCache[cacheKey] = generated
            generated
        }

        _returningHabitLines.value = _returningHabitLines.value + (habitId to line)
        returningClearJobs.remove(habitId)?.cancel()
        returningClearJobs[habitId] = viewModelScope.launch {
            delay(4500L)
            _returningHabitLines.value = _returningHabitLines.value - habitId
            returningClearJobs.remove(habitId)
        }
    }

    fun refreshDailyMotivationIfNeeded(
        context: Context,
        assessment: MotivationAssessment
    ) {
        appContextRef = context.applicationContext
        viewModelScope.launch {
            val prefs = preferencesRepository.getPreferences()
            if (!prefs.subtleMotivationEnabled || !prefs.aiHasApiKey || prefs.aiLocalOnlyMode) return@launch
            val todayEpoch = _today.value.toEpochDay()
            val contextKey = assessment.context.name
            val alreadyCachedForToday = prefs.cachedDailyMotivationEpochDay == todayEpoch &&
                prefs.cachedDailyMotivationContext == contextKey &&
                !prefs.cachedDailyMotivationLine.isNullOrBlank()
            if (alreadyCachedForToday) return@launch

            val requestKey = "$todayEpoch|$contextKey|${prefs.aiSelectedModelId}"
            if (dailyMotivationInFlightKey == requestKey) return@launch
            dailyMotivationInFlightKey = requestKey

            try {
                val tailPattern = readTailPattern(context)
                val aiLine = GeminiInsightsClient.generateDailyMotivationLine(
                    preferencesRepository = preferencesRepository,
                    contextSummary = assessment.toCompactPromptContext(tailPattern),
                    previousLine = prefs.lastMotivationLine,
                    isReturningWhisper = false
                )
                if (!aiLine.isNullOrBlank()) {
                    preferencesRepository.saveDailyMotivationCache(
                        line = aiLine,
                        epochDay = todayEpoch,
                        contextKey = contextKey
                    )
                }
            } finally {
                if (dailyMotivationInFlightKey == requestKey) {
                    dailyMotivationInFlightKey = null
                }
            }
        }
    }

    fun refreshHabitDetailMotivationIfNeeded(
        context: Context,
        habitId: Long,
        assessment: MotivationAssessment
    ) {
        appContextRef = context.applicationContext
        viewModelScope.launch {
            val prefs = preferencesRepository.getPreferences()
            if (!prefs.subtleMotivationEnabled || !prefs.aiHasApiKey || prefs.aiLocalOnlyMode) return@launch
            val todayEpoch = _today.value.toEpochDay()
            val cacheKey = "$habitId|$todayEpoch|${assessment.context.name}|${prefs.aiSelectedModelId}"
            if (habitDetailCacheKeys[habitId] == cacheKey && !_habitDetailMotivationLines.value[habitId].isNullOrBlank()) {
                return@launch
            }
            if (!habitDetailInFlightKeys.add(cacheKey)) return@launch

            try {
                val tailPattern = readTailPattern(context)
                val aiLine = GeminiInsightsClient.generateDailyMotivationLine(
                    preferencesRepository = preferencesRepository,
                    contextSummary = assessment.toCompactPromptContext(tailPattern),
                    previousLine = prefs.lastMotivationLine,
                    isReturningWhisper = false
                )
                if (!aiLine.isNullOrBlank()) {
                    habitDetailCacheKeys[habitId] = cacheKey
                    _habitDetailMotivationLines.value = _habitDetailMotivationLines.value + (habitId to aiLine)
                }
            } finally {
                habitDetailInFlightKeys.remove(cacheKey)
            }
        }
    }

    fun setVacationMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVacationModeEnabled(enabled, _today.value.toEpochDay())
            _snackbarEvents.emit(
                if (enabled) "Vacation Mode on · all streaks frozen"
                else "Welcome back · Vacation Mode turned off"
            )
        }
    }

    fun completeWelcomeTour(selectedTemplates: List<WelcomeHabitTemplate>) {
        viewModelScope.launch {
            if (selectedTemplates.isNotEmpty()) {
                val existingNames = repository.getAllHabits()
                    .map { it.name.trim().lowercase() }
                    .toMutableSet()
                var addedCount = 0
                for (tpl in selectedTemplates) {
                    val key = tpl.name.trim().lowercase()
                    if (existingNames.add(key)) {
                        repository.createHabit(
                            name = tpl.name,
                            description = "",
                            iconKey = tpl.iconKey,
                            colorArgb = tpl.colorArgb,
                            trackingType = tpl.trackingType,
                            dailyTarget = tpl.dailyTarget,
                            unit = tpl.unit,
                            polarity = tpl.polarity,
                            quickStep = tpl.quickStep
                        )
                        addedCount++
                    }
                }
                if (addedCount > 0) {
                    _snackbarEvents.emit("Added $addedCount starter habit${if (addedCount == 1) "" else "s"}")
                }
            }
            preferencesRepository.setHasCompletedWelcomeTour(true)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAppLockEnabled(enabled)
            _snackbarEvents.emit(
                if (enabled) "App Lock enabled"
                else "App Lock turned off"
            )
        }
    }

    fun setAppLockTimeout(timeout: AppLockTimeout) {
        viewModelScope.launch { preferencesRepository.setAppLockTimeout(timeout) }
    }

    fun setHideRecentsPreview(hide: Boolean) {
        viewModelScope.launch { preferencesRepository.setHideRecentsPreview(hide) }
    }

    // Optional AI Insights (user-supplied Gemini key encrypted via Android Keystore)
    fun saveGeminiApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            postMessage("Enter a valid Gemini API key")
            return
        }
        viewModelScope.launch {
            runCatching {
                SecureKeyStore.encrypt(trimmed)
            }.onSuccess { encrypted ->
                preferencesRepository.setEncryptedApiKey(encrypted)
                preferencesRepository.setAiLocalOnlyMode(false)
                dailyMotivationInFlightKey = null
                _snackbarEvents.emit("Gemini API key saved securely on-device")
            }.onFailure {
                _snackbarEvents.emit("Unable to encrypt key on this device")
            }
        }
    }

    fun clearGeminiApiKey() {
        viewModelScope.launch {
            preferencesRepository.setEncryptedApiKey(null)
            preferencesRepository.setSubtleMotivationEnabled(false)
            clearAllMotivationStateAndCache()
            _aiInsightState.value = AiInsightUiState()
            _snackbarEvents.emit("Gemini API key cleared · Local Only mode active")
        }
    }

    fun setAiLocalOnlyMode(localOnly: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAiLocalOnlyMode(localOnly)
            if (localOnly) {
                preferencesRepository.setSubtleMotivationEnabled(false)
                clearAllMotivationStateAndCache()
            } else {
                dailyMotivationInFlightKey = null
            }
        }
    }

    fun setAiSelectedModel(modelId: String, displayName: String) {
        val cleanId = GeminiInsightsClient.sanitizeModelId(modelId)
        if (cleanId.isBlank()) return
        val label = displayName.trim().ifBlank { cleanId }
        viewModelScope.launch {
            preferencesRepository.setAiSelectedModel(cleanId, label)
            _aiInsightState.value = _aiInsightState.value.copy(testModelResult = null)
            _snackbarEvents.emit("Model set to $label")
        }
    }

    fun refreshGeminiModels() {
        if (_aiInsightState.value.isFetchingModels) return
        viewModelScope.launch {
            _aiInsightState.value = _aiInsightState.value.copy(
                isFetchingModels = true,
                modelsFetchMessage = null
            )
            val result = GeminiInsightsClient.fetchAvailableModels(preferencesRepository)
            result.onSuccess { models ->
                _aiInsightState.value = _aiInsightState.value.copy(
                    availableModels = models,
                    isFetchingModels = false,
                    modelsFetchMessage = "Loaded ${models.size} models"
                )
            }.onFailure { err ->
                _aiInsightState.value = _aiInsightState.value.copy(
                    isFetchingModels = false,
                    modelsFetchMessage = err.localizedMessage ?: "Failed to load models"
                )
            }
        }
    }

    fun testGeminiModel(modelId: String) {
        if (_aiInsightState.value.isTestingModel) return
        viewModelScope.launch {
            _aiInsightState.value = _aiInsightState.value.copy(
                isTestingModel = true,
                testModelResult = null
            )
            val result = GeminiInsightsClient.testModel(preferencesRepository, modelId)
            _aiInsightState.value = _aiInsightState.value.copy(
                isTestingModel = false,
                testModelResult = result
            )
        }
    }

    fun setAiDailyTokenLimit(limit: Int) {
        viewModelScope.launch { preferencesRepository.setAiDailyTokenLimit(limit) }
    }

    fun setAiMonthlyTokenLimit(limit: Int) {
        viewModelScope.launch { preferencesRepository.setAiMonthlyTokenLimit(limit) }
    }

    fun setAiRpmLimit(limit: Int) {
        viewModelScope.launch { preferencesRepository.setAiRpmLimit(limit) }
    }

    fun resetAiUsageCounters() {
        viewModelScope.launch {
            preferencesRepository.resetAiUsageCounters()
            _snackbarEvents.emit("AI token counters reset")
        }
    }

    fun analyzeWithGemini(stats: StatsSnapshot, userQuestion: String? = null) {
        if (_aiInsightState.value.isLoading) return
        viewModelScope.launch {
            _aiInsightState.value = _aiInsightState.value.copy(isLoading = true)
            val result = GeminiInsightsClient.generateInsights(
                preferencesRepository = preferencesRepository,
                stats = stats,
                userQuestion = userQuestion
            )
            _aiInsightState.value = _aiInsightState.value.copy(isLoading = false, lastResult = result)
        }
    }

    suspend fun exportBackupJson(includeGeminiApiKey: Boolean = false): String =
        repository.exportBackupJson(includeGeminiApiKey)

    suspend fun parseBackupPreview(rawJson: String): Result<BackupPreview> =
        repository.parseBackupPreview(rawJson)

    fun importBackupJson(rawJson: String, mode: ImportMode = ImportMode.REPLACE) {
        viewModelScope.launch {
            val result = repository.importBackupJson(rawJson, mode)
            result.onSuccess { count ->
                val verb = if (mode == ImportMode.MERGE) "Merged" else "Restored"
                _snackbarEvents.emit("$verb $count habits from backup")
            }.onFailure { err ->
                _snackbarEvents.emit("Import failed: ${err.localizedMessage ?: "Invalid JSON"}")
            }
        }
    }

    fun clearSampleData() {
        viewModelScope.launch {
            repository.clearSampleData()
            _snackbarEvents.emit("Sample habits removed")
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            _snackbarEvents.emit("All habit data cleared")
        }
    }

    fun markWrappedPromptSeen(prompt: PendingWrappedPrompt) {
        viewModelScope.launch {
            when (prompt) {
                is PendingWrappedPrompt.Yearly -> {
                    preferencesRepository.markYearlyWrappedPromptSeen(
                        year = prompt.year,
                        alsoMarkDecemberSeen = prompt.alsoSuppressDecemberMonth
                    )
                }
                is PendingWrappedPrompt.Monthly -> {
                    preferencesRepository.markMonthlyWrappedPromptSeen(prompt.yearMonth)
                }
            }
        }
    }

    val taskLists: StateFlow<List<TaskListEntity>> = repository.taskLists
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val tasks: StateFlow<List<TaskEntity>> = repository.activeTasks
        .map { list -> list.filter { !it.isHidden } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // Strictly for the unlocked Private Vault screen only
    val hiddenHabits: StateFlow<List<HabitWithLogs>> = repository.habitsWithLogs
        .map { list -> list.filter { it.habit.isHidden } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val hiddenTasks: StateFlow<List<TaskEntity>> = repository.activeTasks
        .map { list -> list.filter { it.isHidden } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.upsertTask(task)
        }
    }

    fun saveTaskGroup(
        name: String,
        colorArgb: Long,
        existingId: Long = 0L,
        onCreated: ((Long) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val currentLists = taskLists.value
            val existing = if (existingId > 0L) currentLists.firstOrNull { it.id == existingId } else null
            val list = existing?.copy(
                name = name.trim().ifBlank { existing.name },
                colorArgb = colorArgb
            ) ?: TaskListEntity(
                name = name.trim().ifBlank { "New Group" },
                colorArgb = colorArgb,
                isDefault = false,
                sortOrder = currentLists.size
            )
            val savedId = repository.upsertTaskList(list)
            _snackbarEvents.emit(if (existing == null) "Group created" else "Group updated")
            onCreated?.invoke(savedId)
        }
    }

    fun deleteTaskGroup(listId: Long) {
        viewModelScope.launch {
            val deleted = repository.deleteTaskList(listId)
            if (deleted) {
                _snackbarEvents.emit("Group deleted · Tasks moved to My Tasks")
            }
        }
    }

    fun toggleSubtaskCompleted(taskId: Long, subtaskId: String) {
        viewModelScope.launch {
            val result = repository.toggleSubtaskCompleted(taskId, subtaskId) ?: return@launch
            if (result.isCompleted && result.remainingSubtasks == 0) {
                val nextDate = result.spawnedNextTask?.dueLocalDate()
                if (nextDate != null) {
                    val label = com.example.domain.PlanAndTasksDomain.formatShortDate(nextDate)
                    _snackbarEvents.emit("All sub-tasks done · Next: $label")
                } else {
                    _snackbarEvents.emit("All sub-tasks done · Task completed!")
                }
            }
        }
    }

    fun addSubtaskToTask(taskId: Long, title: String) {
        viewModelScope.launch {
            repository.addSubtask(taskId, title)
        }
    }

    suspend fun createQuickTask(
        title: String,
        notes: String = "",
        dueEpochDay: Long? = null,
        dueMinutes: Int? = null
    ): Long {
        val defaultList = repository.ensureDefaultTaskList()
        return repository.upsertTask(
            TaskEntity(
                listId = defaultList.id,
                title = title.trim(),
                notes = notes.trim(),
                dueEpochDay = dueEpochDay,
                dueMinutes = dueMinutes
            )
        )
    }

    fun deleteTaskSilently(taskId: Long) {
        viewModelScope.launch {
            repository.softDeleteTask(taskId)
        }
    }

    fun reorderHabits(orderedIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderHabits(orderedIds)
        }
    }

    fun setGroupHabitsByTimeOfDay(enabled: Boolean) {
        viewModelScope.launch {
            val prefsSnapshot = preferencesRepository.getPreferences()
            preferencesRepository.setGroupHabitsByTimeOfDay(enabled)
            if (enabled && !prefsSnapshot.timeOfDayAutoSortPromptShown) {
                val eligibleCount = repository.countEligibleForTimeOfDayAutoAssign()
                preferencesRepository.setTimeOfDayAutoSortPromptShown(true)
                if (eligibleCount > 0) {
                    _timeOfDayAutoSortPromptEvents.emit(eligibleCount)
                }
            }
        }
    }

    fun toggleTimeOfDaySectionCollapsed(bucket: com.example.data.local.HabitTimeOfDay) {
        viewModelScope.launch {
            preferencesRepository.toggleTimeOfDaySectionCollapsed(bucket)
        }
    }

    fun autoAssignTimeOfDayFromReminders() {
        viewModelScope.launch {
            val updated = repository.autoAssignTimeOfDayFromReminders()
            val message = when (updated) {
                0 -> "No Anytime habits with reminder times found"
                1 -> "Assigned 1 habit by reminder time"
                else -> "Assigned $updated habits by reminder time"
            }
            _snackbarEvents.emit(message)
        }
    }

    fun setTasksFeatureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTasksFeatureEnabled(enabled)
        }
    }

    fun setAssistantShortcutsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAssistantShortcutsEnabled(enabled)
        }
    }

    fun setHabitHidden(habitId: Long, hidden: Boolean) {
        viewModelScope.launch {
            val habitName = if (hidden) {
                runCatching { repository.getHabitWithLogs(habitId)?.habit?.name }.getOrNull()
            } else null
            repository.setHabitHidden(habitId, hidden)
            if (hidden) {
                appContextRef?.let { ctx ->
                    if (!habitName.isNullOrBlank()) {
                        runCatching { DailyHistoryLogger.scrubHabitFromLog(ctx, habitName) }
                    }
                    com.example.notifications.HabitReminderScheduler.cancelReminder(ctx, habitId)
                    com.example.notifications.StreakExpiryNotifications.cancelForHabit(ctx, habitId)
                }
            }
            _snackbarEvents.emit(if (hidden) "Moved to Private Vault" else "Restored to Habits")
        }
    }

    fun setTaskHidden(taskId: Long, hidden: Boolean) {
        viewModelScope.launch {
            repository.setTaskHidden(taskId, hidden)
            if (hidden) {
                appContextRef?.let { ctx ->
                    com.example.notifications.TaskReminderScheduler.cancelTaskReminder(ctx, taskId)
                }
            }
            _snackbarEvents.emit(if (hidden) "Moved to Private Vault" else "Restored to Tasks")
        }
    }

    fun setVaultUnlockMethod(methodName: String) {
        viewModelScope.launch {
            preferencesRepository.setVaultUnlockMethod(methodName)
        }
    }

    suspend fun saveVaultCustomPin(pin: String): Boolean {
        if (!com.example.security.VaultPinHasher.isValidPinFormat(pin)) return false
        val hashed = com.example.security.VaultPinHasher.hashPin(pin)
        val encrypted = SecureKeyStore.encrypt(hashed)
        preferencesRepository.setVaultEncryptedPinHash(encrypted, pin.length)
        return true
    }

    fun removeVaultCustomPin() {
        viewModelScope.launch {
            preferencesRepository.setVaultEncryptedPinHash(null)
        }
    }

    fun setHabitReminderStyle(style: String) {
        viewModelScope.launch { preferencesRepository.setHabitReminderStyle(style) }
    }

    fun setExpiryAlertStyle(style: String) {
        viewModelScope.launch { preferencesRepository.setExpiryAlertStyle(style) }
    }

    fun setExpiryLeadMinutes(minutes: Int) {
        viewModelScope.launch { preferencesRepository.setExpiryLeadMinutes(minutes) }
    }

    fun setTaskReminderStyle(style: String) {
        viewModelScope.launch { preferencesRepository.setTaskReminderStyle(style) }
    }

    fun setRingAlarmInSilentMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setRingAlarmInSilentMode(enabled) }
    }

    fun setVibrateWithAlarm(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVibrateWithAlarm(enabled) }
    }

    fun setAlarmVisualTheme(themeName: String) {
        viewModelScope.launch { preferencesRepository.setAlarmVisualTheme(themeName) }
    }

    fun setAlarmShowStreak(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setAlarmShowStreak(show) }
    }

    fun setAlarmShowReviveCoinProgress(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setAlarmShowReviveCoinProgress(show) }
    }

    fun setAlarmShowAmbientGlow(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setAlarmShowAmbientGlow(show) }
    }

    fun setAlarmRemindLaterMinutes(minutes: Int) {
        viewModelScope.launch { preferencesRepository.setAlarmRemindLaterMinutes(minutes) }
    }

    fun setAlarmSnoozeMinutes(minutes: Int) {
        viewModelScope.launch { preferencesRepository.setAlarmSnoozeMinutes(minutes) }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val encrypted = preferencesRepository.getVaultEncryptedPinHash() ?: return false
        val decoded = SecureKeyStore.decrypt(encrypted) ?: return false
        return com.example.security.VaultPinHasher.verifyPin(pin, decoded)
    }

    fun toggleTaskCompleted(taskId: Long) {
        viewModelScope.launch {
            val result = repository.toggleTaskCompletedWithRecurrence(taskId) ?: return@launch
            if (result.blockedBySubtasks) {
                val count = result.remainingSubtasks
                val noun = if (count == 1) "sub-task" else "sub-tasks"
                _snackbarEvents.emit("Complete $count remaining $noun first")
                return@launch
            }
            if (result.isCompleted) {
                val nextDate = result.spawnedNextTask?.dueLocalDate()
                if (nextDate != null) {
                    val label = com.example.domain.PlanAndTasksDomain.formatShortDate(nextDate)
                    _snackbarEvents.emit("Task completed · Next: $label")
                } else {
                    _snackbarEvents.emit("Task completed")
                }
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.softDeleteTask(taskId)
            _snackbarEvents.emit("Task deleted")
        }
    }

    fun deleteTaskWithUndo(taskId: Long) {
        viewModelScope.launch {
            repository.softDeleteTask(taskId)
            _taskDeletedUndoEvents.emit(taskId)
        }
    }

    fun restoreTask(taskId: Long) {
        viewModelScope.launch {
            repository.restoreTask(taskId)
            _snackbarEvents.emit("Task restored")
        }
    }

    fun postMessage(message: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(message)
        }
    }

    class Factory(
        private val repository: HabitRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HabitViewModel(repository, preferencesRepository) as T
        }
    }
}
