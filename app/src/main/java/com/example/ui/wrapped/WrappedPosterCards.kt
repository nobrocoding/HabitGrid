package com.example.ui.wrapped

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SeedPalette
import com.example.domain.MilestoneCardData
import com.example.domain.WrappedHeatmapCell
import com.example.domain.WrappedSummary
import com.example.ui.components.IconRegistry
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.PlusJakartaSansFontFamily
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val milestoneDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

fun resolveWrappedScheme(palette: SeedPalette, isDark: Boolean, highContrast: Boolean): ColorScheme =
    if (isDark) HabitPalettes.darkScheme(palette, highContrast)
    else HabitPalettes.lightScheme(palette, highContrast)

fun wrappedGlassColor(scheme: ColorScheme, isDark: Boolean, highContrast: Boolean): Color = when {
    highContrast -> scheme.surfaceContainerLow
    isDark -> Color.White.copy(alpha = 0.065f)
    else -> Color.White.copy(alpha = 0.78f)
}

fun wrappedGlassBorder(scheme: ColorScheme, isDark: Boolean, highContrast: Boolean): BorderStroke = BorderStroke(
    width = if (highContrast) 1.5.dp else 0.75.dp,
    color = when {
        highContrast -> scheme.outline
        isDark -> Color.White.copy(alpha = 0.14f)
        else -> Color.Black.copy(alpha = 0.08f)
    }
)

fun wrappedHeatmapRamp(scheme: ColorScheme, isDark: Boolean, highContrast: Boolean): List<Color> {
    val empty = if (highContrast) scheme.surfaceContainerHighest else scheme.onSurface.copy(alpha = if (isDark) 0.12f else 0.08f)
    val strong = scheme.primary
    return listOf(
        empty,
        lerp(empty, strong, if (highContrast) 0.36f else 0.30f),
        lerp(empty, strong, if (highContrast) 0.58f else 0.54f),
        lerp(empty, strong, if (highContrast) 0.80f else 0.78f),
        strong
    )
}

/**
 * Curated full-card diagonal linear gradient stops plus proportional radial highlights
 * for each of HabitGrid's 6 palettes across Light and Dark share cards.
 */
data class WrappedPosterGradient(
    val diagonal: List<Color>,
    val topRightGlow: Color,
    val bottomLeftGlow: Color,
    val outerBorder: Color
)

fun wrappedPosterGradient(
    palette: SeedPalette,
    isDark: Boolean,
    highContrast: Boolean,
    scheme: ColorScheme
): WrappedPosterGradient {
    if (highContrast) {
        return WrappedPosterGradient(
            diagonal = listOf(scheme.surface, scheme.surfaceContainer),
            topRightGlow = Color.Transparent,
            bottomLeftGlow = Color.Transparent,
            outerBorder = scheme.outline
        )
    }
    return if (isDark) {
        when (palette) {
            SeedPalette.VERMILION -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFF140C0B), Color(0xFF331813), Color(0xFF1E1114), Color(0xFF0C0D12)),
                topRightGlow = Color(0xFF6E291C).copy(alpha = 0.44f),
                bottomLeftGlow = Color(0xFF421C24).copy(alpha = 0.34f),
                outerBorder = Color(0xFFFFB5A0).copy(alpha = 0.22f)
            )
            SeedPalette.BOTANICAL -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFF0A120E), Color(0xFF142E23), Color(0xFF111D1B), Color(0xFF0B0E0E)),
                topRightGlow = Color(0xFF1F5740).copy(alpha = 0.44f),
                bottomLeftGlow = Color(0xFF173830).copy(alpha = 0.32f),
                outerBorder = Color(0xFF9EDBBF).copy(alpha = 0.22f)
            )
            SeedPalette.COBALT -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFF080D17), Color(0xFF15274D), Color(0xFF131B31), Color(0xFF0B0D13)),
                topRightGlow = Color(0xFF21468A).copy(alpha = 0.46f),
                bottomLeftGlow = Color(0xFF1E2B59).copy(alpha = 0.34f),
                outerBorder = Color(0xFFA8C6FF).copy(alpha = 0.22f)
            )
            SeedPalette.TERRACOTTA -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFF140D0A), Color(0xFF362016), Color(0xFF211615), Color(0xFF0D0E12)),
                topRightGlow = Color(0xFF693823).copy(alpha = 0.42f),
                bottomLeftGlow = Color(0xFF3D231C).copy(alpha = 0.32f),
                outerBorder = Color(0xFFEAC2A9).copy(alpha = 0.22f)
            )
            SeedPalette.ULTRAVIOLET -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFF0D0A18), Color(0xFF291B4E), Color(0xFF1B1430), Color(0xFF0B0C12)),
                topRightGlow = Color(0xFF4D2F90).copy(alpha = 0.44f),
                bottomLeftGlow = Color(0xFF312161).copy(alpha = 0.34f),
                outerBorder = Color(0xFFCBB8FF).copy(alpha = 0.22f)
            )
            SeedPalette.MONOCHROME -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFF0D0F14), Color(0xFF222732), Color(0xFF171B24), Color(0xFF0A0B0E)),
                topRightGlow = Color(0xFF3E4657).copy(alpha = 0.42f),
                bottomLeftGlow = Color(0xFF262B38).copy(alpha = 0.32f),
                outerBorder = Color.White.copy(alpha = 0.18f)
            )
        }
    } else {
        when (palette) {
            SeedPalette.VERMILION -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFFFFEFE9), Color(0xFFFFD8C8), Color(0xFFFFE6DC), Color(0xFFFFF5F0)),
                topRightGlow = Color(0xFFFFBDA6).copy(alpha = 0.42f),
                bottomLeftGlow = Color(0xFFFFD7C9).copy(alpha = 0.36f),
                outerBorder = Color.White.copy(alpha = 0.78f)
            )
            SeedPalette.BOTANICAL -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFFDEF5E9), Color(0xFFBFE7D1), Color(0xFFD9F1E4), Color(0xFFF1FBF5)),
                topRightGlow = Color(0xFF9AD6B6).copy(alpha = 0.38f),
                bottomLeftGlow = Color(0xFFCCEADC).copy(alpha = 0.42f),
                outerBorder = Color.White.copy(alpha = 0.78f)
            )
            SeedPalette.COBALT -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFFE0EDFF), Color(0xFFC3D8FF), Color(0xFFDCE8FF), Color(0xFFF2F6FF)),
                topRightGlow = Color(0xFFA2C1FF).copy(alpha = 0.38f),
                bottomLeftGlow = Color(0xFFCFE0FF).copy(alpha = 0.42f),
                outerBorder = Color.White.copy(alpha = 0.78f)
            )
            SeedPalette.TERRACOTTA -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFFF9E8DB), Color(0xFFECC8B0), Color(0xFFF4DAC8), Color(0xFFFBF4EE)),
                topRightGlow = Color(0xFFE3AE8E).copy(alpha = 0.38f),
                bottomLeftGlow = Color(0xFFF2D4BE).copy(alpha = 0.42f),
                outerBorder = Color.White.copy(alpha = 0.78f)
            )
            SeedPalette.ULTRAVIOLET -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFFEDE4FF), Color(0xFFD5C5FF), Color(0xFFE6DCFF), Color(0xFFF6F2FF)),
                topRightGlow = Color(0xFFC1AAFF).copy(alpha = 0.38f),
                bottomLeftGlow = Color(0xFFDFD2FF).copy(alpha = 0.42f),
                outerBorder = Color.White.copy(alpha = 0.78f)
            )
            SeedPalette.MONOCHROME -> WrappedPosterGradient(
                diagonal = listOf(Color(0xFFF8F9FB), Color(0xFFDDE2E9), Color(0xFFEAECEF), Color(0xFFF3F5F8)),
                topRightGlow = Color(0xFFC8D0DC).copy(alpha = 0.38f),
                bottomLeftGlow = Color(0xFFE1E5EC).copy(alpha = 0.44f),
                outerBorder = Color.White.copy(alpha = 0.82f)
            )
        }
    }
}

fun posterGlassColor(scheme: ColorScheme, isDark: Boolean, highContrast: Boolean): Color = when {
    highContrast -> scheme.surfaceContainerLow
    isDark -> Color(0xFF121418).copy(alpha = 0.52f)
    else -> Color.White.copy(alpha = 0.66f)
}

fun posterGlassBorder(scheme: ColorScheme, isDark: Boolean, highContrast: Boolean): BorderStroke = BorderStroke(
    width = if (highContrast) 1.5.dp else 0.85.dp,
    color = when {
        highContrast -> scheme.outline
        isDark -> Color.White.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.84f)
    }
)

private fun Modifier.wrappedPosterBackground(
    gradient: WrappedPosterGradient,
    highContrast: Boolean
): Modifier = this.drawWithCache {
    val baseBrush = Brush.linearGradient(
        colors = gradient.diagonal,
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )
    val maxDim = size.maxDimension
    val topRightBrush = if (!highContrast) {
        Brush.radialGradient(
            colors = listOf(gradient.topRightGlow, Color.Transparent),
            center = Offset(size.width * 0.80f, size.height * 0.16f),
            radius = maxDim * 0.78f
        )
    } else null
    val bottomLeftBrush = if (!highContrast) {
        Brush.radialGradient(
            colors = listOf(gradient.bottomLeftGlow, Color.Transparent),
            center = Offset(size.width * 0.14f, size.height * 0.86f),
            radius = maxDim * 0.64f
        )
    } else null

    onDrawBehind {
        drawRect(brush = baseBrush)
        if (topRightBrush != null) drawRect(brush = topRightBrush)
        if (bottomLeftBrush != null) drawRect(brush = bottomLeftBrush)
    }
}

/**
 * Distinct rich full-card morphing gradient meshes for all 7 animated Wrapped story slides.
 */
internal data class StorySlideBackdrop(
    val base: List<Color>,
    val primaryGlow: Color,
    val primaryGlowCenter: Offset,
    val secondaryGlow: Color,
    val secondaryGlowCenter: Offset,
    val tertiaryGlow: Color,
    val tertiaryGlowCenter: Offset,
    val accentColor: Color
)

internal fun storySlideBackdrop(
    slideIndex: Int,
    activePalette: SeedPalette,
    highContrast: Boolean,
    scheme: ColorScheme
): StorySlideBackdrop {
    if (highContrast) {
        return StorySlideBackdrop(
            base = listOf(scheme.surface, scheme.surfaceContainer),
            primaryGlow = Color.Transparent,
            primaryGlowCenter = Offset(0.5f, 0.2f),
            secondaryGlow = Color.Transparent,
            secondaryGlowCenter = Offset(0.5f, 0.8f),
            tertiaryGlow = Color.Transparent,
            tertiaryGlowCenter = Offset(0.5f, 0.5f),
            accentColor = scheme.primary
        )
    }
    return when (slideIndex) {
        // 0: The Opener — active theme palette rich warm/dark mesh
        0 -> when (activePalette) {
            SeedPalette.BOTANICAL -> StorySlideBackdrop(
                base = listOf(Color(0xFF173D2B), Color(0xFF0C261B), Color(0xFF06130D)),
                primaryGlow = Color(0xFF349968).copy(alpha = 0.58f),
                primaryGlowCenter = Offset(0.24f, 0.22f),
                secondaryGlow = Color(0xFF1E634C).copy(alpha = 0.44f),
                secondaryGlowCenter = Offset(0.84f, 0.78f),
                tertiaryGlow = Color(0xFF7AD9A3).copy(alpha = 0.20f),
                tertiaryGlowCenter = Offset(0.76f, 0.24f),
                accentColor = Color(0xFF8EF0BA)
            )
            SeedPalette.COBALT -> StorySlideBackdrop(
                base = listOf(Color(0xFF1A3163), Color(0xFF0E1D40), Color(0xFF060C1C)),
                primaryGlow = Color(0xFF356BD6).copy(alpha = 0.58f),
                primaryGlowCenter = Offset(0.24f, 0.22f),
                secondaryGlow = Color(0xFF21428F).copy(alpha = 0.46f),
                secondaryGlowCenter = Offset(0.84f, 0.78f),
                tertiaryGlow = Color(0xFF6BA6FF).copy(alpha = 0.22f),
                tertiaryGlowCenter = Offset(0.76f, 0.24f),
                accentColor = Color(0xFF82B8FF)
            )
            SeedPalette.ULTRAVIOLET -> StorySlideBackdrop(
                base = listOf(Color(0xFF2E1E5E), Color(0xFF1A1138), Color(0xFF090616)),
                primaryGlow = Color(0xFF7045D6).copy(alpha = 0.58f),
                primaryGlowCenter = Offset(0.24f, 0.22f),
                secondaryGlow = Color(0xFF422785).copy(alpha = 0.46f),
                secondaryGlowCenter = Offset(0.84f, 0.78f),
                tertiaryGlow = Color(0xFFB58CFF).copy(alpha = 0.22f),
                tertiaryGlowCenter = Offset(0.78f, 0.26f),
                accentColor = Color(0xFFCBB2FF)
            )
            SeedPalette.MONOCHROME -> StorySlideBackdrop(
                base = listOf(Color(0xFF2B303B), Color(0xFF171A21), Color(0xFF0A0C10)),
                primaryGlow = Color(0xFF5E687D).copy(alpha = 0.50f),
                primaryGlowCenter = Offset(0.24f, 0.22f),
                secondaryGlow = Color(0xFF373D4D).copy(alpha = 0.40f),
                secondaryGlowCenter = Offset(0.84f, 0.78f),
                tertiaryGlow = Color(0xFF9EA8BC).copy(alpha = 0.16f),
                tertiaryGlowCenter = Offset(0.78f, 0.26f),
                accentColor = Color(0xFFE6EAF2)
            )
            SeedPalette.TERRACOTTA -> StorySlideBackdrop(
                base = listOf(Color(0xFF592A18), Color(0xFF33160C), Color(0xFF140804)),
                primaryGlow = Color(0xFFB8542C).copy(alpha = 0.60f),
                primaryGlowCenter = Offset(0.24f, 0.22f),
                secondaryGlow = Color(0xFF753016).copy(alpha = 0.46f),
                secondaryGlowCenter = Offset(0.84f, 0.78f),
                tertiaryGlow = Color(0xFFF5A375).copy(alpha = 0.20f),
                tertiaryGlowCenter = Offset(0.78f, 0.28f),
                accentColor = Color(0xFFFFBFA0)
            )
            SeedPalette.VERMILION -> StorySlideBackdrop(
                base = listOf(Color(0xFF612412), Color(0xFF381209), Color(0xFF140603)),
                primaryGlow = Color(0xFFBD471F).copy(alpha = 0.62f),
                primaryGlowCenter = Offset(0.24f, 0.22f),
                secondaryGlow = Color(0xFF822910).copy(alpha = 0.48f),
                secondaryGlowCenter = Offset(0.84f, 0.78f),
                tertiaryGlow = Color(0xFFFF9268).copy(alpha = 0.22f),
                tertiaryGlowCenter = Offset(0.78f, 0.28f),
                accentColor = Color(0xFFFFB296)
            )
        }
        // 1: The Big Number — vivid Botanical emerald forest mesh
        1 -> StorySlideBackdrop(
            base = listOf(Color(0xFF082618), Color(0xFF0E4229), Color(0xFF05180F)),
            primaryGlow = Color(0xFF24995E).copy(alpha = 0.64f),
            primaryGlowCenter = Offset(0.78f, 0.22f),
            secondaryGlow = Color(0xFF136342).copy(alpha = 0.46f),
            secondaryGlowCenter = Offset(0.16f, 0.84f),
            tertiaryGlow = Color(0xFF5CF0A6).copy(alpha = 0.20f),
            tertiaryGlowCenter = Offset(0.22f, 0.30f),
            accentColor = Color(0xFF8BF5B8)
        )
        // 2: Unstoppable Power Day — electric Cobalt royal-blue mesh
        2 -> StorySlideBackdrop(
            base = listOf(Color(0xFF112C63), Color(0xFF0C1D47), Color(0xFF050B1F)),
            primaryGlow = Color(0xFF2E66D4).copy(alpha = 0.66f),
            primaryGlowCenter = Offset(0.24f, 0.18f),
            secondaryGlow = Color(0xFF1E3E94).copy(alpha = 0.48f),
            secondaryGlowCenter = Offset(0.86f, 0.82f),
            tertiaryGlow = Color(0xFF66B2FF).copy(alpha = 0.24f),
            tertiaryGlowCenter = Offset(0.78f, 0.30f),
            accentColor = Color(0xFF70B2FF)
        )
        // 3: Habit Archetype / Persona — lush Velvet Magenta-Indigo mesh
        3 -> StorySlideBackdrop(
            base = listOf(Color(0xFF2D1247), Color(0xFF1A0F3B), Color(0xFF0B061C)),
            primaryGlow = Color(0xFF9C2E99).copy(alpha = 0.56f),
            primaryGlowCenter = Offset(0.22f, 0.24f),
            secondaryGlow = Color(0xFF472BB8).copy(alpha = 0.54f),
            secondaryGlowCenter = Offset(0.82f, 0.78f),
            tertiaryGlow = Color(0xFFFF7EC3).copy(alpha = 0.22f),
            tertiaryGlowCenter = Offset(0.74f, 0.22f),
            accentColor = Color(0xFFFFA8DE)
        )
        // 4: #1 Obsession (MVP Habit) — deep Ultraviolet amethyst mesh
        4 -> StorySlideBackdrop(
            base = listOf(Color(0xFF23154A), Color(0xFF150C33), Color(0xFF080517)),
            primaryGlow = Color(0xFF693ED6).copy(alpha = 0.62f),
            primaryGlowCenter = Offset(0.76f, 0.22f),
            secondaryGlow = Color(0xFF3D258C).copy(alpha = 0.46f),
            secondaryGlowCenter = Offset(0.18f, 0.84f),
            tertiaryGlow = Color(0xFFA782FF).copy(alpha = 0.24f),
            tertiaryGlowCenter = Offset(0.28f, 0.28f),
            accentColor = Color(0xFFCBB2FF)
        )
        // 5: Streaks, Coins & Comebacks — warm Amber-Crimson obsidian mesh
        5 -> StorySlideBackdrop(
            base = listOf(Color(0xFF33180A), Color(0xFF210F14), Color(0xFF0D080B)),
            primaryGlow = Color(0xFFD96E1E).copy(alpha = 0.56f),
            primaryGlowCenter = Offset(0.78f, 0.22f),
            secondaryGlow = Color(0xFF8C2538).copy(alpha = 0.44f),
            secondaryGlowCenter = Offset(0.18f, 0.80f),
            tertiaryGlow = Color(0xFFFFC95C).copy(alpha = 0.22f),
            tertiaryGlowCenter = Offset(0.28f, 0.26f),
            accentColor = Color(0xFFFFCE6B)
        )
        // 6: Full Heatmap Poster — warm Terracotta-Slate mesh
        else -> StorySlideBackdrop(
            base = listOf(Color(0xFF2E1711), Color(0xFF1A1012), Color(0xFF0A090C)),
            primaryGlow = Color(0xFFA64B2C).copy(alpha = 0.56f),
            primaryGlowCenter = Offset(0.24f, 0.22f),
            secondaryGlow = Color(0xFF4F2520).copy(alpha = 0.44f),
            secondaryGlowCenter = Offset(0.84f, 0.82f),
            tertiaryGlow = Color(0xFFFFA580).copy(alpha = 0.18f),
            tertiaryGlowCenter = Offset(0.76f, 0.30f),
            accentColor = Color(0xFFFFBFA6)
        )
    }
}

/**
 * GPU-only drifting, morphing 3-blob ambient mesh background with subtle floating square silhouettes.
 * Pre-compiles every gradient shader once inside [drawWithCache] and only translates/scales them
 * via [withTransform] — zero shader or object allocations per frame at 60/120fps.
 */
internal fun Modifier.animatedMeshBackground(
    backdrop: StorySlideBackdrop,
    highContrast: Boolean,
    phaseProvider: () -> Float
): Modifier = this.clipToBounds().drawWithCache {
    val baseBrush = Brush.linearGradient(
        colors = backdrop.base,
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )
    val maxDim = size.maxDimension
    val primaryRadius = maxDim * 0.68f
    val secondaryRadius = maxDim * 0.60f
    val tertiaryRadius = maxDim * 0.50f
    val primaryBrush = Brush.radialGradient(
        colors = listOf(backdrop.primaryGlow, Color.Transparent),
        center = Offset.Zero,
        radius = primaryRadius
    )
    val secondaryBrush = Brush.radialGradient(
        colors = listOf(backdrop.secondaryGlow, Color.Transparent),
        center = Offset.Zero,
        radius = secondaryRadius
    )
    val tertiaryBrush = Brush.radialGradient(
        colors = listOf(backdrop.tertiaryGlow, Color.Transparent),
        center = Offset.Zero,
        radius = tertiaryRadius
    )
    val sqColor = Color.White.copy(alpha = 0.032f)
    val sqBaseSize = size.width * 0.085f
    val sqSizes = FloatArray(5) { i -> sqBaseSize * (0.55f + (i % 3) * 0.26f) }
    val sqRadii = Array(5) { i -> CornerRadius(sqSizes[i] * 0.24f, sqSizes[i] * 0.24f) }
    val sqBaseX = FloatArray(5) { i -> (i * 0.23f + 0.10f) % 0.90f }
    val sqBaseY = FloatArray(5) { i -> (i * 0.19f + 0.14f) % 0.85f }

    onDrawBehind {
        drawRect(brush = baseBrush)
        if (!highContrast) {
            val phase = phaseProvider()
            val px1 = size.width * (backdrop.primaryGlowCenter.x + sin(phase) * 0.11f)
            val py1 = size.height * (backdrop.primaryGlowCenter.y + cos(phase * 0.8f) * 0.08f)
            val s1 = 1f + sin(phase * 0.7f) * 0.08f
            withTransform({
                translate(px1, py1)
                scale(s1, s1, Offset.Zero)
            }) {
                drawCircle(brush = primaryBrush, radius = primaryRadius, center = Offset.Zero)
            }

            val px2 = size.width * (backdrop.secondaryGlowCenter.x + cos(phase * 0.9f + 1.4f) * 0.10f)
            val py2 = size.height * (backdrop.secondaryGlowCenter.y + sin(phase * 0.7f + 0.8f) * 0.09f)
            val s2 = 1f + cos(phase * 0.6f) * 0.08f
            withTransform({
                translate(px2, py2)
                scale(s2, s2, Offset.Zero)
            }) {
                drawCircle(brush = secondaryBrush, radius = secondaryRadius, center = Offset.Zero)
            }

            val px3 = size.width * (backdrop.tertiaryGlowCenter.x + sin(phase * 0.6f + 2.6f) * 0.12f)
            val py3 = size.height * (backdrop.tertiaryGlowCenter.y + cos(phase * 1.1f + 1.9f) * 0.10f)
            withTransform({
                translate(px3, py3)
            }) {
                drawCircle(brush = tertiaryBrush, radius = tertiaryRadius, center = Offset.Zero)
            }

            for (i in 0..4) {
                val fx = size.width * (sqBaseX[i] + sin(phase * 0.55f + i * 1.3f) * 0.03f)
                val fy = size.height * (sqBaseY[i] + cos(phase * 0.48f + i * 1.7f) * 0.03f)
                val s = sqSizes[i]
                drawRoundRect(
                    color = sqColor,
                    topLeft = Offset(fx, fy),
                    size = Size(s, s),
                    cornerRadius = sqRadii[i]
                )
            }
        }
    }
}

/**
 * Fixed Monochrome Dark HabitGrid 4×4 launcher mark (zero theme tinting or dynamic colorFilter).
 */
@Composable
fun HabitGridMiniMark(
    @Suppress("UNUSED_PARAMETER") tileColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") emptyColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") glowColor: Color = Color.Unspecified,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val corner = (size.value * 0.24f).dp
    Image(
        painter = painterResource(id = R.drawable.ic_brand_mark),
        contentDescription = "HabitGrid logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(corner))
    )
}

@Composable
fun HabitGridWatermark(
    scheme: ColorScheme,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HabitGridMiniMark(size = 20.dp)
        Text(
            text = "HabitGrid",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 0.3.sp,
            color = scheme.onSurface.copy(alpha = 0.68f),
            maxLines = 1
        )
    }
}

/**
 * Combined contribution heatmap canvas adapting seamlessly to Month calendar rows or full-Year columns,
 * honoring normal intensity levels, revived coin days, and exception/paused rest days.
 */
@Composable
fun WrappedContributionGridCanvas(
    columnsOrRows: List<List<WrappedHeatmapCell>>,
    isMonthCalendarGrid: Boolean,
    scheme: ColorScheme,
    isDark: Boolean,
    highContrast: Boolean,
    modifier: Modifier = Modifier,
    revealProgress: Float = 1f
) {
    val ramp = remember(scheme, isDark, highContrast) { wrappedHeatmapRamp(scheme, isDark, highContrast) }
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val exceptionColor = if (highContrast) scheme.tertiary else scheme.tertiary.copy(alpha = if (isDark) 0.55f else 0.48f)
    val pausedColor = scheme.outlineVariant.copy(alpha = if (highContrast) 0.85f else 0.45f)

    Canvas(modifier = modifier) {
        if (columnsOrRows.isEmpty()) return@Canvas
        val clamped = revealProgress.coerceIn(0f, 1f)
        if (isMonthCalendarGrid) {
            val rows = columnsOrRows.size
            val cols = 7
            val maxDiag = (rows + cols - 2).coerceAtLeast(1).toFloat()
            val gap = 4.dp.toPx()
            val cellW = (size.width - gap * (cols - 1)) / cols
            val cellH = (size.height - gap * (rows - 1)) / rows
            val cell = minOf(cellW, cellH).coerceAtLeast(2f)
            val totalW = cell * cols + gap * (cols - 1)
            val totalH = cell * rows + gap * (rows - 1)
            val startX = (size.width - totalW) / 2f
            val startY = (size.height - totalH) / 2f
            val radius = CornerRadius(cell * 0.28f, cell * 0.28f)
            columnsOrRows.forEachIndexed { r, rowCells ->
                rowCells.forEachIndexed { c, tile ->
                    if (!tile.isInPeriod) return@forEachIndexed
                    val waveDelay = ((r + c).toFloat() / maxDiag) * 0.65f
                    val cellAlpha = if (clamped >= 0.999f) 1f else ((clamped - waveDelay) / 0.35f).coerceIn(0f, 1f)
                    if (cellAlpha <= 0.01f) return@forEachIndexed
                    val baseColor = when {
                        tile.isRevived -> coinTokens.revivedTileFill
                        tile.isException -> exceptionColor
                        tile.isPaused -> pausedColor
                        else -> ramp[tile.intensity.coerceIn(0, 4)]
                    }
                    val drawCell = cell * (0.45f + 0.55f * cellAlpha)
                    val offset = (cell - drawCell) / 2f
                    drawRoundRect(
                        color = baseColor.copy(alpha = baseColor.alpha * cellAlpha),
                        topLeft = Offset(startX + c * (cell + gap) + offset, startY + r * (cell + gap) + offset),
                        size = Size(drawCell, drawCell),
                        cornerRadius = radius
                    )
                }
            }
        } else {
            val cols = columnsOrRows.size
            val rows = 7
            val maxDiag = (cols + rows - 2).coerceAtLeast(1).toFloat()
            val gap = (size.width / (cols * 4.2f)).coerceIn(1.2f, 3.2f)
            val cellW = (size.width - gap * (cols - 1)) / cols
            val cellH = (size.height - gap * (rows - 1)) / rows
            val cell = minOf(cellW, cellH).coerceAtLeast(1.5f)
            val totalW = cell * cols + gap * (cols - 1)
            val totalH = cell * rows + gap * (rows - 1)
            val startX = (size.width - totalW) / 2f
            val startY = (size.height - totalH) / 2f
            val radius = CornerRadius(cell * 0.26f, cell * 0.26f)
            columnsOrRows.forEachIndexed { c, colCells ->
                colCells.forEachIndexed { r, tile ->
                    if (!tile.isInPeriod) return@forEachIndexed
                    val waveDelay = ((c + r).toFloat() / maxDiag) * 0.68f
                    val cellAlpha = if (clamped >= 0.999f) 1f else ((clamped - waveDelay) / 0.32f).coerceIn(0f, 1f)
                    if (cellAlpha <= 0.01f) return@forEachIndexed
                    val baseColor = when {
                        tile.isRevived -> coinTokens.revivedTileFill
                        tile.isException -> exceptionColor
                        tile.isPaused -> pausedColor
                        else -> ramp[tile.intensity.coerceIn(0, 4)]
                    }
                    val drawCell = cell * (0.4f + 0.6f * cellAlpha)
                    val offset = (cell - drawCell) / 2f
                    drawRoundRect(
                        color = baseColor.copy(alpha = baseColor.alpha * cellAlpha),
                        topLeft = Offset(startX + c * (cell + gap) + offset, startY + r * (cell + gap) + offset),
                        size = Size(drawCell, drawCell),
                        cornerRadius = radius
                    )
                }
            }
        }
    }
}

@Composable
fun MiniHabitHeatmapCanvas(
    cells: List<WrappedHeatmapCell>,
    columns: Int,
    accent: Color,
    scheme: ColorScheme,
    isDark: Boolean,
    highContrast: Boolean,
    modifier: Modifier = Modifier,
    revealProgress: Float = 1f
) {
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val emptyColor = if (highContrast) scheme.surfaceContainerHighest else scheme.onSurface.copy(alpha = if (isDark) 0.13f else 0.09f)
    val exceptionColor = scheme.tertiary.copy(alpha = 0.50f)
    val rows = ((cells.size + columns - 1) / columns).coerceAtLeast(1)
    Canvas(modifier = modifier) {
        val gap = 4.dp.toPx()
        val cellW = (size.width - gap * (columns - 1)) / columns
        val cellH = (size.height - gap * (rows - 1)) / rows
        val cell = minOf(cellW, cellH).coerceAtLeast(2f)
        val totalW = cell * columns + gap * (columns - 1)
        val totalH = cell * rows + gap * (rows - 1)
        val ox = (size.width - totalW) / 2f
        val oy = (size.height - totalH) / 2f
        val radius = CornerRadius(cell * 0.28f, cell * 0.28f)
        val clamped = revealProgress.coerceIn(0f, 1f)
        val count = cells.size.coerceAtLeast(1).toFloat()
        cells.forEachIndexed { idx, tile ->
            val r = idx / columns
            val c = idx % columns
            val delay = (idx.toFloat() / count) * 0.72f
            val p = if (clamped >= 0.999f) 1f else ((clamped - delay) / 0.28f).coerceIn(0f, 1f)
            if (p <= 0.01f) return@forEachIndexed
            val baseColor = when {
                tile.isRevived -> coinTokens.revivedTileFill
                tile.isException -> exceptionColor
                tile.isPaused -> scheme.outlineVariant.copy(alpha = 0.45f)
                tile.intensity <= 0 -> emptyColor
                tile.intensity == 1 -> lerp(emptyColor, accent, 0.32f)
                tile.intensity == 2 -> lerp(emptyColor, accent, 0.55f)
                tile.intensity == 3 -> lerp(emptyColor, accent, 0.78f)
                else -> accent
            }
            val drawCell = cell * (0.45f + 0.55f * p)
            val inset = (cell - drawCell) / 2f
            drawRoundRect(
                color = baseColor.copy(alpha = baseColor.alpha * p),
                topLeft = Offset(ox + c * (cell + gap) + inset, oy + r * (cell + gap) + inset),
                size = Size(drawCell, drawCell),
                cornerRadius = radius
            )
        }
    }
}

/**
 * Crisp 9:16 Summary Shareable Poster combining all highlights + mini heatmap + HabitGrid watermark.
 * Renders cleanly in any of the 6 SeedPalettes × Light/Dark modes for live preview and PNG export.
 */
@Composable
fun WrappedSummaryPosterCard(
    summary: WrappedSummary,
    palette: SeedPalette,
    isDark: Boolean,
    highContrast: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = remember(palette, isDark, highContrast) { resolveWrappedScheme(palette, isDark, highContrast) }
    val posterGradient = remember(palette, isDark, highContrast, scheme) {
        wrappedPosterGradient(palette, isDark, highContrast, scheme)
    }
    val glassBg = remember(scheme, isDark, highContrast) { posterGlassColor(scheme, isDark, highContrast) }
    val glassBorder = remember(scheme, isDark, highContrast) { posterGlassBorder(scheme, isDark, highContrast) }
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val intFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    val completionsStr = remember(summary.totalCompletions) { intFmt.format(summary.totalCompletions) }
    val bigNumberSp = when {
        completionsStr.length >= 6 -> 38.sp
        completionsStr.length >= 5 -> 44.sp
        else -> 52.sp
    }
    val cardShape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .aspectRatio(9f / 16f)
            .clip(cardShape)
            .wrappedPosterBackground(
                gradient = posterGradient,
                highContrast = highContrast
            )
            .border(
                width = if (highContrast) 1.5.dp else 0.85.dp,
                color = posterGradient.outerBorder,
                shape = cardShape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top period label + bold headline (matches reference screen 04)
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = summary.periodShortLabel.uppercase(Locale.getDefault()),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    color = scheme.onSurface.copy(alpha = if (highContrast) 0.90f else 0.62f),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = summary.title,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 25.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.7).sp,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Giant Completions Hero + Mini Heatmap Poster
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = glassBg,
                    border = glassBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = completionsStr,
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = bigNumberSp,
                                lineHeight = bigNumberSp,
                                letterSpacing = (-1.6).sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                color = scheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "habits completed",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        if (summary.overallConsistencyPercent != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${summary.overallConsistencyPercent}%",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 24.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Consistency",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Heatmap snapshot strip
                if (summary.heatmapColumns.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = glassBg,
                        border = glassBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WrappedContributionGridCanvas(
                            columnsOrRows = summary.heatmapColumns,
                            isMonthCalendarGrid = summary.isMonthCalendarGrid,
                            scheme = scheme,
                            isDark = isDark,
                            highContrast = highContrast,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (summary.isMonthCalendarGrid) 96.dp else 68.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                // 2x2 Key Highlights grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterStatTile(
                        label = "Top Habit",
                        value = summary.topHabit?.habit?.name ?: "—",
                        accent = scheme.primary,
                        scheme = scheme,
                        bg = glassBg,
                        border = glassBorder,
                        modifier = Modifier.weight(1f)
                    )
                    PosterStatTile(
                        label = "Best Streak",
                        value = if (summary.bestStreakDays > 0) "${summary.bestStreakDays}d" else "—",
                        accent = scheme.primary,
                        scheme = scheme,
                        bg = glassBg,
                        border = glassBorder,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterStatTile(
                        label = "Active Days",
                        value = "${summary.totalActiveDays}",
                        accent = scheme.onSurface,
                        scheme = scheme,
                        bg = glassBg,
                        border = glassBorder,
                        modifier = Modifier.weight(1f)
                    )
                    PosterStatTile(
                        label = if (summary.mostProductiveDayLabel != null) "Power Day" else "Revive Coins",
                        value = summary.mostProductiveDayLabel?.take(3) ?: "${summary.reviveCoinsEarned} earned",
                        accent = if (summary.mostProductiveDayLabel != null) scheme.onSurface else coinTokens.accent,
                        scheme = scheme,
                        bg = glassBg,
                        border = glassBorder,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Optional top custom-unit volume pill
                summary.volumeHighlights.firstOrNull()?.let { vol ->
                    Surface(
                        shape = CircleShape,
                        color = if (highContrast) scheme.surfaceContainerLow
                        else if (isDark) scheme.primary.copy(alpha = 0.22f)
                        else scheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(
                            width = if (highContrast) 1.2.dp else 0.85.dp,
                            color = if (highContrast) scheme.outline
                            else if (isDark) scheme.primary.copy(alpha = 0.35f)
                            else scheme.primary.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "${vol.formattedValue} · ${vol.habitName}",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (highContrast) scheme.onSurface else scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Bottom subtle watermark
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HabitGridWatermark(scheme = scheme, isDark = isDark)
                Text(
                    text = summary.periodShortLabel,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = scheme.onSurface.copy(alpha = 0.50f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PosterStatTile(
    label: String,
    value: String,
    accent: Color,
    scheme: ColorScheme,
    bg: Color,
    border: BorderStroke,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = border,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Crisp 9:16 Shareable Milestone Card for major streak milestones (30, 60, 90, 100, 365 days).
 */
@Composable
fun MilestonePosterCard(
    data: MilestoneCardData,
    palette: SeedPalette,
    isDark: Boolean,
    highContrast: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = remember(palette, isDark, highContrast) { resolveWrappedScheme(palette, isDark, highContrast) }
    val posterGradient = remember(palette, isDark, highContrast, scheme) {
        wrappedPosterGradient(palette, isDark, highContrast, scheme)
    }
    val glassBg = remember(scheme, isDark, highContrast) { posterGlassColor(scheme, isDark, highContrast) }
    val glassBorder = remember(scheme, isDark, highContrast) { posterGlassBorder(scheme, isDark, highContrast) }
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val cardShape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .aspectRatio(9f / 16f)
            .clip(cardShape)
            .wrappedPosterBackground(
                gradient = posterGradient,
                highContrast = highContrast
            )
            .border(
                width = if (highContrast) 1.5.dp else 0.85.dp,
                color = posterGradient.outerBorder,
                shape = cardShape
            )
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = coinTokens.container,
                border = BorderStroke(if (highContrast) 1.dp else 0.75.dp, coinTokens.accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = coinTokens.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "STREAK MILESTONE",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp,
                        color = coinTokens.onContainer,
                        maxLines = 1
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = CircleShape,
                    color = glassBg,
                    border = glassBorder,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = IconRegistry.iconFor(data.habit.iconKey),
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "${data.milestoneDays}",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 72.sp,
                    lineHeight = 72.sp,
                    letterSpacing = (-2.6).sp,
                    color = scheme.primary,
                    maxLines = 1
                )
                Text(
                    text = "days unbroken",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = data.habit.name,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = data.title,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = glassBg,
                    border = glassBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        MiniHabitHeatmapCanvas(
                            cells = data.miniGridCells,
                            columns = 10,
                            accent = scheme.primary,
                            scheme = scheme,
                            isDark = isDark,
                            highContrast = highContrast,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = data.consistencyPercent?.let { "$it%" } ?: "—",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp,
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = "Consistency",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 10.sp,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${data.totalCompletions}",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp,
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = "Total Logs",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 10.sp,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HabitGridWatermark(scheme = scheme, isDark = isDark)
                Text(
                    text = data.achievedOn.format(milestoneDateFormatter),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = scheme.onSurface.copy(alpha = 0.52f),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Compact horizontal picker letting users choose any of the 6 color themes + Light / Dark
 * directly on the share card before exporting a PNG. All touch targets ≥ 48.dp.
 */
@Composable
fun ShareThemePickerRow(
    selectedPalette: SeedPalette,
    isDark: Boolean,
    onSelectPalette: (SeedPalette) -> Unit,
    onToggleDark: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Light / Dark quick pill toggle
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f),
            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.24f)),
            onClick = { onToggleDark(!isDark) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .testTag("wrapped_share_toggle_dark")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = if (isDark) "Switch card to light mode" else "Switch card to dark mode",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isDark) "Dark" else "Light",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }

        // All 6 SeedPalette theme swatches
        SeedPalette.entries.forEach { palette ->
            val selected = palette == selectedPalette
            val swatch = HabitPalettes.seedSwatch(palette)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelectPalette(palette) }
                    .testTag("wrapped_theme_${palette.key}")
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}
