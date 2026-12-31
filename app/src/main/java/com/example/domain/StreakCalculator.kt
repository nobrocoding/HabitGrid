package com.example.domain

import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class HabitStats(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalCompletions: Int,
    val consistency30DayPercent: Int
)

data class ExpiredStreakInfo(
    val previousStreak: Int,
    val missedEpochDays: List<Long>
)

data class MilestoneProgress(
    val currentStreak: Int,
    val nextMilestone: Int,
    val daysIntoCycle: Int,
    val daysRemaining: Int,
    val progressFraction: Float
)

enum class HeatmapTileState {
    NORMAL,
    REST,
    PAUSED,
    EXCEPTION,
    SLIP,
    REVIVED,
    FUTURE
}

object StreakCalculator {
    const val MILESTONE_INTERVAL_DAYS = 30
    const val MAX_REVIVE_GAP_DAYS = 7
    private const val MAX_SCAN_DAYS = 1500

    fun effectiveTarget(habit: HabitEntity): Int {
        return if (habit.trackingType == TrackingType.BINARY) 1 else habit.dailyTarget.coerceAtLeast(1)
    }

    fun effectiveTargetDecimal(habit: HabitEntity): Double = habit.effectiveDailyTarget()

    /**
     * For BUILD habits: completed when count >= target.
     * For QUIT habits: a raw day is clean when count == 0 (BINARY) or count <= limit (COUNTABLE).
     */
    fun isCompleted(habit: HabitEntity, count: Int): Boolean =
        isCompleted(habit, count.toDouble())

    fun isCompleted(habit: HabitEntity, value: Double): Boolean {
        return if (habit.isQuitHabit) {
            if (habit.trackingType == TrackingType.BINARY) value <= 0.0
            else value <= effectiveTargetDecimal(habit) + 0.0001
        } else {
            value + 0.0001 >= effectiveTargetDecimal(habit)
        }
    }

    fun isSlipDay(habit: HabitEntity, log: HabitLogEntity?): Boolean {
        if (!habit.isQuitHabit || log == null || log.isRevived) return false
        val value = log.effectiveCount()
        return if (habit.trackingType == TrackingType.BINARY) {
            value >= 0.9999
        } else {
            value > effectiveTargetDecimal(habit) + 0.0001
        }
    }

    fun isSatisfied(habit: HabitEntity, log: HabitLogEntity?): Boolean {
        if (log?.isRevived == true) return true
        return if (habit.isQuitHabit) {
            !isSlipDay(habit, log)
        } else {
            log != null && log.effectiveCount() + 0.0001 >= effectiveTargetDecimal(habit)
        }
    }

    fun isSatisfiedOnDate(
        habit: HabitEntity,
        date: LocalDate,
        log: HabitLogEntity?,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (date.isAfter(today)) return false
        if (habit.isQuitHabit && date.toEpochDay() < habit.createdAtEpochDay) {
            return log != null && !isSlipDay(habit, log)
        }
        return isSatisfied(habit, log)
    }

    fun logsByEpochDay(logs: List<HabitLogEntity>): Map<Long, Int> {
        if (logs.isEmpty()) return emptyMap()
        val map = HashMap<Long, Int>(logs.size)
        for (log in logs) {
            map[log.epochDay] = log.count
        }
        return map
    }

    fun logEntitiesByEpochDay(logs: List<HabitLogEntity>): Map<Long, HabitLogEntity> {
        if (logs.isEmpty()) return emptyMap()
        val map = HashMap<Long, HabitLogEntity>(logs.size)
        for (log in logs) {
            map[log.epochDay] = log
        }
        return map
    }

    fun revivedDaysSet(logs: List<HabitLogEntity>): Set<Long> {
        if (logs.isEmpty()) return emptySet()
        return logs.asSequence().filter { it.isRevived }.map { it.epochDay }.toSet()
    }

    fun slipDaysSet(habit: HabitEntity, logs: List<HabitLogEntity>): Set<Long> {
        if (!habit.isQuitHabit || logs.isEmpty()) return emptySet()
        return logs.asSequence().filter { isSlipDay(habit, it) }.map { it.epochDay }.toSet()
    }

    /**
     * Maps a day's log count to an intensity level in [0..4].
     * For BUILD habits: 0 = empty, 1..4 ramps toward dailyTarget.
     * For QUIT habits: clean days render positively (4 for zero slips/0 used, 2..3 near limit),
     * while slips are distinguished via [tileStateForDate] == [HeatmapTileState.SLIP].
     */
    fun intensityLevel(habit: HabitEntity, count: Int): Int =
        intensityLevel(habit, count.toDouble())

    fun intensityLevel(habit: HabitEntity, value: Double): Int {
        if (habit.isQuitHabit) {
            if (habit.trackingType == TrackingType.BINARY) {
                return if (value <= 0.0) 4 else 0
            }
            val limit = effectiveTargetDecimal(habit)
            return when {
                value <= 0.0 -> 4
                value <= limit / 2.0 + 0.0001 -> 3
                value <= limit + 0.0001 -> 2
                else -> 0
            }
        }
        if (value <= 0.0) return 0
        if (habit.trackingType == TrackingType.BINARY) return 4
        val target = effectiveTargetDecimal(habit)
        if (value + 0.0001 >= target) return 4
        val ratio = (value / target).toFloat()
        return when {
            ratio <= 0.25f -> 1
            ratio <= 0.50f -> 2
            ratio <= 0.75f -> 3
            else -> 4
        }
    }

    private fun isProtectedDay(
        habit: HabitEntity,
        date: LocalDate,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Boolean = habit.isPausedOn(date, globalVacationEnabled, globalVacationSinceEpochDay) ||
        ExceptionResolver.isCoveredByException(habit, date, exceptions)

    fun tileStateForDate(
        habit: HabitEntity,
        date: LocalDate,
        log: HabitLogEntity?,
        today: LocalDate = LocalDate.now(),
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): HeatmapTileState {
        if (date.isAfter(today)) return HeatmapTileState.FUTURE
        if (log?.isRevived == true) return HeatmapTileState.REVIVED
        if (ExceptionResolver.isCoveredByException(habit, date, exceptions)) {
            val hasVoluntaryBuildLog = !habit.isQuitHabit && log != null && log.effectiveCount() > 0.0
            return if (hasVoluntaryBuildLog) HeatmapTileState.NORMAL else HeatmapTileState.EXCEPTION
        }
        if (habit.isPausedOn(date, globalVacationEnabled, globalVacationSinceEpochDay)) {
            return HeatmapTileState.PAUSED
        }
        if (isSlipDay(habit, log)) return HeatmapTileState.SLIP
        if (!habit.isScheduledOnDate(date)) {
            // If user voluntarily completed a rest day, show it as normal progress!
            val hasVoluntaryLog = if (habit.isQuitHabit) {
                log != null && !isSlipDay(habit, log)
            } else {
                log != null && log.effectiveCount() > 0.0
            }
            return if (hasVoluntaryLog) HeatmapTileState.NORMAL else HeatmapTileState.REST
        }
        // For Quit habits before creation date, render as soft rest rather than fake clean history.
        if (habit.isQuitHabit && date.toEpochDay() < habit.createdAtEpochDay && log == null) {
            return HeatmapTileState.REST
        }
        return HeatmapTileState.NORMAL
    }

    fun countSatisfiedInWeek(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        anyDateInWeek: LocalDate,
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        today: LocalDate = LocalDate.now(),
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): Int {
        val start = anyDateInWeek.with(TemporalAdjusters.previousOrSame(weekStartDay))
        var count = 0
        for (i in 0L..6L) {
            val d = start.plusDays(i)
            if (d.isAfter(today)) break
            if (d.toEpochDay() < habit.createdAtEpochDay && !habit.isQuitHabit && logsByDay[d.toEpochDay()] == null) continue
            if (isProtectedDay(habit, d, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) continue
            val log = logsByDay[d.toEpochDay()]
            if (isSatisfiedOnDate(habit, d, log, today)) count++
        }
        return count
    }

    fun countSatisfiedInMonth(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        ym: YearMonth,
        today: LocalDate = LocalDate.now(),
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): Int {
        var count = 0
        val len = ym.lengthOfMonth()
        for (day in 1..len) {
            val d = ym.atDay(day)
            if (d.isAfter(today)) break
            if (isProtectedDay(habit, d, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) continue
            val log = logsByDay[d.toEpochDay()]
            if (isSatisfiedOnDate(habit, d, log, today)) count++
        }
        return count
    }

    /**
     * Determines whether a habit counts toward today's "X of Y completed today" denominator
     * and reminder/alarm triggers.
     */
    fun isDueToday(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): Boolean {
        if (habit.isArchived) return false
        if (isProtectedDay(habit, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) return false
        if (!habit.isScheduledOnDate(today)) return false

        return when (habit.scheduleType) {
            ScheduleType.DAILY, ScheduleType.SPECIFIC_DAYS, ScheduleType.INTERVAL -> true
            ScheduleType.TIMES_PER_WEEK -> {
                val quota = habit.scheduleTargetCount.coerceIn(1, 6)
                val todayDone = isSatisfiedOnDate(habit, today, logsByDay[today.toEpochDay()], today)
                val doneThisWeek = countSatisfiedInWeek(
                    habit, logsByDay, today, weekStartDay, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
                )
                todayDone || doneThisWeek < quota
            }
            ScheduleType.TIMES_PER_MONTH -> {
                val quota = habit.scheduleTargetCount.coerceIn(1, 28)
                val todayDone = isSatisfiedOnDate(habit, today, logsByDay[today.toEpochDay()], today)
                val doneThisMonth = countSatisfiedInMonth(
                    habit, logsByDay, YearMonth.from(today), today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
                )
                todayDone || doneThisMonth < quota
            }
        }
    }

    /**
     * Calculates current active streak ending at [today].
     * - Rest days (non-scheduled days / surplus quota days) preserve the chain without inflating or breaking it.
     * - Paused days (per-habit pause or Global Vacation Mode) freeze the streak cleanly.
     * - Revived days preserve the chain.
     * - Quit habits increment on clean days (>= createdAtEpochDay) and break immediately on a slip.
     */
    fun calculateCurrentStreakFromLogs(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): Int {
        val todayEpoch = today.toEpochDay()
        val earliestLog = logsByDay.keys.minOrNull()
        val lowerBound = if (habit.isQuitHabit) {
            minOf(habit.createdAtEpochDay, earliestLog ?: habit.createdAtEpochDay)
        } else {
            val scanLimit = todayEpoch - MAX_SCAN_DAYS
            minOf(earliestLog ?: todayEpoch, scanLimit.coerceAtLeast(0L)).coerceAtLeast(todayEpoch - MAX_SCAN_DAYS)
        }
        val effectiveFloor = if (habit.isQuitHabit) {
            maxOf(lowerBound, todayEpoch - MAX_SCAN_DAYS)
        } else {
            maxOf(earliestLog ?: todayEpoch, todayEpoch - MAX_SCAN_DAYS)
        }

        // For Quit habits, a slip TODAY breaks the streak immediately to 0 (unless protected).
        if (habit.isQuitHabit && isSlipDay(habit, logsByDay[todayEpoch]) &&
            !isProtectedDay(habit, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)
        ) {
            return 0
        }

        val weeklyCounts = mutableMapOf<LocalDate, Int>()
        val monthlyCounts = mutableMapOf<YearMonth, Int>()

        fun periodAllowsRest(date: LocalDate): Boolean = when (habit.scheduleType) {
            ScheduleType.DAILY -> false
            ScheduleType.SPECIFIC_DAYS, ScheduleType.INTERVAL -> !habit.isScheduledOnDate(date)
            ScheduleType.TIMES_PER_WEEK -> {
                val weekStart = date.with(TemporalAdjusters.previousOrSame(weekStartDay))
                val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(weekStartDay))
                if (weekStart == currentWeekStart) return true // week still open
                val done = weeklyCounts.getOrPut(weekStart) {
                    countSatisfiedInWeek(
                        habit, logsByDay, weekStart, weekStartDay, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
                    )
                }
                done >= habit.scheduleTargetCount.coerceIn(1, 6) ||
                    isEntireWeekProtected(habit, weekStart, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)
            }
            ScheduleType.TIMES_PER_MONTH -> {
                val ym = YearMonth.from(date)
                if (ym == YearMonth.from(today)) return true // month still open
                val done = monthlyCounts.getOrPut(ym) {
                    countSatisfiedInMonth(
                        habit, logsByDay, ym, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
                    )
                }
                done >= habit.scheduleTargetCount.coerceIn(1, 28)
            }
        }

        var streak = 0
        var dayEpoch = todayEpoch
        var skippedLeadingToday = false

        while (dayEpoch >= effectiveFloor) {
            val date = LocalDate.ofEpochDay(dayEpoch)
            val log = logsByDay[dayEpoch]
            val isProtected = isProtectedDay(habit, date, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)

            if (isProtected) {
                dayEpoch--
                continue
            }

            if (habit.isQuitHabit && isSlipDay(habit, log)) {
                break
            }

            val satisfied = isSatisfiedOnDate(habit, date, log, today)
            if (satisfied) {
                streak++
                dayEpoch--
                continue
            }

            // Not satisfied today yet? Preserve active streak while scanning yesterday (Build habits).
            if (dayEpoch == todayEpoch && !skippedLeadingToday && !habit.isQuitHabit) {
                skippedLeadingToday = true
                dayEpoch--
                continue
            }

            if (periodAllowsRest(date)) {
                dayEpoch--
                continue
            }

            break
        }
        return streak
    }

    private fun isEntireWeekProtected(
        habit: HabitEntity,
        weekStart: LocalDate,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Boolean = (0L..6L).all { offset ->
        isProtectedDay(habit, weekStart.plusDays(offset), globalVacationEnabled, globalVacationSinceEpochDay, exceptions)
    }

    fun calculateCurrentStreak(
        habit: HabitEntity,
        countsByDay: Map<Long, Int>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false
    ): Int {
        val logMap = countsByDay.mapValues { (epoch, count) ->
            HabitLogEntity(habitId = habit.id, epochDay = epoch, count = count)
        }
        return calculateCurrentStreakFromLogs(habit, logMap, today, weekStartDay, globalVacationEnabled)
    }

    fun calculateLongestStreakFromLogs(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): Int {
        val startEpoch = when {
            habit.isQuitHabit -> {
                val minLog = logsByDay.keys.minOrNull()
                minOf(habit.createdAtEpochDay, minLog ?: habit.createdAtEpochDay)
            }
            else -> logsByDay.keys.minOrNull() ?: return 0
        }
        val endEpoch = maxOf(today.toEpochDay(), logsByDay.keys.maxOrNull() ?: today.toEpochDay())
            .coerceAtMost(startEpoch + MAX_SCAN_DAYS)

        val weeklyCounts = mutableMapOf<LocalDate, Int>()
        val monthlyCounts = mutableMapOf<YearMonth, Int>()

        fun periodAllowsRest(date: LocalDate): Boolean = when (habit.scheduleType) {
            ScheduleType.DAILY -> false
            ScheduleType.SPECIFIC_DAYS, ScheduleType.INTERVAL -> !habit.isScheduledOnDate(date)
            ScheduleType.TIMES_PER_WEEK -> {
                val weekStart = date.with(TemporalAdjusters.previousOrSame(weekStartDay))
                val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(weekStartDay))
                if (weekStart == currentWeekStart) return true
                val done = weeklyCounts.getOrPut(weekStart) {
                    countSatisfiedInWeek(
                        habit, logsByDay, weekStart, weekStartDay, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
                    )
                }
                done >= habit.scheduleTargetCount.coerceIn(1, 6)
            }
            ScheduleType.TIMES_PER_MONTH -> {
                val ym = YearMonth.from(date)
                if (ym == YearMonth.from(today)) return true
                val done = monthlyCounts.getOrPut(ym) {
                    countSatisfiedInMonth(
                        habit, logsByDay, ym, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
                    )
                }
                done >= habit.scheduleTargetCount.coerceIn(1, 28)
            }
        }

        var longest = 0
        var current = 0
        for (epoch in startEpoch..endEpoch) {
            val date = LocalDate.ofEpochDay(epoch)
            if (date.isAfter(today)) break
            if (isProtectedDay(habit, date, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) continue

            val log = logsByDay[epoch]
            if (habit.isQuitHabit && isSlipDay(habit, log)) {
                current = 0
                continue
            }
            if (isSatisfiedOnDate(habit, date, log, today)) {
                current++
                if (current > longest) longest = current
            } else if (!periodAllowsRest(date)) {
                current = 0
            }
        }
        return longest
    }

    fun calculateLongestStreak(
        habit: HabitEntity,
        countsByDay: Map<Long, Int>
    ): Int {
        val logMap = countsByDay.mapValues { (epoch, count) ->
            HabitLogEntity(habitId = habit.id, epochDay = epoch, count = count)
        }
        return calculateLongestStreakFromLogs(habit, logMap)
    }

    fun calculateTotalCompletions(
        habit: HabitEntity,
        countsByDay: Map<Long, Int>
    ): Int {
        val logMap = countsByDay.mapValues { (epoch, count) ->
            HabitLogEntity(habitId = habit.id, epochDay = epoch, count = count)
        }
        return calculateTotalCompletionsFromLogs(habit, logMap)
    }

    fun calculateTotalCompletionsFromLogs(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (!habit.isQuitHabit) {
            return logsByDay.values.count { isSatisfied(habit, it) }
        }
        val start = habit.createdAtEpochDay
        val end = today.toEpochDay()
        if (end < start) return 0
        var clean = 0
        for (epoch in start..end) {
            val date = LocalDate.ofEpochDay(epoch)
            if (!habit.isScheduledOnDate(date)) continue
            if (!isSlipDay(habit, logsByDay[epoch])) clean++
        }
        return clean
    }

    fun calculate30DayConsistency(
        habit: HabitEntity,
        countsByDay: Map<Long, Int>,
        today: LocalDate = LocalDate.now()
    ): Int {
        val logMap = countsByDay.mapValues { (epoch, count) ->
            HabitLogEntity(habitId = habit.id, epochDay = epoch, count = count)
        }
        return calculate30DayConsistencyFromLogs(habit, logMap, today)
    }

    fun calculate30DayConsistencyFromLogs(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): Int {
        val todayEpoch = today.toEpochDay()
        var possible = 0
        var completed = 0
        for (offset in 0 until 30) {
            val epoch = todayEpoch - offset
            val date = LocalDate.ofEpochDay(epoch)
            if (habit.isQuitHabit && epoch < habit.createdAtEpochDay) continue
            if (isProtectedDay(habit, date, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) continue
            if (!habit.isScheduledOnDate(date)) continue
            possible++
            if (isSatisfiedOnDate(habit, date, logsByDay[epoch], today)) completed++
        }
        if (possible == 0) return 0
        return ((completed.toFloat() / possible.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun computeStats(
        habit: HabitEntity,
        logs: List<HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): HabitStats {
        val logsMap = logEntitiesByEpochDay(logs)
        return HabitStats(
            currentStreak = calculateCurrentStreakFromLogs(
                habit, logsMap, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            ),
            longestStreak = calculateLongestStreakFromLogs(
                habit, logsMap, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            ),
            totalCompletions = calculateTotalCompletionsFromLogs(habit, logsMap, today),
            consistency30DayPercent = calculate30DayConsistencyFromLogs(
                habit, logsMap, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
        )
    }

    fun eligibleMilestoneReward(currentStreak: Int, highestRewardedMilestone: Int): Int? {
        if (currentStreak < MILESTONE_INTERVAL_DAYS) return null
        val milestone = (currentStreak / MILESTONE_INTERVAL_DAYS) * MILESTONE_INTERVAL_DAYS
        return if (milestone > highestRewardedMilestone) milestone else null
    }

    fun computeMilestoneProgress(currentStreak: Int): MilestoneProgress {
        val safeStreak = currentStreak.coerceAtLeast(0)
        val daysIntoCycle = safeStreak % MILESTONE_INTERVAL_DAYS
        val nextMilestone = ((safeStreak / MILESTONE_INTERVAL_DAYS) + 1) * MILESTONE_INTERVAL_DAYS
        val remaining = (nextMilestone - safeStreak).coerceAtLeast(1)
        return MilestoneProgress(
            currentStreak = safeStreak,
            nextMilestone = nextMilestone,
            daysIntoCycle = daysIntoCycle,
            daysRemaining = remaining,
            progressFraction = daysIntoCycle.toFloat() / MILESTONE_INTERVAL_DAYS.toFloat()
        )
    }

    /**
     * Detects an expired streak eligible for revival (strictly for active, non-archived, non-paused/non-exception habits).
     * - Rest days, paused days, and exception days never trigger revival prompts.
     * - For Quit habits, a slip day within MAX_REVIVE_GAP_DAYS that broke a prior ≥2-day streak is revivable.
     */
    fun detectExpiredStreak(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null,
        exceptions: List<HabitExceptionEntity> = emptyList()
    ): ExpiredStreakInfo? {
        if (habit.isArchived) return null
        if (isProtectedDay(habit, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) return null

        val todayEpoch = today.toEpochDay()
        val current = calculateCurrentStreakFromLogs(
            habit, logsByDay, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        if (current > 0) return null

        // For Quit habits, check if today or recent days had a slip breaking a prior clean streak.
        if (habit.isQuitHabit) {
            val missedSlips = mutableListOf<Long>()
            var anchor: Long? = null
            for (offset in 0L..MAX_REVIVE_GAP_DAYS.toLong()) {
                val epoch = todayEpoch - offset
                if (epoch < habit.createdAtEpochDay) break
                val date = LocalDate.ofEpochDay(epoch)
                if (isProtectedDay(habit, date, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) continue
                if (!habit.isScheduledOnDate(date)) continue
                val log = logsByDay[epoch]
                if (isSlipDay(habit, log)) {
                    missedSlips.add(epoch)
                } else {
                    anchor = epoch
                    break
                }
            }
            if (missedSlips.isEmpty() || anchor == null) return null
            val prevStreak = calculateCurrentStreakFromLogs(
                habit = habit,
                logsByDay = logsByDay,
                today = LocalDate.ofEpochDay(anchor),
                weekStartDay = weekStartDay,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                exceptions = exceptions
            )
            if (prevStreak < 2) return null
            return ExpiredStreakInfo(previousStreak = prevStreak, missedEpochDays = missedSlips.sorted())
        }

        // Build habits: scan back over scheduled non-paused, non-exception days only!
        val missed = mutableListOf<Long>()
        var lastSatisfied: Long? = null
        var scannedMissed = 0
        for (offset in 1L..(MAX_REVIVE_GAP_DAYS * 3L)) {
            val epoch = todayEpoch - offset
            val date = LocalDate.ofEpochDay(epoch)
            if (isProtectedDay(habit, date, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) continue
            if (!habit.isScheduledOnDate(date)) continue
            if (isSatisfied(habit, logsByDay[epoch])) {
                lastSatisfied = epoch
                break
            } else {
                missed.add(epoch)
                scannedMissed++
                if (scannedMissed >= MAX_REVIVE_GAP_DAYS) break
            }
        }
        val anchor = lastSatisfied ?: return null
        if (missed.isEmpty()) return null

        val previousStreak = calculateCurrentStreakFromLogs(
            habit = habit,
            logsByDay = logsByDay,
            today = LocalDate.ofEpochDay(anchor),
            weekStartDay = weekStartDay,
            globalVacationEnabled = globalVacationEnabled,
            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
            exceptions = exceptions
        )
        if (previousStreak < 2) return null

        return ExpiredStreakInfo(
            previousStreak = previousStreak,
            missedEpochDays = missed.sorted()
        )
    }
}
