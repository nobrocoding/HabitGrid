package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.data.local.SeedPalette

data class HabitAccentColor(
    val name: String,
    val argb: Long
) {
    val color: Color get() = Color(argb)
}

data class PaletteSwatchPreview(
    val primary: Color,
    val container: Color,
    val tertiary: Color
)

data class ReviveCoinTokens(
    val container: Color,
    val onContainer: Color,
    val accent: Color,
    val revivedTileFill: Color,
    val revivedTileStroke: Color,
    val earnedBadgeContainer: Color,
    val onEarnedBadgeContainer: Color
)

/**
 * Complete Compass X Material 3 tonal palette catalog:
 * 6 curated palettes × Light & Dark × High Contrast overrides (WCAG AAA-oriented).
 */
object HabitPalettes {
    fun coinTokens(dark: Boolean, highContrast: Boolean): ReviveCoinTokens = when {
        highContrast && dark -> ReviveCoinTokens(
            container = Color(0xFF543900),
            onContainer = Color(0xFFFFFFFF),
            accent = Color(0xFFFFDC73),
            revivedTileFill = Color(0xFFE5A910),
            revivedTileStroke = Color(0xFF000000),
            earnedBadgeContainer = Color(0xFF0A5E37),
            onEarnedBadgeContainer = Color(0xFFFFFFFF)
        )
        highContrast && !dark -> ReviveCoinTokens(
            container = Color(0xFFFFDF8A),
            onContainer = Color(0xFF000000),
            accent = Color(0xFF5C3900),
            revivedTileFill = Color(0xFF945800),
            revivedTileStroke = Color(0xFFFFFFFF),
            earnedBadgeContainer = Color(0xFFA7F0C0),
            onEarnedBadgeContainer = Color(0xFF000000)
        )
        dark -> ReviveCoinTokens(
            container = Color(0xFF473000),
            onContainer = Color(0xFFFFE199),
            accent = Color(0xFFF6CA5B),
            revivedTileFill = Color(0xFFB57C0C),
            revivedTileStroke = Color(0xFF1A1200),
            earnedBadgeContainer = Color(0xFF0D4E30),
            onEarnedBadgeContainer = Color(0xFFB6F3C9)
        )
        else -> ReviveCoinTokens(
            container = Color(0xFFFFEDC2),
            onContainer = Color(0xFF472C00),
            accent = Color(0xFF8A5400),
            revivedTileFill = Color(0xFFC98B0A),
            revivedTileStroke = Color(0xFF3E2600),
            earnedBadgeContainer = Color(0xFFC2F3D2),
            onEarnedBadgeContainer = Color(0xFF043018)
        )
    }
    val accentColors: List<HabitAccentColor> = listOf(
        HabitAccentColor("Botanical", 0xFF2E7D52L),
        HabitAccentColor("Vermilion", 0xFFD94126L),
        HabitAccentColor("Cobalt", 0xFF1E56C6L),
        HabitAccentColor("Terracotta", 0xFFC45B37L),
        HabitAccentColor("Ultraviolet", 0xFF6C4AD6L),
        HabitAccentColor("Amber", 0xFFD0831BL),
        HabitAccentColor("Rose", 0xFFC23B65L),
        HabitAccentColor("Teal", 0xFF148582L),
        HabitAccentColor("Moss", 0xFF5D802BL),
        HabitAccentColor("Graphite", 0xFF4F5965L)
    )

    fun seedSwatch(palette: SeedPalette): Color = when (palette) {
        SeedPalette.VERMILION -> VermilionSeed
        SeedPalette.BOTANICAL -> BotanicalSeed
        SeedPalette.COBALT -> CobaltSeed
        SeedPalette.TERRACOTTA -> TerracottaSeed
        SeedPalette.ULTRAVIOLET -> UltravioletSeed
        SeedPalette.MONOCHROME -> MonochromeSeed
    }

    fun swatchPreview(palette: SeedPalette, dark: Boolean): PaletteSwatchPreview {
        val scheme = if (dark) darkScheme(palette, false) else lightScheme(palette, false)
        return PaletteSwatchPreview(
            primary = scheme.primary,
            container = scheme.primaryContainer,
            tertiary = scheme.tertiary
        )
    }

    fun lightScheme(palette: SeedPalette, highContrast: Boolean = false): ColorScheme {
        val baseBg = Color(0xFFF4F5F7)
        val baseCard = Color(0xFFFFFFFF)
        val baseInk = Color(0xFF14161A)
        val baseMuted = Color(0xFF4F5560)
        val baseOutline = Color(0xFF777E8B)
        val baseOutlineVariant = Color(0xFFE0E3E9)
        val baseContainer = Color(0xFFECEEF2)
        val baseContainerHigh = Color(0xFFE4E7EC)
        val baseContainerHighest = Color(0xFFDCE0E6)
        val baseVariant = Color(0xFFE4E7EC)

        val base = when (palette) {
            SeedPalette.VERMILION -> lightColorScheme(
                primary = Color(0xFFB92E16),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFFDFD8),
                onPrimaryContainer = Color(0xFF3E0500),
                secondary = Color(0xFF6B534D),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFF7E4DF),
                onSecondaryContainer = Color(0xFF2C1510),
                tertiary = Color(0xFF725B2E),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFFCE7BF),
                onTertiaryContainer = Color(0xFF261900),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseVariant,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseCard,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.BOTANICAL -> lightColorScheme(
                primary = Color(0xFF216441),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFD9EBDD),
                onPrimaryContainer = Color(0xFF0A2818),
                secondary = Color(0xFF465C4D),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFE2EDE5),
                onSecondaryContainer = Color(0xFF13261A),
                tertiary = Color(0xFF325E6C),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFD4ECF5),
                onTertiaryContainer = Color(0xFF05242D),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseVariant,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseCard,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.COBALT -> lightColorScheme(
                primary = Color(0xFF1B45B4),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFDFE7FF),
                onPrimaryContainer = Color(0xFF0A1F5A),
                secondary = Color(0xFF4D5770),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFE4E9F7),
                onSecondaryContainer = Color(0xFF141E35),
                tertiary = Color(0xFF00617A),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFD1EEFA),
                onTertiaryContainer = Color(0xFF00212B),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseVariant,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseCard,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.TERRACOTTA -> lightColorScheme(
                primary = Color(0xFFA04324),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFFE1D6),
                onPrimaryContainer = Color(0xFF3A1002),
                secondary = Color(0xFF6B534B),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFF6E4DE),
                onSecondaryContainer = Color(0xFF2C150F),
                tertiary = Color(0xFF665828),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFF5E8BE),
                onTertiaryContainer = Color(0xFF231B00),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseVariant,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseCard,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.ULTRAVIOLET -> lightColorScheme(
                primary = Color(0xFF5632BE),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFEBE4FF),
                onPrimaryContainer = Color(0xFF1F0862),
                secondary = Color(0xFF5A556E),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFECE8F7),
                onSecondaryContainer = Color(0xFF1F1A2E),
                tertiary = Color(0xFF7A4B5E),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFF9E0EA),
                onTertiaryContainer = Color(0xFF31111F),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseVariant,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseCard,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.MONOCHROME -> lightColorScheme(
                primary = Color(0xFF1C1F24),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFE2E5EA),
                onPrimaryContainer = Color(0xFF121418),
                secondary = Color(0xFF4F555E),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFE8EBEF),
                onSecondaryContainer = Color(0xFF16191D),
                tertiary = Color(0xFF41464D),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFE0E3E8),
                onTertiaryContainer = Color(0xFF14171B),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseVariant,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseCard,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
        }
        return if (highContrast) applyLightHighContrast(base, palette) else base
    }

    fun darkScheme(palette: SeedPalette, highContrast: Boolean = false): ColorScheme {
        val baseBg = Color(0xFF0C0D10)
        val baseLowest = Color(0xFF090A0D)
        val baseCard = Color(0xFF16171B)
        val baseContainer = Color(0xFF1C1E23)
        val baseContainerHigh = Color(0xFF24262C)
        val baseContainerHighest = Color(0xFF2C2F36)
        val baseInk = Color(0xFFF2F3F6)
        val baseMuted = Color(0xFFA9AFB9)
        val baseOutline = Color(0xFF707682)
        val baseOutlineVariant = Color(0xFF2A2D34)

        val base = when (palette) {
            SeedPalette.VERMILION -> darkColorScheme(
                primary = Color(0xFFFFB09F),
                onPrimary = Color(0xFF5A0B00),
                primaryContainer = Color(0xFF6E1A0D),
                onPrimaryContainer = Color(0xFFFFDFD8),
                secondary = Color(0xFFE5BDB4),
                onSecondary = Color(0xFF40251F),
                secondaryContainer = Color(0xFF3E2924),
                onSecondaryContainer = Color(0xFFFFDFD8),
                tertiary = Color(0xFFE0C28C),
                onTertiary = Color(0xFF3C2B04),
                tertiaryContainer = Color(0xFF463718),
                onTertiaryContainer = Color(0xFFFEE5B8),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseContainerHigh,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseLowest,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.BOTANICAL -> darkColorScheme(
                primary = Color(0xFF8FD4A6),
                onPrimary = Color(0xFF00371E),
                primaryContainer = Color(0xFF123D27),
                onPrimaryContainer = Color(0xFFCFF2DA),
                secondary = Color(0xFFB4CCB9),
                onSecondary = Color(0xFF1F3326),
                secondaryContainer = Color(0xFF223027),
                onSecondaryContainer = Color(0xFFD5E9DA),
                tertiary = Color(0xFF9ACBDD),
                onTertiary = Color(0xFF013340),
                tertiaryContainer = Color(0xFF1B3A45),
                onTertiaryContainer = Color(0xFFC8ECF8),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseContainerHigh,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseLowest,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.COBALT -> darkColorScheme(
                primary = Color(0xFFA9C3FF),
                onPrimary = Color(0xFF002B6C),
                primaryContainer = Color(0xFF143478),
                onPrimaryContainer = Color(0xFFDFE7FF),
                secondary = Color(0xFFBCC5DC),
                onSecondary = Color(0xFF252D40),
                secondaryContainer = Color(0xFF242B3B),
                onSecondaryContainer = Color(0xFFDAE2F9),
                tertiary = Color(0xFF86CEEE),
                onTertiary = Color(0xFF003442),
                tertiaryContainer = Color(0xFF123E4D),
                onTertiaryContainer = Color(0xFFC2EEFF),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseContainerHigh,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseLowest,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.TERRACOTTA -> darkColorScheme(
                primary = Color(0xFFFFB296),
                onPrimary = Color(0xFF561700),
                primaryContainer = Color(0xFF662712),
                onPrimaryContainer = Color(0xFFFFE1D6),
                secondary = Color(0xFFE5BCB0),
                onSecondary = Color(0xFF422820),
                secondaryContainer = Color(0xFF3E2B24),
                onSecondaryContainer = Color(0xFFFFE1D6),
                tertiary = Color(0xFFD9C58D),
                onTertiary = Color(0xFF382D04),
                tertiaryContainer = Color(0xFF433818),
                onTertiaryContainer = Color(0xFFF6E7B9),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseContainerHigh,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseLowest,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.ULTRAVIOLET -> darkColorScheme(
                primary = Color(0xFFC7B8FF),
                onPrimary = Color(0xFF2E008D),
                primaryContainer = Color(0xFF3B1E80),
                onPrimaryContainer = Color(0xFFEBE4FF),
                secondary = Color(0xFFC8C1DC),
                onSecondary = Color(0xFF302B3E),
                secondaryContainer = Color(0xFF2E2A3C),
                onSecondaryContainer = Color(0xFFE8E2FA),
                tertiary = Color(0xFFECB5CB),
                onTertiary = Color(0xFF482333),
                tertiaryContainer = Color(0xFF4E2F3C),
                onTertiaryContainer = Color(0xFFFFDCE9),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseContainerHigh,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseLowest,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
            SeedPalette.MONOCHROME -> darkColorScheme(
                primary = Color(0xFFF2F3F6),
                onPrimary = Color(0xFF0C0D10),
                primaryContainer = Color(0xFF2C2F36),
                onPrimaryContainer = Color(0xFFF2F3F6),
                secondary = Color(0xFFC4C8D0),
                onSecondary = Color(0xFF23262C),
                secondaryContainer = Color(0xFF25282E),
                onSecondaryContainer = Color(0xFFE6E9EE),
                tertiary = Color(0xFFB4B9C2),
                onTertiary = Color(0xFF202329),
                tertiaryContainer = Color(0xFF282B32),
                onTertiaryContainer = Color(0xFFE0E3E8),
                background = baseBg,
                onBackground = baseInk,
                surface = baseBg,
                onSurface = baseInk,
                surfaceVariant = baseContainerHigh,
                onSurfaceVariant = baseMuted,
                outline = baseOutline,
                outlineVariant = baseOutlineVariant,
                surfaceContainerLowest = baseLowest,
                surfaceContainerLow = baseCard,
                surfaceContainer = baseContainer,
                surfaceContainerHigh = baseContainerHigh,
                surfaceContainerHighest = baseContainerHighest
            )
        }
        return if (highContrast) applyDarkHighContrast(base, palette) else base
    }

    /**
     * WCAG AAA-oriented high-contrast overrides for Light theme:
     * pure white surface, pure black foreground, crisp dark outlines, and deepened primaries.
     */
    private fun applyLightHighContrast(base: ColorScheme, palette: SeedPalette): ColorScheme {
        val strongPrimary = when (palette) {
            SeedPalette.VERMILION -> Color(0xFF7D1600)
            SeedPalette.BOTANICAL -> Color(0xFF004523)
            SeedPalette.COBALT -> Color(0xFF002E8A)
            SeedPalette.TERRACOTTA -> Color(0xFF6B240C)
            SeedPalette.ULTRAVIOLET -> Color(0xFF36009A)
            SeedPalette.MONOCHROME -> Color(0xFF000000)
        }
        val strongContainer = when (palette) {
            SeedPalette.VERMILION -> Color(0xFFFFC9BE)
            SeedPalette.BOTANICAL -> Color(0xFF9DE6B5)
            SeedPalette.COBALT -> Color(0xFFC5D5FF)
            SeedPalette.TERRACOTTA -> Color(0xFFFFCBB9)
            SeedPalette.ULTRAVIOLET -> Color(0xFFDBCFFF)
            SeedPalette.MONOCHROME -> Color(0xFFD1D6DC)
        }
        return base.copy(
            primary = strongPrimary,
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = strongContainer,
            onPrimaryContainer = Color(0xFF000000),
            background = Color(0xFFFFFFFF),
            onBackground = Color(0xFF000000),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF000000),
            surfaceVariant = Color(0xFFDDE1E6),
            onSurfaceVariant = Color(0xFF1A1E22),
            outline = Color(0xFF1D2227),
            outlineVariant = Color(0xFF4B525A),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F7F9),
            surfaceContainer = Color(0xFFECEFF2),
            surfaceContainerHigh = Color(0xFFE3E7EB),
            surfaceContainerHighest = Color(0xFFD6DBE0)
        )
    }

    /**
     * WCAG AAA-oriented high-contrast overrides for Dark theme:
     * true black surface, pure white foreground, bright outlines, and luminous primaries.
     */
    private fun applyDarkHighContrast(base: ColorScheme, palette: SeedPalette): ColorScheme {
        val brightPrimary = when (palette) {
            SeedPalette.VERMILION -> Color(0xFFFFD1C6)
            SeedPalette.BOTANICAL -> Color(0xFFA7F5C0)
            SeedPalette.COBALT -> Color(0xFFCADBFF)
            SeedPalette.TERRACOTTA -> Color(0xFFFFD3C2)
            SeedPalette.ULTRAVIOLET -> Color(0xFFE2D8FF)
            SeedPalette.MONOCHROME -> Color(0xFFFFFFFF)
        }
        val strongContainer = when (palette) {
            SeedPalette.VERMILION -> Color(0xFF9C2109)
            SeedPalette.BOTANICAL -> Color(0xFF085C35)
            SeedPalette.COBALT -> Color(0xFF13429E)
            SeedPalette.TERRACOTTA -> Color(0xFF873215)
            SeedPalette.ULTRAVIOLET -> Color(0xFF4C26B2)
            SeedPalette.MONOCHROME -> Color(0xFF434950)
        }
        return base.copy(
            primary = brightPrimary,
            onPrimary = Color(0xFF000000),
            primaryContainer = strongContainer,
            onPrimaryContainer = Color(0xFFFFFFFF),
            background = Color(0xFF000000),
            onBackground = Color(0xFFFFFFFF),
            surface = Color(0xFF000000),
            onSurface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFF2B3137),
            onSurfaceVariant = Color(0xFFE5E9EE),
            outline = Color(0xFFD0D6DE),
            outlineVariant = Color(0xFF929BA6),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0D1013),
            surfaceContainer = Color(0xFF15191D),
            surfaceContainerHigh = Color(0xFF1E2328),
            surfaceContainerHighest = Color(0xFF2C3239)
        )
    }
}
