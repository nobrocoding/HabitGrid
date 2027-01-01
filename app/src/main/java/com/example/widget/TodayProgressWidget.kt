package com.example.widget

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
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
import com.example.data.local.UserPreferences
import java.time.LocalDate

/**
 * Widget #2: Today Progress (2×2) — Deep tonal dark block matching the active palette.
 * Displays `Today` label, small Revive Coins pill, giant chunky percentage, thick rounded
 * pill progress bar, and a single clean line (`4 of 6 habits done`).
 */
class TodayProgressWidget : GlanceAppWidget() {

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
        val summary = WidgetDataLoader.loadTodayProgressSummary(dao, userPrefs, LocalDate.now())
        val barBitmap = WidgetBitmapRenderer.renderPillProgressBar(
            progress = summary.progressFraction,
            colors = colors
        )
        val coinIcon = WidgetBitmapRenderer.renderVectorIcon(
            vector = Icons.Rounded.MonetizationOn,
            tint = colors.coinPillFg,
            sizePx = 38
        )

        provideContent {
            val widgetSize = LocalSize.current
            val isTight = (widgetSize.width.takeIf { it.value > 0f } ?: 170.dp) < 160.dp
            val doneLabel = when (summary.scheduledCount) {
                0 -> "No habits today"
                1 -> "${summary.doneCount} of 1 habit done"
                else -> "${summary.doneCount} of ${summary.scheduledCount} habits done"
            }

            ExpressiveWidgetCard(
                backgroundColor = colors.progressBlockBg,
                borderColor = if (colors.highContrast || colors.isTranslucent) colors.cardBorder else null,
                outerRadius = if (isTight) 28.dp else 32.dp,
                onClick = actionStartActivity(WidgetDataLoader.openAppIntent(context))
            ) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .padding(if (isTight) 14.dp else 18.dp)
                ) {
                    // Top row: Today label + Revive Coins pill
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today",
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(colors.progressBlockAccent),
                                fontSize = if (isTight) 12.sp else 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Row(
                            modifier = GlanceModifier
                                .cornerRadius(14.dp)
                                .background(ColorProvider(colors.coinPillBg))
                                .clickable(actionStartActivity(WidgetDataLoader.openStatsIntent(context)))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                provider = ImageProvider(coinIcon),
                                contentDescription = "Revive coins",
                                modifier = GlanceModifier.size(13.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(4.dp))
                            Text(
                                text = "${summary.coinBalance}",
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(colors.coinPillFg),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    // Giant chunky percentage
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${summary.consistencyPercent}",
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(colors.progressBlockFg),
                                fontSize = if (isTight) 46.sp else 54.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = GlanceModifier.width(2.dp))
                        Text(
                            text = "%",
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(colors.progressBlockAccent),
                                fontSize = if (isTight) 22.sp else 26.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = GlanceModifier.padding(bottom = 7.dp)
                        )
                    }

                    Spacer(modifier = GlanceModifier.height(if (isTight) 10.dp else 14.dp))

                    // Thick rounded pill progress bar
                    Image(
                        provider = ImageProvider(barBitmap),
                        contentDescription = "${summary.consistencyPercent}% complete",
                        contentScale = ContentScale.FillBounds,
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(if (isTight) 13.dp else 16.dp)
                    )

                    Spacer(modifier = GlanceModifier.height(8.dp))

                    Text(
                        text = doneLabel,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(colors.progressBlockFg.copy(alpha = 0.88f)),
                            fontSize = if (isTight) 11.sp else 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

class TodayProgressWidgetReceiver : BaseHabitGridWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayProgressWidget()
}
