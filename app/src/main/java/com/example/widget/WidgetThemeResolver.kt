package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.ui.theme.HabitPalettes

data class TonalRowStyle(
    val rowBg: Color,
    val ringColor: Color,
    val filledColor: Color,
    val checkFg: Color,
    val titleColor: Color,
    val metaColor: Color
)

data class HabitTintedCardStyle(
    val cardBg: Color,
    val borderColor: Color?,
    val iconContainerBg: Color,
    val iconFg: Color,
    val titleFg: Color,
    val subtitleFg: Color,
    val streakNumFg: Color,
    val streakLabelFg: Color,
    val actionBg: Color,
    val actionFg: Color,
    val axisLabelFg: Color,
    val levelColors: IntArray,
    val todayOutline: Color
)

/**
 * Resolved Material 3 Expressive color tokens shared across all v2 Glance widgets
 * and the Compose live preview, adapting cleanly across all 6 HabitGrid palettes,
 * Dynamic Color, High Contrast, and Match App Theme / Light / Dark / Translucent styles.
 */
data class WidgetResolvedColors(
    val isDark: Boolean,
    val highContrast: Boolean,
    val isTranslucent: Boolean,
    // Habit Focus (2x2 bold primaryContainer tonal block)
    val focusBlockBg: Color,
    val focusBlockFg: Color,
    val focusBlockMutedFg: Color,
    val focusPillBg: Color,
    val focusActionBg: Color,
    val focusActionFg: Color,
    // Today Progress (2x2 deep tonal block)
    val progressBlockBg: Color,
    val progressBlockFg: Color,
    val progressBlockAccent: Color,
    val progressTrackBg: Color,
    val progressFillColor: Color,
    val coinPillBg: Color,
    val coinPillFg: Color,
    // Contribution Heatmap & Today Stack (4x2/4x3 spacious surface card)
    val surfaceCardBg: Color,
    val surfaceCardFg: Color,
    val surfaceCardMutedFg: Color,
    val surfaceActionBg: Color,
    val surfaceActionFg: Color,
    val cardBorder: Color?,
    // Heatmap tiles & shared tokens
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val emptyTile: Color,
    val todayOutline: Color
) {
    /**
     * 5-step expressive intensity ramp (0 = empty charcoal/soft neutral, 1..4 = deep to luminous accent)
     * closely matching `habitgrid_widgets_v2_render_6c66264f.png`.
     */
    fun heatmapLevelColors(habitAccent: Color? = null): IntArray {
        val peak = when {
            habitAccent != null && isDark -> lerp(habitAccent, Color.White, 0.48f)
            habitAccent != null && !isDark -> habitAccent
            isDark -> lerp(primaryContainer, Color.White, 0.10f)
            else -> primary
        }
        val midBase = habitAccent ?: primary
        return if (isDark) {
            intArrayOf(
                emptyTile.toArgb(),
                lerp(emptyTile, midBase, 0.48f).toArgb(),
                lerp(emptyTile, midBase, 0.80f).toArgb(),
                lerp(midBase, peak, 0.45f).toArgb(),
                peak.toArgb()
            )
        } else {
            intArrayOf(
                emptyTile.toArgb(),
                lerp(emptyTile, peak, 0.28f).toArgb(),
                lerp(emptyTile, peak, 0.54f).toArgb(),
                lerp(emptyTile, peak, 0.78f).toArgb(),
                peak.toArgb()
            )
        }
    }

    /**
     * Computes clean tonal pill row styling matching the soft colored rows in Today Stack (4A / 4B).
     */
    fun tonalRowStyle(itemColor: Color, isCompleted: Boolean): TonalRowStyle {
        val rowBase = if (isDark) Color(0xFF1A1E1A) else Color(0xFFFFFFFF)
        val rawTint = lerp(rowBase, itemColor, if (isDark) 0.28f else 0.14f)
        val rowBg = when {
            isTranslucent && isCompleted -> rawTint.copy(alpha = if (isDark) 0.46f else 0.52f)
            isTranslucent -> rawTint.copy(alpha = if (isDark) 0.72f else 0.78f)
            isCompleted -> lerp(surfaceCardBg, rawTint, 0.62f)
            else -> rawTint
        }
        val brightAccent = if (isDark) lerp(itemColor, Color.White, 0.34f) else itemColor
        val checkFg = if (brightAccent.luminance() > 0.44f) Color(0xFF102016) else Color(0xFFFFFFFF)
        val titleBase = if (isDark) Color(0xFFF3F6F4) else Color(0xFF141916)
        val titleColor = if (isCompleted) titleBase.copy(alpha = 0.55f) else titleBase
        val metaColor = if (isCompleted) {
            if (isDark) lerp(itemColor, Color.White, 0.42f).copy(alpha = 0.58f) else itemColor.copy(alpha = 0.62f)
        } else {
            if (isDark) lerp(itemColor, Color.White, 0.52f) else lerp(itemColor, Color.Black, 0.22f)
        }
        return TonalRowStyle(
            rowBg = rowBg,
            ringColor = brightAccent,
            filledColor = if (isCompleted) brightAccent.copy(alpha = 0.85f) else brightAccent,
            checkFg = checkFg,
            titleColor = titleColor,
            metaColor = metaColor
        )
    }

    fun contrastForegroundFor(background: Color): Color =
        if (background.luminance() > 0.46f) Color(0xFF0E1F15) else Color(0xFFFFFFFF)

    /**
     * Builds the habit-color-tinted Material 3 Expressive surface and 5-step intensity ramp
     * used by the Single-Habit GitHub-Style Heatmap widget (4×2 compact & 4×3 full 7-row).
     */
    fun habitTintedCardStyle(habitColor: Color): HabitTintedCardStyle {
        val baseSurface = if (isDark) Color(0xFF141514) else Color(0xFFF6F7F6)
        val rawCardBg = lerp(baseSurface, habitColor, if (isDark) 0.14f else 0.09f)
        val cardBg = if (isTranslucent) rawCardBg.copy(alpha = if (isDark) 0.78f else 0.84f) else rawCardBg

        val border = when {
            highContrast -> if (isDark) habitColor.copy(alpha = 0.85f) else lerp(habitColor, Color.Black, 0.25f)
            isTranslucent -> if (isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.72f)
            else -> if (isDark) habitColor.copy(alpha = 0.18f) else habitColor.copy(alpha = 0.20f)
        }

        val pastelTile = if (isDark) {
            lerp(habitColor, Color.White, 0.62f)
        } else {
            lerp(habitColor, Color.White, 0.70f)
        }
        val brightAccent = if (isDark) {
            lerp(habitColor, Color.White, 0.56f)
        } else {
            lerp(habitColor, Color.Black, 0.14f)
        }
        val darkInkOnPastel = lerp(habitColor, Color(0xFF0A110E), 0.80f)

        val titleFg = if (isDark) Color(0xFFF5F7F5) else Color(0xFF141816)
        val subtitleFg = if (isDark) {
            lerp(Color(0xFFAEB6B0), habitColor, 0.20f)
        } else {
            lerp(Color(0xFF555E58), habitColor, 0.16f)
        }

        val emptyCell = if (isDark) {
            lerp(rawCardBg, Color.White, 0.11f)
        } else {
            lerp(rawCardBg, Color.Black, 0.08f)
        }

        val levels = if (isDark) {
            intArrayOf(
                emptyCell.toArgb(),
                lerp(emptyCell, habitColor, 0.42f).toArgb(),
                lerp(emptyCell, habitColor, 0.78f).toArgb(),
                lerp(habitColor, Color.White, 0.28f).toArgb(),
                pastelTile.toArgb()
            )
        } else {
            intArrayOf(
                emptyCell.toArgb(),
                lerp(emptyCell, habitColor, 0.28f).toArgb(),
                lerp(emptyCell, habitColor, 0.55f).toArgb(),
                lerp(habitColor, Color.Black, 0.06f).toArgb(),
                lerp(habitColor, Color.Black, 0.22f).toArgb()
            )
        }

        val iconBg = if (isDark) pastelTile else lerp(habitColor, Color.White, 0.72f)
        return HabitTintedCardStyle(
            cardBg = cardBg,
            borderColor = border,
            iconContainerBg = iconBg,
            iconFg = darkInkOnPastel,
            titleFg = titleFg,
            subtitleFg = subtitleFg,
            streakNumFg = brightAccent,
            streakLabelFg = subtitleFg.copy(alpha = 0.88f),
            actionBg = iconBg,
            actionFg = darkInkOnPastel,
            axisLabelFg = subtitleFg.copy(alpha = 0.82f),
            levelColors = levels,
            todayOutline = if (isDark) Color.White else titleFg
        )
    }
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
        val style = backgroundStyle.normalized()
        val appDark = isDarkEffective(context, preferences.themeMode)
        val effectiveDark = when (style) {
            WidgetBackgroundStyle.DARK -> true
            WidgetBackgroundStyle.LIGHT -> false
            WidgetBackgroundStyle.MATCH_APP_THEME,
            WidgetBackgroundStyle.TRANSLUCENT,
            WidgetBackgroundStyle.SOLID -> appDark
        }
        val highContrast = preferences.highContrastEnabled
        val scheme = when {
            highContrast -> if (effectiveDark) {
                HabitPalettes.darkScheme(preferences.seedPalette, highContrast = true)
            } else {
                HabitPalettes.lightScheme(preferences.seedPalette, highContrast = true)
            }
            preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (effectiveDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            effectiveDark -> HabitPalettes.darkScheme(preferences.seedPalette, highContrast = false)
            else -> HabitPalettes.lightScheme(preferences.seedPalette, highContrast = false)
        }
        return fromColorScheme(
            scheme = scheme,
            isDark = effectiveDark,
            highContrast = highContrast,
            backgroundStyle = style
        )
    }

    fun fromColorScheme(
        scheme: ColorScheme,
        isDark: Boolean,
        highContrast: Boolean,
        backgroundStyle: WidgetBackgroundStyle
    ): WidgetResolvedColors {
        val style = backgroundStyle.normalized()
        val isTranslucent = style == WidgetBackgroundStyle.TRANSLUCENT
        val cardAlpha = if (isTranslucent) (if (isDark) 0.74f else 0.80f) else 1f

        // 1. Habit Focus (2x2): Bold bright primaryContainer tonal block (bright mint in Botanical)
        val lightTone = if (isDark) lerp(scheme.primaryContainer, Color.White, 0.36f) else scheme.primaryContainer
        val rawFocusBg = if (lightTone.luminance() < 0.45f) lerp(scheme.primary, Color.White, 0.66f) else lightTone
        val focusBg = rawFocusBg.copy(alpha = if (isTranslucent) 0.88f else 1f)
        val focusFg = lerp(scheme.primary, Color(0xFF0A140F), 0.78f)
        val focusMutedFg = focusFg.copy(alpha = 0.72f)
        val focusPillBg = focusFg.copy(alpha = 0.10f)
        val focusActionBg = focusFg
        val focusActionFg = rawFocusBg

        // 2. Today Progress (2x2): Deep secondary/tonal dark block matching active palette
        val rawProgressBg = lerp(Color(0xFF0F1612), scheme.primary, 0.24f)
        val progressBg = if (isTranslucent) rawProgressBg.copy(alpha = 0.82f) else rawProgressBg
        val progressFg = Color(0xFFF6FBF7)
        val progressAccent = lerp(scheme.primary, Color.White, 0.56f)
        val progressTrack = Color.White.copy(alpha = 0.14f)
        val coinPillBg = Color.White.copy(alpha = 0.12f)
        val coinPillFg = Color(0xFFF2C864)

        // 3. Contribution Heatmap & Today Stack (4x2/4x3): Clean spacious surface card
        val baseSurface = when {
            style == WidgetBackgroundStyle.DARK -> if (highContrast) Color(0xFF0B0D0B) else Color(0xFF161816)
            style == WidgetBackgroundStyle.LIGHT -> if (highContrast) Color(0xFFFFFFFF) else Color(0xFFF5F7F5)
            isDark -> if (highContrast) Color(0xFF0B0D0B) else Color(0xFF161816)
            else -> if (highContrast) Color(0xFFFFFFFF) else Color(0xFFF5F7F5)
        }
        val surfaceBg = if (isTranslucent) baseSurface.copy(alpha = cardAlpha) else baseSurface
        val surfaceFg = if (isDark) Color(0xFFF4F7F5) else Color(0xFF121614)
        val surfaceMutedFg = if (isDark) Color(0xFF9EA7A0) else Color(0xFF5D665F)
        val surfaceActionBg = if (isDark) Color(0xFFF4F7F5) else Color(0xFF121614)
        val surfaceActionFg = if (isDark) Color(0xFF121614) else Color(0xFFF4F7F5)

        val cardBorder = when {
            highContrast -> scheme.outline
            isTranslucent -> if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.70f)
            else -> if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
        }

        val emptyTile = if (isDark) {
            if (isTranslucent) Color.White.copy(alpha = 0.13f) else Color(0xFF282C28)
        } else {
            if (isTranslucent) Color.Black.copy(alpha = 0.08f) else Color(0xFFE1E5E2)
        }

        return WidgetResolvedColors(
            isDark = isDark,
            highContrast = highContrast,
            isTranslucent = isTranslucent,
            focusBlockBg = focusBg,
            focusBlockFg = focusFg,
            focusBlockMutedFg = focusMutedFg,
            focusPillBg = focusPillBg,
            focusActionBg = focusActionBg,
            focusActionFg = focusActionFg,
            progressBlockBg = progressBg,
            progressBlockFg = progressFg,
            progressBlockAccent = progressAccent,
            progressTrackBg = progressTrack,
            progressFillColor = progressAccent,
            coinPillBg = coinPillBg,
            coinPillFg = coinPillFg,
            surfaceCardBg = surfaceBg,
            surfaceCardFg = surfaceFg,
            surfaceCardMutedFg = surfaceMutedFg,
            surfaceActionBg = surfaceActionBg,
            surfaceActionFg = surfaceActionFg,
            cardBorder = cardBorder,
            primary = scheme.primary,
            primaryContainer = rawFocusBg,
            onPrimaryContainer = focusFg,
            emptyTile = emptyTile,
            todayOutline = if (isDark) Color.White else surfaceFg
        )
    }
}
