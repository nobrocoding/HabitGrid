package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class ExceptionTag(val label: String, val logSlug: String) {
    HOLIDAY("Holiday", "holiday"),
    TRIP("Trip", "trip"),
    SAFARI("Safari", "safari"),
    SICK("Sick", "sick"),
    CUSTOM("Custom", "custom");

    companion object {
        val scheduledChoices: List<ExceptionTag> = listOf(HOLIDAY, TRIP, SAFARI, CUSTOM)

        fun fromName(raw: String?): ExceptionTag {
            if (raw.isNullOrBlank()) return HOLIDAY
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: CUSTOM
        }
    }
}

@Entity(tableName = "habit_exceptions")
data class HabitExceptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tag: String = ExceptionTag.HOLIDAY.name,
    val customLabel: String = "",
    val startEpochDay: Long,
    val endEpochDay: Long,
    val appliesToAllActive: Boolean = true,
    /** Comma-separated habit IDs when [appliesToAllActive] is false. */
    val habitIdsCsv: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun parsedTag(): ExceptionTag = ExceptionTag.fromName(tag)

    fun targetHabitIds(): Set<Long> {
        if (habitIdsCsv.isBlank()) return emptySet()
        return habitIdsCsv.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .toSet()
    }

    fun appliesToHabit(habitId: Long): Boolean {
        return appliesToAllActive || habitId in targetHabitIds()
    }

    fun coversEpochDay(epochDay: Long): Boolean {
        val start = minOf(startEpochDay, endEpochDay)
        val end = maxOf(startEpochDay, endEpochDay)
        return epochDay in start..end
    }

    fun coversHabitOnDate(habitId: Long, date: LocalDate): Boolean {
        return appliesToHabit(habitId) && coversEpochDay(date.toEpochDay())
    }

    fun displayLabel(): String {
        val parsed = parsedTag()
        return if (parsed == ExceptionTag.CUSTOM && customLabel.isNotBlank()) {
            customLabel.trim()
        } else {
            parsed.label
        }
    }

    fun logSlug(): String {
        val parsed = parsedTag()
        return if (parsed == ExceptionTag.CUSTOM && customLabel.isNotBlank()) {
            customLabel.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "custom" }
        } else {
            parsed.logSlug
        }
    }

    val isSingleDay: Boolean
        get() = startEpochDay == endEpochDay
}
