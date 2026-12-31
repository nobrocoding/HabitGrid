package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.ui.theme.HabitPalettes

/**
 * Resolved visual token set for both Glance widgets and the Compose live preview,
 * ensuring exact parity across all 6 curated palettes, Light/Dark/System, High Contrast,
 * and Solid vs Frosted/Translucent backgrounds.
 */
data class WidgetResolvedColors(
    val isDark: Boolean,
    val highContrast: Boolean,
    val cardBackground: Color,
    val cardBorder: Color?,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val emptyTile: Color,
    val emptyTileBorder: Color,
    val futureTileStroke: Color,
    val todayRing: Color,
    val revivedTileFill: Color,
    val revivedTileStroke: Color,
    val streakBadgeBg: Color,
    val streakBadgeFg: Color,
    val quickLogIdleBg: Color,
    val quickLogIdleFg: Color,
    val archivedBadgeBg: Color,
    val archivedBadgeFg: Color
) {
    fun heatmapLevelColors(habitAccent: Color): IntArray {
        val strongAccent = when {
            highContrast && isDark -> lerp(habitAccent, Color.White, 0.22f)
            highContrast && !isDark -> lerp(habitAccent, Color.Black, 0.16f)
            isDark -> lerp(habitAccent, Color.White, 0.08f)
            else -> habitAccent
        }
        val fractions = when {
            highContrast -> floatArrayOf(0f, 0.34f, 0.58f, 0.80f, 1f)
            isDark -> floatArrayOf(0f, 0.28f, 0.52f, 0.76f, 1f)
            else -> floatArrayOf(0f, 0.26f, 0.50f, 0.75f, 1f)
        }
        return IntArray(5) { level ->
            when (level) {
                0 -> emptyTile.toArgb()
                4 -> strongAccent.toArgb()
                else -> lerp(emptyTile, strongAccent, fractions[level]).toArgb()
            }
        }
    }

    fun contrastForegroundFor(background: Color): Color =
        if (background.luminance() > 0.46f) Color(0xFF101316) else Color(0xFFFFFFFF)
}

object WidgetThemeResolver {

    fun isDarkEffective(context: Context, themeMode: ThemeMode): Boolean {
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return isDarkEffective(systemDark, themeMode)
    }

    fun isDarkEffective(systemDark: Boolean, themeMode: ThemeMode): Boolean = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    fun resolve(
        context: Context,
        preferences: UserPreferences,
        backgroundStyle: WidgetBackgroundStyle
    ): WidgetResolvedColors {
        val isDark = isDarkEffective(context, preferences.themeMode)
        val highContrast = preferences.highContrastEnabled
        val scheme = when {
            highContrast -> if (isDark) {
                HabitPalettes.darkScheme(preferences.seedPalette, highContrast = true)
            } else {
                HabitPalettes.lightScheme(preferences.seedPalette, highContrast = true)
            }
            preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            isDark -> HabitPalettes.darkScheme(preferences.seedPalette, highContrast = false)
            else -> HabitPalettes.lightScheme(preferences.seedPalette, highContrast = false)
        }
        return fromColorScheme(
            scheme = scheme,
            isDark = isDark,
            highContrast = highContrast,
            backgroundStyle = backgroundStyle
        )
    }

    fun fromColorScheme(
        scheme: androidx.compose.material3.ColorScheme,
        isDark: Boolean,
        highContrast: Boolean,
        backgroundStyle: WidgetBackgroundStyle
    ): WidgetResolvedColors {
        val coinTokens = HabitPalettes.coinTokens(dark = isDark, highContrast = highContrast)
        val baseCard = if (highContrast) {
            scheme.surface
        } else {
            scheme.surfaceContainerLow
        }

        val cardBg = when (backgroundStyle) {
            WidgetBackgroundStyle.SOLID -> baseCard
            WidgetBackgroundStyle.TRANSLUCENT -> when {
                highContrast && isDark -> baseCard.copy(alpha = 0.88f)
                highContrast && !isDark -> baseCard.copy(alpha = 0.90f)
                isDark -> baseCard.copy(alpha = 0.72f)
                else -> baseCard.copy(alpha = 0.78f)
            }
        }

        val cardBorder = when {
            highContrast -> scheme.outline
            backgroundStyle == WidgetBackgroundStyle.TRANSLUCENT -> {
                if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.62f)
            }
            else -> scheme.outlineVariant.copy(alpha = 0.25f)
        }

        val emptyTile = if (backgroundStyle == WidgetBackgroundStyle.TRANSLUCENT) {
            if (isDark) Color.White.copy(alpha = if (highContrast) 0.22f else 0.12f)
            else Color.Black.copy(alpha = if (highContrast) 0.14f else 0.08f)
        } else {
            scheme.surfaceContainerHighest
        }

        val emptyTileBorder = when {
            highContrast -> scheme.outline.copy(alpha = 0.34f)
            else -> scheme.outlineVariant.copy(alpha = 0.24f)
        }

        val futureTileStroke = when {
            highContrast -> scheme.outlineVariant.copy(alpha = 0.60f)
            else -> scheme.outlineVariant.copy(alpha = 0.36f)
        }

        val todayRing = if (highContrast) scheme.onSurface else scheme.primary

        val streakBadgeBg = when {
            highContrast && isDark -> Color(0xFF4F2B00)
            highContrast && !isDark -> Color(0xFFFFE0A6)
            isDark -> Color(0xFF3E2610)
            else -> Color(0xFFFFEAD0)
        }
        val streakBadgeFg = when {
            highContrast && isDark -> Color(0xFFFFD485)
            highContrast && !isDark -> Color(0xFF4A2500)
            isDark -> Color(0xFFFFBC6B)
            else -> Color(0xFFA04800)
        }

        val quickLogIdleBg = if (backgroundStyle == WidgetBackgroundStyle.TRANSLUCENT) {
            if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)
        } else {
            scheme.surfaceContainerHighest
        }

        return WidgetResolvedColors(
            isDark = isDark,
            highContrast = highContrast,
            cardBackground = cardBg,
            cardBorder = cardBorder,
            onSurface = scheme.onSurface,
            onSurfaceVariant = scheme.onSurfaceVariant,
            primary = scheme.primary,
            onPrimary = scheme.onPrimary,
            primaryContainer = scheme.primaryContainer,
            onPrimaryContainer = scheme.onPrimaryContainer,
            emptyTile = emptyTile,
            emptyTileBorder = emptyTileBorder,
            futureTileStroke = futureTileStroke,
            todayRing = todayRing,
            revivedTileFill = coinTokens.revivedTileFill,
            revivedTileStroke = coinTokens.revivedTileStroke,
            streakBadgeBg = streakBadgeBg,
            streakBadgeFg = streakBadgeFg,
            quickLogIdleBg = quickLogIdleBg,
            quickLogIdleFg = scheme.onSurface,
            archivedBadgeBg = scheme.surfaceContainerHighest,
            archivedBadgeFg = scheme.onSurfaceVariant
        )
    }
}
