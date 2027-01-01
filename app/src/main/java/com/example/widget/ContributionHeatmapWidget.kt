package com.example.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import java.time.LocalDate

/**
 * Widget #3: Contribution Heatmap (4×2, resizable) — Spacious rounded card with
 * bold header (`All Habits` / `Last 8 weeks`), big chunky `24/31` count, and a large
 * `14 columns × 4 rows` contribution grid with a crisp white outline on today's tile.
 */
class ContributionHeatmapWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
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
        val targetHabitId = config.resolvedHeatmapHabitId()
        val data = WidgetDataLoader.loadExpressiveHeatmapData(dao, targetHabitId, LocalDate.now())
        val density = context.resources.displayMetrics.density

        provideContent {
            val widgetSize = LocalSize.current
            if (data.isSingleHabitMissing) {
                ExpressiveReconfigureState(
                    context = context,
                    appWidgetId = appWidgetId,
                    title = "Habit unavailable",
                    subtitle = "Tap to pick another",
                    colors = colors
                )
            } else {
                val widthDp = widgetSize.width.takeIf { it.value > 0f } ?: 320.dp
                val heightDp = widgetSize.height.takeIf { it.value > 0f } ?: 148.dp
                val padH = 18.dp
                val padV = 16.dp
                val gridAvailW = (widthDp.value - padH.value * 2f).coerceAtLeast(160f)
                val gridAvailH = (heightDp.value - padV.value * 2f - 48f).coerceAtLeast(48f)
                val accent = data.accentArgb?.let { Color(it) }

                val heatmapBitmap = WidgetBitmapRenderer.renderExpressiveHeatmap(
                    intensityByIndex = data.intensityByIndex,
                    accentColor = accent,
                    colors = colors,
                    availableWidthDp = gridAvailW,
                    availableHeightDp = gridAvailH,
                    density = density
                )
                val countColor = accent ?: colors.progressBlockAccent
                val openIntent = if (targetHabitId != null) {
                    WidgetDataLoader.openHabitIntent(context, targetHabitId)
                } else {
                    WidgetDataLoader.openStatsIntent(context)
                }

                ExpressiveWidgetCard(
                    backgroundColor = colors.surfaceCardBg,
                    borderColor = colors.cardBorder,
                    outerRadius = 32.dp,
                    onClick = actionStartActivity(openIntent)
                ) {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .padding(horizontal = padH, vertical = padV)
                    ) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = data.title,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(colors.surfaceCardFg),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = data.subtitle,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(colors.surfaceCardMutedFg),
                                        fontSize = 12.sp
                                    )
                                )
                            }

                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${data.activeDaysLast31}",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(countColor),
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "/${data.totalDaysWindow}",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(colors.surfaceCardMutedFg),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = GlanceModifier.padding(bottom = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = GlanceModifier.height(10.dp))

                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(heatmapBitmap),
                                contentDescription = "${data.title} last 8 weeks heatmap",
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

class ContributionHeatmapWidgetReceiver : BaseHabitGridWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContributionHeatmapWidget()
}
