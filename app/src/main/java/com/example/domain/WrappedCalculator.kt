package com.example.domain

import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.ReviveCoinTransactionEntity
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

sealed class WrappedPeriod {
    abstract val storageKey: String
    abstract fun startDate(): LocalDate
    abstract fun endDate(today: LocalDate): LocalDate

    data class Month(val yearMonth: YearMonth) : WrappedPeriod() {
        override val storageKey: String get() = "month_${yearMonth}"
        override fun startDate(): LocalDate = yearMonth.atDay(1)
        override fun endDate(today: LocalDate): LocalDate {
            val end = yearMonth.atEndOfMonth()
            return if (end.isAfter(today)) today else end
        }
    }

    data class Year(val year: Int) : WrappedPeriod() {
        override val storageKey: String get() = "year_$year"
        override fun startDate(): LocalDate = LocalDate.of(year, 1, 1)
        override fun endDate(today: LocalDate): LocalDate {
            val end = LocalDate.of(year, 12, 31)
            return if (end.isAfter(today)) today else end
        }
    }
}

object WrappedMilestones {
    val MAJOR_MILESTONES: List<Int> = listOf(30, 60, 90, 100, 365)

    fun highestReached(streak: Int): Int? =
        MAJOR_MILESTONES.lastOrNull { streak >= it }

    fun reachedOnTransition(previousStreak: Int, newStreak: Int): Int? =
        MAJOR_MILESTONES.lastOrNull { it in (previousStreak + 1)..newStreak }

    fun labelFor(milestoneDays: Int): String = when (milestoneDays) {
        365 -> "1 Year Legend"
        100 -> "Centurion Streak"
        90 -> "Quarter Champion"
        60 -> "Unstoppable Habit"
        30 -> "30-Day Builder"
        else -> "$milestoneDays-Day Streak"
    }
}

data class WrappedPeriodOption(
    val period: WrappedPeriod,
    val label: String,
    val subtitle: String,
    val completionCount: Int,
    val isCurrent: Boolean
)

data class WrappedVolumeHighlight(
    val habitId: Long,
    val habitName: String,
    val iconKey: String,
    val colorArgb: Long,
    val totalValue: Double,
    val unit: String,
    val formattedValue: String
)

data class WrappedHeatmapCell(
    val date: LocalDate,
    val intensity: Int,
    val isRevived: Boolean,
    val isException: Boolean,
    val isPaused: Boolean,
    val isInPeriod: Boolean
)

data class WrappedTopHabit(
    val habit: HabitEntity,
    val consistencyPercent: Int,
    val completions: Int,
    val longestStreakInPeriod: Int,
    val currentStreak: Int,
    val miniGridColumns: Int,
    val miniGridCells: List<WrappedHeatmapCell>
)

enum class WrappedArchetype(
    val title: String,
    val badge: String,
    val description: String,
    val iconKey: String
) {
    NIGHT_OWL(
        title = "The Night Owl",
        badge = "AFTER-DARK BUILDER",
        description = "When the day quiets down, your discipline locks in.",
        iconKey = "night"
    ),
    EARLY_RISER(
        title = "The Early Riser",
        badge = "FIRST-LIGHT STARTER",
        description = "You stack wins before the rest of the world wakes up.",
        iconKey = "sun"
    ),
    COMEBACK_KID(
        title = "The Comeback Kid",
        badge = "UNSHAKEABLE GRIT",
        description = "One missed day never gets the final word on your streak.",
        iconKey = "restore"
    ),
    WEEKEND_WARRIOR(
        title = "The Weekend Warrior",
        badge = "SEVEN-DAY ENERGY",
        description = "While most people coast on weekends, you build momentum.",
        iconKey = "bolt"
    ),
    STREAK_KEEPER(
        title = "The Streak Keeper",
        badge = "QUIET CONSISTENCY",
        description = "Relentless, grounded, and nearly impossible to break.",
        iconKey = "flame"
    ),
    QUIET_ARCHITECT(
        title = "The Quiet Architect",
        badge = "DAILY CRAFT",
        description = "Small deliberate squares, patiently stacked into something real.",
        iconKey = "grid"
    )
}

data class WrappedArchetypeResult(
    val archetype: WrappedArchetype,
    val proofLabel: String
)

data class WrappedSummary(
    val period: WrappedPeriod,
    val title: String,
    val periodBadge: String,
    val periodShortLabel: String,
    val isUnlocked: Boolean,
    val daysLoggedSoFar: Int,
    val unlockTargetDays: Int,
    val daysUntilUnlock: Int,
    val totalActiveDays: Int,
    val totalCompletions: Int,
    val totalHabitsTracked: Int,
    val overallConsistencyPercent: Int?,
    val volumeHighlights: List<WrappedVolumeHighlight>,
    val topHabit: WrappedTopHabit?,
    val bestStreakDays: Int,
    val bestStreakHabitName: String?,
    val bestStreakHabitIconKey: String?,
    val bestStreakHabitColorArgb: Long?,
    val reviveCoinsEarned: Int,
    val reviveCoinsUsed: Int,
    val revivedDaysCount: Int,
    val mostProductiveDay: DayOfWeek?,
    val mostProductiveDayLabel: String?,
    val dayOfWeekCounts: List<Pair<String, Int>>,
    val avgCompletionTimeLabel: String?,
    val peakMonthLabel: String?,
    val peakMonthCompletions: Int,
    val heatmapColumns: List<List<WrappedHeatmapCell>>,
    val isMonthCalendarGrid: Boolean,
    val monthWeekdayLabels: List<String> = emptyList(),
    val protectedExceptionDays: Int = 0,
    val archetype: WrappedArchetypeResult = WrappedArchetypeResult(
        archetype = WrappedArchetype.QUIET_ARCHITECT,
        proofLabel = "Building momentum"
    ),
    val isLateStarter: Boolean = false,
    val effectiveStartDate: LocalDate? = null,
    val lateStarterWindowDays: Int = 0,
    val lateStarterSubtitle: String? = null
)

data class MilestoneCardData(
    val habit: HabitEntity,
    val milestoneDays: Int,
    val title: String,
    val currentStreak: Int,
    val consistencyPercent: Int?,
    val totalCompletions: Int,
    val achievedOn: LocalDate,
    val miniGridCells: List<WrappedHeatmapCell>
)

private val wrappedTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

object WrappedCalculator {
    const val MONTH_UNLOCK_ACTIVE_DAYS = 3
    const val YEAR_UNLOCK_ACTIVE_DAYS = 5

    fun discoverPeriods(
        habitsWithLogs: List<HabitWithLogs>,
        today: LocalDate = LocalDate.now(),
        locale: Locale = Locale.getDefault()
    ): List<WrappedPeriodOption> {
        val active = habitsWithLogs.filter { !it.habit.isArchived }
        val logDates = mutableMapOf<YearMonth, Int>()
        val yearCounts = mutableMapOf<Int, Int>()

        for (hwl in active) {
            for (log in hwl.logs) {
                if (log.isRevived || log.effectiveCount() <= 0.0) continue
                val date = LocalDate.ofEpochDay(log.epochDay)
                if (date.isAfter(today)) continue
                val ym = YearMonth.from(date)
                logDates[ym] = (logDates[ym] ?: 0) + 1
                yearCounts[date.year] = (yearCounts[date.year] ?: 0) + 1
            }
        }

        val currentYm = YearMonth.from(today)
        val currentMonthName = currentYm.month.getDisplayName(TextStyle.FULL, locale)
        val options = mutableListOf<WrappedPeriodOption>()

        options += WrappedPeriodOption(
            period = WrappedPeriod.Month(currentYm),
            label = "This Month",
            subtitle = currentMonthName,
            completionCount = logDates[currentYm] ?: 0,
            isCurrent = true
        )
        options += WrappedPeriodOption(
            period = WrappedPeriod.Year(today.year),
            label = "This Year",
            subtitle = today.year.toString(),
            completionCount = yearCounts[today.year] ?: 0,
            isCurrent = true
        )

        // Past years with data
        yearCounts.keys
            .filter { it < today.year }
            .sortedDescending()
            .forEach { year ->
                options += WrappedPeriodOption(
                    period = WrappedPeriod.Year(year),
                    label = year.toString(),
                    subtitle = "Full year recap",
                    completionCount = yearCounts[year] ?: 0,
                    isCurrent = false
                )
            }

        // Past months with data (most recent first, cap at 18 for crisp picker)
        logDates.keys
            .filter { it < currentYm }
            .sortedDescending()
            .take(18)
            .forEach { ym ->
                val monthLabel = ym.month.getDisplayName(TextStyle.FULL, locale)
                val label = if (ym.year == today.year) monthLabel else "$monthLabel ${ym.year}"
                options += WrappedPeriodOption(
                    period = WrappedPeriod.Month(ym),
                    label = label,
                    subtitle = "Monthly recap",
                    completionCount = logDates[ym] ?: 0,
                    isCurrent = false
                )
            }

        return options
    }

    fun compute(
        habitsWithLogs: List<HabitWithLogs>,
        coinTransactions: List<ReviveCoinTransactionEntity> = emptyList(),
        period: WrappedPeriod,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        locale: Locale = Locale.getDefault(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        exceptions: List<HabitExceptionEntity> = emptyList(),
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null
    ): WrappedSummary {
        val active = habitsWithLogs.filter { !it.habit.isArchived }
        val start = period.startDate()
        val end = period.endDate(today)
        val startEpoch = start.toEpochDay()
        val endEpoch = end.toEpochDay()

        val title = when (period) {
            is WrappedPeriod.Year -> "Your ${period.year} Wrapped"
            is WrappedPeriod.Month -> {
                val monthName = period.yearMonth.month.getDisplayName(TextStyle.FULL, locale)
                if (period.yearMonth.year == today.year) "$monthName Wrapped"
                else "$monthName ${period.yearMonth.year}"
            }
        }
        val periodBadge = when (period) {
            is WrappedPeriod.Year -> "${period.year} RECAP"
            is WrappedPeriod.Month -> period.yearMonth.month.getDisplayName(TextStyle.SHORT, locale).uppercase(locale) + " ${period.yearMonth.year}"
        }
        val periodShortLabel = when (period) {
            is WrappedPeriod.Year -> period.year.toString()
            is WrappedPeriod.Month -> "${period.yearMonth.month.getDisplayName(TextStyle.SHORT, locale)} ${period.yearMonth.year}"
        }
        val unlockTarget = when (period) {
            is WrappedPeriod.Month -> MONTH_UNLOCK_ACTIVE_DAYS
            is WrappedPeriod.Year -> YEAR_UNLOCK_ACTIVE_DAYS
        }

        if (active.isEmpty() || start.isAfter(end)) {
            return WrappedSummary(
                period = period,
                title = title,
                periodBadge = periodBadge,
                periodShortLabel = periodShortLabel,
                isUnlocked = false,
                daysLoggedSoFar = 0,
                unlockTargetDays = unlockTarget,
                daysUntilUnlock = unlockTarget,
                totalActiveDays = 0,
                totalCompletions = 0,
                totalHabitsTracked = 0,
                overallConsistencyPercent = null,
                volumeHighlights = emptyList(),
                topHabit = null,
                bestStreakDays = 0,
                bestStreakHabitName = null,
                bestStreakHabitIconKey = null,
                bestStreakHabitColorArgb = null,
                reviveCoinsEarned = 0,
                reviveCoinsUsed = 0,
                revivedDaysCount = 0,
                mostProductiveDay = null,
                mostProductiveDayLabel = null,
                dayOfWeekCounts = emptyList(),
                avgCompletionTimeLabel = null,
                peakMonthLabel = null,
                peakMonthCompletions = 0,
                heatmapColumns = emptyList(),
                isMonthCalendarGrid = period is WrappedPeriod.Month
            )
        }

        val logsByHabitId = active.associate { hwl ->
            hwl.habit.id to StreakCalculator.logEntitiesByEpochDay(hwl.logs)
        }

        // Accumulate daily totals, active days, total completions, rhythm stats, revived count
        val activeDaysSet = mutableSetOf<Long>()
        val dayCompletionsByEpoch = mutableMapOf<Long, Int>()
        val dayEligibleByEpoch = mutableMapOf<Long, Int>()
        val dayHasRevived = mutableSetOf<Long>()
        val dayHasException = mutableSetOf<Long>()
        val dayHasPaused = mutableSetOf<Long>()
        val dowCounts = mutableMapOf<DayOfWeek, Int>()
        val monthCounts = mutableMapOf<YearMonth, Int>()
        val completionMinutes = mutableListOf<Int>()

        var totalCompletions = 0
        var totalRevivedDays = 0
        var overallDone = 0
        var overallPossible = 0

        for (hwl in active) {
            val habit = hwl.habit
            val logMap = logsByHabitId[habit.id].orEmpty()

            // Fair Consistency Score for period
            val (hDone, hPoss) = computeHabitFairScore(
                habit, logMap, start, end, today, weekStartDay,
                globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            overallDone += hDone
            overallPossible += hPoss

            var d = start
            while (!d.isAfter(end)) {
                val epoch = d.toEpochDay()
                val log = logMap[epoch]
                val isPaused = habit.isPausedOn(d, globalVacationEnabled, globalVacationSinceEpochDay)
                val isException = ExceptionResolver.isCoveredByException(habit, d, exceptions)
                if (isPaused) dayHasPaused += epoch
                if (isException) dayHasException += epoch

                if (log != null && log.isRevived) {
                    dayHasRevived += epoch
                    totalRevivedDays++
                }

                val isRealCompletion = if (habit.isQuitHabit) {
                    epoch >= habit.createdAtEpochDay &&
                        !isPaused && !isException &&
                        StreakCalculator.isSatisfiedOnDate(habit, d, log, today) &&
                        (log == null || !log.isRevived)
                } else {
                    log != null && !log.isRevived && StreakCalculator.isSatisfiedOnDate(habit, d, log, today)
                }

                if (isEligibleDay(habit, d, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) {
                    dayEligibleByEpoch[epoch] = (dayEligibleByEpoch[epoch] ?: 0) + 1
                }

                if (isRealCompletion) {
                    totalCompletions++
                    activeDaysSet += epoch
                    dayCompletionsByEpoch[epoch] = (dayCompletionsByEpoch[epoch] ?: 0) + 1
                    dowCounts[d.dayOfWeek] = (dowCounts[d.dayOfWeek] ?: 0) + 1
                    val ym = YearMonth.from(d)
                    monthCounts[ym] = (monthCounts[ym] ?: 0) + 1
                    log?.completedAtEpochMillis?.let { millis ->
                        val localTime = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalTime()
                        completionMinutes += localTime.hour * 60 + localTime.minute
                    }
                }
                d = d.plusDays(1)
            }
        }

        val overallConsistencyPercent = toPercentOrNull(overallDone, overallPossible)
        val activeDaysCount = activeDaysSet.size
        val rawPeriodEnd = when (period) {
            is WrappedPeriod.Month -> period.yearMonth.atEndOfMonth()
            is WrappedPeriod.Year -> LocalDate.of(period.year, 12, 31)
        }
        val isPastPeriod = today.isAfter(rawPeriodEnd)
        val isUnlocked = activeDaysCount >= unlockTarget ||
            (isPastPeriod && (activeDaysCount >= 1 || totalCompletions >= 1))

        val earliestCreatedEpoch = active.minOf { it.habit.createdAtEpochDay }
        val earliestRealLogEpoch = active
            .flatMap { it.logs }
            .filter { !it.isRevived && it.effectiveCount() > 0.0 && it.epochDay <= endEpoch }
            .minOfOrNull { it.epochDay }
        val earliestUserEpoch = if (earliestRealLogEpoch != null) {
            minOf(earliestCreatedEpoch, earliestRealLogEpoch)
        } else {
            earliestCreatedEpoch
        }
        val earliestUserDate = LocalDate.ofEpochDay(earliestUserEpoch)
        val effectiveStartDate = if (earliestUserDate.isAfter(start)) earliestUserDate else start
        val daysAfterPeriodStart = ChronoUnit.DAYS.between(start, effectiveStartDate)
        val lateThresholdDays = when (period) {
            is WrappedPeriod.Month -> 3L
            is WrappedPeriod.Year -> 14L
        }
        val isLateStarter = !earliestUserDate.isAfter(end) && daysAfterPeriodStart >= lateThresholdDays
        val lateStarterWindowDays = if (isLateStarter) {
            (ChronoUnit.DAYS.between(effectiveStartDate, end).toInt() + 1).coerceAtLeast(1)
        } else 0
        val lateStarterSubtitle = if (isLateStarter) {
            val periodDisplay = when (period) {
                is WrappedPeriod.Month -> period.yearMonth.month.getDisplayName(TextStyle.FULL, locale)
                is WrappedPeriod.Year -> period.year.toString()
            }
            "Active for $lateStarterWindowDays ${if (lateStarterWindowDays == 1) "day" else "days"} in $periodDisplay"
        } else null

        // Volume highlights for countable habits with Custom Units
        val intFmt = NumberFormat.getIntegerInstance(locale)
        val volumeHighlights = active.mapNotNull { hwl ->
            val habit = hwl.habit
            if (habit.trackingType != TrackingType.COUNTABLE) return@mapNotNull null
            val totalVal = hwl.logs
                .filter { !it.isRevived && it.epochDay in startEpoch..endEpoch && it.effectiveCount() > 0.0 }
                .sumOf { it.effectiveCount() }
            if (totalVal <= 0.0) return@mapNotNull null
            val unitTrimmed = habit.unit.trim()
            val formatted = if (totalVal % 1.0 == 0.0 && totalVal >= 1000.0) {
                val n = intFmt.format(totalVal.roundToInt())
                if (unitTrimmed.isNotEmpty()) "$n $unitTrimmed" else n
            } else {
                UnitCatalog.formatAmount(totalVal, unitTrimmed, maxChars = 18)
            }
            WrappedVolumeHighlight(
                habitId = habit.id,
                habitName = habit.name,
                iconKey = habit.iconKey,
                colorArgb = habit.colorArgb,
                totalValue = totalVal,
                unit = unitTrimmed,
                formattedValue = formatted
            )
        }.sortedByDescending { it.totalValue }.take(3)

        // Per-habit MVP & best unbroken streak in period
        data class PeriodHabitCandidate(
            val habit: HabitEntity,
            val consistency: Int?,
            val completions: Int,
            val longestInPeriod: Int,
            val currentStreak: Int
        )

        val candidates = active.map { hwl ->
            val habit = hwl.habit
            val logMap = logsByHabitId[habit.id].orEmpty()
            val (hDone, hPoss) = computeHabitFairScore(
                habit, logMap, start, end, today, weekStartDay,
                globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val completions = countRealCompletionsInRange(habit, logMap, start, end, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)
            val longestInPeriod = computeLongestStreakInRange(
                habit, logMap, start, end, today, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            val currentStreak = StreakCalculator.calculateCurrentStreakFromLogs(
                habit, logMap, today, weekStartDay, globalVacationEnabled, globalVacationSinceEpochDay, exceptions
            )
            PeriodHabitCandidate(
                habit = habit,
                consistency = toPercentOrNull(hDone, hPoss),
                completions = completions,
                longestInPeriod = longestInPeriod,
                currentStreak = currentStreak
            )
        }

        val mvpCandidate = candidates
            .filter { it.completions > 0 || (it.consistency ?: 0) > 0 }
            .maxWithOrNull(
                compareBy<PeriodHabitCandidate> { it.consistency ?: -1 }
                    .thenBy { it.longestInPeriod }
                    .thenBy { it.completions }
                    .thenByDescending { it.habit.name.lowercase(locale) }
            )

        val topHabit = mvpCandidate?.let { c ->
            val miniCols = 10
            val miniCells = buildHabitMiniGrid(
                habit = c.habit,
                logMap = logsByHabitId[c.habit.id].orEmpty(),
                endDate = end,
                totalCells = miniCols * 4,
                today = today,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay,
                exceptions = exceptions
            )
            WrappedTopHabit(
                habit = c.habit,
                consistencyPercent = c.consistency ?: 0,
                completions = c.completions,
                longestStreakInPeriod = c.longestInPeriod,
                currentStreak = c.currentStreak,
                miniGridColumns = miniCols,
                miniGridCells = miniCells
            )
        }

        val bestStreakCandidate = candidates.maxWithOrNull(
            compareBy<PeriodHabitCandidate> { it.longestInPeriod }
                .thenBy { it.currentStreak }
                .thenBy { it.completions }
        )

        // Revive Coins earned & used within period
        val coinsInRange = coinTransactions.filter { it.epochDay in startEpoch..endEpoch }
        val reviveCoinsEarned = coinsInRange.filter { it.delta > 0 }.sumOf { it.delta }
        val reviveCoinsUsed = coinsInRange.filter { it.delta < 0 }.sumOf { -it.delta }

        // Local Rhythm (zero API calls)
        val orderedWeekdays = HeatmapGridBuilder.weekdaySequence(weekStartDay)
        val dayOfWeekCounts = orderedWeekdays.map { dow ->
            dow.getDisplayName(TextStyle.SHORT, locale).take(2) to (dowCounts[dow] ?: 0)
        }
        val mostProductiveDay = dowCounts.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
        val mostProductiveDayLabel = mostProductiveDay?.getDisplayName(TextStyle.FULL, locale)

        val avgMinutesOfDay = if (completionMinutes.isNotEmpty()) {
            completionMinutes.average().roundToInt().coerceIn(0, 1439)
        } else null
        val avgCompletionTimeLabel = avgMinutesOfDay?.let {
            LocalTime.of(it / 60, it % 60).format(wrappedTimeFormatter)
        }

        val weekendCompletions = (dowCounts[DayOfWeek.SATURDAY] ?: 0) + (dowCounts[DayOfWeek.SUNDAY] ?: 0)
        val bestStreakDays = bestStreakCandidate?.longestInPeriod ?: 0
        val archetypeResult = computeArchetype(
            avgMinutesOfDay = avgMinutesOfDay,
            avgCompletionTimeLabel = avgCompletionTimeLabel,
            bestStreakDays = bestStreakDays,
            overallConsistencyPercent = overallConsistencyPercent,
            activeDaysCount = activeDaysCount,
            totalCompletions = totalCompletions,
            weekendCompletions = weekendCompletions,
            revivedDaysCount = totalRevivedDays,
            reviveCoinsUsed = reviveCoinsUsed
        )

        val peakMonthEntry = monthCounts.maxByOrNull { it.value }?.takeIf { it.value > 0 }
        val peakMonthLabel = peakMonthEntry?.key?.month?.getDisplayName(TextStyle.FULL, locale)
        val peakMonthCompletions = peakMonthEntry?.value ?: 0

        // Combined contribution heatmap grid
        val isMonthGrid = period is WrappedPeriod.Month
        val weekdayHeaders = orderedWeekdays.map { it.getDisplayName(TextStyle.SHORT, locale).take(1) }
        val heatmapColumns = if (isMonthGrid) {
            buildMonthHeatmapRows(
                ym = period.yearMonth,
                weekStartDay = weekStartDay,
                dayCompletions = dayCompletionsByEpoch,
                dayEligible = dayEligibleByEpoch,
                dayRevived = dayHasRevived,
                dayException = dayHasException,
                dayPaused = dayHasPaused,
                today = today
            )
        } else {
            buildYearHeatmapColumns(
                year = (period as WrappedPeriod.Year).year,
                weekStartDay = weekStartDay,
                dayCompletions = dayCompletionsByEpoch,
                dayEligible = dayEligibleByEpoch,
                dayRevived = dayHasRevived,
                dayException = dayHasException,
                dayPaused = dayHasPaused,
                today = today
            )
        }

        return WrappedSummary(
            period = period,
            title = title,
            periodBadge = periodBadge,
            periodShortLabel = periodShortLabel,
            isUnlocked = isUnlocked,
            daysLoggedSoFar = activeDaysCount,
            unlockTargetDays = unlockTarget,
            daysUntilUnlock = (unlockTarget - activeDaysCount).coerceAtLeast(0),
            totalActiveDays = activeDaysCount,
            totalCompletions = totalCompletions,
            totalHabitsTracked = active.size,
            overallConsistencyPercent = overallConsistencyPercent,
            volumeHighlights = volumeHighlights,
            topHabit = topHabit,
            bestStreakDays = bestStreakCandidate?.longestInPeriod ?: 0,
            bestStreakHabitName = bestStreakCandidate?.takeIf { it.longestInPeriod > 0 }?.habit?.name,
            bestStreakHabitIconKey = bestStreakCandidate?.takeIf { it.longestInPeriod > 0 }?.habit?.iconKey,
            bestStreakHabitColorArgb = bestStreakCandidate?.takeIf { it.longestInPeriod > 0 }?.habit?.colorArgb,
            reviveCoinsEarned = reviveCoinsEarned,
            reviveCoinsUsed = reviveCoinsUsed,
            revivedDaysCount = totalRevivedDays,
            mostProductiveDay = mostProductiveDay,
            mostProductiveDayLabel = mostProductiveDayLabel,
            dayOfWeekCounts = dayOfWeekCounts,
            avgCompletionTimeLabel = avgCompletionTimeLabel,
            peakMonthLabel = peakMonthLabel,
            peakMonthCompletions = peakMonthCompletions,
            heatmapColumns = heatmapColumns,
            isMonthCalendarGrid = isMonthGrid,
            monthWeekdayLabels = weekdayHeaders,
            protectedExceptionDays = dayHasException.size,
            archetype = archetypeResult,
            isLateStarter = isLateStarter,
            effectiveStartDate = effectiveStartDate,
            lateStarterWindowDays = lateStarterWindowDays,
            lateStarterSubtitle = lateStarterSubtitle
        )
    }

    private fun computeArchetype(
        avgMinutesOfDay: Int?,
        avgCompletionTimeLabel: String?,
        bestStreakDays: Int,
        overallConsistencyPercent: Int?,
        activeDaysCount: Int,
        totalCompletions: Int,
        weekendCompletions: Int,
        revivedDaysCount: Int,
        reviveCoinsUsed: Int
    ): WrappedArchetypeResult {
        val weekendRatio = if (totalCompletions > 0) weekendCompletions.toDouble() / totalCompletions.toDouble() else 0.0
        return when {
            revivedDaysCount > 0 && (reviveCoinsUsed > 0 || revivedDaysCount >= 2) -> WrappedArchetypeResult(
                archetype = WrappedArchetype.COMEBACK_KID,
                proofLabel = "$revivedDaysCount comeback ${if (revivedDaysCount == 1) "day" else "days"} saved"
            )
            avgMinutesOfDay != null && avgMinutesOfDay >= 20 * 60 -> WrappedArchetypeResult(
                archetype = WrappedArchetype.NIGHT_OWL,
                proofLabel = "Avg check-in · ${avgCompletionTimeLabel ?: "After 8 PM"}"
            )
            avgMinutesOfDay != null && avgMinutesOfDay < 9 * 60 -> WrappedArchetypeResult(
                archetype = WrappedArchetype.EARLY_RISER,
                proofLabel = "Avg check-in · ${avgCompletionTimeLabel ?: "Before 9 AM"}"
            )
            totalCompletions >= 6 && weekendRatio >= 0.38 -> WrappedArchetypeResult(
                archetype = WrappedArchetype.WEEKEND_WARRIOR,
                proofLabel = "${(weekendRatio * 100).roundToInt()}% of wins on weekends"
            )
            bestStreakDays >= 14 || ((overallConsistencyPercent ?: 0) >= 85 && activeDaysCount >= 7) -> WrappedArchetypeResult(
                archetype = WrappedArchetype.STREAK_KEEPER,
                proofLabel = if (bestStreakDays >= 14) "${bestStreakDays}-day unbroken streak"
                else "${overallConsistencyPercent ?: 0}% Consistency Score"
            )
            else -> WrappedArchetypeResult(
                archetype = WrappedArchetype.QUIET_ARCHITECT,
                proofLabel = "$activeDaysCount active ${if (activeDaysCount == 1) "day" else "days"} stacked"
            )
        }
    }

    fun buildMilestoneCard(
        habit: HabitEntity,
        logs: List<HabitLogEntity>,
        milestoneDays: Int,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        exceptions: List<HabitExceptionEntity> = emptyList(),
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null
    ): MilestoneCardData {
        val logMap = StreakCalculator.logEntitiesByEpochDay(logs)
        val stats = StreakCalculator.computeStats(
            habit, logs, today, weekStartDay,
            globalVacationEnabled, globalVacationSinceEpochDay, exceptions
        )
        val miniCells = buildHabitMiniGrid(
            habit = habit,
            logMap = logMap,
            endDate = today,
            totalCells = 40,
            today = today,
            globalVacationEnabled = globalVacationEnabled,
            globalVacationSinceEpochDay = globalVacationSinceEpochDay,
            exceptions = exceptions
        )
        return MilestoneCardData(
            habit = habit,
            milestoneDays = milestoneDays,
            title = WrappedMilestones.labelFor(milestoneDays),
            currentStreak = stats.currentStreak.coerceAtLeast(milestoneDays),
            consistencyPercent = stats.consistency30DayPercent,
            totalCompletions = stats.totalCompletions,
            achievedOn = today,
            miniGridCells = miniCells
        )
    }

    private fun isEligibleDay(
        habit: HabitEntity,
        date: LocalDate,
        log: HabitLogEntity?,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Boolean {
        if (habit.isArchived) return false
        val epoch = date.toEpochDay()
        if (epoch < habit.createdAtEpochDay && (habit.isQuitHabit || log == null)) return false
        if (habit.isPausedOn(date, globalVacationEnabled, globalVacationSinceEpochDay)) return false
        if (ExceptionResolver.isCoveredByException(habit, date, exceptions)) return false
        return habit.isScheduledOnDate(date)
    }

    private fun computeHabitFairScore(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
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
            ScheduleType.TIMES_PER_WEEK -> {
                val target = habit.scheduleTargetCount.coerceIn(1, 7)
                var done = 0
                var poss = 0
                var cursor = startDate
                while (!cursor.isAfter(effectiveEnd)) {
                    val anchor = cursor.with(TemporalAdjusters.previousOrSame(weekStartDay))
                    val weekEnd = minOf(effectiveEnd, anchor.plusDays(6))
                    var eligible = 0
                    var satisfied = 0
                    var d = cursor
                    while (!d.isAfter(weekEnd)) {
                        val log = logsByDay[d.toEpochDay()]
                        if (isEligibleDay(habit, d, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) {
                            eligible++
                            if (StreakCalculator.isSatisfiedOnDate(habit, d, log, today)) satisfied++
                        }
                        d = d.plusDays(1)
                    }
                    if (eligible > 0) {
                        val quota = minOf(target, eligible)
                        poss += quota
                        done += minOf(quota, satisfied)
                    }
                    cursor = weekEnd.plusDays(1)
                }
                done to poss
            }
            ScheduleType.TIMES_PER_MONTH -> {
                val target = habit.scheduleTargetCount.coerceAtLeast(1)
                var done = 0
                var poss = 0
                var cursor = startDate
                while (!cursor.isAfter(effectiveEnd)) {
                    val monthEnd = minOf(effectiveEnd, YearMonth.from(cursor).atEndOfMonth())
                    var eligible = 0
                    var satisfied = 0
                    var d = cursor
                    while (!d.isAfter(monthEnd)) {
                        val log = logsByDay[d.toEpochDay()]
                        if (isEligibleDay(habit, d, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) {
                            eligible++
                            if (StreakCalculator.isSatisfiedOnDate(habit, d, log, today)) satisfied++
                        }
                        d = d.plusDays(1)
                    }
                    if (eligible > 0) {
                        val quota = minOf(target, eligible)
                        poss += quota
                        done += minOf(quota, satisfied)
                    }
                    cursor = monthEnd.plusDays(1)
                }
                done to poss
            }
            else -> {
                var done = 0
                var poss = 0
                var d = startDate
                while (!d.isAfter(effectiveEnd)) {
                    val log = logsByDay[d.toEpochDay()]
                    if (isEligibleDay(habit, d, log, globalVacationEnabled, globalVacationSinceEpochDay, exceptions)) {
                        poss++
                        if (StreakCalculator.isSatisfiedOnDate(habit, d, log, today)) done++
                    }
                    d = d.plusDays(1)
                }
                done to poss
            }
        }
    }

    private fun countRealCompletionsInRange(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        startDate: LocalDate,
        endDate: LocalDate,
        today: LocalDate,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Int {
        var count = 0
        var d = startDate
        while (!d.isAfter(endDate)) {
            val epoch = d.toEpochDay()
            val log = logsByDay[epoch]
            val satisfied = if (habit.isQuitHabit) {
                epoch >= habit.createdAtEpochDay &&
                    !habit.isPausedOn(d, globalVacationEnabled, globalVacationSinceEpochDay) &&
                    !ExceptionResolver.isCoveredByException(habit, d, exceptions) &&
                    StreakCalculator.isSatisfiedOnDate(habit, d, log, today) &&
                    (log == null || !log.isRevived)
            } else {
                log != null && !log.isRevived && StreakCalculator.isSatisfiedOnDate(habit, d, log, today)
            }
            if (satisfied) count++
            d = d.plusDays(1)
        }
        return count
    }

    private fun computeLongestStreakInRange(
        habit: HabitEntity,
        logsByDay: Map<Long, HabitLogEntity>,
        startDate: LocalDate,
        endDate: LocalDate,
        today: LocalDate,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): Int {
        var best = 0
        var running = 0
        var d = startDate
        while (!d.isAfter(endDate)) {
            val epoch = d.toEpochDay()
            val log = logsByDay[epoch]
            val paused = habit.isPausedOn(d, globalVacationEnabled, globalVacationSinceEpochDay)
            val exception = ExceptionResolver.isCoveredByException(habit, d, exceptions)
            val scheduled = habit.isScheduledOnDate(d)
            val satisfied = StreakCalculator.isSatisfiedOnDate(habit, d, log, today)

            when {
                epoch < habit.createdAtEpochDay && (habit.isQuitHabit || log == null) -> {
                    // before habit existed — ignore
                }
                paused || exception -> {
                    // protected days freeze streaks without resetting or incrementing
                }
                !scheduled -> {
                    if (satisfied) {
                        running++
                        if (running > best) best = running
                    }
                }
                satisfied -> {
                    running++
                    if (running > best) best = running
                }
                else -> {
                    running = 0
                }
            }
            d = d.plusDays(1)
        }
        return best
    }

    private fun buildHabitMiniGrid(
        habit: HabitEntity,
        logMap: Map<Long, HabitLogEntity>,
        endDate: LocalDate,
        totalCells: Int,
        today: LocalDate,
        globalVacationEnabled: Boolean,
        globalVacationSinceEpochDay: Long?,
        exceptions: List<HabitExceptionEntity>
    ): List<WrappedHeatmapCell> {
        val startDate = endDate.minusDays((totalCells - 1).toLong())
        return (0 until totalCells).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            val epoch = date.toEpochDay()
            val log = logMap[epoch]
            val isPaused = habit.isPausedOn(date, globalVacationEnabled, globalVacationSinceEpochDay)
            val isException = ExceptionResolver.isCoveredByException(habit, date, exceptions)
            val isRevived = log?.isRevived == true
            val intensity = when {
                date.isAfter(today) || isRevived || isException || isPaused -> 0
                habit.isQuitHabit && epoch < habit.createdAtEpochDay -> 0
                habit.isQuitHabit -> if (StreakCalculator.isSatisfiedOnDate(habit, date, log, today)) 4 else 0
                else -> StreakCalculator.intensityLevel(habit, log?.effectiveCount() ?: 0.0)
            }
            WrappedHeatmapCell(
                date = date,
                intensity = intensity,
                isRevived = isRevived,
                isException = isException,
                isPaused = isPaused,
                isInPeriod = !date.isAfter(today)
            )
        }
    }

    private fun buildMonthHeatmapRows(
        ym: YearMonth,
        weekStartDay: DayOfWeek,
        dayCompletions: Map<Long, Int>,
        dayEligible: Map<Long, Int>,
        dayRevived: Set<Long>,
        dayException: Set<Long>,
        dayPaused: Set<Long>,
        today: LocalDate
    ): List<List<WrappedHeatmapCell>> {
        val firstDay = ym.atDay(1)
        val lastDay = ym.atEndOfMonth()
        val gridStart = firstDay.with(TemporalAdjusters.previousOrSame(weekStartDay))
        val gridEnd = lastDay.with(TemporalAdjusters.nextOrSame(weekStartDay.plus(6)))
        val rows = mutableListOf<List<WrappedHeatmapCell>>()
        var cursor = gridStart
        while (!cursor.isAfter(gridEnd)) {
            val row = (0L..6L).map { offset ->
                val date = cursor.plusDays(offset)
                val epoch = date.toEpochDay()
                val inPeriod = YearMonth.from(date) == ym && !date.isAfter(today)
                val done = dayCompletions[epoch] ?: 0
                val eligible = (dayEligible[epoch] ?: 0).coerceAtLeast(if (done > 0) done else 0)
                val intensity = if (!inPeriod || done <= 0) 0 else intensityForRatio(done, eligible)
                WrappedHeatmapCell(
                    date = date,
                    intensity = intensity,
                    isRevived = inPeriod && epoch in dayRevived && done == 0,
                    isException = inPeriod && epoch in dayException && done == 0,
                    isPaused = inPeriod && epoch in dayPaused && done == 0,
                    isInPeriod = YearMonth.from(date) == ym
                )
            }
            rows += row
            cursor = cursor.plusDays(7)
        }
        return rows
    }

    private fun buildYearHeatmapColumns(
        year: Int,
        weekStartDay: DayOfWeek,
        dayCompletions: Map<Long, Int>,
        dayEligible: Map<Long, Int>,
        dayRevived: Set<Long>,
        dayException: Set<Long>,
        dayPaused: Set<Long>,
        today: LocalDate
    ): List<List<WrappedHeatmapCell>> {
        val yearStart = LocalDate.of(year, 1, 1)
        val yearEnd = LocalDate.of(year, 12, 31)
        val gridStart = yearStart.with(TemporalAdjusters.previousOrSame(weekStartDay))
        val gridEnd = yearEnd.with(TemporalAdjusters.nextOrSame(weekStartDay.plus(6)))
        val columns = mutableListOf<List<WrappedHeatmapCell>>()
        var cursor = gridStart
        while (!cursor.isAfter(gridEnd)) {
            val col = (0L..6L).map { offset ->
                val date = cursor.plusDays(offset)
                val epoch = date.toEpochDay()
                val inYear = date.year == year
                val visible = inYear && !date.isAfter(today)
                val done = dayCompletions[epoch] ?: 0
                val eligible = (dayEligible[epoch] ?: 0).coerceAtLeast(if (done > 0) done else 0)
                val intensity = if (!visible || done <= 0) 0 else intensityForRatio(done, eligible)
                WrappedHeatmapCell(
                    date = date,
                    intensity = intensity,
                    isRevived = visible && epoch in dayRevived && done == 0,
                    isException = visible && epoch in dayException && done == 0,
                    isPaused = visible && epoch in dayPaused && done == 0,
                    isInPeriod = inYear
                )
            }
            columns += col
            cursor = cursor.plusDays(7)
        }
        return columns
    }

    private fun intensityForRatio(done: Int, eligible: Int): Int {
        if (done <= 0) return 0
        if (eligible <= 0) return 4
        val ratio = done.toFloat() / eligible.toFloat()
        return when {
            ratio >= 0.99f -> 4
            ratio >= 0.65f -> 3
            ratio >= 0.35f -> 2
            else -> 1
        }
    }

    private fun toPercentOrNull(completed: Int, possible: Int): Int? {
        if (possible <= 0) return null
        return ((completed.toFloat() / possible.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }
}

sealed class PendingWrappedPrompt {
    abstract val period: WrappedPeriod
    abstract val summary: WrappedSummary
    abstract val title: String
    abstract val primaryButtonLabel: String
    abstract val isLateStarter: Boolean
    abstract val activeWindowSubtitle: String?

    data class Yearly(
        val year: Int,
        override val summary: WrappedSummary,
        val alsoSuppressDecemberMonth: Boolean,
        override val title: String,
        override val primaryButtonLabel: String,
        override val isLateStarter: Boolean,
        override val activeWindowSubtitle: String?
    ) : PendingWrappedPrompt() {
        override val period: WrappedPeriod = WrappedPeriod.Year(year)
    }

    data class Monthly(
        val yearMonth: YearMonth,
        override val summary: WrappedSummary,
        override val title: String,
        override val primaryButtonLabel: String,
        override val isLateStarter: Boolean,
        override val activeWindowSubtitle: String?
    ) : PendingWrappedPrompt() {
        override val period: WrappedPeriod = WrappedPeriod.Month(yearMonth)
    }
}

object WrappedAutoPromptEvaluator {

    fun hasPeriodData(
        habitsWithLogs: List<HabitWithLogs>,
        period: WrappedPeriod,
        today: LocalDate
    ): Boolean {
        val active = habitsWithLogs.filter { !it.habit.isArchived }
        if (active.isEmpty()) return false
        val startEpoch = period.startDate().toEpochDay()
        val endEpoch = period.endDate(today).toEpochDay()
        val hasHabitInPeriod = active.any { it.habit.createdAtEpochDay <= endEpoch }
        val hasCompletionInPeriod = active.any { hwl ->
            hwl.logs.any { !it.isRevived && it.epochDay in startEpoch..endEpoch && it.effectiveCount() > 0.0 }
        }
        return hasHabitInPeriod || hasCompletionInPeriod
    }

    fun evaluatePendingPrompt(
        habitsWithLogs: List<HabitWithLogs>,
        coinTransactions: List<ReviveCoinTransactionEntity> = emptyList(),
        seenMonthlyKeys: Set<String>,
        seenYearlyKeys: Set<String>,
        today: LocalDate = LocalDate.now(),
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        locale: Locale = Locale.getDefault(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        exceptions: List<HabitExceptionEntity> = emptyList(),
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null
    ): PendingWrappedPrompt? {
        val previousYear = today.year - 1
        val previousMonth = YearMonth.from(today).minusMonths(1)

        // Priority 1: Yearly Wrapped (no double-popup spam on new year; suppresses December popup).
        val yearlyPeriod = WrappedPeriod.Year(previousYear)
        if (previousYear.toString() !in seenYearlyKeys && hasPeriodData(habitsWithLogs, yearlyPeriod, today)) {
            val summary = WrappedCalculator.compute(
                habitsWithLogs = habitsWithLogs,
                coinTransactions = coinTransactions,
                period = yearlyPeriod,
                today = today,
                weekStartDay = weekStartDay,
                locale = locale,
                zoneId = zoneId,
                exceptions = exceptions,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay
            )
            val decKey = YearMonth.of(previousYear, 12).toString()
            val suppressDecember = previousMonth.year == previousYear &&
                previousMonth.monthValue == 12 &&
                decKey !in seenMonthlyKeys
            return PendingWrappedPrompt.Yearly(
                year = previousYear,
                summary = summary,
                alsoSuppressDecemberMonth = suppressDecember,
                title = "Hey, your $previousYear Wrapped is ready!",
                primaryButtonLabel = "Open Yearly Wrapped",
                isLateStarter = summary.isLateStarter,
                activeWindowSubtitle = summary.lateStarterSubtitle
            )
        }

        // Priority 2: Monthly Wrapped for the previous month.
        val monthlyPeriod = WrappedPeriod.Month(previousMonth)
        if (previousMonth.toString() !in seenMonthlyKeys && hasPeriodData(habitsWithLogs, monthlyPeriod, today)) {
            val summary = WrappedCalculator.compute(
                habitsWithLogs = habitsWithLogs,
                coinTransactions = coinTransactions,
                period = monthlyPeriod,
                today = today,
                weekStartDay = weekStartDay,
                locale = locale,
                zoneId = zoneId,
                exceptions = exceptions,
                globalVacationEnabled = globalVacationEnabled,
                globalVacationSinceEpochDay = globalVacationSinceEpochDay
            )
            val monthName = previousMonth.month.getDisplayName(TextStyle.FULL, locale)
            return PendingWrappedPrompt.Monthly(
                yearMonth = previousMonth,
                summary = summary,
                title = "Hey, your Wrapped for $monthName is ready!",
                primaryButtonLabel = "Open Wrapped",
                isLateStarter = summary.isLateStarter,
                activeWindowSubtitle = summary.lateStarterSubtitle
            )
        }

        return null
    }
}

