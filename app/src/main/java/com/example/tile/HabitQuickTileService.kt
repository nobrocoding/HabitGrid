package com.example.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.R
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TrackingType
import com.example.di.AppContainer
import com.example.domain.ExceptionResolver
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import com.example.notifications.StreakExpiryNotifications
import com.example.widget.WidgetRefreshHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Native Android Quick Settings Tile for 1-tap habit logging from the notification shade.
 *
 * Intentionally operates directly against the local repository so logging works smoothly
 * even when MainActivity is locked behind Biometric / PIN App Lock.
 */
class HabitQuickTileService : TileService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        serviceScope.launch {
            refreshTileState()
        }
    }

    override fun onClick() {
        super.onClick()
        serviceScope.launch {
            handleTileClick()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun resolvePinnedHabits(container: AppContainer): Pair<List<HabitWithLogs>, Int> {
        val prefs = container.preferencesRepository.getPreferences()
        val allActive = container.habitRepository.habitsWithLogs.first()
            .filter { !it.habit.isArchived && !it.habit.isHidden }
        if (allActive.isEmpty()) return emptyList<HabitWithLogs>() to 0

        val byId = allActive.associateBy { it.habit.id }
        val pinned = prefs.quickTileHabitIds.mapNotNull { byId[it] }
        val resolvedList = if (pinned.isNotEmpty()) pinned else listOf(allActive.first())
        val activeIdx = prefs.quickTileActiveIndex.coerceIn(0, resolvedList.lastIndex)
        return resolvedList to activeIdx
    }

    private suspend fun handleTileClick() {
        val appContext = applicationContext
        val container = AppContainer.get(appContext)
        val repo = container.habitRepository
        val (pinned, activeIdx) = resolvePinnedHabits(container)

        if (pinned.isEmpty()) {
            val intent = Intent(appContext, TileConfigActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            launchActivityCompat(intent)
            return
        }

        val current = pinned[activeIdx]
        val habit = current.habit
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val prefs = container.preferencesRepository.getPreferences()
        val exceptions = repo.getAllExceptions()

        val status = resolveTodayStatus(
            hwl = current,
            today = today,
            globalVacationEnabled = prefs.vacationModeEnabled,
            globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
            exceptions = exceptions
        )

        // Never falsely log on paused, exception, or rest days.
        if (status == TileDayStatus.PAUSED || status == TileDayStatus.EXCEPTION || status == TileDayStatus.REST) {
            if (pinned.size > 1) {
                container.preferencesRepository.setQuickTileActiveIndex((activeIdx + 1) % pinned.size)
            }
            refreshTileState()
            return
        }

        if (habit.trackingType == TrackingType.BINARY) {
            repo.toggleBinaryDay(habit.id, todayEpoch)
        } else {
            repo.incrementDayDecimal(habit.id, todayEpoch, delta = habit.effectiveQuickStep())
        }

        // Sync 1-hour expiry warning and home widgets immediately.
        val updated = repo.getHabitWithLogs(habit.id)
        if (updated != null) {
            val logsMap = StreakCalculator.logEntitiesByEpochDay(updated.logs)
            if (StreakCalculator.isSatisfiedOnDate(updated.habit, today, logsMap[todayEpoch], today)) {
                StreakExpiryNotifications.cancelForHabit(appContext, habit.id)
            } else {
                StreakExpiryNotifications.syncAlarms(
                    context = appContext,
                    habitsWithLogs = listOf(updated),
                    enabled = prefs.expiryNotificationsEnabled,
                    today = today,
                    weekStartDay = prefs.weekStartDay.dayOfWeek,
                    globalVacationEnabled = prefs.vacationModeEnabled,
                    globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
                    exceptions = exceptions,
                    leadMinutes = prefs.expiryLeadMinutes,
                    globalStyle = com.example.notifications.AlertDeliveryStyle.fromName(prefs.expiryAlertStyleName)
                )
            }
        }
        WidgetRefreshHelper.refreshAllWidgets(appContext)
        refreshTileState()
    }

    private suspend fun refreshTileState() {
        val tile = qsTile ?: return
        val appContext = applicationContext
        val container = AppContainer.get(appContext)
        val (pinned, activeIdx) = resolvePinnedHabits(container)

        tile.icon = Icon.createWithResource(appContext, R.drawable.ic_qs_habitgrid)

        if (pinned.isEmpty()) {
            tile.label = getString(R.string.qs_tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Tap to set up"
            }
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
            return
        }

        val current = pinned[activeIdx]
        val habit = current.habit
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val prefs = container.preferencesRepository.getPreferences()
        val exceptions = container.habitRepository.getAllExceptions()
        val todayLog = current.logs.firstOrNull { it.epochDay == todayEpoch }
        val status = resolveTodayStatus(
            hwl = current,
            today = today,
            globalVacationEnabled = prefs.vacationModeEnabled,
            globalVacationSinceEpochDay = prefs.vacationSinceEpochDay,
            exceptions = exceptions
        )

        val multiSuffix = if (pinned.size > 1) " · ${activeIdx + 1}/${pinned.size}" else ""
        tile.label = habit.name

        val subtitleText = when (status) {
            TileDayStatus.PAUSED -> "Paused$multiSuffix"
            TileDayStatus.EXCEPTION -> "Exception$multiSuffix"
            TileDayStatus.REST -> "Rest day$multiSuffix"
            TileDayStatus.COMPLETED -> {
                if (habit.trackingType == TrackingType.BINARY) {
                    if (habit.isQuitHabit) "Clean$multiSuffix" else "Done$multiSuffix"
                } else {
                    val value = todayLog?.effectiveCount() ?: 0.0
                    val target = habit.effectiveDailyTarget()
                    "${UnitCatalog.formatProgress(value, target, habit.unit, compact = true)}$multiSuffix"
                }
            }
            TileDayStatus.PENDING -> {
                if (habit.trackingType == TrackingType.BINARY) {
                    if (habit.isQuitHabit) "Slipped$multiSuffix" else "Tap to log$multiSuffix"
                } else {
                    val value = todayLog?.effectiveCount() ?: 0.0
                    val target = habit.effectiveDailyTarget()
                    "${UnitCatalog.formatProgress(value, target, habit.unit, compact = true)}$multiSuffix"
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitleText
        }

        tile.state = when (status) {
            TileDayStatus.COMPLETED -> Tile.STATE_ACTIVE
            TileDayStatus.PENDING, TileDayStatus.PAUSED, TileDayStatus.EXCEPTION, TileDayStatus.REST -> Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }

    private fun launchActivityCompat(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                QS_OPEN_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private const val QS_OPEN_REQUEST_CODE = 9712

        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, HabitQuickTileService::class.java)
                )
            }
        }

        internal enum class TileDayStatus {
            PAUSED,
            EXCEPTION,
            REST,
            COMPLETED,
            PENDING
        }

        internal fun resolveTodayStatus(
            hwl: HabitWithLogs,
            today: LocalDate,
            globalVacationEnabled: Boolean,
            globalVacationSinceEpochDay: Long?,
            exceptions: List<HabitExceptionEntity>
        ): TileDayStatus {
            val habit = hwl.habit
            if (habit.isPausedOn(today, globalVacationEnabled, globalVacationSinceEpochDay)) {
                return TileDayStatus.PAUSED
            }
            if (ExceptionResolver.isCoveredByException(habit, today, exceptions)) {
                return TileDayStatus.EXCEPTION
            }
            if (!habit.isScheduledOnDate(today)) {
                return TileDayStatus.REST
            }
            val todayLog = hwl.logs.firstOrNull { it.epochDay == today.toEpochDay() }
            return if (StreakCalculator.isSatisfiedOnDate(habit, today, todayLog, today)) {
                TileDayStatus.COMPLETED
            } else {
                TileDayStatus.PENDING
            }
        }
    }
}
