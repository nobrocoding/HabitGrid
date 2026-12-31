package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.local.SeedPalette
import com.example.data.local.ThemeMode

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

val LocalHighContrast = staticCompositionLocalOf { false }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

val HabitGridShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun Typography.withHighContrast(): Typography = copy(
    titleMedium = titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = titleSmall.copy(fontWeight = FontWeight.Bold),
    bodyLarge = bodyLarge.copy(fontWeight = FontWeight.Medium),
    bodyMedium = bodyMedium.copy(fontWeight = FontWeight.Medium),
    bodySmall = bodySmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = labelLarge.copy(fontWeight = FontWeight.Bold),
    labelMedium = labelMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = labelSmall.copy(fontWeight = FontWeight.SemiBold)
)

@Composable
private fun Color.animatedThemeColor(): Color {
    val animated by animateColorAsState(
        targetValue = this,
        animationSpec = tween(durationMillis = 240),
        label = "theme_color"
    )
    return animated
}

@Composable
private fun ColorScheme.animateChanges(): ColorScheme = copy(
    primary = primary.animatedThemeColor(),
    onPrimary = onPrimary.animatedThemeColor(),
    primaryContainer = primaryContainer.animatedThemeColor(),
    onPrimaryContainer = onPrimaryContainer.animatedThemeColor(),
    secondary = secondary.animatedThemeColor(),
    onSecondary = onSecondary.animatedThemeColor(),
    secondaryContainer = secondaryContainer.animatedThemeColor(),
    onSecondaryContainer = onSecondaryContainer.animatedThemeColor(),
    tertiary = tertiary.animatedThemeColor(),
    onTertiary = onTertiary.animatedThemeColor(),
    tertiaryContainer = tertiaryContainer.animatedThemeColor(),
    onTertiaryContainer = onTertiaryContainer.animatedThemeColor(),
    background = background.animatedThemeColor(),
    onBackground = onBackground.animatedThemeColor(),
    surface = surface.animatedThemeColor(),
    onSurface = onSurface.animatedThemeColor(),
    surfaceVariant = surfaceVariant.animatedThemeColor(),
    onSurfaceVariant = onSurfaceVariant.animatedThemeColor(),
    outline = outline.animatedThemeColor(),
    outlineVariant = outlineVariant.animatedThemeColor(),
    surfaceContainerLowest = surfaceContainerLowest.animatedThemeColor(),
    surfaceContainerLow = surfaceContainerLow.animatedThemeColor(),
    surfaceContainer = surfaceContainer.animatedThemeColor(),
    surfaceContainerHigh = surfaceContainerHigh.animatedThemeColor(),
    surfaceContainerHighest = surfaceContainerHighest.animatedThemeColor()
)

@Composable
fun HabitGridTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    seedPalette: SeedPalette = SeedPalette.BOTANICAL,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val targetScheme = when {
        highContrast -> if (darkTheme) {
            HabitPalettes.darkScheme(seedPalette, highContrast = true)
        } else {
            HabitPalettes.lightScheme(seedPalette, highContrast = true)
        }
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> HabitPalettes.darkScheme(seedPalette, highContrast = false)
        else -> HabitPalettes.lightScheme(seedPalette, highContrast = false)
    }

    val animatedScheme = targetScheme.animateChanges()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val activeTypography = remember(highContrast) {
        if (highContrast) Typography.withHighContrast() else Typography
    }

    CompositionLocalProvider(
        LocalHighContrast provides highContrast,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = activeTypography,
            shapes = HabitGridShapes,
            content = content
        )
    }
}
