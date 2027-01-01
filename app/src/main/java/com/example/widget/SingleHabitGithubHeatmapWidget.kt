package com.example.widget

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.ui.components.IconRegistry
import java.time.LocalDate

/**
 * Dedicated Single-Habit GitHub-Style Heatmap Widget (4×2 compact 5-row, resizable to 4×3 full 7-row).
 * Each placed instance binds to one non-hidden habit via `appWidgetId`, subtly tints its rounded card
 * surface to match the habit's own color, and updates Room directly from the squircle action button.
 */
class SingleHabitGithubHeatmapWidget : GlanceAppWidget() {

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

        val targetHabitId = storedConfig?.habitId?.takeIf { it > 0L } ?: run {
            runCatching {
                dao.getAllHabits().firstOrNull { !it.isArchived && !it.isHidden }?.id
            }.getOrNull() ?: -1L
        }

        val today = LocalDate.now()
        val data = WidgetDataLoader.loadSingleHabitGithubHeatmap(dao, targetHabitId, today)
        val baseColors = WidgetThemeResolver.resolve(
            context = context,
            preferences = userPrefs,
            backgroundStyle = storedConfig?.effectiveBackgroundStyle ?: WidgetBackgroundStyle.MATCH_APP_THEME
        )
        val density = context.resources.displayMetrics.density

        provideContent {
            val widgetSize = LocalSize.current
            if (data == null) {
                ExpressiveReconfigureState(
                    context = context,
                    appWidgetId = appWidgetId,
                    title = "Tap to select a habit",
                    subtitle = "Choose a visible habit to track",
                    colors = baseColors
                )
            } else {
                val widthDp = widgetSize.width.takeIf { it.value > 0f } ?: 320.dp
                val heightDp = widgetSize.height.takeIf { it.value > 0f } ?: 160.dp
                val isCompactFiveRow = heightDp.value < 188f

                val tinted = baseColors.habitTintedCardStyle(Color(data.colorArgb))
                val padH = if (isCompactFiveRow) 16.dp else 18.dp
                val padV = if (isCompactFiveRow) 14.dp else 16.dp
                val gridAvailW = (widthDp.value - padH.value * 2f).coerceAtLeast(180f)
                val gridAvailH = (heightDp.value - padV.value * 2f - 58f).coerceAtLeast(56f)

                val heatmapBitmap = WidgetBitmapRenderer.renderSingleHabitGithubHeatmap(
                    intensityByEpochDay = data.intensityByEpochDay,
                    today = today,
                    weekStartDay = userPrefs.weekStartDay.dayOfWeek,
                    compactFiveRow = isCompactFiveRow,
                    tintedStyle = tinted,
                    availableWidthDp = gridAvailW,
                    availableHeightDp = gridAvailH,
                    density = density
                )

                val habitIconBitmap = WidgetBitmapRenderer.renderVectorIcon(
                    vector = IconRegistry.iconFor(data.iconKey),
                    tint = tinted.iconFg,
                    sizePx = 64
                )
                val isCountable = data.trackingType == TrackingType.COUNTABLE
                val actionIconBitmap = WidgetBitmapRenderer.renderVectorIcon(
                    vector = if (isCountable) Icons.Rounded.Add else Icons.Rounded.Check,
                    tint = tinted.actionFg,
                    sizePx = 60
                )
                val actionCallback = if (isCountable) {
                    actionRunCallback<IncrementHabitActionCallback>(
                        parameters = actionParametersOf(WidgetActionKeys.HABIT_ID to data.habitId)
                    )
                } else {
                    actionRunCallback<ToggleHabitActionCallback>(
                        parameters = actionParametersOf(WidgetActionKeys.HABIT_ID to data.habitId)
                    )
                }

                ExpressiveWidgetCard(
                    backgroundColor = tinted.cardBg,
                    borderColor = tinted.borderColor,
                    outerRadius = 34.dp,
                    onClick = actionStartActivity(WidgetDataLoader.openHabitIntent(context, data.habitId))
                ) {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .padding(horizontal = padH, vertical = padV)
                    ) {
                        // Top row: Icon squircle + title/subtitle on left, chunky streak + action squircle on right
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .size(if (isCompactFiveRow) 42.dp else 46.dp)
                                    .cornerRadius(15.dp)
                                    .background(ColorProvider(tinted.iconContainerBg)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(habitIconBitmap),
                                    contentDescription = data.name,
                                    modifier = GlanceModifier.size(if (isCompactFiveRow) 22.dp else 24.dp)
                                )
                            }

                            Spacer(modifier = GlanceModifier.width(12.dp))

                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = data.name,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(tinted.titleFg),
                                        fontSize = if (isCompactFiveRow) 17.sp else 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = data.subtitle,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(tinted.subtitleFg),
                                        fontSize = 11.sp
                                    )
                                )
                            }

                            Spacer(modifier = GlanceModifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${data.streak}",
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = ColorProvider(tinted.streakNumFg),
                                            fontSize = if (isCompactFiveRow) 24.sp else 26.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = "d",
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = ColorProvider(tinted.streakNumFg.copy(alpha = 0.85f)),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = GlanceModifier.padding(bottom = 2.dp)
                                    )
                                }
                                Text(
                                    text = "STREAK",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(tinted.streakLabelFg),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            Spacer(modifier = GlanceModifier.width(10.dp))

                            Box(
                                modifier = GlanceModifier
                                    .size(if (isCompactFiveRow) 42.dp else 44.dp)
                                    .cornerRadius(15.dp)
                                    .background(ColorProvider(tinted.actionBg))
                                    .clickable(actionCallback),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(actionIconBitmap),
                                    contentDescription = if (isCountable) {
                                        "Increment ${data.name}"
                                    } else if (data.completedToday) {
                                        "Completed ${data.name}"
                                    } else {
                                        "Log ${data.name}"
                                    },
                                    modifier = GlanceModifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = GlanceModifier.height(if (isCompactFiveRow) 10.dp else 12.dp))

                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(heatmapBitmap),
                                contentDescription = "${data.name} contribution heatmap",
                                contentScale = ContentScale.Fit,
                                modifier = GlanceModifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

class SingleHabitGithubHeatmapWidgetReceiver : BaseHabitGridWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SingleHabitGithubHeatmapWidget()
}
