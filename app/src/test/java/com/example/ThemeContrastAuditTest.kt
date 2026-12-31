package com.example

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.data.local.SeedPalette
import com.example.ui.theme.HabitPalettes
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class ThemeContrastAuditTest {

    private fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = fg.luminance()
        val l2 = bg.luminance()
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    @Test
    fun auditAll6PalettesLightDarkAndHighContrast() {
        val failures = mutableListOf<String>()
        val report = StringBuilder()

        for (palette in SeedPalette.entries) {
            val variants = listOf(
                "Light" to (HabitPalettes.lightScheme(palette, false) to false),
                "Dark" to (HabitPalettes.darkScheme(palette, false) to false),
                "Light-HC" to (HabitPalettes.lightScheme(palette, true) to true),
                "Dark-HC" to (HabitPalettes.darkScheme(palette, true) to true)
            )
            for ((modeName, pair) in variants) {
                val (scheme, hc) = pair
                val minText = if (hc) 7.0f else 4.5f
                val minSecondaryText = if (hc) 7.0f else 4.5f
                val minOutline = if (hc) 4.5f else 2.2f
                val minPrimaryAccent = if (hc) 7.0f else 4.5f

                checkPair(failures, report, "$palette/$modeName", "onPrimary/primary", scheme.onPrimary, scheme.primary, minText)
                checkPair(failures, report, "$palette/$modeName", "onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, minText)
                checkPair(failures, report, "$palette/$modeName", "onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, minText)
                checkPair(failures, report, "$palette/$modeName", "onTertiaryContainer/tertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer, minText)
                checkPair(failures, report, "$palette/$modeName", "onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer, minText)
                checkPair(failures, report, "$palette/$modeName", "onSurface/surface", scheme.onSurface, scheme.surface, minText)
                checkPair(failures, report, "$palette/$modeName", "onSurface/surfaceContainerLow", scheme.onSurface, scheme.surfaceContainerLow, minText)
                checkPair(failures, report, "$palette/$modeName", "onSurface/surfaceContainer", scheme.onSurface, scheme.surfaceContainer, minText)
                checkPair(failures, report, "$palette/$modeName", "onSurface/surfaceContainerHigh", scheme.onSurface, scheme.surfaceContainerHigh, minText)
                checkPair(failures, report, "$palette/$modeName", "onSurface/surfaceContainerHighest", scheme.onSurface, scheme.surfaceContainerHighest, minText)
                checkPair(failures, report, "$palette/$modeName", "onSurfaceVariant/surfaceContainerLow", scheme.onSurfaceVariant, scheme.surfaceContainerLow, minSecondaryText)
                checkPair(failures, report, "$palette/$modeName", "onSurfaceVariant/surfaceContainer", scheme.onSurfaceVariant, scheme.surfaceContainer, minSecondaryText)
                checkPair(failures, report, "$palette/$modeName", "primary/surfaceContainerLow", scheme.primary, scheme.surfaceContainerLow, minPrimaryAccent)
                checkPair(failures, report, "$palette/$modeName", "outline/surfaceContainerLow", scheme.outline, scheme.surfaceContainerLow, minOutline)

                val dark = modeName.startsWith("Dark")
                val coin = HabitPalettes.coinTokens(dark = dark, highContrast = hc)
                val emptyTile = scheme.surfaceContainerHighest
                checkPair(failures, report, "$palette/$modeName", "coin.onContainer/container", coin.onContainer, coin.container, minText)
                checkPair(failures, report, "$palette/$modeName", "coin.onEarnedBadgeContainer/earnedBadgeContainer", coin.onEarnedBadgeContainer, coin.earnedBadgeContainer, minText)
                checkPair(failures, report, "$palette/$modeName", "coin.revivedTileStroke/revivedTileFill", coin.revivedTileStroke, coin.revivedTileFill, if (hc) 4.5f else 2.5f)
                checkPair(failures, report, "$palette/$modeName", "coin.revivedTileFill/emptyTile", coin.revivedTileFill, emptyTile, if (hc) 3.0f else 1.5f)
            }
        }

        // Verify heatmap intensity step separation across Light, Dark, and High Contrast
        val sampleAccents = listOf(Color(0xFF2E7D52L), Color(0xFFD94126L), Color(0xFF1E56C6L))
        for (palette in listOf(SeedPalette.BOTANICAL, SeedPalette.VERMILION, SeedPalette.COBALT)) {
            for (dark in listOf(false, true)) {
                for (hc in listOf(false, true)) {
                    val scheme = if (dark) HabitPalettes.darkScheme(palette, hc) else HabitPalettes.lightScheme(palette, hc)
                    val empty = scheme.surfaceContainerHighest
                    for (accent in sampleAccents) {
                        val strong = when {
                            hc && dark -> lerp(accent, Color.White, 0.22f)
                            hc && !dark -> lerp(accent, Color.Black, 0.16f)
                            dark -> lerp(accent, Color.White, 0.08f)
                            else -> accent
                        }
                        val l4Ratio = contrastRatio(strong, empty)
                        val tag = "$palette/${if (dark) "Dark" else "Light"}${if (hc) "-HC" else ""}/accent=${accent.value}"
                        if (hc && l4Ratio < 3.0f) {
                            failures.add("$tag: level4 vs empty ratio=${"%.2f".format(l4Ratio)} < 3.00")
                        }
                        val todayRingColor = if (hc) scheme.onSurface else scheme.primary
                        val ringVsEmpty = contrastRatio(todayRingColor, empty)
                        if (ringVsEmpty < 3.0f) {
                            failures.add("$tag: todayRing vs empty ratio=${"%.2f".format(ringVsEmpty)} < 3.00")
                        }
                    }
                }
            }
        }

        println("Contrast Audit Results (${failures.size} failures):\n${failures.joinToString("\n")}")
        assertTrue(
            "Found ${failures.size} WCAG contrast failures:\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }

    private fun checkPair(
        failures: MutableList<String>,
        report: StringBuilder,
        context: String,
        label: String,
        fg: Color,
        bg: Color,
        minRatio: Float
    ) {
        val ratio = contrastRatio(fg, bg)
        if (ratio < minRatio) {
            failures.add("$context [$label] = ${"%.2f".format(ratio)}:1 (min ${"%.1f".format(minRatio)}:1)")
        }
    }
}
