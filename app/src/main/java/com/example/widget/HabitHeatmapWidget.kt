package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.data.local.AppDatabase
import com.example.data.local.HabitEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.di.AppContainer
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import com.example.notifications.StreakExpiryNotifications
import com.example.ui.components.IconRegistry
import java.time.LocalDate

private val HABIT_ID_KEY = ActionParameters.Key<Long>("habit_id")

class HabitHeatmapWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = manager.getAppWidgetId(id)
        val prefsRepo = PreferencesRepository(context)
        val dao = AppDatabase.getInstance(context).habitDao()

        val userPrefs = prefsRepo.getPreferences()
        val storedConfig = prefsRepo.getWidgetConfig(appWidgetId)
        val effectiveConfig = when {
            storedConfig != null -> storedConfig
            else -> {
                val fallbackId = dao.getAllHabits().firstOrNull { !it.isArchived && !it.isHidden }?.id
                WidgetConfig(habitId = fallbackId ?: -1L)
            }
        }

        val habitWithLogs = effectiveConfig.habitId.takeIf { it > 0L }?.let { dao.getHabitWithLogs(it) }
        val colors = WidgetThemeResolver.resolve(context, userPrefs, effectiveConfig.backgroundStyle)
        val today = LocalDate.now()
        val density = context.resources.displayMetrics.density
        val weekStartDay = userPrefs.weekStartDay.dayOfWeek

        provideContent {
            val widgetSize = LocalSize.current
            when {
                storedConfig != null && habitWithLogs == null -> {
                    ReconfigureWidgetContent(
                        context = context,
                        appWidgetId = appWidgetId,
                        title = "Habit deleted",
                        subtitle = "Tap to pick another",
                        colors = colors
                    )
                }
                storedConfig != null && (habitWithLogs?.habit?.isArchived == true || habitWithLogs?.habit?.isHidden == true) -> {
                    ReconfigureWidgetContent(
                        context = context,
                        appWidgetId = appWidgetId,
                        title = if (habitWithLogs.habit.isHidden) "Habit hidden" else "Habit archived",
                        subtitle = "Tap to pick another",
                        colors = colors
                    )
                }
                habitWithLogs == null -> {
                    EmptyWidgetContent(context = context, colors = colors)
                }
                else -> {
                    val habit = habitWithLogs.habit
                    val logsByDay = StreakCalculator.logEntitiesByEpochDay(habitWithLogs.logs)
                    val countsMap = StreakCalculator.logsByEpochDay(habitWithLogs.logs)
                    val revivedDays = StreakCalculator.revivedDaysSet(habitWithLogs.logs)
                    val streak = StreakCalculator.calculateCurrentStreakFromLogs(habit, logsByDay, today)
                    val todayValue = logsByDay[today.toEpochDay()]?.effectiveCount() ?: 0.0
                    val completedToday = StreakCalculator.isSatisfied(habit, logsByDay[today.toEpochDay()])

                    val widthDp = widgetSize.width.takeIf { it.value > 0f } ?: 250.dp
                    val heightDp = widgetSize.height.takeIf { it.value > 0f } ?: 110.dp
                    val isCompactWidth = widthDp < 195.dp
                    val isShortHeight = heightDp < 115.dp
                    val padDp = if (isCompactWidth || isShortHeight) 10.dp else 12.dp
                    val hasHeader = effectiveConfig.hasAnyHeaderElement
                    val headerReserveDp = when {
                        !hasHeader -> 0f
                        isCompactWidth && effectiveConfig.showName && effectiveConfig.showStreak -> 34f
                        effectiveConfig.showName || effectiveConfig.showIcon || effectiveConfig.showQuickLog -> 34f
                        else -> 24f
                    }
                    val headerGapDp = if (hasHeader) 8.dp else 0.dp
                    val gridAvailWidth = (widthDp.value - padDp.value * 2f - 4f).coerceAtLeast(60f)
                    val gridAvailHeight = (heightDp.value - padDp.value * 2f - headerReserveDp - headerGapDp.value - 2f)
                        .coerceAtLeast(52f)

                    val heatmapBitmap = WidgetBitmapRenderer.renderHeatmap(
                        habit = habit,
                        countsByEpochDay = countsMap,
                        revivedEpochDays = revivedDays,
                        gridRange = effectiveConfig.gridRange,
                        availableWidthDp = gridAvailWidth,
                        availableHeightDp = gridAvailHeight,
                        density = density,
                        colors = colors,
                        showTodayOutline = effectiveConfig.showTodayOutline,
                        weekStartDay = weekStartDay,
                        today = today
                    )

                    val iconBitmap = if (effectiveConfig.showIcon) {
                        WidgetBitmapRenderer.renderVectorIcon(
                            vector = IconRegistry.iconFor(habit.iconKey),
                            tint = Color(habit.colorArgb),
                            sizePx = (if (isCompactWidth) 56 else 64)
                        )
                    } else null

                    val flameBitmap = if (effectiveConfig.showStreak) {
                        WidgetBitmapRenderer.renderVectorIcon(
                            vector = Icons.Rounded.LocalFireDepartment,
                            tint = colors.streakBadgeFg,
                            sizePx = 44
                        )
                    } else null

                    val quickLogIconBitmap = if (effectiveConfig.showQuickLog) {
                        val isBinaryDone = habit.trackingType == TrackingType.BINARY && completedToday
                        val isCountable = habit.trackingType == TrackingType.COUNTABLE
                        val showCountText = isCountable && !isCompactWidth
                        if (!showCountText) {
                            val iconTint = if (completedToday) {
                                colors.contrastForegroundFor(Color(habit.colorArgb))
                            } else {
                                colors.quickLogIdleFg
                            }
                            val vector = if (isBinaryDone || (isCountable && completedToday)) {
                                Icons.Rounded.Check
                            } else {
                                Icons.Rounded.Add
                            }
                            WidgetBitmapRenderer.renderVectorIcon(vector, iconTint, sizePx = 56)
                        } else null
                    } else null

                    HabitWidgetContent(
                        context = context,
                        habit = habit,
                        config = effectiveConfig,
                        colors = colors,
                        streak = streak,
                        todayValue = todayValue,
                        completedToday = completedToday,
                        isCompactWidth = isCompactWidth,
                        padDp = padDp,
                        headerGapDp = headerGapDp,
                        heatmapBitmap = heatmapBitmap,
                        iconBitmap = iconBitmap,
                        flameBitmap = flameBitmap,
                        quickLogIconBitmap = quickLogIconBitmap
                    )
                }
            }
        }
    }

    companion object {
        suspend fun updateAll(context: Context) {
            runCatching {
                HabitHeatmapWidget().updateAll(context)
                WidgetMidnightScheduler.scheduleNextMidnight(context)
            }
        }
    }
}

@Composable
private fun WidgetCardSurface(
    colors: WidgetResolvedColors,
    outerRadius: Dp = 22.dp,
    onClick: androidx.glance.action.Action,
    content: @Composable () -> Unit
) {
    val border = colors.cardBorder
    if (border != null) {
        val borderWidth = if (colors.highContrast) 1.5.dp else 1.dp
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(border))
                .cornerRadius(outerRadius)
                .padding(borderWidth)
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(colors.cardBackground))
                    .cornerRadius((outerRadius.value - borderWidth.value).coerceAtLeast(16f).dp)
                    .clickable(onClick)
            ) {
                content()
            }
        }
    } else {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(colors.cardBackground))
                .cornerRadius(outerRadius)
                .clickable(onClick)
        ) {
            content()
        }
    }
}

@Composable
private fun EmptyWidgetContent(context: Context, colors: WidgetResolvedColors) {
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    WidgetCardSurface(colors = colors, onClick = actionStartActivity(openAppIntent)) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "HabitGrid",
                    style = TextStyle(
                        color = ColorProvider(colors.onSurface),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = "Open app to add a habit",
                    style = TextStyle(
                        color = ColorProvider(colors.onSurfaceVariant),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }
    }
}

@Composable
private fun ReconfigureWidgetContent(
    context: Context,
    appWidgetId: Int,
    title: String,
    subtitle: String,
    colors: WidgetResolvedColors
) {
    val reconfigureIntent = Intent(context, WidgetConfigActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
    val archiveIcon = WidgetBitmapRenderer.renderVectorIcon(
        vector = Icons.Rounded.Archive,
        tint = colors.archivedBadgeFg,
        sizePx = 56
    )

    WidgetCardSurface(colors = colors, onClick = actionStartActivity(reconfigureIntent)) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = GlanceModifier
                        .size(34.dp)
                        .cornerRadius(17.dp)
                        .background(ColorProvider(colors.archivedBadgeBg)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(archiveIcon),
                        contentDescription = title,
                        modifier = GlanceModifier.size(18.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = title,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.onSurface),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = subtitle,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.onSurfaceVariant),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }
    }
}

@Composable
private fun HabitWidgetContent(
    context: Context,
    habit: HabitEntity,
    config: WidgetConfig,
    colors: WidgetResolvedColors,
    streak: Int,
    todayValue: Double,
    completedToday: Boolean,
    isCompactWidth: Boolean,
    padDp: Dp,
    headerGapDp: Dp,
    heatmapBitmap: android.graphics.Bitmap,
    iconBitmap: android.graphics.Bitmap?,
    flameBitmap: android.graphics.Bitmap?,
    quickLogIconBitmap: android.graphics.Bitmap?
) {
    val accent = Color(habit.colorArgb)
    val openHabitIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habit.id)
        putExtra(MainActivity.EXTRA_OPEN_DETAIL_SHEET, true)
    }

    val radius = if (isCompactWidth) 20.dp else 22.dp

    WidgetCardSurface(
        colors = colors,
        outerRadius = radius,
        onClick = actionStartActivity(openHabitIntent)
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(padDp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (config.hasAnyHeaderElement) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left group: optional icon + optional habit name
                    if (config.showIcon && iconBitmap != null) {
                        val badgeSize = if (isCompactWidth) 26.dp else 30.dp
                        val innerIconSize = if (isCompactWidth) 15.dp else 17.dp
                        Box(
                            modifier = GlanceModifier
                                .size(badgeSize)
                                .cornerRadius(badgeSize / 2)
                                .background(ColorProvider(accent.copy(alpha = if (colors.isDark) 0.24f else 0.16f))),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(iconBitmap),
                                contentDescription = habit.name,
                                modifier = GlanceModifier.size(innerIconSize)
                            )
                        }
                        if (config.showName) {
                            Spacer(modifier = GlanceModifier.width(if (isCompactWidth) 6.dp else 8.dp))
                        }
                    }

                    if (config.showName) {
                        Text(
                            text = habit.name,
                            maxLines = if (isCompactWidth) 1 else 2,
                            style = TextStyle(
                                color = ColorProvider(colors.onSurface),
                                fontSize = if (isCompactWidth) 12.sp else 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = GlanceModifier.defaultWeight()
                        )
                    } else {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                    }

                    // Right group: optional streak badge + optional quick-log button
                    if (config.showStreak && flameBitmap != null) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Row(
                            modifier = GlanceModifier
                                .cornerRadius(12.dp)
                                .background(ColorProvider(colors.streakBadgeBg))
                                .padding(horizontal = if (isCompactWidth) 6.dp else 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                provider = ImageProvider(flameBitmap),
                                contentDescription = "Streak",
                                modifier = GlanceModifier.size(if (isCompactWidth) 12.dp else 13.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(2.dp))
                            Text(
                                text = "${streak}d",
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(colors.streakBadgeFg),
                                    fontSize = if (isCompactWidth) 11.sp else 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    if (config.showQuickLog) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        val isCountable = habit.trackingType == TrackingType.COUNTABLE
                        val showCountLabel = isCountable && !isCompactWidth
                        val buttonBg = if (completedToday) accent else colors.quickLogIdleBg
                        val buttonFg = if (completedToday) {
                            colors.contrastForegroundFor(accent)
                        } else {
                            colors.quickLogIdleFg
                        }

                        if (showCountLabel) {
                            Box(
                                modifier = GlanceModifier
                                    .height(30.dp)
                                    .cornerRadius(15.dp)
                                    .background(ColorProvider(buttonBg))
                                    .clickable(
                                        actionRunCallback<QuickLogWidgetAction>(
                                            parameters = actionParametersOf(HABIT_ID_KEY to habit.id)
                                        )
                                    )
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = UnitCatalog.formatProgress(
                                        value = todayValue,
                                        target = habit.effectiveDailyTarget(),
                                        unit = habit.unit,
                                        compact = true
                                    ),
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(buttonFg),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        } else {
                            val btnSize = if (isCompactWidth) 28.dp else 32.dp
                            Box(
                                modifier = GlanceModifier
                                    .size(btnSize)
                                    .cornerRadius(btnSize / 2)
                                    .background(ColorProvider(buttonBg))
                                    .clickable(
                                        actionRunCallback<QuickLogWidgetAction>(
                                            parameters = actionParametersOf(HABIT_ID_KEY to habit.id)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (quickLogIconBitmap != null) {
                                    Image(
                                        provider = ImageProvider(quickLogIconBitmap),
                                        contentDescription = if (completedToday) "Completed" else "Log habit",
                                        modifier = GlanceModifier.size(if (isCompactWidth) 16.dp else 18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(headerGapDp))
            }

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(heatmapBitmap),
                    contentDescription = "${habit.name} contribution heatmap",
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.fillMaxSize()
                )
            }
        }
    }
}

class QuickLogWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val habitId = parameters[HABIT_ID_KEY] ?: return
        val container = AppContainer.get(context)
        val repo = container.habitRepository
        val habitWithLogs = repo.getHabitWithLogs(habitId) ?: run {
            HabitHeatmapWidget().update(context, glanceId)
            return
        }
        val habit = habitWithLogs.habit
        if (habit.isArchived || habit.isHidden) {
            HabitHeatmapWidget().update(context, glanceId)
            return
        }

        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        if (habit.trackingType == TrackingType.BINARY) {
            repo.toggleBinaryDay(habitId, todayEpoch)
        } else {
            repo.incrementDayDecimal(habitId, todayEpoch, delta = habit.effectiveQuickStep())
        }

        // Sync 1-hour expiry warning immediately after widget quick-log.
        val updated = repo.getHabitWithLogs(habitId)
        val prefs = container.preferencesRepository.getPreferences()
        if (updated != null) {
            val logsMap = StreakCalculator.logEntitiesByEpochDay(updated.logs)
            if (StreakCalculator.isSatisfied(updated.habit, logsMap[todayEpoch])) {
                StreakExpiryNotifications.cancelForHabit(context, habitId)
            } else {
                StreakExpiryNotifications.syncAlarms(
                    context = context,
                    habitsWithLogs = listOf(updated),
                    enabled = prefs.expiryNotificationsEnabled,
                    today = today
                )
            }
        }

        // Update all widgets (also called by repository mutation hook) so duplicates stay synced.
        HabitHeatmapWidget.updateAll(context)
    }
}
