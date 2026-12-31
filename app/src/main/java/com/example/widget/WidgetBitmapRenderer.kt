package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.example.data.local.HabitEntity
import com.example.domain.HeatmapGridBuilder
import com.example.domain.StreakCalculator
import java.time.DayOfWeek
import java.time.LocalDate

object WidgetBitmapRenderer {

    /**
     * Renders a crisp, evenly rounded square contribution grid sized to fit [availableWidthDp] ×
     * [availableHeightDp] without stretching or clipping, respecting [weekStartDay],
     * [showTodayOutline], and resolved [colors].
     */
    fun renderHeatmap(
        habit: HabitEntity,
        countsByEpochDay: Map<Long, Int>,
        revivedEpochDays: Set<Long> = emptySet(),
        gridRange: WidgetGridRange = WidgetGridRange.AUTO,
        availableWidthDp: Float = 220f,
        availableHeightDp: Float = 96f,
        density: Float = 2.5f,
        colors: WidgetResolvedColors,
        showTodayOutline: Boolean = true,
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        today: LocalDate = LocalDate.now()
    ): Bitmap {
        val metrics = WidgetGridMetricsCalculator.compute(
            availableWidthDp = availableWidthDp,
            availableHeightDp = availableHeightDp,
            gridRange = gridRange
        )

        // Render sharply for display density while keeping bitmap safely under RemoteViews binder limits.
        val rawScale = density.coerceIn(1.5f, 3.25f)
        val rawWidthPx = metrics.gridWidthDp * rawScale
        val rawHeightPx = metrics.gridHeightDp * rawScale
        val clampFactor = minOf(
            1f,
            1200f / rawWidthPx.coerceAtLeast(1f),
            700f / rawHeightPx.coerceAtLeast(1f)
        )
        val pxScale = rawScale * clampFactor

        val tilePx = (metrics.tileDp * pxScale).coerceAtLeast(4f)
        val spacingPx = (metrics.spacingDp * pxScale).coerceAtLeast(1f)
        val cornerPx = (metrics.cornerRadiusDp * pxScale).coerceAtLeast(1.5f)
        val stepPx = tilePx + spacingPx

        val grid = HeatmapGridBuilder.build(
            weekCount = metrics.weekCount,
            today = today,
            weekStartDay = weekStartDay
        )

        val width = ((grid.weeks.size * tilePx) + ((grid.weeks.size - 1).coerceAtLeast(0) * spacingPx))
            .toInt().coerceAtLeast(1)
        val height = ((7 * tilePx) + (6 * spacingPx)).toInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val borderStrokePx = (0.8f * pxScale).coerceAtLeast(1f)
        val todayStrokePx = (if (colors.highContrast) 2.0f else 1.6f) * pxScale
        val emptyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = borderStrokePx
            color = colors.emptyTileBorder.toArgb()
        }
        val futureBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = borderStrokePx
            color = colors.futureTileStroke.toArgb()
        }
        val todayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = todayStrokePx.coerceAtLeast(2f)
            color = colors.todayRing.toArgb()
        }
        val revivedStrokeArgb = colors.revivedTileStroke.toArgb()
        val revivedFillArgb = colors.revivedTileFill.toArgb()
        val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (borderStrokePx * 1.2f).coerceAtLeast(1.5f)
            pathEffect = DashPathEffect(floatArrayOf(tilePx * 0.25f, tilePx * 0.18f), 0f)
            color = revivedStrokeArgb
        }

        val levelColors = colors.heatmapLevelColors(Color(habit.colorArgb))
        val rect = RectF()
        val insetRect = RectF()
        val todayEpoch = grid.todayEpochDay

        for (w in grid.weeks.indices) {
            val left = w * stepPx
            val weekStartEpoch = grid.weeks[w].startEpochDay
            for (d in 0..6) {
                val top = d * stepPx
                val epochDay = weekStartEpoch + d.toLong()
                rect.set(left, top, left + tilePx, top + tilePx)

                if (epochDay > todayEpoch) {
                    val half = borderStrokePx / 2f
                    insetRect.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                    canvas.drawRoundRect(insetRect, cornerPx, cornerPx, futureBorderPaint)
                } else {
                    if (epochDay in revivedEpochDays) {
                        fillPaint.color = revivedFillArgb
                        canvas.drawRoundRect(rect, cornerPx, cornerPx, fillPaint)
                        val dashHalf = dashedPaint.strokeWidth / 2f
                        insetRect.set(rect.left + dashHalf, rect.top + dashHalf, rect.right - dashHalf, rect.bottom - dashHalf)
                        canvas.drawRoundRect(insetRect, cornerPx, cornerPx, dashedPaint)
                        fillPaint.color = revivedStrokeArgb
                        canvas.drawCircle(rect.centerX(), rect.centerY(), tilePx * 0.14f, fillPaint)
                    } else {
                        val count = countsByEpochDay[epochDay] ?: 0
                        val level = StreakCalculator.intensityLevel(habit, count)
                        fillPaint.color = levelColors[level]
                        canvas.drawRoundRect(rect, cornerPx, cornerPx, fillPaint)
                        if (level == 0) {
                            val half = borderStrokePx / 2f
                            insetRect.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                            canvas.drawRoundRect(insetRect, cornerPx, cornerPx, emptyBorderPaint)
                        }
                    }

                    if (showTodayOutline && epochDay == todayEpoch) {
                        val half = todayPaint.strokeWidth / 2f
                        insetRect.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                        canvas.drawRoundRect(insetRect, cornerPx, cornerPx, todayPaint)
                    }
                }
            }
        }

        return bitmap
    }

    /**
     * Renders any Compose Material [ImageVector] directly to a crisp ARGB_8888 Bitmap
     * for display inside Glance RemoteViews.
     */
    fun renderVectorIcon(
        vector: ImageVector,
        tint: Color,
        sizePx: Int = 72
    ): Bitmap {
        val safeSize = sizePx.coerceIn(24, 192)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scaleX = safeSize / vector.viewportWidth.coerceAtLeast(1f)
        val scaleY = safeSize / vector.viewportHeight.coerceAtLeast(1f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = tint.toArgb()
        }
        canvas.save()
        canvas.scale(scaleX, scaleY)
        drawVectorGroup(canvas, vector.root, paint)
        canvas.restore()
        return bitmap
    }

    private fun drawVectorGroup(canvas: Canvas, group: VectorGroup, paint: Paint) {
        canvas.save()
        canvas.translate(group.translationX + group.pivotX, group.translationY + group.pivotY)
        canvas.rotate(group.rotation)
        canvas.scale(group.scaleX, group.scaleY)
        canvas.translate(-group.pivotX, -group.pivotY)

        for (i in 0 until group.size) {
            when (val node = group[i]) {
                is VectorGroup -> drawVectorGroup(canvas, node, paint)
                is VectorPath -> {
                    val path = PathParser()
                        .addPathNodes(node.pathData)
                        .toPath()
                        .asAndroidPath()
                    if (node.fill != null || node.stroke == null) {
                        val baseAlpha = (paint.color ushr 24) and 0xFF
                        val prevColor = paint.color
                        val alpha = (baseAlpha * node.fillAlpha).toInt().coerceIn(0, 255)
                        paint.color = (alpha shl 24) or (prevColor and 0x00FFFFFF)
                        canvas.drawPath(path, paint)
                        paint.color = prevColor
                    }
                }
            }
        }
        canvas.restore()
    }
}
