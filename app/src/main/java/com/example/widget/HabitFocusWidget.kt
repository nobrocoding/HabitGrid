package com.example.widget

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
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
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import com.example.ui.components.IconRegistry
import java.time.LocalDate

private val LEGACY_HABIT_ID_KEY = ActionParameters.Key<Long>("habit_id")

/**
 * Widget #1: Habit Focus (2×2) — Material 3 Expressive bold `primaryContainer` tonal block.
 * Shows compact tonal habit pill, giant chunky streak numeral, minimal progress caption,
 * and one bold rounded-square squircle `+` / `✓` button in the bottom-right corner.
 */
class HabitFocusWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = runCatching { manager.getAppWidgetId(id) }.getOrDefault(-1)
        val prefsRepo = PreferencesRepository(context)
        val dao = AppDatabase.getInstance(context).habitDao()

        val userPrefs = runCatching { prefsRepo.getPreferences() }.getOrDefault(UserPreferences())
        val storedConfig = runCatching {
            if (appWidgetId >= 0) prefsRepo.getWidgetConfig(appWidgetId) else null
        }.getOrNull()

        val effectiveHabitId = storedConfig?.habitId?.takeIf { it > 0L } ?: run {
            runCatching {
                dao.getAllHabits().firstOrNull { !it.isArchived && !it.isHidden }?.id
            }.getOrNull() ?: -1L
        }

        val habitWithLogs = runCatching {
            effectiveHabitId.takeIf { it > 0L }?.let { dao.getHabitWithLogs(it) }
        }.getOrNull()

        val colors = WidgetThemeResolver.resolve(
            context = context,
            preferences = userPrefs,
            backgroundStyle = storedConfig?.effectiveBackgroundStyle ?: WidgetBackgroundStyle.MATCH_APP_THEME
        )
        val today = LocalDate.now()

        provideContent {
            val widgetSize = LocalSize.current
            when {
                storedConfig != null && (habitWithLogs == null || habitWithLogs.habit.isArchived || habitWithLogs.habit.isHidden) -> {
                    ExpressiveReconfigureState(
                        context = context,
                        appWidgetId = appWidgetId,
                        title = "Habit unavailable",
                        subtitle = "Tap to pick another",
                        colors = colors
                    )
                }
                habitWithLogs == null -> {
                    ExpressiveEmptyState(
                        context = context,
                        colors = colors,
                        title = "Habit Focus",
                        subtitle = "Tap to pick a habit",
                        onClick = actionStartActivity(
                            if (appWidgetId >= 0) WidgetDataLoader.reconfigureIntent(context, appWidgetId)
                            else WidgetDataLoader.openAppIntent(context)
                        )
                    )
                }
                else -> {
                    val habit = habitWithLogs.habit
                    val logsMap = StreakCalculator.logEntitiesByEpochDay(habitWithLogs.logs)
                    val streak = StreakCalculator.calculateCurrentStreakFromLogs(habit, logsMap, today)
                    val todayValue = logsMap[today.toEpochDay()]?.effectiveCount() ?: 0.0
                    val completedToday = StreakCalculator.isSatisfied(habit, logsMap[today.toEpochDay()])

                    val widthDp = widgetSize.width.takeIf { it.value > 0f } ?: 170.dp
                    val isTight = widthDp < 160.dp

                    val caption = if (habit.trackingType == TrackingType.COUNTABLE) {
                        val target = habit.effectiveDailyTarget()
                        val valLabel = UnitCatalog.formatAmount(todayValue, unit = "", maxChars = 6)
                        val tgtLabel = UnitCatalog.formatAmount(target, unit = habit.unit, maxChars = 12)
                        "$valLabel / $tgtLabel"
                    } else {
                        if (completedToday) "Done today" else "Not done yet"
                    }

                    val habitIconBitmap = WidgetBitmapRenderer.renderVectorIcon(
                        vector = IconRegistry.iconFor(habit.iconKey),
                        tint = colors.focusBlockFg,
                        sizePx = 44
                    )
                    val actionIconBitmap = WidgetBitmapRenderer.renderVectorIcon(
                        vector = if (habit.trackingType == TrackingType.BINARY && completedToday) Icons.Rounded.Check
                        else if (completedToday && habit.trackingType == TrackingType.COUNTABLE) Icons.Rounded.Check
                        else Icons.Rounded.Add,
                        tint = colors.focusActionFg,
                        sizePx = 56
                    )

                    ExpressiveWidgetCard(
                        backgroundColor = colors.focusBlockBg,
                        borderColor = if (colors.highContrast || colors.isTranslucent) colors.cardBorder else null,
                        outerRadius = if (isTight) 28.dp else 32.dp,
                        onClick = actionStartActivity(WidgetDataLoader.openHabitIntent(context, habit.id))
                    ) {
                        Column(
                            modifier = GlanceModifier
                                .fillMaxSize()
                                .padding(if (isTight) 14.dp else 18.dp)
                        ) {
                            // Top tonal habit pill
                            Row(
                                modifier = GlanceModifier
                                    .cornerRadius(16.dp)
                                    .background(ColorProvider(colors.focusPillBg))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    provider = ImageProvider(habitIconBitmap),
                                    contentDescription = habit.name,
                                    modifier = GlanceModifier.size(14.dp)
                                )
                                Spacer(modifier = GlanceModifier.width(5.dp))
                                Text(
                                    text = habit.name.split(" ").firstOrNull().orEmpty().take(12),
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(colors.focusBlockFg),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            Spacer(modifier = GlanceModifier.defaultWeight())

                            // Giant chunky streak numeral
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "$streak",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(colors.focusBlockFg),
                                        fontSize = if (isTight) 46.sp else 56.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(modifier = GlanceModifier.width(3.dp))
                                Text(
                                    text = "d",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(colors.focusBlockMutedFg),
                                        fontSize = if (isTight) 20.sp else 24.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = GlanceModifier.padding(bottom = 7.dp)
                                )
                            }

                            Spacer(modifier = GlanceModifier.defaultWeight())

                            // Bottom row: minimal progress caption + squircle action button
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = caption,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(colors.focusBlockFg),
                                        fontSize = if (isTight) 11.sp else 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .padding(bottom = 4.dp, end = 6.dp)
                                )
                                val btnSize = if (isTight) 42.dp else 48.dp
                                Box(
                                    modifier = GlanceModifier
                                        .size(btnSize)
                                        .cornerRadius(if (isTight) 14.dp else 16.dp)
                                        .background(ColorProvider(colors.focusActionBg))
                                        .clickable(
                                            actionRunCallback<ToggleHabitActionCallback>(
                                                parameters = actionParametersOf(WidgetActionKeys.HABIT_ID to habit.id)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        provider = ImageProvider(actionIconBitmap),
                                        contentDescription = if (completedToday) "Completed" else "Check in",
                                        modifier = GlanceModifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Legacy callback preserved so any already-placed widget pending intents keep working.
 */
class QuickLogWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val habitId = parameters[LEGACY_HABIT_ID_KEY] ?: return
        performHabitCheckIn(context, habitId, forceIncrement = false)
    }
}
