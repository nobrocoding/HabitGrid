package com.example.widget

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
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
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.data.local.AppDatabase
import com.example.data.local.HabitWithLogs
import com.example.data.local.PreferencesRepository
import com.example.data.local.TaskEntity
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.domain.StreakCalculator
import com.example.domain.UnitCatalog
import com.example.ui.components.IconRegistry
import java.time.LocalDate

/**
 * Widget #4A: Today Stack — Habits Variant (4×2, resizable to 4×3).
 */
class TodayHabitsStackWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideTodayStackGlance(context, id, defaultVariant = TodayStackVariant.HABITS)
    }
}

/**
 * Widget #4B: Today Stack — Tasks Variant (4×2, resizable to 4×3).
 */
class TodayTasksStackWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideTodayStackGlance(context, id, defaultVariant = TodayStackVariant.TASKS)
    }
}

private suspend fun GlanceAppWidget.provideTodayStackGlance(
    context: Context,
    id: GlanceId,
    defaultVariant: TodayStackVariant
) {
    val manager = GlanceAppWidgetManager(context)
    val appWidgetId = runCatching { manager.getAppWidgetId(id) }.getOrDefault(-1)
    val prefsRepo = PreferencesRepository(context)
    val dao = AppDatabase.getInstance(context).habitDao()

    val userPrefs = runCatching { prefsRepo.getPreferences() }.getOrDefault(UserPreferences())
    val config = runCatching {
        if (appWidgetId >= 0) prefsRepo.getWidgetConfig(appWidgetId) else null
    }.getOrNull() ?: WidgetConfig()

    val colors = WidgetThemeResolver.resolve(
        context = context,
        preferences = userPrefs,
        backgroundStyle = config.effectiveBackgroundStyle
    )
    val variant = config.resolvedStackVariant(defaultVariant)
    val today = LocalDate.now()

    if (variant == TodayStackVariant.TASKS) {
        if (!userPrefs.tasksFeatureEnabled) {
            provideContent {
                TasksPausedCard(context, colors)
            }
            return
        }
        val tasks = WidgetDataLoader.loadTodayDueTasks(dao, today)
        val addIcon = WidgetBitmapRenderer.renderVectorIcon(Icons.Rounded.Add, colors.surfaceActionFg, 52)
        provideContent {
            ExpressiveWidgetCard(
                backgroundColor = colors.surfaceCardBg,
                borderColor = colors.cardBorder,
                outerRadius = 32.dp
            ) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    StackHeader(
                        title = "Today's Tasks",
                        addIcon = addIcon,
                        colors = colors,
                        onTitleClick = actionStartActivity(WidgetDataLoader.openTasksIntent(context)),
                        onAddClick = actionStartActivity(WidgetDataLoader.openAddTaskIntent(context, today))
                    )
                    Spacer(modifier = GlanceModifier.height(10.dp))
                    if (tasks.isEmpty()) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight()
                                .clickable(actionStartActivity(WidgetDataLoader.openAddTaskIntent(context, today))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No tasks due today",
                                style = TextStyle(
                                    color = ColorProvider(colors.surfaceCardMutedFg),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight()
                        ) {
                            items(tasks, itemId = { it.id }) { task ->
                                TaskTonalPillRow(context = context, task = task, colors = colors)
                            }
                        }
                    }
                }
            }
        }
    } else {
        val activeHabits = WidgetDataLoader.loadVisibleActiveHabitsWithLogs(dao)
        val addIcon = WidgetBitmapRenderer.renderVectorIcon(Icons.Rounded.Add, colors.surfaceActionFg, 52)
        provideContent {
            ExpressiveWidgetCard(
                backgroundColor = colors.surfaceCardBg,
                borderColor = colors.cardBorder,
                outerRadius = 32.dp
            ) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    StackHeader(
                        title = "Today's Habits",
                        addIcon = addIcon,
                        colors = colors,
                        onTitleClick = actionStartActivity(WidgetDataLoader.openAppIntent(context)),
                        onAddClick = actionStartActivity(WidgetDataLoader.openNewHabitIntent(context))
                    )
                    Spacer(modifier = GlanceModifier.height(10.dp))
                    if (activeHabits.isEmpty()) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight()
                                .clickable(actionStartActivity(WidgetDataLoader.openNewHabitIntent(context))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tap + to add your first habit",
                                style = TextStyle(
                                    color = ColorProvider(colors.surfaceCardMutedFg),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight()
                        ) {
                            items(activeHabits, itemId = { it.habit.id }) { hwl ->
                                HabitTonalPillRow(context = context, hwl = hwl, colors = colors, today = today)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StackHeader(
    title: String,
    addIcon: android.graphics.Bitmap,
    colors: WidgetResolvedColors,
    onTitleClick: androidx.glance.action.Action,
    onAddClick: androidx.glance.action.Action
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(colors.surfaceCardFg),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(onTitleClick)
        )
        Box(
            modifier = GlanceModifier
                .size(38.dp)
                .cornerRadius(13.dp)
                .background(ColorProvider(colors.surfaceActionBg))
                .clickable(onAddClick),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(addIcon),
                contentDescription = "Add",
                modifier = GlanceModifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HabitTonalPillRow(
    context: Context,
    hwl: HabitWithLogs,
    colors: WidgetResolvedColors,
    today: LocalDate
) {
    val habit = hwl.habit
    val itemColor = Color(habit.colorArgb)
    val logsMap = StreakCalculator.logEntitiesByEpochDay(hwl.logs)
    val doneToday = StreakCalculator.isSatisfied(habit, logsMap[today.toEpochDay()])
    val todayVal = logsMap[today.toEpochDay()]?.effectiveCount() ?: 0.0
    val streak = StreakCalculator.calculateCurrentStreakFromLogs(habit, logsMap, today)
    val rowStyle = colors.tonalRowStyle(itemColor, isCompleted = doneToday)

    val statText = if (habit.trackingType == TrackingType.COUNTABLE && !doneToday) {
        val v = UnitCatalog.formatAmount(todayVal, unit = "", maxChars = 5)
        val t = UnitCatalog.formatAmount(habit.effectiveDailyTarget(), unit = "", maxChars = 5)
        "$v / $t"
    } else {
        "${streak}d"
    }

    val circleBitmap = WidgetBitmapRenderer.renderCheckCircle(
        isChecked = doneToday,
        ringColor = rowStyle.ringColor,
        filledColor = rowStyle.filledColor,
        checkFg = rowStyle.checkFg,
        sizePx = 76
    )

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(18.dp)
                .background(ColorProvider(rowStyle.rowBg))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(30.dp)
                    .clickable(
                        actionRunCallback<ToggleHabitActionCallback>(
                            parameters = actionParametersOf(WidgetActionKeys.HABIT_ID to habit.id)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(circleBitmap),
                    contentDescription = if (doneToday) "Completed ${habit.name}" else "Complete ${habit.name}",
                    modifier = GlanceModifier.size(26.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(12.dp))
            Text(
                text = habit.name,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(rowStyle.titleColor),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (doneToday) TextDecoration.LineThrough else TextDecoration.None
                ),
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(WidgetDataLoader.openHabitIntent(context, habit.id)))
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = statText,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(rowStyle.metaColor),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
    }
}

@Composable
private fun TaskTonalPillRow(
    context: Context,
    task: TaskEntity,
    colors: WidgetResolvedColors
) {
    val itemColor = task.colorArgb?.let { Color(it) } ?: colors.primary
    val rowStyle = colors.tonalRowStyle(itemColor, isCompleted = task.isCompleted)
    val metaText = if (task.isCompleted) {
        "Done"
    } else {
        task.formattedDueTime()
            ?.replace(":00 ", " ")
            .orEmpty()
    }

    val circleBitmap = WidgetBitmapRenderer.renderCheckCircle(
        isChecked = task.isCompleted,
        ringColor = rowStyle.ringColor,
        filledColor = rowStyle.filledColor,
        checkFg = rowStyle.checkFg,
        sizePx = 76
    )

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(18.dp)
                .background(ColorProvider(rowStyle.rowBg))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(30.dp)
                    .clickable(
                        actionRunCallback<ToggleTaskActionCallback>(
                            parameters = actionParametersOf(WidgetActionKeys.TASK_ID to task.id)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(circleBitmap),
                    contentDescription = if (task.isCompleted) "Undo ${task.title}" else "Complete ${task.title}",
                    modifier = GlanceModifier.size(26.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(12.dp))
            Text(
                text = task.title,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(rowStyle.titleColor),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                ),
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(WidgetDataLoader.openTasksIntent(context)))
            )
            if (metaText.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = metaText,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(rowStyle.metaColor),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
    }
}

@Composable
private fun TasksPausedCard(context: Context, colors: WidgetResolvedColors) {
    val settingsIcon = WidgetBitmapRenderer.renderVectorIcon(
        vector = Icons.Rounded.Settings,
        tint = colors.surfaceCardMutedFg,
        sizePx = 56
    )
    ExpressiveWidgetCard(
        backgroundColor = colors.surfaceCardBg,
        borderColor = colors.cardBorder,
        outerRadius = 32.dp,
        onClick = actionStartActivity(WidgetDataLoader.openSettingsIntent(context))
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ImageProvider(settingsIcon),
                    contentDescription = "Settings",
                    modifier = GlanceModifier.size(24.dp)
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                Text(
                    text = "Tasks paused",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.surfaceCardFg),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = "Tap to turn on in Settings",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.surfaceCardMutedFg),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }
    }
}

class TodayHabitsStackWidgetReceiver : BaseHabitGridWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayHabitsStackWidget()
}

class TodayTasksStackWidgetReceiver : BaseHabitGridWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayTasksStackWidget()
}
