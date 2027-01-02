package com.example.data.local

import android.content.Context
import com.example.domain.ExceptionResolver
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Silent, local-only, append-only plain-text daily history collector.
 * Runs at local midnight (via [com.example.widget.MidnightWidgetRefreshReceiver]) and on
 * app resume to catch up any finished days if the device was powered off.
 *
 * Strictly storage-only: performs zero network/AI calls and zero analysis.
 */
object DailyHistoryLogger {

    const val LOG_FILE_NAME = "habitgrid_daily_history.log"
    private const val MAX_CATCH_UP_DAYS = 30L
    private val completionTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
    private val writeMutex = Mutex()

    fun logFile(context: Context): File = File(context.filesDir, LOG_FILE_NAME)

    fun resolveStatus(
        habit: HabitEntity,
        date: LocalDate,
        log: HabitLogEntity?,
        exceptions: List<HabitExceptionEntity>
    ): String {
        if (log?.isRevived == true) return "revived"

        val activeException = ExceptionResolver.activeExceptionForHabit(habit, date, exceptions)
        val effectiveTarget = StreakCalculator.effectiveTargetDecimal(habit)
        val loggedValue = log?.effectiveCount() ?: 0.0

        if (activeException != null) {
            val voluntarilyCompletedBuild = !habit.isQuitHabit && log != null && loggedValue + 0.0001 >= effectiveTarget
            return if (voluntarilyCompletedBuild) "completed" else "exception:${activeException.logSlug()}"
        }

        if (!habit.isScheduledOnDate(date)) {
            val voluntarilyCompletedBuild = !habit.isQuitHabit && log != null && loggedValue + 0.0001 >= effectiveTarget
            return if (voluntarilyCompletedBuild) "completed" else "rest"
        }

        return if (habit.isQuitHabit) {
            if (StreakCalculator.isSlipDay(habit, log)) "missed" else "completed"
        } else {
            if (log != null && loggedValue + 0.0001 >= effectiveTarget) "completed" else "missed"
        }
    }

    fun formatCompletionTime(
        completedAtEpochMillis: Long?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (completedAtEpochMillis == null || completedAtEpochMillis <= 0L) return "-"
        return Instant.ofEpochMilli(completedAtEpochMillis)
            .atZone(zoneId)
            .toLocalTime()
            .format(completionTimeFormatter)
    }

    fun sanitizeHabitName(name: String): String =
        name.replace("|", "/").replace("\n", " ").trim()

    /**
     * Produces one compact plain-text line for a finished day:
     * `YYYY-MM-DD | Mon | Habit Name | status | value/target [unit] | hh:mm AM/PM`
     */
    fun formatDailyLine(
        date: LocalDate,
        habit: HabitEntity,
        log: HabitLogEntity?,
        exceptions: List<HabitExceptionEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dayOfWeekShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
        val safeName = sanitizeHabitName(habit.name)
        val status = resolveStatus(habit, date, log, exceptions)
        val target = StreakCalculator.effectiveTargetDecimal(habit)
        val value = log?.effectiveCount() ?: 0.0
        val progress = UnitCatalog.formatProgress(value, target, habit.unit, compact = false)
        val timeLabel = formatCompletionTime(log?.completedAtEpochMillis, zoneId)
        val noteText = log?.cleanNote()?.replace("|", "/")?.take(140)
        val baseLine = "$date | $dayOfWeekShort | $safeName | $status | $progress | $timeLabel"
        return if (noteText != null) "$baseLine | note: $noteText" else baseLine
    }

    /**
     * Removes any existing daily log lines belonging to [habitName] from the plaintext log file.
     * Called when a habit is moved into the Private Vault.
     */
    suspend fun scrubHabitFromLog(
        context: Context,
        habitName: String
    ) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val safeName = sanitizeHabitName(habitName)
                if (safeName.isEmpty()) return@withLock
                val file = logFile(context.applicationContext)
                if (!file.exists()) return@withLock
                val original = file.readLines(Charsets.UTF_8)
                val filtered = original.filterNot { line ->
                    line.split("|").getOrNull(2)?.trim().equals(safeName, ignoreCase = true)
                }
                if (filtered.size != original.size) {
                    val content = if (filtered.isEmpty()) "" else filtered.joinToString("\n") + "\n"
                    file.writeText(content, Charsets.UTF_8)
                }
            }
        }
    }

    /**
     * Appends daily plain-text records for all finished days since the last recorded epoch day
     * up through yesterday. Safe to call repeatedly; deduplicated via DataStore epoch marker.
     */
    suspend fun catchUpFinishedDays(
        context: Context,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val appContext = context.applicationContext
                val prefsRepo = PreferencesRepository(appContext)
                val yesterdayEpoch = today.toEpochDay() - 1L
                val lastLogged = prefsRepo.getLastDailyLogEpochDay()

                val startEpoch = if (lastLogged == null) {
                    yesterdayEpoch
                } else {
                    maxOf(lastLogged + 1L, yesterdayEpoch - (MAX_CATCH_UP_DAYS - 1L))
                }
                if (startEpoch > yesterdayEpoch) return@withLock

                val dao = AppDatabase.getInstance(appContext).habitDao()
                val activeHabits = dao.getAllHabits().filter { !it.isArchived && !it.isHidden }
                if (activeHabits.isEmpty()) {
                    prefsRepo.setLastDailyLogEpochDay(yesterdayEpoch)
                    return@withLock
                }

                val exceptions = dao.getAllExceptions()
                val logsByHabitDay = dao.getAllLogs().associateBy { it.habitId to it.epochDay }

                val lines = buildList {
                    for (epoch in startEpoch..yesterdayEpoch) {
                        val date = LocalDate.ofEpochDay(epoch)
                        for (habit in activeHabits) {
                            if (epoch < habit.createdAtEpochDay && logsByHabitDay[habit.id to epoch] == null) {
                                continue
                            }
                            val log = logsByHabitDay[habit.id to epoch]
                            add(formatDailyLine(date, habit, log, exceptions, zoneId))
                        }
                    }
                }

                if (lines.isNotEmpty()) {
                    val file = logFile(appContext)
                    FileOutputStream(file, true).bufferedWriter(Charsets.UTF_8).use { writer ->
                        lines.forEach { line ->
                            writer.write(line)
                            writer.newLine()
                        }
                    }
                }
                prefsRepo.setLastDailyLogEpochDay(yesterdayEpoch)
            }
        }
    }
}
