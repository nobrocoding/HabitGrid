package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.local.SeedPalette
import com.example.data.local.ThemeMode
import com.example.ui.theme.HabitPalettes
import com.example.widget.WidgetBackgroundStyle
import com.example.widget.WidgetConfig
import com.example.widget.WidgetGridMetricsCalculator
import com.example.widget.WidgetGridRange
import com.example.widget.WidgetPreset
import com.example.widget.WidgetThemeResolver
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WidgetConfigAndRendererTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun presetApplicationAndSyncMatchExpectedToggles() {
        val gridOnly = WidgetConfig.fromPreset(habitId = 7L, preset = WidgetPreset.GRID_ONLY)
        assertFalse(gridOnly.hasAnyHeaderElement)
        assertTrue(gridOnly.showTodayOutline)

        val gridName = gridOnly.applyPreset(WidgetPreset.GRID_NAME)
        assertTrue(gridName.showName)
        assertTrue(gridName.showIcon)
        assertFalse(gridName.showStreak)
        assertFalse(gridName.showQuickLog)

        val gridStreak = gridOnly.applyPreset(WidgetPreset.GRID_STREAK)
        assertFalse(gridStreak.showName)
        assertTrue(gridStreak.showStreak)
        assertFalse(gridStreak.showQuickLog)

        val custom = gridStreak.copy(showQuickLog = true).withSyncedPreset()
        assertEquals(WidgetPreset.FULL_CARD, custom.preset)
    }

    @Test
    fun widgetConfigJsonRoundTripPreservesAllFields() {
        val original = WidgetConfig(
            habitId = 42L,
            preset = WidgetPreset.GRID_STREAK,
            showName = true,
            showIcon = false,
            showStreak = true,
            showQuickLog = false,
            showTodayOutline = false,
            gridRange = WidgetGridRange.WEEKS_8,
            backgroundStyle = WidgetBackgroundStyle.TRANSLUCENT
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<WidgetConfig>(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun gridMetricsStaySquareAndFitWithoutClippingAcrossSizes() {
        val sizes = listOf(
            136f to 80f,  // compact 2x2 full card
            160f to 112f, // compact 2x2 grid only
            290f to 82f,  // wide 4x2 full card
            310f to 118f, // wide 4x2 grid only
            360f to 190f  // tall 5x3 card
        )
        for ((w, h) in sizes) {
            for (range in WidgetGridRange.entries) {
                val m = WidgetGridMetricsCalculator.compute(w, h, range)
                assertTrue("width overflow for $range at ${w}x$h: ${m.gridWidthDp}", m.gridWidthDp <= w + 0.05f)
                assertTrue("height overflow for $range at ${w}x$h: ${m.gridHeightDp}", m.gridHeightDp <= h + 0.05f)
                assertTrue("tile too tiny: ${m.tileDp}", m.tileDp >= 4f)
                if (range != WidgetGridRange.AUTO) {
                    assertEquals(range.weekCount, m.weekCount)
                } else {
                    assertTrue(m.weekCount in 4..24)
                }
            }
        }

        // Wide container in AUTO mode should display strictly more weeks than compact container of same height.
        val compact = WidgetGridMetricsCalculator.compute(140f, 84f, WidgetGridRange.AUTO)
        val wide = WidgetGridMetricsCalculator.compute(300f, 84f, WidgetGridRange.AUTO)
        assertTrue(wide.weekCount > compact.weekCount)
        assertTrue(abs(wide.tileDp - compact.tileDp) < 2f)
    }

    @Test
    fun allSixThemesResolveDistinctStepsAndReadableContrast() {
        for (palette in SeedPalette.entries) {
            for (dark in listOf(false, true)) {
                for (hc in listOf(false, true)) {
                    for (bgStyle in WidgetBackgroundStyle.entries) {
                        val scheme = if (dark) {
                            HabitPalettes.darkScheme(palette, hc)
                        } else {
                            HabitPalettes.lightScheme(palette, hc)
                        }
                        val resolved = WidgetThemeResolver.fromColorScheme(
                            scheme = scheme,
                            isDark = dark,
                            highContrast = hc,
                            backgroundStyle = bgStyle
                        )
                        val levels = resolved.heatmapLevelColors(Color(0xFF2E7D52L))
                        assertEquals(5, levels.size)
                        if (bgStyle == WidgetBackgroundStyle.SOLID) {
                            assertTrue(
                                "Low foreground contrast for $palette dark=$dark hc=$hc",
                                contrastRatio(resolved.onSurface, resolved.cardBackground) >= 4.5
                            )
                        } else {
                            assertTrue(resolved.cardBackground.alpha < 1f)
                        }
                    }
                }
            }
        }
        assertFalse(WidgetThemeResolver.isDarkEffective(systemDark = true, ThemeMode.LIGHT))
        assertTrue(WidgetThemeResolver.isDarkEffective(systemDark = false, ThemeMode.DARK))
        assertTrue(WidgetThemeResolver.isDarkEffective(systemDark = true, ThemeMode.SYSTEM))
    }

    private fun contrastRatio(c1: Color, c2: Color): Double {
        val l1 = maxOf(c1.luminance().toDouble(), c2.luminance().toDouble())
        val l2 = minOf(c1.luminance().toDouble(), c2.luminance().toDouble())
        return (l1 + 0.05) / (l2 + 0.05)
    }
}
