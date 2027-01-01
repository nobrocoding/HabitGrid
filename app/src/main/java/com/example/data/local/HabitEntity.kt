package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.UnitCatalog
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Serializable
enum class TrackingType {
    BINARY,
    COUNTABLE
}

@Serializable
enum class ScheduleType(val label: String, val shortLabel: String) {
    DAILY("Daily", "Daily"),
    SPECIFIC_DAYS("Specific Days", "Days"),
    TIMES_PER_WEEK("X Times / Week", "×/wk"),
    TIMES_PER_MONTH("X Times / Month", "×/mo"),
    INTERVAL("Every N Days", "Interval")
}

@Serializable
enum class HabitPolarity(val label: String) {
    BUILD("Build"),
    QUIT("Quit / Avoid")
}

@Serializable
enum class HabitTimeOfDay(
    val label: String,
    val timeRangeLabel: String
) {
    MORNING("Morning", "5 AM – 12 PM"),
    AFTERNOON("Afternoon", "12 PM – 5 PM"),
    EVENING("Evening", "5 PM – 9 PM"),
    NIGHT("Night", "9 PM – 12 AM"),
    MIDNIGHT("Midnight", "12 AM – 5 AM"),
    ANYTIME("Anytime", "Flexible");

    companion object {
        val sectionOrder: List<HabitTimeOfDay> = listOf(
            MORNING, AFTERNOON, EVENING, NIGHT, MIDNIGHT, ANYTIME
        )

        val editorOrder: List<HabitTimeOfDay> = listOf(
            ANYTIME, MORNING, AFTERNOON, EVENING, NIGHT, MIDNIGHT
        )

        fun fromName(name: String?): HabitTimeOfDay =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: ANYTIME

        fun fromHour(hour: Int): HabitTimeOfDay = when (Math.floorMod(hour, 24)) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            in 21..23 -> NIGHT
            else -> MIDNIGHT
        }

        fun current(now: LocalTime = LocalTime.now()): HabitTimeOfDay = fromHour(now.hour)
    }
}

private val habitTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val iconKey: String = "check_circle",
    val colorArgb: Long = 0xFF2E7D52L,
    val trackingType: TrackingType = TrackingType.BINARY,
    val dailyTarget: Int = 1,
    val unit: String = "",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochDay: Long,
    val highestRewardedMilestone: Int = 0,
    val scheduledHour: Int? = null,
    val scheduledMinute: Int? = null,
    /** 7-bit mask: bit 0 = MONDAY .. bit 6 = SUNDAY. 127 = every day. */
    val scheduledDaysMask: Int = ALL_DAYS_MASK,
    val reminderEnabled: Boolean = false,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    /** Used for TIMES_PER_WEEK (1..6), TIMES_PER_MONTH (1..28), or INTERVAL (every N days, 2..30). */
    val scheduleTargetCount: Int = 3,
    val polarity: HabitPolarity = HabitPolarity.BUILD,
    val isPaused: Boolean = false,
    val pausedSinceEpochDay: Long? = null,
    val pauseUntilEpochDay: Long? = null,
    /** Optional ID of the active habit that precedes this habit in a stack ("After X -> Do Y"). */
    val stackedAfterHabitId: Long? = null,
    /** Increment/decrement step per `+`/`-` tap for countable/measurable habits (e.g., 250 for ml, 0.5 for L). */
    val quickStep: Double = 1.0,
    /** Optional decimal daily target/limit (takes precedence over [dailyTarget] when positive). */
    val dailyTargetDecimal: Double? = null,
    /** When true, excluded from main lists, stats, Wrapped, widgets, tiles, AI, and all alarms. */
    val isHidden: Boolean = false,
    /** Per-item reminder override: DEFAULT, NOTIFICATION, ALARM, or MUTED. */
    val reminderStyleOverride: String = "DEFAULT",
    /** Optional time-of-day grouping bucket: MORNING, AFTERNOON, EVENING, NIGHT, MIDNIGHT, or ANYTIME. */
    val timeOfDay: String = HabitTimeOfDay.ANYTIME.name,
    /** Anchor epoch day for INTERVAL ("Every N Days") schedules; falls back to [createdAtEpochDay] when null. */
    val scheduleStartEpochDay: Long? = null
) {
    fun timeOfDayBucket(): HabitTimeOfDay = HabitTimeOfDay.fromName(timeOfDay)

    fun effectiveDailyTarget(): Double =
        if (trackingType == TrackingType.BINARY) 1.0
        else dailyTargetDecimal?.takeIf { it > 0.0 } ?: dailyTarget.coerceAtLeast(1).toDouble()

    fun effectiveQuickStep(): Double =
        if (quickStep.isNaN() || quickStep.isInfinite() || quickStep <= 0.0) 1.0 else quickStep
    val hasScheduledTime: Boolean
        get() = scheduledHour != null && scheduledMinute != null

    val isQuitHabit: Boolean
        get() = polarity == HabitPolarity.QUIT

    fun isScheduledOnDay(dayOfWeek: DayOfWeek): Boolean {
        val bit = 1 shl (dayOfWeek.value - 1)
        return (scheduledDaysMask and bit) != 0
    }

    /**
     * Returns whether this habit is explicitly scheduled on [date] according to its [scheduleType].
     * For TIMES_PER_WEEK and TIMES_PER_MONTH, every day is eligible until the period quota is met.
     */
    fun isScheduledOnDate(date: LocalDate): Boolean = when (scheduleType) {
        ScheduleType.DAILY -> true
        ScheduleType.SPECIFIC_DAYS -> isScheduledOnDay(date.dayOfWeek)
        ScheduleType.TIMES_PER_WEEK -> true
        ScheduleType.TIMES_PER_MONTH -> true
        ScheduleType.INTERVAL -> {
            val interval = scheduleTargetCount.coerceIn(2, 90)
            val anchor = scheduleStartEpochDay ?: createdAtEpochDay
            val delta = date.toEpochDay() - anchor
            Math.floorMod(delta, interval.toLong()) == 0L
        }
    }

    /** Returns the next [count] scheduled dates on or after [from] (used for editor preview captions). */
    fun nextScheduledDates(from: LocalDate = LocalDate.now(), count: Int = 3): List<LocalDate> {
        if (count <= 0) return emptyList()
        val result = mutableListOf<LocalDate>()
        var cursor = from
        val maxLookahead = when (scheduleType) {
            ScheduleType.INTERVAL -> scheduleTargetCount.coerceIn(2, 90) * (count + 1)
            else -> 60
        }
        var steps = 0
        while (result.size < count && steps <= maxLookahead) {
            if (isScheduledOnDate(cursor)) {
                result.add(cursor)
            }
            cursor = cursor.plusDays(1)
            steps++
        }
        return result
    }

    fun isPausedOn(date: LocalDate, globalVacationEnabled: Boolean = false, globalVacationSinceEpochDay: Long? = null): Boolean {
        val epoch = date.toEpochDay()
        if (globalVacationEnabled) {
            if (globalVacationSinceEpochDay == null || epoch >= globalVacationSinceEpochDay) {
                return true
            }
        }
        if (!isPaused) return false
        val start = pausedSinceEpochDay ?: return true
        val end = pauseUntilEpochDay
        return if (end != null) epoch in start..end else epoch >= start
    }

    fun isCurrentlyPaused(today: LocalDate = LocalDate.now(), globalVacationEnabled: Boolean = false): Boolean {
        if (globalVacationEnabled) return true
        if (!isPaused) return false
        val end = pauseUntilEpochDay
        return end == null || today.toEpochDay() <= end
    }

    fun scheduleBadgeLabel(weekStartDay: DayOfWeek = DayOfWeek.MONDAY): String? = when (scheduleType) {
        ScheduleType.DAILY -> null
        ScheduleType.SPECIFIC_DAYS -> {
            when (scheduledDaysMask and ALL_DAYS_MASK) {
                ALL_DAYS_MASK -> null
                WEEKDAYS_MASK -> "Weekdays"
                WEEKENDS_MASK -> "Weekends"
                else -> {
                    val ordered = List(7) { offset -> weekStartDay.plus(offset.toLong()) }
                    val selected = ordered.filter { isScheduledOnDay(it) }
                    if (selected.isEmpty()) null
                    else selected.joinToString("·") { dow ->
                        when (dow) {
                            DayOfWeek.MONDAY -> "M"
                            DayOfWeek.TUESDAY -> "T"
                            DayOfWeek.WEDNESDAY -> "W"
                            DayOfWeek.THURSDAY -> "Th"
                            DayOfWeek.FRIDAY -> "F"
                            DayOfWeek.SATURDAY -> "Sa"
                            DayOfWeek.SUNDAY -> "Su"
                        }
                    }
                }
            }
        }
        ScheduleType.TIMES_PER_WEEK -> "${scheduleTargetCount.coerceIn(1, 6)}×/wk"
        ScheduleType.TIMES_PER_MONTH -> "${scheduleTargetCount.coerceIn(1, 28)}×/mo"
        ScheduleType.INTERVAL -> "Every ${scheduleTargetCount.coerceIn(2, 90)}d"
    }

    fun polarityBadgeLabel(): String? = when {
        polarity == HabitPolarity.BUILD -> null
        trackingType == TrackingType.BINARY -> "Avoid"
        else -> {
            val target = effectiveDailyTarget()
            val formatted = UnitCatalog.formatAmount(target, unit, maxChars = 12)
            "Limit: $formatted"
        }
    }

    fun formattedScheduledTime(): String? {
        val h = scheduledHour ?: return null
        val m = scheduledMinute ?: return null
        return runCatching { LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59)).format(habitTimeFormatter) }.getOrNull()
    }

    companion object {
        const val ALL_DAYS_MASK = 0b1111111 // 127
        const val WEEKDAYS_MASK = 0b0011111 // Mon..Fri
        const val WEEKENDS_MASK = 0b1100000 // Sat..Sun

        fun toggleDayBit(mask: Int, dayOfWeek: DayOfWeek): Int {
            val bit = 1 shl (dayOfWeek.value - 1)
            val next = mask xor bit
            return if (next == 0) mask else next // Require at least 1 active day
        }

        fun isDaySelected(mask: Int, dayOfWeek: DayOfWeek): Boolean {
            val bit = 1 shl (dayOfWeek.value - 1)
            return (mask and bit) != 0
        }
    }
}
