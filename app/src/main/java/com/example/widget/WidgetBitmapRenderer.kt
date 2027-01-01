package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

object WidgetBitmapRenderer {

    /**
     * Renders the chunky Material 3 Expressive 14-column × 4-row (56 days = Last 8 weeks)
     * contribution heatmap with 5 clean intensity steps and a crisp white outline on today's
     * tile (bottom-right).
     */
    fun renderExpressiveHeatmap(
        intensityByIndex: IntArray, // length 56: index 0 = today-55, index 55 = today
        accentColor: Color?,
        colors: WidgetResolvedColors,
        availableWidthDp: Float,
        availableHeightDp: Float,
        density: Float = 2.5f
    ): Bitmap {
        val cols = 14
        val rows = 4
        val gapRatio = 0.24f
        val cornerRatio = 0.28f

        val safeW = availableWidthDp.coerceAtLeast(160f)
        val safeH = availableHeightDp.coerceAtLeast(48f)
        val colSpan = cols + (cols - 1) * gapRatio
        val rowSpan = rows + (rows - 1) * gapRatio
        val tileDp = minOf(safeW / colSpan, safeH / rowSpan).coerceAtLeast(6f)
        val gapDp = tileDp * gapRatio
        val gridW = cols * tileDp + (cols - 1) * gapDp
        val gridH = rows * tileDp + (rows - 1) * gapDp

        val rawScale = density.coerceIn(1.5f, 3.0f)
        val clampFactor = minOf(
            1f,
            1280f / (gridW * rawScale).coerceAtLeast(1f),
            520f / (gridH * rawScale).coerceAtLeast(1f)
        )
        val scale = rawScale * clampFactor

        val tilePx = (tileDp * scale).coerceAtLeast(6f)
        val gapPx = (gapDp * scale).coerceAtLeast(2f)
        val stepPx = tilePx + gapPx
        val cornerPx = (tilePx * cornerRatio).coerceAtLeast(2f)

        val widthPx = (cols * tilePx + (cols - 1) * gapPx).toInt().coerceAtLeast(1)
        val heightPx = (rows * tilePx + (rows - 1) * gapPx).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val levelColors = colors.heatmapLevelColors(accentColor)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val todayStrokePx = (tilePx * 0.13f).coerceIn(2.5f, 5.5f)
        val todayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = todayStrokePx
            color = colors.todayOutline.toArgb()
        }

        val rect = RectF()
        val inset = RectF()
        val totalCells = cols * rows

        for (r in 0 until rows) {
            val top = r * stepPx
            for (c in 0 until cols) {
                val left = c * stepPx
                val idx = r * cols + c
                val level = if (idx in intensityByIndex.indices) intensityByIndex[idx].coerceIn(0, 4) else 0
                rect.set(left, top, left + tilePx, top + tilePx)
                fillPaint.color = levelColors[level]
                canvas.drawRoundRect(rect, cornerPx, cornerPx, fillPaint)

                if (idx == totalCells - 1) {
                    val half = todayStrokePx / 2f
                    inset.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                    canvas.drawRoundRect(inset, cornerPx, cornerPx, todayPaint)
                }
            }
        }
        return bitmap
    }

    /**
     * Renders the Single-Habit GitHub-Style Heatmap Bitmap:
     * - Full 7-row mode (`4×3`, [compactFiveRow] = false): ~28–32 weeks respecting [weekStartDay],
     *   clean month labels along the top, subtle weekday labels (`M/W/F/S`) along the left,
     *   5 intensity levels from [tintedStyle], and a crisp white outline on today's tile.
     * - Compact 5-row mode (`4×2`, [compactFiveRow] = true): chunky 5-row tile grid filling
     *   the width cleanly with no cramped labels and a crisp white outline on today (bottom-right).
     */
    fun renderSingleHabitGithubHeatmap(
        intensityByEpochDay: Map<Long, Int>,
        today: LocalDate,
        weekStartDay: DayOfWeek,
        compactFiveRow: Boolean,
        tintedStyle: HabitTintedCardStyle,
        availableWidthDp: Float,
        availableHeightDp: Float,
        density: Float = 2.5f
    ): Bitmap {
        val safeW = availableWidthDp.coerceAtLeast(180f)
        val safeH = availableHeightDp.coerceAtLeast(56f)
        val rawScale = density.coerceIn(1.5f, 3.0f)

        val levelColors = tintedStyle.levelColors
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val todayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = tintedStyle.todayOutline.toArgb()
        }
        val rect = RectF()
        val inset = RectF()

        if (compactFiveRow) {
            val rows = 5
            val gapRatio = 0.22f
            val cornerRatio = 0.24f
            val tileByH = safeH / (rows + (rows - 1) * gapRatio)
            val cols = ((safeW / (tileByH * (1f + gapRatio))).toInt()).coerceIn(12, 22)
            val tileDp = minOf(
                safeW / (cols + (cols - 1) * gapRatio),
                tileByH
            ).coerceAtLeast(6f)
            val gapDp = tileDp * gapRatio

            val gridW = cols * tileDp + (cols - 1) * gapDp
            val gridH = rows * tileDp + (rows - 1) * gapDp
            val clampFactor = minOf(
                1f,
                1360f / (gridW * rawScale).coerceAtLeast(1f),
                640f / (gridH * rawScale).coerceAtLeast(1f)
            )
            val scale = rawScale * clampFactor
            val tilePx = (tileDp * scale).coerceAtLeast(6f)
            val gapPx = (gapDp * scale).coerceAtLeast(2f)
            val stepPx = tilePx + gapPx
            val cornerPx = (tilePx * cornerRatio).coerceAtLeast(2f)
            val strokePx = (tilePx * 0.11f).coerceIn(2.2f, 5.2f)
            todayPaint.strokeWidth = strokePx

            val widthPx = (cols * tilePx + (cols - 1) * gapPx).toInt().coerceAtLeast(1)
            val heightPx = (rows * tilePx + (rows - 1) * gapPx).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val totalCells = cols * rows
            val startEpoch = today.toEpochDay() - (totalCells - 1)
            for (r in 0 until rows) {
                val top = r * stepPx
                for (c in 0 until cols) {
                    val left = c * stepPx
                    val idx = r * cols + c
                    val epoch = startEpoch + idx
                    val level = (intensityByEpochDay[epoch] ?: 0).coerceIn(0, 4)
                    rect.set(left, top, left + tilePx, top + tilePx)
                    fillPaint.color = levelColors[level]
                    canvas.drawRoundRect(rect, cornerPx, cornerPx, fillPaint)
                    if (idx == totalCells - 1) {
                        val half = strokePx / 2f
                        inset.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                        canvas.drawRoundRect(inset, cornerPx, cornerPx, todayPaint)
                    }
                }
            }
            return bitmap
        } else {
            val rows = 7
            val gapRatio = 0.22f
            val cornerRatio = 0.24f
            val leftLabelDp = 16f
            val topLabelDp = 16f
            val gridAreaW = (safeW - leftLabelDp).coerceAtLeast(140f)
            val gridAreaH = (safeH - topLabelDp).coerceAtLeast(64f)

            val tileByH = gridAreaH / (rows + (rows - 1) * gapRatio)
            val computedCols = (gridAreaW / (tileByH * (1f + gapRatio))).toInt()
            val weeks = computedCols.coerceIn(22, 32)
            val tileDp = minOf(
                gridAreaW / (weeks + (weeks - 1) * gapRatio),
                tileByH
            ).coerceAtLeast(5f)
            val gapDp = tileDp * gapRatio

            val totalW = leftLabelDp + weeks * tileDp + (weeks - 1) * gapDp
            val totalH = topLabelDp + rows * tileDp + (rows - 1) * gapDp
            val clampFactor = minOf(
                1f,
                1440f / (totalW * rawScale).coerceAtLeast(1f),
                760f / (totalH * rawScale).coerceAtLeast(1f)
            )
            val scale = rawScale * clampFactor
            val leftOffsetPx = leftLabelDp * scale
            val topOffsetPx = topLabelDp * scale
            val tilePx = (tileDp * scale).coerceAtLeast(5f)
            val gapPx = (gapDp * scale).coerceAtLeast(1.8f)
            val stepPx = tilePx + gapPx
            val cornerPx = (tilePx * cornerRatio).coerceAtLeast(1.8f)
            val strokePx = (tilePx * 0.13f).coerceIn(2.0f, 4.5f)
            todayPaint.strokeWidth = strokePx

            val widthPx = (leftOffsetPx + weeks * tilePx + (weeks - 1) * gapPx).toInt().coerceAtLeast(1)
            val heightPx = (topOffsetPx + rows * tilePx + (rows - 1) * gapPx).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintedStyle.axisLabelFg.toArgb()
                textSize = (9.5f * scale).coerceIn(13f, 28f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val weekStartIso = weekStartDay.value
            val todayRowOffset = ((today.dayOfWeek.value - weekStartIso) + 7) % 7
            val currentWeekStart = today.minusDays(todayRowOffset.toLong())
            val firstWeekStart = currentWeekStart.minusWeeks((weeks - 1).toLong())
            val todayEpoch = today.toEpochDay()

            // Weekday labels along the left gutter respecting Monday/Sunday start.
            val rowLabels: List<Pair<Int, String>> = if (weekStartDay == DayOfWeek.SUNDAY) {
                listOf(0 to "S", 2 to "T", 4 to "T", 6 to "S")
            } else {
                listOf(0 to "M", 2 to "W", 4 to "F", 6 to "S")
            }
            val fm = labelPaint.fontMetrics
            val vCenterAdjust = -(fm.ascent + fm.descent) / 2f
            labelPaint.textAlign = Paint.Align.CENTER
            for ((rowIdx, txt) in rowLabels) {
                val cy = topOffsetPx + rowIdx * stepPx + tilePx / 2f
                canvas.drawText(txt, leftOffsetPx * 0.42f, cy + vCenterAdjust, labelPaint)
            }

            // Month labels along the top edge.
            labelPaint.textAlign = Paint.Align.LEFT
            var lastMonth = -1
            var lastLabelRightX = -999f
            val monthBaselineY = (topOffsetPx - (4.5f * scale)).coerceAtLeast(-fm.ascent)
            for (c in 0 until weeks) {
                val colStart = firstWeekStart.plusWeeks(c.toLong())
                val refDate = colStart.plusDays(3) // mid-week avoids sliver months
                val m = refDate.monthValue
                if (m != lastMonth) {
                    val colX = leftOffsetPx + c * stepPx
                    val monthName = refDate.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        .replaceFirstChar { it.uppercase() }
                    val w = labelPaint.measureText(monthName)
                    if (colX > lastLabelRightX + 6f * scale) {
                        if (colX + w <= widthPx.toFloat()) {
                            canvas.drawText(monthName, colX, monthBaselineY, labelPaint)
                            lastLabelRightX = colX + w
                        }
                    }
                    lastMonth = m
                }
            }

            // Draw the 7-row GitHub grid tiles.
            for (c in 0 until weeks) {
                val colStart = firstWeekStart.plusWeeks(c.toLong())
                val left = leftOffsetPx + c * stepPx
                for (r in 0 until rows) {
                    val cellDate = colStart.plusDays(r.toLong())
                    val epoch = cellDate.toEpochDay()
                    if (epoch > todayEpoch) continue

                    val top = topOffsetPx + r * stepPx
                    val level = (intensityByEpochDay[epoch] ?: 0).coerceIn(0, 4)
                    rect.set(left, top, left + tilePx, top + tilePx)
                    fillPaint.color = levelColors[level]
                    canvas.drawRoundRect(rect, cornerPx, cornerPx, fillPaint)

                    if (epoch == todayEpoch) {
                        val half = strokePx / 2f
                        inset.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                        canvas.drawRoundRect(inset, cornerPx, cornerPx, todayPaint)
                    }
                }
            }
            return bitmap
        }
    }

    /**
     * Renders a thick rounded pill progress bar for the Today Progress (2×2) widget.
     */
    fun renderPillProgressBar(
        progress: Float,
        colors: WidgetResolvedColors,
        widthPx: Int = 420,
        heightPx: Int = 44
    ): Bitmap {
        val safeW = widthPx.coerceIn(120, 640)
        val safeH = heightPx.coerceIn(18, 64)
        val radius = safeH / 2f
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = colors.progressTrackBg.toArgb()
        }
        val trackRect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat())
        canvas.drawRoundRect(trackRect, radius, radius, trackPaint)

        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0.001f) {
            val fillWidth = (safeW * clamped).coerceAtLeast(safeH.toFloat())
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = colors.progressFillColor.toArgb()
            }
            val fillRect = RectF(0f, 0f, fillWidth.coerceAtMost(safeW.toFloat()), safeH.toFloat())
            canvas.drawRoundRect(fillRect, radius, radius, fillPaint)
        }
        return bitmap
    }

    /**
     * Renders a razor-sharp circular check toggle for Today Stack pill rows:
     * thick outlined ring when incomplete, solid filled circle + dark checkmark when completed.
     */
    fun renderCheckCircle(
        isChecked: Boolean,
        ringColor: Color,
        filledColor: Color,
        checkFg: Color,
        sizePx: Int = 84
    ): Bitmap {
        val safeSize = sizePx.coerceIn(48, 128)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = safeSize / 2f

        if (isChecked) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = filledColor.toArgb()
            }
            canvas.drawCircle(center, center, safeSize * 0.46f, fillPaint)

            val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = safeSize * 0.11f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = checkFg.toArgb()
            }
            val path = Path().apply {
                moveTo(safeSize * 0.30f, safeSize * 0.51f)
                lineTo(safeSize * 0.44f, safeSize * 0.65f)
                lineTo(safeSize * 0.71f, safeSize * 0.36f)
            }
            canvas.drawPath(path, checkPaint)
        } else {
            val strokeWidth = safeSize * 0.085f
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = ringColor.toArgb()
            }
            canvas.drawCircle(center, center, safeSize * 0.46f - strokeWidth / 2f, ringPaint)
        }
        return bitmap
    }

    /**
     * Renders the fixed Monochrome Dark 4×4 HabitGrid mark bitmap for widget empty states.
     */
    fun renderMonochromeBrandMark(context: Context, sizePx: Int = 96): Bitmap {
        val safeSize = sizePx.coerceIn(40, 160)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFF1A1D21.toInt()
        }
        canvas.drawRoundRect(RectF(0f, 0f, safeSize.toFloat(), safeSize.toFloat()), safeSize * 0.26f, safeSize * 0.26f, bgPaint)

        val pad = safeSize * 0.20f
        val inner = safeSize - pad * 2f
        val gap = inner * 0.08f
        val cell = (inner - gap * 3f) / 4f
        val r = cell * 0.24f
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val alphas = arrayOf(
            intArrayOf(255, 255, 110, 60),
            intArrayOf(255, 180, 255, 110),
            intArrayOf(110, 255, 255, 180),
            intArrayOf(60, 110, 180, 255)
        )
        val tileRect = RectF()
        for (row in 0..3) {
            for (col in 0..3) {
                val left = pad + col * (cell + gap)
                val top = pad + row * (cell + gap)
                tileRect.set(left, top, left + cell, top + cell)
                cellPaint.color = android.graphics.Color.argb(alphas[row][col], 255, 255, 255)
                canvas.drawRoundRect(tileRect, r, r, cellPaint)
            }
        }
        return bitmap
    }

    /**
     * Renders any Compose Material [ImageVector] directly to a crisp ARGB_8888 Bitmap.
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
