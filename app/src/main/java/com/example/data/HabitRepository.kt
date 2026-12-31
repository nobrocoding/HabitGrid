package com.example.data

import com.example.ai.SecureKeyStore
import com.example.data.local.BackupCoinTransaction
import com.example.data.local.BackupException
import com.example.data.local.BackupHabit
import com.example.data.local.BackupLog
import com.example.data.local.BackupPlanBlock
import com.example.data.local.BackupPreferences
import com.example.data.local.BackupTask
import com.example.data.local.BackupTaskList
import com.example.data.local.ExceptionTag
import com.example.data.local.HabitBackupPayload
import com.example.data.local.HabitDao
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.HabitWithLogs
import com.example.data.local.PlanBlockEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReviveCoinTransactionEntity
import com.example.data.local.SampleDataSeeder
import com.example.data.local.ScheduleType
import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import com.example.data.local.TrackingType
import com.example.domain.ExceptionResolver
import com.example.domain.HabitStackResolver
import com.example.domain.StreakCalculator
import android.content.Context
import com.example.sync.PhoneCalendarSyncClient
import com.example.sync.PhoneCalendarSyncOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

data class CoinRewardEvent(
    val habitName: String,
    val milestoneDays: Int
)

enum class ImportMode {
    REPLACE,
    MERGE
}

data class BackupPreview(
    val payload: HabitBackupPayload,
    val habitCount: Int,
    val logCount: Int,
    val activeStreakCount: Int,
    val coinBalance: Int,
    val coinTransactionCount: Int,
    val exportedAtIso: String,
    val version: Int,
    val exceptionCount: Int = 0,
    val planBlockCount: Int = 0,
    val taskCount: Int = 0
)

class HabitRepository(
    private val dao: HabitDao,
    private val preferencesRepository: PreferencesRepository,
    private val onDataMutated: suspend () -> Unit = {}
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val habitsWithLogs: Flow<List<HabitWithLogs>> = dao.observeHabitsWithLogs()
    val coinBalance: Flow<Int> = dao.observeCoinBalance()
    val coinTransactions: Flow<List<ReviveCoinTransactionEntity>> = dao.observeCoinTransactions()
    val exceptions: Flow<List<HabitExceptionEntity>> = dao.observeAllExceptions()
    val planBlocks: Flow<List<PlanBlockEntity>> = dao.observeAllPlanBlocks()
    val taskLists: Flow<List<TaskListEntity>> = dao.observeAllTaskLists()
    val activeTasks: Flow<List<TaskEntity>> = dao.observeActiveTasks()

    suspend fun getAllExceptions(): List<HabitExceptionEntity> = dao.getAllExceptions()

    suspend fun ensureDefaultTaskList(): TaskListEntity {
        val existing = dao.getAllTaskLists()
        val found = existing.firstOrNull { it.isDefault } ?: existing.firstOrNull()
        if (found != null) return found
        val newList = TaskListEntity(name = "My Tasks", isDefault = true, sortOrder = 0)
        val id = dao.insertTaskList(newList)
        return newList.copy(id = id)
    }

    suspend fun upsertPlanBlock(block: PlanBlockEntity): Long {
        val stamped = block.copy(
            title = block.title.trim().ifBlank { "Time Block" },
            notes = block.notes.trim(),
            durationMinutes = block.durationMinutes.coerceIn(15, 720),
            startMinutes = block.startMinutes.coerceIn(0, 23 * 60 + 59),
            updatedAtMillis = System.currentTimeMillis()
        )
        val savedId = if (stamped.id == 0L) {
            dao.insertPlanBlock(stamped)
        } else {
            dao.updatePlanBlock(stamped)
            stamped.id
        }
        return savedId
    }

    suspend fun togglePlanBlockCompleted(blockId: Long): Boolean? {
        val existing = dao.getPlanBlockById(blockId) ?: return null
        val next = !existing.isCompleted
        dao.updatePlanBlock(existing.copy(isCompleted = next, updatedAtMillis = System.currentTimeMillis()))
        return next
    }

    suspend fun deletePlanBlock(blockId: Long) {
        dao.deletePlanBlockById(blockId)
    }

    suspend fun upsertTaskList(list: TaskListEntity): Long {
        val clean = list.copy(name = list.name.trim().ifBlank { "Tasks" })
        return if (clean.id == 0L) {
            dao.insertTaskList(clean)
        } else {
            dao.updateTaskList(clean)
            clean.id
        }
    }

    suspend fun upsertTask(task: TaskEntity): Long {
        val listId = if (task.listId > 0L) task.listId else ensureDefaultTaskList().id
        val clean = task.copy(
            listId = listId,
            title = task.title.trim().ifBlank { "Untitled task" },
            notes = task.notes.trim(),
            updatedAtMillis = System.currentTimeMillis(),
            isDeleted = false
        )
        val savedId = if (clean.id == 0L) {
            dao.insertTask(clean)
        } else {
            dao.updateTask(clean)
            clean.id
        }
        return savedId
    }

    suspend fun toggleTaskCompleted(taskId: Long): Boolean? {
        val existing = dao.getTaskById(taskId) ?: return null
        val now = System.currentTimeMillis()
        val next = !existing.isCompleted
        dao.updateTask(
            existing.copy(
                isCompleted = next,
                completedAtMillis = if (next) now else null,
                updatedAtMillis = now
            )
        )
        return next
    }

    suspend fun softDeleteTask(taskId: Long) {
        dao.softDeleteTask(taskId, System.currentTimeMillis())
    }

    suspend fun restoreTask(taskId: Long) {
        val existing = dao.getTaskById(taskId) ?: return
        dao.updateTask(existing.copy(isDeleted = false, updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun scheduleTaskOnPlan(
        task: TaskEntity,
        epochDay: Long,
        startMinutes: Int,
        durationMinutes: Int = 30,
        colorArgb: Long = 0xFF3B82F6L
    ): Long {
        val updatedTask = task.copy(
            dueEpochDay = epochDay,
            dueMinutes = startMinutes,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.updateTask(updatedTask)
        return upsertPlanBlock(
            PlanBlockEntity(
                title = task.title,
                notes = task.notes,
                epochDay = epochDay,
                startMinutes = startMinutes,
                durationMinutes = durationMinutes.coerceIn(15, 720),
                colorArgb = colorArgb,
                iconKey = "task",
                isCompleted = task.isCompleted,
                sourceTaskId = task.id
            )
        )
    }

    suspend fun syncPhoneCalendar(
        context: Context,
        today: LocalDate = LocalDate.now()
    ): PhoneCalendarSyncOutcome =
        PhoneCalendarSyncClient.syncPhoneCalendar(context, dao, preferencesRepository, today)

    suspend fun writeLocalBlockToPhoneCalendar(
        context: Context,
        block: PlanBlockEntity
    ): Result<String> =
        PhoneCalendarSyncClient.writeLocalBlockToPhoneCalendar(context, preferencesRepository, block)

    suspend fun removeAllPhoneCalendarBlocks() {
        val phoneBlocks = dao.getAllPlanBlocks().filter { PhoneCalendarSyncClient.isPhoneCalendarBlock(it) }
        phoneBlocks.forEach { dao.deletePlanBlockById(it.id) }
    }

    suspend fun addException(
        tag: ExceptionTag,
        customLabel: String,
        startEpochDay: Long,
        endEpochDay: Long,
        appliesToAllActive: Boolean,
        selectedHabitIds: Set<Long>
    ): Long {
        val start = minOf(startEpochDay, endEpochDay)
        val end = maxOf(startEpochDay, endEpochDay)
        val id = dao.insertException(
            HabitExceptionEntity(
                tag = tag.name,
                customLabel = if (tag == ExceptionTag.CUSTOM) customLabel.trim() else "",
                startEpochDay = start,
                endEpochDay = end,
                appliesToAllActive = appliesToAllActive,
                habitIdsCsv = if (appliesToAllActive) "" else ExceptionResolver.buildHabitIdsCsv(selectedHabitIds),
                createdAtMillis = System.currentTimeMillis()
            )
        )
        onDataMutated()
        return id
    }

    suspend fun updateException(exception: HabitExceptionEntity) {
        val start = minOf(exception.startEpochDay, exception.endEpochDay)
        val end = maxOf(exception.startEpochDay, exception.endEpochDay)
        val parsed = exception.parsedTag()
        dao.updateException(
            exception.copy(
                tag = parsed.name,
                customLabel = if (parsed == ExceptionTag.CUSTOM) exception.customLabel.trim() else "",
                startEpochDay = start,
                endEpochDay = end,
                habitIdsCsv = if (exception.appliesToAllActive) "" else exception.habitIdsCsv
            )
        )
        onDataMutated()
    }

    suspend fun endExceptionEarly(exceptionId: Long, today: LocalDate = LocalDate.now()) {
        val existing = dao.getExceptionById(exceptionId) ?: return
        val yesterdayEpoch = today.toEpochDay() - 1L
        if (existing.startEpochDay >= today.toEpochDay()) {
            // Starts today or in the future: ending it simply removes it.
            dao.deleteExceptionById(exceptionId)
        } else {
            // Already started in the past: preserve past protected days and end yesterday.
            dao.updateException(existing.copy(endEpochDay = yesterdayEpoch))
        }
        onDataMutated()
    }

    suspend fun deleteException(exceptionId: Long) {
        dao.deleteExceptionById(exceptionId)
        onDataMutated()
    }

    /** One-tap Sick today toggle (day-by-day, no end date required). Returns true if now active. */
    suspend fun toggleSickToday(today: LocalDate = LocalDate.now()): Boolean {
        val existing = ExceptionResolver.findSickTodayException(dao.getAllExceptions(), today)
        val nowActive = if (existing != null) {
            dao.deleteExceptionById(existing.id)
            false
        } else {
            val todayEpoch = today.toEpochDay()
            dao.insertException(
                HabitExceptionEntity(
                    tag = ExceptionTag.SICK.name,
                    customLabel = "",
                    startEpochDay = todayEpoch,
                    endEpochDay = todayEpoch,
                    appliesToAllActive = true,
                    habitIdsCsv = "",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            true
        }
        onDataMutated()
        return nowActive
    }

    fun observeHabitWithLogs(habitId: Long): Flow<HabitWithLogs?> =
        dao.observeHabitWithLogs(habitId)

    suspend fun getAllHabits(): List<HabitEntity> = dao.getAllHabits()

    suspend fun getHabitWithLogs(habitId: Long): HabitWithLogs? = dao.getHabitWithLogs(habitId)

    suspend fun seedInitialDataIfNeeded() {
        SampleDataSeeder.seedIfFirstLaunch(dao, preferencesRepository)
    }

    suspend fun createHabit(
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
        dailyTargetDecimal: Double? = null
    ): Long {
        val nextSort = dao.getMaxSortOrder() + 1
        val safeDecimalTarget = if (trackingType == TrackingType.BINARY) null
        else dailyTargetDecimal?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
        val effectiveTarget = safeDecimalTarget ?: dailyTarget.coerceAtLeast(1).toDouble()
        val normalizedTarget = if (trackingType == TrackingType.BINARY) 1
        else effectiveTarget.roundToInt().coerceAtLeast(1)
        val storedDecimalTarget = if (
            trackingType == TrackingType.COUNTABLE &&
            safeDecimalTarget != null &&
            abs(safeDecimalTarget - normalizedTarget.toDouble()) >= 0.0001
        ) safeDecimalTarget else null
        val safeQuickStep = if (quickStep.isNaN() || quickStep.isInfinite() || quickStep <= 0.0) 1.0 else quickStep
        val normalizedScheduleCount = when (scheduleType) {
            ScheduleType.TIMES_PER_WEEK -> scheduleTargetCount.coerceIn(1, 6)
            ScheduleType.TIMES_PER_MONTH -> scheduleTargetCount.coerceIn(1, 28)
            ScheduleType.INTERVAL -> scheduleTargetCount.coerceIn(2, 30)
            else -> scheduleTargetCount.coerceAtLeast(1)
        }
        val validParentId = stackedAfterHabitId?.takeIf { candidateId ->
            dao.getHabitById(candidateId)?.let { !it.isArchived } == true
        }
        val id = dao.insertHabit(
            HabitEntity(
                name = name.trim(),
                description = description.trim(),
                iconKey = iconKey,
                colorArgb = colorArgb,
                trackingType = trackingType,
                dailyTarget = normalizedTarget,
                unit = if (trackingType == TrackingType.BINARY) "" else unit.trim(),
                isArchived = false,
                sortOrder = nextSort,
                createdAtEpochDay = LocalDate.now().toEpochDay(),
                highestRewardedMilestone = 0,
                scheduledHour = scheduledHour,
                scheduledMinute = scheduledMinute,
                scheduledDaysMask = scheduledDaysMask,
                reminderEnabled = reminderEnabled && scheduledHour != null && scheduledMinute != null,
                scheduleType = scheduleType,
                scheduleTargetCount = normalizedScheduleCount,
                polarity = polarity,
                stackedAfterHabitId = validParentId,
                quickStep = if (trackingType == TrackingType.BINARY) 1.0 else safeQuickStep,
                dailyTargetDecimal = storedDecimalTarget
            )
        )
        onDataMutated()
        return id
    }

    suspend fun setHabitPaused(
        habitId: Long,
        paused: Boolean,
        pauseUntilEpochDay: Long? = null,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        val existing = dao.getHabitById(habitId) ?: return
        val updated = if (paused) {
            existing.copy(
                isPaused = true,
                pausedSinceEpochDay = existing.pausedSinceEpochDay ?: todayEpochDay,
                pauseUntilEpochDay = pauseUntilEpochDay
            )
        } else {
            existing.copy(
                isPaused = false,
                pausedSinceEpochDay = null,
                pauseUntilEpochDay = null
            )
        }
        dao.updateHabit(updated)
        onDataMutated()
    }

    suspend fun updateHabit(habit: HabitEntity) {
        val safeDecimal = if (habit.trackingType == TrackingType.BINARY) null
        else habit.dailyTargetDecimal?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
        val normalizedTarget = if (habit.trackingType == TrackingType.BINARY) 1
        else (safeDecimal ?: habit.dailyTarget.coerceAtLeast(1).toDouble()).roundToInt().coerceAtLeast(1)
        val storedDecimal = if (
            habit.trackingType == TrackingType.COUNTABLE &&
            safeDecimal != null &&
            abs(safeDecimal - normalizedTarget.toDouble()) >= 0.0001
        ) safeDecimal else null
        val safeQuickStep = if (habit.trackingType == TrackingType.BINARY) 1.0 else habit.effectiveQuickStep()
        val allHabits = dao.getAllHabits()
        val candidateParent = habit.stackedAfterHabitId
        val safeParentId = if (
            candidateParent != null &&
            !habit.isArchived &&
            allHabits.any { it.id == candidateParent && !it.isArchived } &&
            !HabitStackResolver.wouldCreateCycle(allHabits, habit.id, candidateParent)
        ) {
            candidateParent
        } else {
            null
        }
        dao.updateHabit(
            habit.copy(
                name = habit.name.trim(),
                description = habit.description.trim(),
                dailyTarget = normalizedTarget,
                dailyTargetDecimal = storedDecimal,
                quickStep = safeQuickStep,
                unit = if (habit.trackingType == TrackingType.BINARY) "" else habit.unit.trim(),
                reminderEnabled = habit.reminderEnabled && habit.scheduledHour != null && habit.scheduledMinute != null,
                stackedAfterHabitId = safeParentId
            )
        )
        onDataMutated()
    }

    suspend fun setArchived(habitId: Long, archived: Boolean) {
        dao.archiveHabitAndRelink(habitId, archived)
        onDataMutated()
    }

    suspend fun deleteHabit(habitId: Long) {
        dao.deleteHabitAndRelink(habitId)
        onDataMutated()
    }

    /**
     * Toggles today's binary log. Returns a [CoinRewardEvent] if a new 30-day milestone coin was awarded.
     */
    suspend fun toggleBinaryDay(habitId: Long, epochDay: Long): CoinRewardEvent? {
        val existing = dao.getLogForDay(habitId, epochDay)
        val preservedNote = existing?.cleanNote()
        if ((existing?.count ?: 0) >= 1 && existing?.isRevived != true) {
            if (preservedNote != null) {
                dao.upsertLog(
                    HabitLogEntity(
                        habitId = habitId,
                        epochDay = epochDay,
                        count = 0,
                        isRevived = false,
                        completedAtEpochMillis = null,
                        decimalCount = null,
                        note = preservedNote
                    )
                )
            } else {
                dao.deleteLog(habitId, epochDay)
            }
            onDataMutated()
            return null
        } else {
            dao.upsertLog(
                HabitLogEntity(
                    habitId = habitId,
                    epochDay = epochDay,
                    count = 1,
                    isRevived = false,
                    completedAtEpochMillis = System.currentTimeMillis(),
                    note = preservedNote
                )
            )
            val reward = evaluateAndGrantMilestoneCoin(habitId)
            onDataMutated()
            return reward
        }
    }

    suspend fun markCompletedToday(habitId: Long, epochDay: Long = LocalDate.now().toEpochDay()): CoinRewardEvent? {
        val habit = dao.getHabitById(habitId) ?: return null
        val existing = dao.getLogForDay(habitId, epochDay)
        val targetValue = habit.effectiveDailyTarget()
        val nextValue = maxOf(existing?.effectiveCount() ?: 0.0, targetValue)
        return setCountForDayDecimal(habitId, epochDay, nextValue)
    }

    suspend fun incrementDay(habitId: Long, epochDay: Long, delta: Int = 1): CoinRewardEvent? {
        return incrementDayDecimal(habitId, epochDay, delta.toDouble())
    }

    suspend fun incrementDayDecimal(habitId: Long, epochDay: Long, delta: Double): CoinRewardEvent? {
        val habit = dao.getHabitById(habitId) ?: return null
        val existing = dao.getLogForDay(habitId, epochDay)
        if (habit.trackingType == TrackingType.BINARY) {
            return toggleBinaryDay(habitId, epochDay)
        }
        val baseValue = if (existing?.isRevived == true) 0.0 else (existing?.effectiveCount() ?: 0.0)
        // Round to 4 decimals to eliminate IEEE 754 drift (e.g., 0.1 + 0.2 = 0.30000000000000004).
        val rawNext = (baseValue + delta).coerceAtLeast(0.0)
        val next = (rawNext * 10_000.0).roundToInt() / 10_000.0
        return setCountForDayDecimal(habitId, epochDay, next)
    }

    suspend fun setCountForDay(habitId: Long, epochDay: Long, count: Int): CoinRewardEvent? {
        return setCountForDayDecimal(habitId, epochDay, count.coerceAtLeast(0).toDouble())
    }

    suspend fun setCountForDayDecimal(habitId: Long, epochDay: Long, value: Double): CoinRewardEvent? {
        val safeValue = if (value.isNaN() || value.isInfinite()) 0.0
        else ((value.coerceAtLeast(0.0)) * 10_000.0).roundToInt() / 10_000.0
        val existing = dao.getLogForDay(habitId, epochDay)
        val preservedNote = existing?.cleanNote()
        if (safeValue <= 0.0001) {
            if (preservedNote != null) {
                dao.upsertLog(
                    HabitLogEntity(
                        habitId = habitId,
                        epochDay = epochDay,
                        count = 0,
                        isRevived = false,
                        completedAtEpochMillis = null,
                        decimalCount = null,
                        note = preservedNote
                    )
                )
            } else {
                dao.deleteLog(habitId, epochDay)
            }
            onDataMutated()
            return null
        }
        val isWhole = abs(safeValue - safeValue.roundToInt().toDouble()) < 0.0001
        val legacyCount = if (safeValue > 0.0 && safeValue < 1.0) 1 else safeValue.roundToInt()
        val storedDecimal = if (isWhole) null else safeValue
        val timestamp = existing?.completedAtEpochMillis ?: System.currentTimeMillis()
        // Explicitly setting a real count clears isRevived so real effort replaces a revived marker,
        // while keeping any 1-line note attached to this date.
        dao.upsertLog(
            HabitLogEntity(
                habitId = habitId,
                epochDay = epochDay,
                count = legacyCount,
                isRevived = false,
                completedAtEpochMillis = timestamp,
                decimalCount = storedDecimal,
                note = preservedNote
            )
        )
        val reward = evaluateAndGrantMilestoneCoin(habitId)
        onDataMutated()
        return reward
    }

    /**
     * Saves or clears a short 1-line note on any date without altering its completion value or streak status.
     * Deletes the row only if the note is cleared and there is no logged value or revived flag.
     */
    suspend fun saveNoteForDay(habitId: Long, epochDay: Long, rawNote: String?) {
        val cleaned = rawNote?.trim()?.replace('\n', ' ')?.take(140)?.takeIf { it.isNotEmpty() }
        val existing = dao.getLogForDay(habitId, epochDay)
        if (existing == null) {
            if (cleaned == null) return
            dao.upsertLog(
                HabitLogEntity(
                    habitId = habitId,
                    epochDay = epochDay,
                    count = 0,
                    isRevived = false,
                    completedAtEpochMillis = null,
                    decimalCount = null,
                    note = cleaned
                )
            )
        } else if (cleaned == null && existing.effectiveCount() <= 0.0001 && !existing.isRevived) {
            dao.deleteLog(habitId, epochDay)
        } else {
            dao.upsertLog(existing.copy(note = cleaned))
        }
        onDataMutated()
    }

    /**
     * Idempotently checks whether the habit reached a new 30-day milestone (30, 60, 90, ...).
     * Never double-claims because [HabitEntity.highestRewardedMilestone] only moves forward.
     */
    private suspend fun evaluateAndGrantMilestoneCoin(
        habitId: Long,
        today: LocalDate = LocalDate.now()
    ): CoinRewardEvent? {
        val habit = dao.getHabitById(habitId) ?: return null
        if (habit.isArchived) return null
        val logs = dao.getLogsForHabit(habitId)
        val logsMap = StreakCalculator.logEntitiesByEpochDay(logs)
        val exceptionsList = dao.getAllExceptions()
        val prefs = preferencesRepository.getPreferences()
        val currentStreak = StreakCalculator.calculateCurrentStreakFromLogs(
            habit = habit,
            logsByDay = logsMap,
            today = today,
            weekStartDay = prefs.weekStartDay.dayOfWeek,
            globalVacationEnabled = prefs.vacationModeEnabled,
            globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
            exceptions = exceptionsList
        )
        val eligible = StreakCalculator.eligibleMilestoneReward(currentStreak, habit.highestRewardedMilestone)
            ?: return null

        val updatedRows = dao.updateHighestRewardedMilestone(habitId, eligible)
        if (updatedRows > 0) {
            dao.insertCoinTransaction(
                ReviveCoinTransactionEntity(
                    habitId = habit.id,
                    habitName = habit.name,
                    delta = +1,
                    milestoneOrStreakDays = eligible,
                    epochDay = today.toEpochDay(),
                    timestampMillis = System.currentTimeMillis(),
                    note = "$eligible-day streak milestone"
                )
            )
            return CoinRewardEvent(habitName = habit.name, milestoneDays = eligible)
        }
        return null
    }

    suspend fun reviveExpiredStreak(
        habitId: Long,
        missedEpochDays: List<Long>,
        previousStreak: Int,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val habit = dao.getHabitById(habitId) ?: return false
        if (habit.isArchived) return false
        val revived = dao.reviveMissedDays(
            habitId = habit.id,
            habitName = habit.name,
            missedEpochDays = missedEpochDays,
            previousStreak = previousStreak,
            todayEpochDay = today.toEpochDay()
        )
        if (revived) {
            onDataMutated()
        }
        return revived
    }

    suspend fun clearSampleData() {
        val habits = dao.getAllHabits()
        val samples = habits.filter { it.name in SampleDataSeeder.SAMPLE_NAMES }
        for (sample in samples) {
            dao.deleteHabitAndRelink(sample.id)
        }
        onDataMutated()
    }

    suspend fun resetAllData() {
        dao.clearAllData()
        onDataMutated()
    }

    suspend fun exportBackupJson(includeGeminiApiKey: Boolean = false): String = withContext(Dispatchers.Default) {
        val habits = dao.getAllHabits()
        val logs = dao.getAllLogs()
        val txs = dao.getAllCoinTransactions()
        val exceptionsList = dao.getAllExceptions()
        val localPlanBlocks = dao.getAllPlanBlocks().filter { !it.isExternalCalendarEvent }
        val localTaskLists = dao.getAllTaskLists()
        val localTasks = dao.getAllTasksIncludingDeleted().filter { !it.isDeleted }
        val prefs = preferencesRepository.getPreferences()
        val optionalKey = if (includeGeminiApiKey) {
            preferencesRepository.getEncryptedApiKey()?.let { SecureKeyStore.decrypt(it) }
        } else {
            null
        }
        val payload = HabitBackupPayload(
            version = 9,
            exportedAtIso = Instant.now().toString(),
            habits = habits.map { h ->
                BackupHabit(
                    id = h.id,
                    name = h.name,
                    description = h.description,
                    iconKey = h.iconKey,
                    colorArgb = h.colorArgb,
                    trackingType = h.trackingType,
                    dailyTarget = h.dailyTarget,
                    unit = h.unit,
                    isArchived = h.isArchived,
                    sortOrder = h.sortOrder,
                    createdAtIsoDate = LocalDate.ofEpochDay(h.createdAtEpochDay).toString(),
                    highestRewardedMilestone = h.highestRewardedMilestone,
                    scheduledHour = h.scheduledHour,
                    scheduledMinute = h.scheduledMinute,
                    scheduledDaysMask = h.scheduledDaysMask,
                    reminderEnabled = h.reminderEnabled,
                    scheduleType = h.scheduleType,
                    scheduleTargetCount = h.scheduleTargetCount,
                    polarity = h.polarity,
                    isPaused = h.isPaused,
                    pausedSinceIsoDate = h.pausedSinceEpochDay?.let { LocalDate.ofEpochDay(it).toString() },
                    pauseUntilIsoDate = h.pauseUntilEpochDay?.let { LocalDate.ofEpochDay(it).toString() },
                    stackedAfterHabitId = h.stackedAfterHabitId,
                    quickStep = h.effectiveQuickStep(),
                    dailyTargetDecimal = h.dailyTargetDecimal
                )
            },
            logs = logs.map { l ->
                BackupLog(
                    habitId = l.habitId,
                    isoDate = LocalDate.ofEpochDay(l.epochDay).toString(),
                    count = l.count,
                    isRevived = l.isRevived,
                    completedAtEpochMillis = l.completedAtEpochMillis,
                    decimalCount = l.decimalCount,
                    note = l.cleanNote()
                )
            },
            coinTransactions = txs.map { tx ->
                BackupCoinTransaction(
                    id = tx.id,
                    habitId = tx.habitId,
                    habitName = tx.habitName,
                    delta = tx.delta,
                    milestoneOrStreakDays = tx.milestoneOrStreakDays,
                    isoDate = LocalDate.ofEpochDay(tx.epochDay).toString(),
                    timestampMillis = tx.timestampMillis,
                    note = tx.note
                )
            },
            exceptions = exceptionsList.map { ex ->
                BackupException(
                    id = ex.id,
                    tag = ex.tag,
                    customLabel = ex.customLabel,
                    startIsoDate = LocalDate.ofEpochDay(ex.startEpochDay).toString(),
                    endIsoDate = LocalDate.ofEpochDay(ex.endEpochDay).toString(),
                    appliesToAllActive = ex.appliesToAllActive,
                    habitIds = ex.targetHabitIds().sorted(),
                    createdAtMillis = ex.createdAtMillis
                )
            },
            planBlocks = localPlanBlocks.map { b ->
                BackupPlanBlock(
                    id = b.id,
                    title = b.title,
                    notes = b.notes,
                    isoDate = LocalDate.ofEpochDay(b.epochDay).toString(),
                    startMinutes = b.startMinutes,
                    durationMinutes = b.durationMinutes,
                    colorArgb = b.colorArgb,
                    iconKey = b.iconKey,
                    isCompleted = b.isCompleted,
                    isWindDown = b.isWindDown,
                    sourceHabitId = b.sourceHabitId,
                    sourceTaskId = b.sourceTaskId,
                    updatedAtMillis = b.updatedAtMillis
                )
            },
            taskLists = localTaskLists.map { list ->
                BackupTaskList(
                    id = list.id,
                    name = list.name,
                    colorArgb = list.colorArgb,
                    isDefault = list.isDefault,
                    sortOrder = list.sortOrder
                )
            },
            tasks = localTasks.map { t ->
                BackupTask(
                    id = t.id,
                    listId = t.listId,
                    title = t.title,
                    notes = t.notes,
                    dueIsoDate = t.dueEpochDay?.let { LocalDate.ofEpochDay(it).toString() },
                    dueMinutes = t.dueMinutes,
                    isPriority = t.isPriority,
                    isCompleted = t.isCompleted,
                    completedAtMillis = t.completedAtMillis,
                    updatedAtMillis = t.updatedAtMillis
                )
            },
            preferences = BackupPreferences(
                themeMode = prefs.themeMode.name,
                seedPaletteKey = prefs.seedPalette.key,
                highContrastEnabled = prefs.highContrastEnabled,
                weekStartDay = prefs.weekStartDay.name,
                gridDensity = prefs.gridDensity.name,
                celebrationSoundEnabled = prefs.celebrationSoundEnabled,
                confettiEnabled = prefs.confettiEnabled,
                hapticsEnabled = prefs.hapticsEnabled,
                vacationModeEnabled = prefs.vacationModeEnabled,
                aiSelectedModelId = prefs.aiSelectedModelId,
                customUnits = prefs.customUnits,
                quickSettingsTileHabitIds = prefs.quickTileHabitIds
            ),
            exportedGeminiApiKey = optionalKey
        )
        json.encodeToString(HabitBackupPayload.serializer(), payload)
    }

    suspend fun parseBackupPreview(rawJson: String): Result<BackupPreview> = withContext(Dispatchers.Default) {
        runCatching {
            val payload = json.decodeFromString(HabitBackupPayload.serializer(), rawJson)
            val today = LocalDate.now()
            val logsByHabit = payload.logs.groupBy { it.habitId }
            val activeStreaks = payload.habits.count { bh ->
                if (bh.isArchived) return@count false
                val entity = HabitEntity(
                    id = bh.id,
                    name = bh.name,
                    trackingType = bh.trackingType,
                    dailyTarget = if (bh.trackingType == TrackingType.BINARY) 1 else bh.dailyTarget.coerceAtLeast(1),
                    createdAtEpochDay = today.toEpochDay()
                )
                val logEntities = logsByHabit[bh.id].orEmpty().mapNotNull { bl ->
                    val epoch = runCatching { LocalDate.parse(bl.isoDate).toEpochDay() }.getOrNull()
                        ?: return@mapNotNull null
                    HabitLogEntity(bh.id, epoch, bl.count, bl.isRevived)
                }
                StreakCalculator.calculateCurrentStreakFromLogs(
                    entity,
                    StreakCalculator.logEntitiesByEpochDay(logEntities),
                    today
                ) > 0
            }
            val coinBal = payload.coinTransactions.sumOf { it.delta }.coerceAtLeast(0)
            val incomingExceptionPreview = payload.exceptions
            BackupPreview(
                payload = payload,
                habitCount = payload.habits.size,
                logCount = payload.logs.size,
                activeStreakCount = activeStreaks,
                coinBalance = coinBal,
                coinTransactionCount = payload.coinTransactions.size,
                exportedAtIso = payload.exportedAtIso,
                version = payload.version,
                exceptionCount = incomingExceptionPreview.size,
                planBlockCount = payload.planBlocks.size,
                taskCount = payload.tasks.size
            )
        }
    }

    suspend fun importBackupJson(
        rawJson: String,
        mode: ImportMode = ImportMode.REPLACE
    ): Result<Int> = withContext(Dispatchers.Default) {
        runCatching {
            val payload = json.decodeFromString(HabitBackupPayload.serializer(), rawJson)
            val validHabitIds = payload.habits.map { it.id }.toSet()
            val incomingHabits = payload.habits.map { bh ->
                val createdEpoch = runCatching { LocalDate.parse(bh.createdAtIsoDate).toEpochDay() }
                    .getOrElse { LocalDate.now().toEpochDay() }
                HabitEntity(
                    id = bh.id,
                    name = bh.name.ifBlank { "Untitled Habit" },
                    description = bh.description,
                    iconKey = bh.iconKey,
                    colorArgb = bh.colorArgb,
                    trackingType = bh.trackingType,
                    dailyTarget = if (bh.trackingType == TrackingType.BINARY) 1 else bh.dailyTarget.coerceAtLeast(1),
                    unit = bh.unit,
                    isArchived = bh.isArchived,
                    sortOrder = bh.sortOrder,
                    createdAtEpochDay = createdEpoch,
                    highestRewardedMilestone = bh.highestRewardedMilestone.coerceAtLeast(0),
                    scheduledHour = bh.scheduledHour,
                    scheduledMinute = bh.scheduledMinute,
                    scheduledDaysMask = bh.scheduledDaysMask,
                    reminderEnabled = bh.reminderEnabled,
                    scheduleType = bh.scheduleType,
                    scheduleTargetCount = bh.scheduleTargetCount,
                    polarity = bh.polarity,
                    isPaused = bh.isPaused,
                    pausedSinceEpochDay = bh.pausedSinceIsoDate?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() },
                    pauseUntilEpochDay = bh.pauseUntilIsoDate?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() },
                    stackedAfterHabitId = bh.stackedAfterHabitId?.takeIf { it in validHabitIds },
                    quickStep = if (bh.quickStep > 0.0) bh.quickStep else 1.0,
                    dailyTargetDecimal = bh.dailyTargetDecimal?.takeIf { it > 0.0 }
                )
            }
            val incomingLogs = payload.logs.mapNotNull { bl ->
                val effectiveVal = bl.decimalCount ?: bl.count.toDouble()
                val cleanedNote = bl.note?.trim()?.replace('\n', ' ')?.take(140)?.takeIf { it.isNotEmpty() }
                if (bl.habitId !in validHabitIds || (effectiveVal <= 0.0 && !bl.isRevived && cleanedNote == null)) return@mapNotNull null
                val epoch = runCatching { LocalDate.parse(bl.isoDate).toEpochDay() }.getOrNull()
                    ?: return@mapNotNull null
                HabitLogEntity(
                    habitId = bl.habitId,
                    epochDay = epoch,
                    count = if (bl.isRevived && bl.count <= 0) 1 else bl.count,
                    isRevived = bl.isRevived,
                    completedAtEpochMillis = bl.completedAtEpochMillis,
                    decimalCount = bl.decimalCount?.takeIf { it > 0.0 },
                    note = cleanedNote
                )
            }
            val incomingTxs = payload.coinTransactions.mapNotNull { bt ->
                val epoch = runCatching { LocalDate.parse(bt.isoDate).toEpochDay() }.getOrNull()
                    ?: return@mapNotNull null
                ReviveCoinTransactionEntity(
                    id = bt.id,
                    habitId = bt.habitId,
                    habitName = bt.habitName,
                    delta = bt.delta,
                    milestoneOrStreakDays = bt.milestoneOrStreakDays,
                    epochDay = epoch,
                    timestampMillis = bt.timestampMillis,
                    note = bt.note
                )
            }

            val incomingExceptions = payload.exceptions.mapNotNull { be ->
                val startEpoch = runCatching { LocalDate.parse(be.startIsoDate).toEpochDay() }.getOrNull()
                    ?: return@mapNotNull null
                val endEpoch = runCatching { LocalDate.parse(be.endIsoDate).toEpochDay() }.getOrNull()
                    ?: startEpoch
                val mappedIds = be.habitIds.filter { it in validHabitIds }.toSet()
                HabitExceptionEntity(
                    id = be.id,
                    tag = ExceptionTag.fromName(be.tag).name,
                    customLabel = be.customLabel.trim(),
                    startEpochDay = minOf(startEpoch, endEpoch),
                    endEpochDay = maxOf(startEpoch, endEpoch),
                    appliesToAllActive = be.appliesToAllActive,
                    habitIdsCsv = if (be.appliesToAllActive) "" else ExceptionResolver.buildHabitIdsCsv(mappedIds),
                    createdAtMillis = be.createdAtMillis
                )
            }

            val incomingTaskLists = if (payload.taskLists.isNotEmpty()) {
                payload.taskLists.map { tl ->
                    TaskListEntity(
                        id = tl.id,
                        name = tl.name.ifBlank { "My Tasks" },
                        colorArgb = tl.colorArgb,
                        isDefault = tl.isDefault,
                        sortOrder = tl.sortOrder
                    )
                }
            } else {
                listOf(TaskListEntity(id = 1L, name = "My Tasks", isDefault = true, sortOrder = 0))
            }
            val validListIds = incomingTaskLists.map { it.id }.toSet()
            val fallbackListId = incomingTaskLists.firstOrNull { it.isDefault }?.id ?: incomingTaskLists.first().id
            val incomingTasks = payload.tasks.map { bt ->
                TaskEntity(
                    id = bt.id,
                    listId = bt.listId.takeIf { it in validListIds } ?: fallbackListId,
                    title = bt.title.ifBlank { "Untitled task" },
                    notes = bt.notes,
                    dueEpochDay = bt.dueIsoDate?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() },
                    dueMinutes = bt.dueMinutes,
                    isPriority = bt.isPriority,
                    isCompleted = bt.isCompleted,
                    completedAtMillis = bt.completedAtMillis,
                    updatedAtMillis = bt.updatedAtMillis
                )
            }
            val incomingPlanBlocks = payload.planBlocks.mapNotNull { bb ->
                val epoch = runCatching { LocalDate.parse(bb.isoDate).toEpochDay() }.getOrNull()
                    ?: return@mapNotNull null
                PlanBlockEntity(
                    id = bb.id,
                    title = bb.title.ifBlank { "Time Block" },
                    notes = bb.notes,
                    epochDay = epoch,
                    startMinutes = bb.startMinutes.coerceIn(0, 23 * 60 + 59),
                    durationMinutes = bb.durationMinutes.coerceIn(15, 720),
                    colorArgb = bb.colorArgb,
                    iconKey = bb.iconKey,
                    isCompleted = bb.isCompleted,
                    isWindDown = bb.isWindDown,
                    sourceHabitId = bb.sourceHabitId?.takeIf { it in validHabitIds },
                    sourceTaskId = bb.sourceTaskId,
                    updatedAtMillis = bb.updatedAtMillis
                )
            }

            if (mode == ImportMode.REPLACE) {
                val sanitizedHabits = HabitStackResolver.sanitizeStackLinks(incomingHabits)
                dao.replaceAllData(
                    habits = sanitizedHabits,
                    logs = incomingLogs,
                    transactions = incomingTxs,
                    exceptions = incomingExceptions,
                    planBlocks = if (payload.planBlocks.isNotEmpty() || payload.version >= 9) incomingPlanBlocks else null,
                    taskLists = if (payload.taskLists.isNotEmpty() || payload.version >= 9) incomingTaskLists else null,
                    tasks = if (payload.tasks.isNotEmpty() || payload.version >= 9) incomingTasks else null
                )
                payload.preferences?.let { preferencesRepository.applyBackupPreferences(it) }
                payload.exportedGeminiApiKey?.takeIf { it.isNotBlank() }?.let { rawKey ->
                    runCatching { SecureKeyStore.encrypt(rawKey) }.getOrNull()?.let { enc ->
                        preferencesRepository.setEncryptedApiKey(enc)
                    }
                }
            } else {
                // MERGE: preserve existing habits, append non-duplicate habits (remapping IDs if colliding),
                // merge logs keeping the higher count / real log over revived, and append new transactions.
                val existingHabits = dao.getAllHabits()
                val existingLogs = dao.getAllLogs()
                val existingTxs = dao.getAllCoinTransactions()

                var nextHabitId = (existingHabits.maxOfOrNull { it.id } ?: 0L) + 1L
                val existingByName = existingHabits.associateBy { it.name.trim().lowercase() }
                val idMap = mutableMapOf<Long, Long>()
                val mergedHabits = existingHabits.toMutableList()
                val newlyAddedRawParents = mutableListOf<Pair<Int, Long>>()

                for (h in incomingHabits) {
                    val match = existingByName[h.name.trim().lowercase()]
                    if (match != null) {
                        idMap[h.id] = match.id
                        val idx = mergedHabits.indexOfFirst { it.id == match.id }
                        if (idx >= 0 && h.highestRewardedMilestone > mergedHabits[idx].highestRewardedMilestone) {
                            mergedHabits[idx] = mergedHabits[idx].copy(
                                highestRewardedMilestone = h.highestRewardedMilestone
                            )
                        }
                    } else {
                        val assignedId = nextHabitId++
                        idMap[h.id] = assignedId
                        val newIndex = mergedHabits.size
                        mergedHabits.add(
                            h.copy(
                                id = assignedId,
                                sortOrder = newIndex,
                                stackedAfterHabitId = null
                            )
                        )
                        h.stackedAfterHabitId?.let { oldParent ->
                            newlyAddedRawParents.add(newIndex to oldParent)
                        }
                    }
                }

                // Remap stack links for newly imported habits after all IDs are assigned.
                for ((idx, oldParentId) in newlyAddedRawParents) {
                    val mappedParent = idMap[oldParentId]
                    if (mappedParent != null) {
                        mergedHabits[idx] = mergedHabits[idx].copy(stackedAfterHabitId = mappedParent)
                    }
                }
                val sanitizedMerged = HabitStackResolver.sanitizeStackLinks(mergedHabits)

                val logMap = existingLogs.associateBy { it.habitId to it.epochDay }.toMutableMap()
                for (l in incomingLogs) {
                    val mappedId = idMap[l.habitId] ?: continue
                    val key = mappedId to l.epochDay
                    val cur = logMap[key]
                    if (cur == null) {
                        logMap[key] = l.copy(habitId = mappedId)
                    } else {
                        val mergedNote = cur.cleanNote() ?: l.cleanNote()
                        val preferIncoming = (cur.isRevived && !l.isRevived) || (l.effectiveCount() > cur.effectiveCount())
                        logMap[key] = if (preferIncoming) {
                            l.copy(habitId = mappedId, note = l.cleanNote() ?: cur.cleanNote())
                        } else {
                            cur.copy(note = mergedNote)
                        }
                    }
                }

                val existingTxKeys = existingTxs.map {
                    Triple(it.habitName, it.epochDay, it.timestampMillis)
                }.toSet()
                var nextTxId = (existingTxs.maxOfOrNull { it.id } ?: 0L) + 1L
                val mergedTxs = existingTxs.toMutableList()
                for (tx in incomingTxs) {
                    val key = Triple(tx.habitName, tx.epochDay, tx.timestampMillis)
                    if (key !in existingTxKeys) {
                        mergedTxs.add(
                            tx.copy(
                                id = nextTxId++,
                                habitId = tx.habitId?.let { idMap[it] }
                            )
                        )
                    }
                }

                val existingExceptions = dao.getAllExceptions()
                val existingExKeys = existingExceptions.map {
                    "${it.tag}|${it.customLabel}|${it.startEpochDay}|${it.endEpochDay}|${it.appliesToAllActive}|${it.habitIdsCsv}"
                }.toSet()
                var nextExId = (existingExceptions.maxOfOrNull { it.id } ?: 0L) + 1L
                val mergedExceptions = existingExceptions.toMutableList()
                for (ex in incomingExceptions) {
                    val remappedIds = ex.targetHabitIds().mapNotNull { idMap[it] }.toSet()
                    val remappedCsv = if (ex.appliesToAllActive) "" else ExceptionResolver.buildHabitIdsCsv(remappedIds)
                    if (!ex.appliesToAllActive && remappedIds.isEmpty()) continue
                    val key = "${ex.tag}|${ex.customLabel}|${ex.startEpochDay}|${ex.endEpochDay}|${ex.appliesToAllActive}|$remappedCsv"
                    if (key !in existingExKeys) {
                        mergedExceptions.add(ex.copy(id = nextExId++, habitIdsCsv = remappedCsv))
                    }
                }

                // Merge Task Lists & Tasks
                val existingLists = dao.getAllTaskLists().toMutableList()
                val existingListByName = existingLists.associateBy { it.name.trim().lowercase() }
                var nextListId = (existingLists.maxOfOrNull { it.id } ?: 0L) + 1L
                val listIdMap = mutableMapOf<Long, Long>()
                for (tl in incomingTaskLists) {
                    val match = existingListByName[tl.name.trim().lowercase()]
                    if (match != null) {
                        listIdMap[tl.id] = match.id
                    } else {
                        val newId = nextListId++
                        listIdMap[tl.id] = newId
                        existingLists.add(tl.copy(id = newId, isDefault = false, sortOrder = existingLists.size))
                    }
                }
                val existingTasks = dao.getAllTasksIncludingDeleted().toMutableList()
                val existingTaskKeys = existingTasks.filter { !it.isDeleted }
                    .map { Triple(it.title.trim().lowercase(), it.dueEpochDay, it.listId) }.toSet()
                var nextTaskId = (existingTasks.maxOfOrNull { it.id } ?: 0L) + 1L
                val taskIdMap = mutableMapOf<Long, Long>()
                for (t in incomingTasks) {
                    val mappedList = listIdMap[t.listId] ?: existingLists.firstOrNull()?.id ?: 1L
                    val key = Triple(t.title.trim().lowercase(), t.dueEpochDay, mappedList)
                    if (key !in existingTaskKeys) {
                        val newId = nextTaskId++
                        taskIdMap[t.id] = newId
                        existingTasks.add(t.copy(id = newId, listId = mappedList))
                    }
                }

                val existingBlocks = dao.getAllPlanBlocks().toMutableList()
                val existingBlockKeys = existingBlocks.map {
                    Triple(it.title.trim().lowercase(), it.epochDay, it.startMinutes)
                }.toSet()
                var nextBlockId = (existingBlocks.maxOfOrNull { it.id } ?: 0L) + 1L
                for (b in incomingPlanBlocks) {
                    val key = Triple(b.title.trim().lowercase(), b.epochDay, b.startMinutes)
                    if (key !in existingBlockKeys) {
                        existingBlocks.add(
                            b.copy(
                                id = nextBlockId++,
                                sourceHabitId = b.sourceHabitId?.let { idMap[it] },
                                sourceTaskId = b.sourceTaskId?.let { taskIdMap[it] }
                            )
                        )
                    }
                }

                dao.replaceAllData(
                    habits = sanitizedMerged,
                    logs = logMap.values.toList(),
                    transactions = mergedTxs,
                    exceptions = mergedExceptions,
                    planBlocks = if (payload.planBlocks.isNotEmpty()) existingBlocks else null,
                    taskLists = if (payload.taskLists.isNotEmpty()) existingLists else null,
                    tasks = if (payload.tasks.isNotEmpty()) existingTasks else null
                )
            }

            onDataMutated()
            incomingHabits.size
        }
    }

    fun computeStreakSummary(habitWithLogs: HabitWithLogs, today: LocalDate = LocalDate.now()) =
        StreakCalculator.computeStats(habitWithLogs.habit, habitWithLogs.logs, today)
}
