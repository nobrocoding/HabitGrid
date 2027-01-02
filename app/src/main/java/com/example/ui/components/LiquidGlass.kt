package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.positionInWindow
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme

/**
 * Shared real-time backdrop capture state for floating liquid-glass pills.
 *
 * Attach [Modifier.liquidGlassSource] to the scrollable content layer behind the
 * floating pills; each [LiquidGlassPill] then samples and blurs only the pixels
 * directly beneath its own bounds using GPU-accelerated [BlurEffect] (API 31+)
 * with a clean frosted fallback on older Android versions.
 */
@Stable
class LiquidGlassBackdrop(val recordLayer: GraphicsLayer) {
    var sourcePositionInWindow by mutableStateOf(Offset.Zero)
    var hasRecordedContent by mutableStateOf(false)
    var scrollTick by mutableIntStateOf(0)
    var parentBackdrop: LiquidGlassBackdrop? = null
}

@Composable
fun rememberLiquidGlassBackdrop(): LiquidGlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassBackdrop(layer) }
}

/**
 * Forces sibling frosted pills to resample and re-blur [recordLayer] on every scroll pixel
 * during the draw phase (zero recomposition overhead).
 */
@Composable
fun LiquidGlassBackdrop.bindToScroll(listState: LazyListState) {
    LaunchedEffect(this, listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex * 100_000 + listState.firstVisibleItemScrollOffset
        }.collect {
            scrollTick += 1
            parentBackdrop?.let { it.scrollTick += 1 }
        }
    }
}

@Composable
fun LiquidGlassBackdrop.bindToGridScroll(gridState: LazyGridState) {
    LaunchedEffect(this, gridState) {
        snapshotFlow {
            gridState.firstVisibleItemIndex * 100_000 + gridState.firstVisibleItemScrollOffset
        }.collect {
            scrollTick += 1
            parentBackdrop?.let { it.scrollTick += 1 }
        }
    }
}

@Composable
fun LiquidGlassBackdrop.bindToScrollState(scrollState: androidx.compose.foundation.ScrollState) {
    LaunchedEffect(this, scrollState) {
        snapshotFlow { scrollState.value }.collect {
            scrollTick += 1
            parentBackdrop?.let { it.scrollTick += 1 }
        }
    }
}

fun Modifier.liquidGlassSource(backdrop: LiquidGlassBackdrop): Modifier = this
    .onGloballyPositioned { coords ->
        val pos = coords.positionInWindow()
        if (backdrop.sourcePositionInWindow != pos) {
            backdrop.sourcePositionInWindow = pos
        }
        if (!backdrop.hasRecordedContent) {
            backdrop.hasRecordedContent = true
        }
    }
    .drawWithContent {
        backdrop.recordLayer.record {
            this@drawWithContent.drawContent()
        }
        drawLayer(backdrop.recordLayer)
    }

/**
 * Core translucent liquid-glass surface with true strong GPU backdrop blur (26dp–32dp + saturation
 * boost on API 31+), high-readability frosted tint opacity, automatic opaque fallback on older
 * devices without live blur, luxury specular hairline rim, and soft ambient drop shadow.
 */
@Composable
fun LiquidGlassSurface(
    backdrop: LiquidGlassBackdrop,
    shape: Shape = CircleShape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 28.dp,
    glassAlpha: Float = 1f,
    tintColor: Color? = null,
    surfaceOpacityOverride: Float? = null,
    borderColorOverride: Color? = null,
    shadowElevation: Dp = 10.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val effectiveAlpha = glassAlpha.coerceIn(0f, 1f)
    var pillPosInWindow by remember { mutableStateOf(Offset.Zero) }
    val hasLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Theme-matched frosted base tint (dark surface token blended gently with #181C1A in Dark,
    // crisp porcelain white in Light, warm container tint when caller overrides e.g. Coin pill).
    val baseTint = tintColor ?: when {
        highContrast && isDark -> scheme.surfaceContainerHigh
        highContrast && !isDark -> scheme.surface
        isDark -> lerp(Color(0xFF181C1A), scheme.surfaceContainer, 0.45f)
        else -> Color.White
    }

    // Guaranteed heavy-frosted opacity (zero sharp bleed-through behind pills):
    // - High Contrast: ~0.94 with crisp 1.5.dp border
    // - Older Android (< API 31, no live blur): ~0.92
    // - Dark Mode: ~0.82 (0.78–0.84)
    // - Light Mode: ~0.86 (0.82–0.88)
    val targetOpacity = when {
        highContrast -> surfaceOpacityOverride?.coerceAtLeast(0.92f) ?: 0.94f
        !hasLiveBlur -> surfaceOpacityOverride?.coerceAtLeast(0.90f) ?: 0.92f
        surfaceOpacityOverride != null -> surfaceOpacityOverride.coerceIn(0f, 1f)
        tintColor != null -> tintColor.alpha.coerceIn(0.80f, 0.92f)
        isDark -> 0.82f
        else -> 0.86f
    }
    val fillOpacity = targetOpacity * effectiveAlpha

    val topSpecular = if (highContrast) {
        (borderColorOverride ?: scheme.onSurface).copy(alpha = 0.92f * effectiveAlpha)
    } else if (isDark) {
        (borderColorOverride ?: Color.White).copy(alpha = 0.22f * effectiveAlpha)
    } else {
        (borderColorOverride ?: Color.White).copy(alpha = 0.95f * effectiveAlpha)
    }

    val bottomSpecular = if (highContrast) {
        (borderColorOverride ?: scheme.outline).copy(alpha = 0.92f * effectiveAlpha)
    } else if (isDark) {
        (borderColorOverride ?: Color.White).copy(alpha = 0.08f * effectiveAlpha)
    } else {
        (borderColorOverride ?: scheme.onSurface).copy(alpha = 0.12f * effectiveAlpha)
    }

    val borderStroke = BorderStroke(
        width = if (highContrast) 1.5.dp else 1.dp,
        brush = Brush.verticalGradient(listOf(topSpecular, bottomSpecular))
    )

    val blurPx = with(density) { blurRadius.toPx().coerceAtLeast(1f) }
    val blurEffect: ComposeRenderEffect? = remember(blurPx, effectiveAlpha, hasLiveBlur) {
        if (hasLiveBlur && effectiveAlpha > 0.05f) {
            val blur = android.graphics.RenderEffect.createBlurEffect(
                blurPx,
                blurPx,
                android.graphics.Shader.TileMode.CLAMP
            )
            val saturationMatrix = android.graphics.ColorMatrix().apply {
                setSaturation(1.55f)
            }
            val saturation = android.graphics.RenderEffect.createColorFilterEffect(
                android.graphics.ColorMatrixColorFilter(saturationMatrix)
            )
            android.graphics.RenderEffect.createChainEffect(blur, saturation).asComposeRenderEffect()
        } else {
            null
        }
    }

    val ambientShadowColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.10f)
    val spotShadowColor = if (isDark) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.14f)
    val effectiveShadow = if (highContrast) 1.dp * effectiveAlpha else shadowElevation * effectiveAlpha

    val sheenBrush = remember(isDark, highContrast, effectiveAlpha) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (isDark) 0.10f else 0.36f) * effectiveAlpha),
                Color.Transparent,
                Color.Black.copy(alpha = (if (isDark) 0.08f else 0.03f) * effectiveAlpha)
            )
        )
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                if (pillPosInWindow != pos) {
                    pillPosInWindow = pos
                }
            }
            .then(
                if (effectiveShadow > 0.5.dp) {
                    Modifier.shadow(
                        elevation = effectiveShadow,
                        shape = shape,
                        clip = false,
                        ambientColor = ambientShadowColor,
                        spotColor = spotShadowColor
                    )
                } else Modifier
            )
            .then(
                if (effectiveAlpha > 0.02f) Modifier.clip(shape) else Modifier
            ),
        contentAlignment = contentAlignment
    ) {
        // Real blurred backdrop slice (API 31+ Offscreen GPU blur + saturation boost).
        // Reads backdrop.scrollTick during draw phase so pills re-blur smoothly on every scroll frame.
        if (effectiveAlpha > 0.02f && backdrop.hasRecordedContent && blurEffect != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        this.alpha = effectiveAlpha
                        this.compositingStrategy = CompositingStrategy.Offscreen
                        this.clip = true
                        this.renderEffect = blurEffect
                    }
                    .drawWithContent {
                        // Subscribe to live scroll updates in Draw phase (zero recomposition)
                        @Suppress("UNUSED_VARIABLE")
                        val frameTick = backdrop.scrollTick
                        val dx = backdrop.sourcePositionInWindow.x - pillPosInWindow.x
                        val dy = backdrop.sourcePositionInWindow.y - pillPosInWindow.y
                        drawContext.canvas.save()
                        drawContext.canvas.translate(dx, dy)
                        drawLayer(backdrop.recordLayer)
                        drawContext.canvas.restore()
                    }
            )
        }

        // High-readability frosted fill + specular sheen + luxury hairline rim
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(baseTint.copy(alpha = fillOpacity))
                .background(sheenBrush)
                .then(
                    if (effectiveAlpha > 0.02f) {
                        Modifier.border(borderStroke, shape)
                    } else Modifier
                )
        )

        content()
    }
}

/**
 * Compact circular frosted liquid-glass icon button (48.dp touch target, 40.dp pill visual).
 */
@Composable
fun LiquidGlassIconButton(
    backdrop: LiquidGlassBackdrop,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurface
) {
    val view = LocalView.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
    ) {
        LiquidGlassSurface(
            backdrop = backdrop,
            shape = CircleShape,
            blurRadius = 28.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
        ) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Frosted liquid-glass Revive Coin balance pill matching the floating top controls.
 */
@Composable
fun LiquidGlassCoinPill(
    backdrop: LiquidGlassBackdrop,
    balance: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val tokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }

    val glassTint = when {
        highContrast -> tokens.container
        isDark -> tokens.container.copy(alpha = 0.82f)
        else -> tokens.container.copy(alpha = 0.84f)
    }

    LiquidGlassSurface(
        backdrop = backdrop,
        shape = CircleShape,
        blurRadius = 28.dp,
        tintColor = glassTint,
        borderColorOverride = if (highContrast) tokens.onContainer else tokens.accent.copy(alpha = 0.38f),
        shadowElevation = 8.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(CircleShape)
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .testTag("revive_coin_pill")
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = "Revive Coins: $balance",
                tint = tokens.accent,
                modifier = Modifier.size(18.dp)
            )
            AnimatedContent(
                targetState = balance,
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { it / 2 } + fadeIn())
                        .togetherWith(slideOutVertically { -it / 2 } + fadeOut())
                },
                label = "glass_coin_balance_roll"
            ) { displayed ->
                Text(
                    text = "$displayed",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.onContainer,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Matching translucent frosted liquid-glass Extended FAB that smoothly shrinks on scroll.
 */
@Composable
fun LiquidGlassExtendedFab(
    backdrop: LiquidGlassBackdrop,
    expanded: Boolean,
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme

    val fabTint = when {
        highContrast -> scheme.primary
        isDark -> lerp(Color(0xFF181C1A), scheme.surfaceContainerHigh, 0.55f).copy(alpha = 0.82f)
        else -> scheme.primaryContainer.copy(alpha = 0.84f)
    }

    val fabContentColor = when {
        highContrast -> scheme.onPrimary
        isDark -> scheme.onSurface
        else -> scheme.onPrimaryContainer
    }

    val textProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glass_fab_expand"
    )

    val shape = RoundedCornerShape(20.dp)
    LiquidGlassSurface(
        backdrop = backdrop,
        shape = shape,
        blurRadius = 28.dp,
        tintColor = fabTint,
        borderColorOverride = if (highContrast) scheme.onPrimary else null,
        shadowElevation = if (highContrast) 2.dp else 10.dp,
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .testTag("new_habit_fab")
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = if (expanded) 18.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = fabContentColor,
                modifier = Modifier.size(24.dp)
            )
            androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = fabContentColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer { alpha = textProgress }
                    )
                }
            }
        }
    }
}

/**
 * 100% transparent floating liquid-glass header that morphs a bold expanded headline
 * directly into a compact frosted pill on scroll — with zero full-width opaque bar.
 */
@Composable
fun FloatingLiquidGlassHeader(
    backdrop: LiquidGlassBackdrop,
    title: String,
    scrollFraction: Float,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val clamped = scrollFraction.coerceIn(0f, 1f)
    // Solidify the frosted pill quickly once scrolling begins so cards never clash behind the title.
    val pillAlpha = ((clamped - 0.04f) / 0.36f).coerceIn(0f, 1f)
    val titleFontSize = androidx.compose.ui.unit.lerp(
        androidx.compose.ui.unit.TextUnit(34f, androidx.compose.ui.unit.TextUnitType.Sp),
        androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp),
        clamped
    )
    val titleLineHeight = androidx.compose.ui.unit.lerp(
        androidx.compose.ui.unit.TextUnit(44f, androidx.compose.ui.unit.TextUnitType.Sp),
        androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp),
        clamped
    )
    val titleLetterSpacing = androidx.compose.ui.unit.lerp(
        androidx.compose.ui.unit.TextUnit(-1.02f, androidx.compose.ui.unit.TextUnitType.Sp),
        androidx.compose.ui.unit.TextUnit(-0.4f, androidx.compose.ui.unit.TextUnitType.Sp),
        clamped
    )
    val expandedDropPx = with(density) { 50.dp.toPx() }
    val titleOffsetY = expandedDropPx * (1f - clamped)
    val collapsedLeadingShiftPx = with(density) { if (leadingIcon != null) 50.dp.toPx() else 0.dp.toPx() }
    val titleOffsetX = collapsedLeadingShiftPx * clamped
    val pillPadH = (16f * pillAlpha).dp
    val pillPadV = (8f * pillAlpha).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(110.dp)
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .height(48.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                leadingIcon()
            }
        }

        // Morphing title: large open headline at rest -> snug compact frosted glass pill on scroll
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .heightIn(min = 48.dp)
                .graphicsLayer {
                    translationX = titleOffsetX
                    translationY = titleOffsetY
                },
            contentAlignment = Alignment.CenterStart
        ) {
            LiquidGlassSurface(
                backdrop = backdrop,
                shape = CircleShape,
                blurRadius = 28.dp,
                glassAlpha = pillAlpha,
                shadowElevation = 10.dp
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = titleFontSize,
                        lineHeight = titleLineHeight,
                        letterSpacing = titleLetterSpacing,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(
                        horizontal = pillPadH,
                        vertical = if (pillAlpha > 0.02f) pillPadV else 4.dp
                    )
                )
            }
        }

        // Right-aligned frosted liquid-glass action pills (always floating over transparent bg)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            actions()
        }
    }
}

/**
 * Soft progressive backdrop blur + vertical fade scrim behind the system status bar
 * and camera cutout area so clock, battery, and status icons remain crisp over scrolled content
 * with zero hard cut line.
 *
 * Spans strictly `WindowInsets.statusBars` top inset plus a subtle feathered tail ([featherTail]).
 */
@Composable
fun StatusBarProgressiveBlurScrim(
    backdrop: LiquidGlassBackdrop?,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 20.dp,
    featherTail: Dp = 16.dp
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (statusBarTop <= 0.dp) return

    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val density = LocalDensity.current
    val hasLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val totalHeight = statusBarTop + featherTail
    var scrimPosInWindow by remember { mutableStateOf(Offset.Zero) }

    val topAlpha = when {
        highContrast -> 0.92f
        isDark -> 0.82f
        else -> 0.85f
    }
    val scrimBrush = remember(surfaceColor, topAlpha) {
        Brush.verticalGradient(
            0.0f to surfaceColor.copy(alpha = topAlpha),
            0.48f to surfaceColor.copy(alpha = topAlpha * 0.80f),
            0.78f to surfaceColor.copy(alpha = topAlpha * 0.32f),
            1.0f to Color.Transparent
        )
    }
    val blurAlphaMask = remember {
        Brush.verticalGradient(
            0.0f to Color.Black,
            0.55f to Color.Black.copy(alpha = 0.86f),
            0.82f to Color.Black.copy(alpha = 0.35f),
            1.0f to Color.Transparent
        )
    }
    val blurPx = with(density) { blurRadius.toPx().coerceAtLeast(1f) }
    val blurEffect: ComposeRenderEffect? = remember(blurPx, hasLiveBlur) {
        if (hasLiveBlur) {
            android.graphics.RenderEffect.createBlurEffect(
                blurPx,
                blurPx,
                android.graphics.Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                if (scrimPosInWindow != pos) {
                    scrimPosInWindow = pos
                }
            }
            .testTag("status_bar_progressive_scrim")
    ) {
        // Feathered live GPU backdrop blur (API 31+): DstIn alpha mask eliminates any hard bottom seam.
        if (backdrop != null && backdrop.hasRecordedContent && blurEffect != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = blurAlphaMask, blendMode = BlendMode.DstIn)
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            clip = true
                            renderEffect = blurEffect
                        }
                        .drawWithContent {
                            @Suppress("UNUSED_VARIABLE")
                            val frameTick = backdrop.scrollTick
                            val dx = backdrop.sourcePositionInWindow.x - scrimPosInWindow.x
                            val dy = backdrop.sourcePositionInWindow.y - scrimPosInWindow.y
                            drawContext.canvas.save()
                            drawContext.canvas.translate(dx, dy)
                            drawLayer(backdrop.recordLayer)
                            drawContext.canvas.restore()
                        }
                )
            }
        }

        // Smooth surface-tinted vertical gradient scrim fading seamlessly to 0% transparent
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )
    }
}

/**
 * Progressive frosted blur overlay replacing the solid opaque drag-handle bar at the top
 * of modal bottom sheets (Add/Edit Habit, Add/Edit Task).
 *
 * Applies a two-stage live GPU blur on API 31+ (~95% frosted at the top edge, smoothly
 * stepping down through a soft mid-blur and dissolving cleanly to 0% crystal-clear below)
 * with a floating rounded pill drag handle on top and zero hard cut line.
 */
@Composable
fun SheetTopProgressiveBlurOverlay(
    backdrop: LiquidGlassBackdrop,
    scrollOffsetPx: Float,
    modifier: Modifier = Modifier,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    height: Dp = 44.dp,
    strongBlurRadius: Dp = 14.dp,
    softBlurRadius: Dp = 6.dp,
    showDragHandle: Boolean = true
) {
    val density = LocalDensity.current
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val hasLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Keep the top lip crisp when resting at scroll 0 so the sheet headline stays sharp,
    // and smoothly bring in a compact, subtle feathered blur as content scrolls underneath.
    val scrollRangePx = with(density) { 48.dp.toPx().coerceAtLeast(1f) }
    val scrollFraction = (scrollOffsetPx / scrollRangePx).coerceIn(0f, 1f)
    val effectiveHeight = with(density) {
        androidx.compose.ui.unit.lerp(28.dp, height, scrollFraction)
    }

    var overlayPosInWindow by remember { mutableStateOf(Offset.Zero) }

    val topTintAlpha = when {
        highContrast -> 0.68f
        isDark -> 0.22f
        else -> 0.18f
    } * (0.15f + 0.85f * scrollFraction)

    val scrimBrush = remember(tintColor, topTintAlpha) {
        Brush.verticalGradient(
            0.0f to tintColor.copy(alpha = topTintAlpha),
            0.40f to tintColor.copy(alpha = topTintAlpha * 0.48f),
            0.75f to tintColor.copy(alpha = topTintAlpha * 0.10f),
            1.0f to Color.Transparent
        )
    }

    val strongBlurMask = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.80f),
            0.25f to Color.Black.copy(alpha = 0.52f),
            0.55f to Color.Black.copy(alpha = 0.16f),
            0.85f to Color.Black.copy(alpha = 0.0f),
            1.0f to Color.Transparent
        )
    }
    val softBlurMask = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.65f),
            0.35f to Color.Black.copy(alpha = 0.36f),
            0.70f to Color.Black.copy(alpha = 0.08f),
            1.0f to Color.Transparent
        )
    }

    val strongPx = with(density) { strongBlurRadius.toPx().coerceAtLeast(1f) }
    val softPx = with(density) { softBlurRadius.toPx().coerceAtLeast(1f) }
    val strongBlurEffect: ComposeRenderEffect? = remember(strongPx, hasLiveBlur) {
        if (hasLiveBlur) {
            android.graphics.RenderEffect.createBlurEffect(
                strongPx,
                strongPx,
                android.graphics.Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else null
    }
    val softBlurEffect: ComposeRenderEffect? = remember(softPx, hasLiveBlur) {
        if (hasLiveBlur) {
            android.graphics.RenderEffect.createBlurEffect(
                softPx,
                softPx,
                android.graphics.Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(effectiveHeight)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                if (overlayPosInWindow != pos) {
                    overlayPosInWindow = pos
                }
            }
            .testTag("sheet_top_progressive_blur")
    ) {
        if (scrollFraction > 0.01f && backdrop.hasRecordedContent && hasLiveBlur) {
            // Stage 1: Soft mid-range blur feathering smoothly into crystal-clear content below
            if (softBlurEffect != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = scrollFraction
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(brush = softBlurMask, blendMode = BlendMode.DstIn)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                clip = true
                                renderEffect = softBlurEffect
                            }
                            .drawWithContent {
                                @Suppress("UNUSED_VARIABLE")
                                val frameTick = backdrop.scrollTick
                                // Opaque sheet backing prevents sharp unblurred outlines bleeding through
                                drawRect(color = tintColor)
                                val dx = backdrop.sourcePositionInWindow.x - overlayPosInWindow.x
                                val dy = backdrop.sourcePositionInWindow.y - overlayPosInWindow.y
                                drawContext.canvas.save()
                                drawContext.canvas.translate(dx, dy)
                                drawLayer(backdrop.recordLayer)
                                drawContext.canvas.restore()
                            }
                    )
                }
            }

            // Stage 2: Deep 95% frosted blur concentrated at the top edge
            if (strongBlurEffect != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = scrollFraction
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(brush = strongBlurMask, blendMode = BlendMode.DstIn)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                clip = true
                                renderEffect = strongBlurEffect
                            }
                            .drawWithContent {
                                @Suppress("UNUSED_VARIABLE")
                                val frameTick = backdrop.scrollTick
                                // Opaque sheet backing ensures ~96% pure frosted blur with zero ghosting
                                drawRect(color = tintColor)
                                val dx = backdrop.sourcePositionInWindow.x - overlayPosInWindow.x
                                val dy = backdrop.sourcePositionInWindow.y - overlayPosInWindow.y
                                drawContext.canvas.save()
                                drawContext.canvas.translate(dx, dy)
                                drawLayer(backdrop.recordLayer)
                                drawContext.canvas.restore()
                            }
                    )
                }
            }
        }

        // Subtle airy fade scrim (and clean fallback tint on API < 31 without live blur)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (hasLiveBlur) {
                        scrimBrush
                    } else {
                        val fallbackAlpha = (if (highContrast) 0.90f else 0.78f) * (0.20f + 0.80f * scrollFraction)
                        Brush.verticalGradient(
                            0.0f to tintColor.copy(alpha = fallbackAlpha),
                            0.35f to tintColor.copy(alpha = fallbackAlpha * 0.55f),
                            0.72f to tintColor.copy(alpha = fallbackAlpha * 0.14f),
                            1.0f to Color.Transparent
                        )
                    }
                )
        )

        if (showDragHandle) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .size(width = 34.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (highContrast) 0.65f else 0.40f))
            )
        }
    }
}



