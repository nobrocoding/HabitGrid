package com.example.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Centralized Material 3 Expressive spring physics for HabitGrid.
 *
 * - [SpatialSpring] (`0.80f`, `Medium`): screen slides, expanded cards, sheets, list placement.
 * - [BouncySpring] (`0.62f`, `Medium`): check-ins, pill toggles, press rebounds, icon pops.
 * - [SnappySpring] (`0.88f`, `MediumLow`): fast smooth settles without wobble (fades, colors, labels).
 * - [TabSlideSpring] (`0.84f`, `Medium`): opaque horizontal `Habits ↔ Tasks` tab slide.
 */
object MotionTokens {

    const val SPATIAL_DAMPING = 0.80f
    const val BOUNCY_DAMPING = 0.62f
    const val SNAPPY_DAMPING = 0.88f
    const val TAB_SLIDE_DAMPING = 0.84f

    fun <T> spatialSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SPATIAL_DAMPING,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = visibilityThreshold
    )

    fun <T> bouncySpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = BOUNCY_DAMPING,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = visibilityThreshold
    )

    fun <T> snappySpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SNAPPY_DAMPING,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = visibilityThreshold
    )

    val spatialFloat: SpringSpec<Float> = spatialSpring()
    val spatialDp: SpringSpec<Dp> = spatialSpring()
    val spatialIntOffset: SpringSpec<IntOffset> = spatialSpring()
    val spatialIntSize: SpringSpec<IntSize> = spatialSpring()
    val spatialColor: SpringSpec<Color> = spatialSpring()

    val bouncyFloat: SpringSpec<Float> = bouncySpring()
    val bouncyDp: SpringSpec<Dp> = bouncySpring()
    val bouncyIntOffset: SpringSpec<IntOffset> = bouncySpring()
    val bouncyColor: SpringSpec<Color> = bouncySpring()

    val snappyFloat: SpringSpec<Float> = snappySpring()
    val snappyDp: SpringSpec<Dp> = snappySpring()
    val snappyColor: SpringSpec<Color> = snappySpring()

    val tabSlideOffset: SpringSpec<IntOffset> = spring(
        dampingRatio = TAB_SLIDE_DAMPING,
        stiffness = Spring.StiffnessMedium
    )
}

/**
 * Applies tactile Material 3 Expressive press feedback (scale down to [pressedScale] on press,
 * rebound smoothly with [MotionTokens.bouncyFloat] on release) without altering layout bounds.
 */
@Composable
fun Modifier.pressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = MotionTokens.bouncyFloat,
        label = "press_bounce_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
