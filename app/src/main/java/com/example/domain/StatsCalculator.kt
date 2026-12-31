package com.example.domain

import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

data class DailyCompletionPoint(
    val date: LocalDate,
    val label: String,
    val completedCount: Int,
    val totalActiveHabits: Int,
    val isToday: Boolean,
    val isFuture: Boolean
) {
    val rateFraction: Float
        get() = if (totalActiveHabits <= 0) 0f else (completedCount.toFloat() / totalActiveHabits.toFloat()).coerceIn(0f, 1f)
}

data class MonthlyComparisonPoint(
    val yearMonth: YearMonth,
    val shortLabel: String,
    val totalCheckIns: Int,
    val completionRatePercent: Int,
    val isCurrentMonth: Boolean,
    val consistencyScorePercent: Int? = completionRatePercent
)

data class RankedHabitStat(
    val habitWithLogs: HabitWithLogs,
    val currentStreak: Int,
    val longestStreak: Int,
    val completionRate30d: Int,
    val totalLoggedDays: Int,
    val totalLoggedValue: Double = 0.0,
    val currentMonthLoggedValue: Double = 0.0,
    val avgDailyValue: Double = 0.0,
    val weekConsistencyPercent: Int? = null,
    val monthConsistencyPercent: Int? = null,
    val yearConsistencyPercent: Int? = null
)

data class HabitAttentionHighlight(
    val habit: HabitEntity,
    val ratePercent: Int,
    val streak: Int
)

data class HabitAverageTime(
    val habitId: Long,
    val habitName: String,
    val colorArgb: Long,
    val iconKey: String,
    val avgMinutesOfDay: Int,
    val formattedTime: String,
    val sampleCount: Int
)

data class DayOfWeekPattern(
    val dayOfWeek: DayOfWeek,
    val shortLabel: String,
    val completionCount: Int,
    val rateFraction: Float
)

data class YearlyProjection(
    val projectedAnnualCheckIns: Int,
    val projectedYearEndRatePercent: Int,
    val estimatedReviveCoinsNext12Months: Int,
    val pacePerDay: Float
)

data class StatsSnapshot(
    val hasActiveHabits: Boolean,
    val weeklyPoints: List<DailyCompletionPoint>,
    val weeklyTotalCompletions: Int,
    val weeklyPossibleCompletions: Int,
    val weeklyConsistencyPercent: Int,
    val currentMonthRatePercent: Int,
    val currentMonthCheckIns: Int,
    val activeStreaksCount: Int,
    val bestHabit: HabitAttentionHighlight?,
    val needsAttentionHabit: HabitAttentionHighlight?,
    val monthlyHistory: List<MonthlyComparisonPoint>,
    val monthOverMonthDeltaPercent: Int,
    val yearlyProjection: YearlyProjection,
    val rankedHabits: List<RankedHabitStat>,
    val dayOfWeekPatterns: List<DayOfWeekPattern> = emptyList(),
    val strongestDayOfWeek: DayOfWeek? = null,
    val weakestDayOfWeek: DayOfWeek? = null,
    val habitAverageTimes: List<HabitAverageTime> = emptyList(),
    val localInsightBullets: List<String> = emptyList(),
    val weeklyScorePercent: Int? = null,
    val previousWeekScorePercent: Int? = null,
    val weekOverWeekDeltaPercent: Int? = null,
    val monthlyScorePercent: Int? = null,
    val previousMonthScorePercent: Int? = null,
    val monthScoreDeltaPercent: Int? = null,
    val currentMonthPossibleCompletions: Int = 0,
    val yearlyScorePercent: Int? = null,
    val previousYearScorePercent: Int? = null,
    val yearOverYearDeltaPercent: Int? = null,
    val yearlyTotalCompletions: Int = 0,
    val yearlyPossibleCompletions: Int = 0
)

private val avgTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

object StatsCalculator {

    private fun isEligibleScheduledDay(
        habit: HabitEntity,
        date: LocalDate,
        logForDay: com.example.data.local.HabitLogEntity?,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Boolean {
        if (habit.isArchived) return false
        val epoch = date.toEpochDay()
        // Never penalize days before habit creation (unless the user explicitly backfilled a log on a Build habit).
        if (epoch < habit.createdAtEpochDay && (habit.isQuitHabit || logForDay == null)) return false
        if (habit.isPausedOn(date, globalVacationEnabled, globalVacationSinceEpochDay)) return false
        if (ExceptionResolver.isCoveredByException(habit, date, exceptions)) return false
        return habit.isScheduledOnDate(date)
    }

    private fun computeHabitRangeScore(
        habit: HabitEntity,
        logsByDay: Map<Long, com.example.data.local.HabitLogEntity>,
        startDate: LocalDate,
        endDate: LocalDate,
        today: LocalDate,
        weekStartDay: DayOfWeek,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Pair<Int, Int> {
        if (habit.isArchived || startDate.isAfter(endDate) || startDate.isAfter(today)) return 0 to 0
        val effectiveEnd = if (endDate.isAfter(today)) today else endDate

        return when (habit.scheduleType) {
            com.example.data.local.ScheduleType.TIMES_PER_WEEK -> {
                val target = habit.scheduleTargetCount.coerceIn(1, 7)
                var completed = 0
                var possible = 0
                var cursor = startDate
                while (!cursor.isAfter(effectiveEnd)) {
                    val weekAnchor = cursor.with(TemporalAdjusters.previousOrSame(weekStartDay))
                    val weekEnd = minOf(effectiveEnd, weekAnchor.plusDays(6))
                    var eligibleDays = 0
                    var satisfiedDays = 0
                    var d = cursor
                    while (!d.isAfter(weekEnd)) {
                        val epoch = d.toEpochDay()
                        val log = logsByDay[epoch]
                        if (isEligibleScheduledDay(habit, d, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) {
                            eligibleDays++
                            if (StreakCalculator.isSatisfiedOnDate(habit, d, log, today)) {
                                satisfiedDays++
                            }
                        }
                        d = d.plusDays(1)
                    }
                    if (eligibleDays > 0) {
                        val weekQuota = minOf(target, eligibleDays)
                        possible += weekQuota
                        completed += minOf(weekQuota, satisfiedDays)
                    }
                    cursor = weekEnd.plusDays(1)
                }
                completed to possible
            }
            com.example.data.local.ScheduleType.TIMES_PER_MONTH -> {
                val target = habit.scheduleTargetCount.coerceAtLeast(1)
                var completed = 0
                var possible = 0
                var cursor = startDate
                while (!cursor.isAfter(effectiveEnd)) {
                    val ym = YearMonth.from(cursor)
                    val monthEnd = minOf(effectiveEnd, ym.atEndOfMonth())
                    var eligibleDays = 0
                    var satisfiedDays = 0
                    var d = cursor
                    while (!d.isAfter(monthEnd)) {
                        val epoch = d.toEpochDay()
                        val log = logsByDay[epoch]
                        if (isEligibleScheduledDay(habit, d, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) {
                            eligibleDays++
                            if (StreakCalculator.isSatisfiedOnDate(habit, d, log, today)) {
                                satisfiedDays++
                            }
                        }
                        d = d.plusDays(1)
                    }
                    if (eligibleDays > 0) {
                        val monthQuota = minOf(target, eligibleDays)
                        possible += monthQuota
                        completed += minOf(monthQuota, satisfiedDays)
                    }
                    cursor = monthEnd.plusDays(1)
                }
                completed to possible
            }
            else -> {
                var completed = 0
                var possible = 0
                var d = startDate
                while (!d.isAfter(effectiveEnd)) {
                    val epoch = d.toEpochDay()
                    val log = logsByDay[epoch]
                    if (isEligibleScheduledDay(habit, d, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) {
                        possible++
                        if (StreakCalculator.isSatisfiedOnDate(habit, d, log, today)) {
                            completed++
                        }
                    }
                    d = d.plusDays(1)
                }
                completed to possible
            }
        }
    }

    private fun computeGroupRangeScore(
        habits: List<HabitWithLogs>,
        logsByHabitId: Map<Long, Map<Long, com.example.data.local.HabitLogEntity>>,
        startDate: LocalDate,
        endDate: LocalDate,
        today: LocalDate,
        weekStartDay: DayOfWeek,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Pair<Int, Int> {
        var totalCompleted = 0
        var totalPossible = 0
        for (hwl in habits) {
            val (done, poss) = computeHabitRangeScore(
                habit = hwl.habit,
                logsByDay = logsByHabitId[hwl.habit.id].orEmpty(),
                startDate = startDate,
                endDate = endDate,
                today = today,
                weekStartDay = weekStartDay,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                exceptions = exceptions
            )
            totalCompleted += done
            totalPossible += poss
        }
        return totalCompleted to totalPossible
    }

    private fun toPercentOrNull(completed: Int, possible: Int): Int? {
        if (possible <= 0) return null
        return ((completed.toFloat() / possible.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun compute(
        habitsWithLogs: List<HabitWithLogs>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        locale: Locale = Locale.getDefault(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        exceptions: List<HabitExceptionEntity> = emptyList(),
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null
    ): StatsSnapshot {
        val active = habitsWithLogs.filter { !it.habit.isArchived }
        if (active.isEmpty()) {
            return StatsSnapshot(
                hasActiveHabits = false,
                weeklyPoints = emptyList(),
                weeklyTotalCompletions = 0,
                weeklyPossibleCompletions = 0,
                weeklyConsistencyPercent = 0,
                currentMonthRatePercent = 0,
                currentMonthCheckIns = 0,
                activeStreaksCount = 0,
                bestHabit = null,
                needsAttentionHabit = null,
                monthlyHistory = emptyList(),
                monthOverMonthDeltaPercent = 0,
                yearlyProjection = YearlyProjection(0, 0, 0, 0f),
                rankedHabits = emptyList()
            )
        }

        val logsByHabitId = active.associate { hwl ->
            hwl.habit.id to StreakCalculator.logEntitiesByEpochDay(hwl.logs)
        }
        val activeCount = active.size

        // 1. Weekly Performance & Fair Consistency Score aligned to weekStartDay
        val weekStart = today.with(TemporalAdjusters.previousOrSame(weekStartDay))
        val prevWeekStart = weekStart.minusDays(7)
        val prevWeekEnd = prevWeekStart.plusDays(6)
        val weeklyPoints = (0L..6L).map { offset ->
            val date = weekStart.plusDays(offset)
            val epoch = date.toEpochDay()
            val isFuture = date.isAfter(today)
            val eligibleOnDay = if (isFuture) emptyList() else active.filter { hwl ->
                val log = logsByHabitId[hwl.habit.id]?.get(epoch)
                isEligibleScheduledDay(hwl.habit, date, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)
            }
            val completedOnDay = if (isFuture) 0 else eligibleOnDay.count { hwl ->
                StreakCalculator.isSatisfiedOnDate(hwl.habit, date, logsByHabitId[hwl.habit.id]?.get(epoch), today)
            }
            val dayDenominator = if (isFuture) activeCount else eligibleOnDay.size
            DailyCompletionPoint(
                date = date,
                label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).take(2),
                completedCount = completedOnDay,
                totalActiveHabits = dayDenominator,
                isToday = date == today,
                isFuture = isFuture
            )
        }
        val (weeklyCompleted, weeklyPossible) = computeGroupRangeScore(
            active, logsByHabitId, weekStart, today, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        val weeklyScorePercent = toPercentOrNull(weeklyCompleted, weeklyPossible)
        val (prevWeekCompleted, prevWeekPossible) = computeGroupRangeScore(
            active, logsByHabitId, prevWeekStart, prevWeekEnd, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        val previousWeekScorePercent = toPercentOrNull(prevWeekCompleted, prevWeekPossible)
        val weekOverWeekDelta = if (weeklyScorePercent != null && previousWeekScorePercent != null) {
            weeklyScorePercent - previousWeekScorePercent
        } else null
        val weeklyConsistency = weeklyScorePercent ?: 0

        // 2. Current Month Overview + Previous Months Comparison (6 months, fair Consistency Score)
        val currentYm = YearMonth.from(today)
        val monthlyHistory = (5L downTo 0L).map { monthsBack ->
            val ym = currentYm.minusMonths(monthsBack)
            val isCurrent = ym == currentYm
            val monthEnd = if (isCurrent) today else ym.atEndOfMonth()
            val (checkIns, possible) = computeGroupRangeScore(
                active, logsByHabitId, ym.atDay(1), monthEnd, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val score = toPercentOrNull(checkIns, possible)
            MonthlyComparisonPoint(
                yearMonth = ym,
                shortLabel = ym.month.getDisplayName(TextStyle.SHORT, locale),
                totalCheckIns = checkIns,
                completionRatePercent = score ?: 0,
                isCurrentMonth = isCurrent,
                consistencyScorePercent = score
            )
        }
        val currentMonthPoint = monthlyHistory.last()
        val previousMonthPoint = monthlyHistory.getOrNull(monthlyHistory.size - 2)
        val (currentMonthDone, currentMonthPossible) = computeGroupRangeScore(
            active, logsByHabitId, currentYm.atDay(1), today, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        val monthlyScorePercent = currentMonthPoint.consistencyScorePercent
        val previousMonthScorePercent = previousMonthPoint?.consistencyScorePercent
        val monthScoreDeltaPercent = if (monthlyScorePercent != null && previousMonthScorePercent != null) {
            monthlyScorePercent - previousMonthScorePercent
        } else null
        val momDelta = monthScoreDeltaPercent ?: (currentMonthPoint.completionRatePercent - (previousMonthPoint?.completionRatePercent ?: 0))

        // 2b. Year-to-Date Consistency Score (Jan 1 .. today) vs Prior Year same YTD window
        val yearStart = LocalDate.of(today.year, 1, 1)
        val (yearlyDone, yearlyPossible) = computeGroupRangeScore(
            active, logsByHabitId, yearStart, today, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        val yearlyScorePercent = toPercentOrNull(yearlyDone, yearlyPossible)
        val prevYearStart = LocalDate.of(today.year - 1, 1, 1)
        val prevYearEnd = today.minusYears(1)
        val (prevYearDone, prevYearPossible) = computeGroupRangeScore(
            active, logsByHabitId, prevYearStart, prevYearEnd, prevYearEnd, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        val previousYearScorePercent = toPercentOrNull(prevYearDone, prevYearPossible)
        val yearOverYearDeltaPercent = if (yearlyScorePercent != null && previousYearScorePercent != null) {
            yearlyScorePercent - previousYearScorePercent
        } else null

        // 3. Per-Habit Breakdown & Highlights
        val monthStart = currentYm.atDay(1)
        val monthStartEpoch = monthStart.toEpochDay()
        val todayEpoch = today.toEpochDay()
        val ranked = active.map { hwl ->
            val map = logsByHabitId[hwl.habit.id].orEmpty()
            val currentStreak = StreakCalculator.calculateCurrentStreakFromLogs(
                hwl.habit, map, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val longestStreak = StreakCalculator.calculateLongestStreakFromLogs(
                hwl.habit, map, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val rate30 = StreakCalculator.calculate30DayConsistencyFromLogs(
                hwl.habit, map, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val (hWeekDone, hWeekPoss) = computeHabitRangeScore(
                hwl.habit, map, weekStart, today, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val (hMonthDone, hMonthPoss) = computeHabitRangeScore(
                hwl.habit, map, monthStart, today, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val (hYearDone, hYearPoss) = computeHabitRangeScore(
                hwl.habit, map, yearStart, today, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val totalDays = StreakCalculator.calculateTotalCompletionsFromLogs(hwl.habit, map, today)
            val realLogs = map.values.filter { !it.isRevived && it.effectiveCount() > 0.0 }
            val totalVal = realLogs.sumOf { it.effectiveCount() }
            val monthVal = realLogs
                .filter { it.epochDay in monthStartEpoch..todayEpoch }
                .sumOf { it.effectiveCount() }
            val avgVal = if (realLogs.isEmpty()) 0.0 else totalVal / realLogs.size
            RankedHabitStat(
                habitWithLogs = hwl,
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                completionRate30d = rate30,
                totalLoggedDays = totalDays,
                totalLoggedValue = totalVal,
                currentMonthLoggedValue = monthVal,
                avgDailyValue = avgVal,
                weekConsistencyPercent = toPercentOrNull(hWeekDone, hWeekPoss),
                monthConsistencyPercent = toPercentOrNull(hMonthDone, hMonthPoss),
                yearConsistencyPercent = toPercentOrNull(hYearDone, hYearPoss)
            )
        }.sortedWith(
            compareByDescending<RankedHabitStat> { it.completionRate30d }
                .thenByDescending { it.currentStreak }
                .thenBy { it.habitWithLogs.habit.name.lowercase() }
        )

        val activeStreaksCount = ranked.count { it.currentStreak > 0 }
        val best = ranked.firstOrNull()?.let {
            HabitAttentionHighlight(it.habitWithLogs.habit, it.completionRate30d, it.currentStreak)
        }
        val needsAttention = ranked.lastOrNull()
            ?.takeIf { ranked.size > 1 && it.completionRate30d < (best?.ratePercent ?: 100) }
            ?.let { HabitAttentionHighlight(it.habitWithLogs.habit, it.completionRate30d, it.currentStreak) }

        // 4. Yearly Projection based on last 30 eligible scheduled days pace
        val last30Start = today.minusDays(29)
        val (last30CheckIns, last30Possible) = computeGroupRangeScore(
            active, logsByHabitId, last30Start, today, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        val pacePerDay = if (last30Possible <= 0) 0f else (last30CheckIns.toFloat() / last30Possible.toFloat()) * activeCount
        val daysInYear = if (today.isLeapYear) 366 else 365
        val projectedAnnual = (pacePerDay * daysInYear).roundToInt()
        val projectedRate = toPercentOrNull(last30CheckIns, last30Possible) ?: 0

        val estimatedCoins = ranked.sumOf { stat ->
            when {
                stat.completionRate30d >= 90 -> 12
                stat.completionRate30d >= 75 -> 6
                stat.completionRate30d >= 50 -> 2
                else -> 0
            }
        }

        // 5. Local Time-of-Day & Day-of-Week Pattern Summary (last 60 days)
        val dayCounts = mutableMapOf<DayOfWeek, Int>()
        for (offset in 0L until 60L) {
            val date = today.minusDays(offset)
            val epoch = date.toEpochDay()
            val done = active.count { hwl ->
                StreakCalculator.isSatisfied(hwl.habit, logsByHabitId[hwl.habit.id]?.get(epoch))
            }
            if (done > 0) {
                dayCounts[date.dayOfWeek] = (dayCounts[date.dayOfWeek] ?: 0) + done
            }
        }
        val orderedDays = HeatmapGridBuilder.weekdaySequence(weekStartDay)
        val maxDayCount = (dayCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
        val dowPatterns = orderedDays.map { dow ->
            val count = dayCounts[dow] ?: 0
            DayOfWeekPattern(
                dayOfWeek = dow,
                shortLabel = dow.getDisplayName(TextStyle.SHORT, locale).take(2),
                completionCount = count,
                rateFraction = (count.toFloat() / maxDayCount.toFloat()).coerceIn(0f, 1f)
            )
        }
        val strongestDow = dowPatterns.maxByOrNull { it.completionCount }?.takeIf { it.completionCount > 0 }?.dayOfWeek
        val weakestDow = dowPatterns.minByOrNull { it.completionCount }
            ?.takeIf { strongestDow != null && it.dayOfWeek != strongestDow }
            ?.dayOfWeek

        val avgTimes = active.mapNotNull { hwl ->
            val timestamps = hwl.logs.mapNotNull { it.completedAtEpochMillis }
            if (timestamps.isEmpty()) return@mapNotNull null
            val minutesList = timestamps.map { millis ->
                val localTime = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalTime()
                localTime.hour * 60 + localTime.minute
            }
            val avgMins = minutesList.average().roundToInt().coerceIn(0, 1439)
            val formatted = LocalTime.of(avgMins / 60, avgMins % 60).format(avgTimeFormatter)
            HabitAverageTime(
                habitId = hwl.habit.id,
                habitName = hwl.habit.name,
                colorArgb = hwl.habit.colorArgb,
                iconKey = hwl.habit.iconKey,
                avgMinutesOfDay = avgMins,
                formattedTime = formatted,
                sampleCount = timestamps.size
            )
        }

        // Local heuristic insight bullets (zero network/API required!)
        val insights = buildList {
            if (strongestDow != null && weakestDow != null) {
                val strongName = strongestDow.getDisplayName(TextStyle.FULL, locale)
                val weakName = weakestDow.getDisplayName(TextStyle.FULL, locale)
                add("You're strongest on ${strongName}s and miss most often on ${weakName}s.")
            }
            avgTimes.firstOrNull()?.let { first ->
                add("You usually log \"${first.habitName}\" around ${first.formattedTime}.")
            }
            if (needsAttention != null) {
                add("\"${needsAttention.habit.name}\" has a ${needsAttention.ratePercent}% Consistency Score over 30 days — try pairing it with an alarm reminder.")
            } else if (best != null && best.ratePercent >= 80) {
                add("Awesome momentum! \"${best.habit.name}\" is leading with a ${best.ratePercent}% Consistency Score.")
            }
        }

        return StatsSnapshot(
            hasActiveHabits = true,
            weeklyPoints = weeklyPoints,
            weeklyTotalCompletions = weeklyCompleted,
            weeklyPossibleCompletions = weeklyPossible,
            weeklyConsistencyPercent = weeklyConsistency,
            currentMonthRatePercent = currentMonthPoint.completionRatePercent,
            currentMonthCheckIns = currentMonthDone,
            activeStreaksCount = activeStreaksCount,
            bestHabit = best,
            needsAttentionHabit = needsAttention,
            monthlyHistory = monthlyHistory,
            monthOverMonthDeltaPercent = momDelta,
            yearlyProjection = YearlyProjection(
                projectedAnnualCheckIns = projectedAnnual,
                projectedYearEndRatePercent = projectedRate,
                estimatedReviveCoinsNext12Months = estimatedCoins,
                pacePerDay = pacePerDay
            ),
            rankedHabits = ranked,
            dayOfWeekPatterns = dowPatterns,
            strongestDayOfWeek = strongestDow,
            weakestDayOfWeek = weakestDow,
            habitAverageTimes = avgTimes,
            localInsightBullets = insights,
            weeklyScorePercent = weeklyScorePercent,
            previousWeekScorePercent = previousWeekScorePercent,
            weekOverWeekDeltaPercent = weekOverWeekDelta,
            monthlyScorePercent = monthlyScorePercent,
            previousMonthScorePercent = previousMonthScorePercent,
            monthScoreDeltaPercent = monthScoreDeltaPercent,
            currentMonthPossibleCompletions = currentMonthPossible,
            yearlyScorePercent = yearlyScorePercent,
            previousYearScorePercent = previousYearScorePercent,
            yearOverYearDeltaPercent = yearOverYearDeltaPercent,
            yearlyTotalCompletions = yearlyDone,
            yearlyPossibleCompletions = yearlyPossible
        )
    }
}
