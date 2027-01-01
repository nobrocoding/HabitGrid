package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.MainActivity
import com.example.data.local.HabitDao
import com.example.data.local.HabitWithLogs
import com.example.data.local.TaskEntity
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import java.time.LocalDate
import kotlin.math.roundToInt

data class TodayProgressSummary(
    val doneCount: Int,
    val scheduledCount: Int,
    val consistencyPercent: Int,
    val coinBalance: Int
) {
    val progressFraction: Float
        get() = if (scheduledCount <= 0) 0f else (doneCount.toFloat() / scheduledCount.toFloat()).coerceIn(0f, 1f)
}

data class ExpressiveHeatmapData(
    val title: String,
    val subtitle: String,
    val activeDaysLast31: Int,
    val totalDaysWindow: Int,
    val accentArgb: Long?,
    /** 56 cells (14 cols × 4 rows), index 0 = today-55, index 55 = today. */
    val intensityByIndex: IntArray,
    val isSingleHabitMissing: Boolean = false
)

data class SingleHabitGithubHeatmapData(
    val habitId: Long,
    val name: String,
    val iconKey: String,
    val colorArgb: Long,
    val trackingType: TrackingType,
    val streak: Int,
    val todayValue: Double,
    val dailyTarget: Double,
    val unit: String,
    val completedToday: Boolean,
    val totalCheckIns: Int,
    val subtitle: String,
    val intensityByEpochDay: Map<Long, Int>
)

/**
 * Single privacy-enforcing data loader for ALL HabitGrid Home Screen Widgets.
 * Strictly excludes Private Vault / hidden habits (`isHidden == true`), archived habits,
 * hidden tasks (`isHidden == true`), deleted tasks (`isDeleted == true`), and any Revive Coin
 * transactions tied to hidden habits.
 */
object WidgetDataLoader {

    suspend fun loadVisibleActiveHabitsWithLogs(dao: HabitDao): List<HabitWithLogs> {
        return runCatching {
            dao.getAllHabits()
                .filter { !it.isArchived && !it.isHidden }
                .mapNotNull { habit -> dao.getHabitWithLogs(habit.id) }
        }.getOrDefault(emptyList())
    }

    suspend fun loadTodayProgressSummary(
        dao: HabitDao,
        preferences: UserPreferences,
        today: LocalDate = LocalDate.now()
    ): TodayProgressSummary {
        return runCatching {
            val allHabits = dao.getAllHabits()
            val hiddenIds = allHabits.filter { it.isHidden }.map { it.id }.toSet()
            val activeHabits = allHabits
                .filter { !it.isArchived && !it.isHidden }
                .mapNotNull { dao.getHabitWithLogs(it.id) }

            val exceptions = dao.getAllExceptions()
            val todayEpoch = today.toEpochDay()
            var scheduledCount = 0
            var doneCount = 0

            for (hwl in activeHabits) {
                val habit = hwl.habit
                val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
                val isDue = StreakCalculator.isDueToday(
                    habit = habit,
                    logsByDay = logsMap,
                    today = today,
                    weekStartDay = preferences.weekStartDay.dayOfWeek,
                    globalVacationEnabled = preferences.vacationModeEnabled,
                    globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                    exceptions = exceptions
                )
                if (isDue) {
                    scheduledCount++
                    if (StreakCalculator.isSatisfied(habit, logsMap[todayEpoch])) {
                        doneCount++
                    }
                }
            }

            val consistency = if (scheduledCount == 0) {
                if (activeHabits.isEmpty()) 0 else 100
            } else {
                ((doneCount.toFloat() / scheduledCount.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
            }

            val publicCoinBalance = dao.getAllCoinTransactions()
                .filter { tx -> tx.habitId == null || tx.habitId !in hiddenIds }
                .sumOf { it.delta }
                .coerceAtLeast(0)

            TodayProgressSummary(
                doneCount = doneCount,
                scheduledCount = scheduledCount,
                consistencyPercent = consistency,
                coinBalance = publicCoinBalance
            )
        }.getOrDefault(TodayProgressSummary(0, 0, 0, 0))
    }

    /**
     * Loads the exact 14×4 (56 days = Last 8 weeks) Expressive heatmap ending on [today],
     * plus the big `activeDays/31` count.
     */
    suspend fun loadExpressiveHeatmapData(
        dao: HabitDao,
        targetHabitId: Long?,
        today: LocalDate = LocalDate.now()
    ): ExpressiveHeatmapData {
        val windowDays = 56 // 14 cols × 4 rows
        val todayEpoch = today.toEpochDay()
        val startEpoch = todayEpoch - (windowDays - 1)
        val last31Start = todayEpoch - 30

        return runCatching {
            val cells = IntArray(windowDays)
            if (targetHabitId != null && targetHabitId > 0L) {
                val hwl = dao.getHabitWithLogs(targetHabitId)
                if (hwl == null || hwl.habit.isHidden || hwl.habit.isArchived) {
                    return@runCatching ExpressiveHeatmapData(
                        title = "Contribution Heatmap",
                        subtitle = "Habit unavailable",
                        activeDaysLast31 = 0,
                        totalDaysWindow = 31,
                        accentArgb = null,
                        intensityByIndex = cells,
                        isSingleHabitMissing = true
                    )
                }
                val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
                var active31 = 0
                for (i in 0 until windowDays) {
                    val epoch = startEpoch + i
                    val log = logsMap[epoch]
                    val level = when {
                        log?.isRevived == true -> 2
                        log != null -> StreakCalculator.intensityLevel(hwl.habit, log.count)
                        else -> 0
                    }
                    cells[i] = level.coerceIn(0, 4)
                    if (epoch >= last31Start && (level > 0 || log?.isRevived == true)) {
                        active31++
                    }
                }
                ExpressiveHeatmapData(
                    title = hwl.habit.name,
                    subtitle = "Last 8 weeks",
                    activeDaysLast31 = active31,
                    totalDaysWindow = 31,
                    accentArgb = hwl.habit.colorArgb,
                    intensityByIndex = cells
                )
            } else {
                val activeHabits = dao.getAllHabits()
                    .filter { !it.isArchived && !it.isHidden }
                    .mapNotNull { dao.getHabitWithLogs(it.id) }
                if (activeHabits.isEmpty()) {
                    return@runCatching ExpressiveHeatmapData(
                        title = "All Habits",
                        subtitle = "Last 8 weeks",
                        activeDaysLast31 = 0,
                        totalDaysWindow = 31,
                        accentArgb = null,
                        intensityByIndex = cells
                    )
                }
                val doneByDay = IntArray(windowDays)
                for (hwl in activeHabits) {
                    val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
                    for (i in 0 until windowDays) {
                        val epoch = startEpoch + i
                        if (StreakCalculator.isSatisfied(hwl.habit, logsMap[epoch])) {
                            doneByDay[i]++
                        }
                    }
                }
                val denom = activeHabits.size.coerceAtLeast(1).toFloat()
                var active31 = 0
                for (i in 0 until windowDays) {
                    val count = doneByDay[i]
                    val ratio = (count / denom).coerceIn(0f, 1f)
                    cells[i] = when {
                        count <= 0 -> 0
                        ratio >= 0.99f -> 4
                        ratio >= 0.66f -> 3
                        ratio >= 0.33f -> 2
                        else -> 1
                    }
                    if (startEpoch + i >= last31Start && count > 0) {
                        active31++
                    }
                }
                ExpressiveHeatmapData(
                    title = "All Habits",
                    subtitle = "Last 8 weeks",
                    activeDaysLast31 = active31,
                    totalDaysWindow = 31,
                    accentArgb = null,
                    intensityByIndex = cells
                )
            }
        }.getOrDefault(
            ExpressiveHeatmapData(
                title = "All Habits",
                subtitle = "Last 8 weeks",
                activeDaysLast31 = 0,
                totalDaysWindow = 31,
                accentArgb = null,
                intensityByIndex = IntArray(windowDays)
            )
        )
    }

    /**
     * Loads per-habit GitHub-style contribution heatmap data covering up to 34 weeks ending today.
     * Strictly returns null if the habit is missing, archived, or inside the Private Vault (`isHidden`).
     */
    suspend fun loadSingleHabitGithubHeatmap(
        dao: HabitDao,
        habitId: Long,
        today: LocalDate = LocalDate.now()
    ): SingleHabitGithubHeatmapData? {
        if (habitId <= 0L) return null
        return runCatching {
            val hwl = dao.getHabitWithLogs(habitId) ?: return@runCatching null
            val habit = hwl.habit
            if (habit.isArchived || habit.isHidden) return@runCatching null

            val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
            val todayEpoch = today.toEpochDay()
            val todayLog = logsMap[todayEpoch]
            val todayValue = todayLog?.effectiveCount() ?: 0.0
            val completedToday = StreakCalculator.isSatisfied(habit, todayLog)
            val streak = StreakCalculator.calculateCurrentStreakFromLogs(habit, logsMap, today)
            val totalCheckIns = hwl.logs.count { StreakCalculator.isSatisfied(habit, it) }

            val intensityMap = HashMap<Long, Int>(hwl.logs.size)
            val earliestEpoch = todayEpoch - 245L
            for ((epoch, log) in logsMap) {
                if (epoch in earliestEpoch..todayEpoch) {
                    val level = when {
                        log.isRevived -> 2
                        else -> StreakCalculator.intensityLevel(habit, log.count)
                    }.coerceIn(0, 4)
                    if (level > 0) {
                        intensityMap[epoch] = level
                    }
                }
            }

            val subtitle = if (habit.trackingType == TrackingType.COUNTABLE) {
                val valStr = UnitCatalog.formatAmount(todayValue, unit = "", maxChars = 6)
                val tgtStr = UnitCatalog.formatAmount(habit.effectiveDailyTarget(), unit = habit.unit, maxChars = 12)
                if (totalCheckIns > 0) {
                    "$valStr / $tgtStr today · $totalCheckIns total check-ins"
                } else {
                    "$valStr / $tgtStr today"
                }
            } else {
                when {
                    completedToday && totalCheckIns > 0 -> "Completed today · $totalCheckIns total check-ins"
                    completedToday -> "Completed today"
                    else -> "Tap checkmark to log today"
                }
            }

            SingleHabitGithubHeatmapData(
                habitId = habit.id,
                name = habit.name,
                iconKey = habit.iconKey,
                colorArgb = habit.colorArgb,
                trackingType = habit.trackingType,
                streak = streak,
                todayValue = todayValue,
                dailyTarget = habit.effectiveDailyTarget(),
                unit = habit.unit,
                completedToday = completedToday,
                totalCheckIns = totalCheckIns,
                subtitle = subtitle,
                intensityByEpochDay = intensityMap
            )
        }.getOrNull()
    }

    suspend fun loadTodayDueTasks(
        dao: HabitDao,
        today: LocalDate = LocalDate.now()
    ): List<TaskEntity> {
        return runCatching {
            val todayEpoch = today.toEpochDay()
            dao.getAllTasksIncludingDeleted()
                .filter { !it.isDeleted && !it.isHidden && it.dueEpochDay == todayEpoch }
                .sortedWith(
                    compareBy<TaskEntity>(
                        { it.isCompleted },
                        { it.dueMinutes ?: 1440 },
                        { !it.isPriority },
                        { it.id }
                    )
                )
        }.getOrDefault(emptyList())
    }

    fun openAppIntent(context: Context): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    fun openHabitIntent(context: Context, habitId: Long): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habitId)
        putExtra(MainActivity.EXTRA_OPEN_DETAIL_SHEET, true)
    }

    fun openNewHabitIntent(context: Context): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("habitgrid://habits/new"),
        context,
        MainActivity::class.java
    ).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    fun openStatsIntent(context: Context): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("habitgrid://stats"),
        context,
        MainActivity::class.java
    ).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    fun openTasksIntent(context: Context): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("habitgrid://tasks"),
        context,
        MainActivity::class.java
    ).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    fun openAddTaskIntent(context: Context, date: LocalDate = LocalDate.now()): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("habitgrid://tasks/add?date=$date"),
        context,
        MainActivity::class.java
    ).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    fun openSettingsIntent(context: Context): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("habitgrid://settings"),
        context,
        MainActivity::class.java
    ).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    fun reconfigureIntent(context: Context, appWidgetId: Int): Intent =
        Intent(context, WidgetConfigActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
}
