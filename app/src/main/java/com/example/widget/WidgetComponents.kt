package com.example.widget

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/**
 * Spacious rounded Expressive card surface (`~34dp` corners) matching the Pixel-style render.
 */
@Composable
fun ExpressiveWidgetCard(
    backgroundColor: Color,
    borderColor: Color? = null,
    outerRadius: Dp = 32.dp,
    borderWidth: Dp = 1.dp,
    onClick: Action? = null,
    content: @Composable () -> Unit
) {
    if (borderColor != null) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(borderColor))
                .cornerRadius(outerRadius)
                .padding(borderWidth)
        ) {
            val innerMod = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(backgroundColor))
                .cornerRadius((outerRadius.value - borderWidth.value).coerceAtLeast(20f).dp)
            Box(modifier = if (onClick != null) innerMod.clickable(onClick) else innerMod) {
                content()
            }
        }
    } else {
        val mod = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(backgroundColor))
            .cornerRadius(outerRadius)
        Box(modifier = if (onClick != null) mod.clickable(onClick) else mod) {
            content()
        }
    }
}

@Composable
fun ExpressiveEmptyState(
    context: Context,
    colors: WidgetResolvedColors,
    title: String = "HabitGrid",
    subtitle: String = "Tap to configure",
    onClick: Action = actionStartActivity(WidgetDataLoader.openAppIntent(context))
) {
    val brandBitmap = WidgetBitmapRenderer.renderMonochromeBrandMark(context, sizePx = 88)
    ExpressiveWidgetCard(
        backgroundColor = colors.surfaceCardBg,
        borderColor = colors.cardBorder,
        onClick = onClick
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ImageProvider(brandBitmap),
                    contentDescription = "HabitGrid mark",
                    modifier = GlanceModifier.size(34.dp)
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                Text(
                    text = title,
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
                    text = subtitle,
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

@Composable
fun ExpressiveReconfigureState(
    context: Context,
    appWidgetId: Int,
    title: String,
    subtitle: String,
    colors: WidgetResolvedColors
) {
    val icon = WidgetBitmapRenderer.renderVectorIcon(
        vector = Icons.Rounded.Archive,
        tint = colors.surfaceCardMutedFg,
        sizePx = 56
    )
    ExpressiveWidgetCard(
        backgroundColor = colors.surfaceCardBg,
        borderColor = colors.cardBorder,
        onClick = actionStartActivity(WidgetDataLoader.reconfigureIntent(context, appWidgetId))
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ImageProvider(icon),
                    contentDescription = title,
                    modifier = GlanceModifier.size(26.dp)
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                Text(
                    text = title,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.surfaceCardFg),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = subtitle,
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
