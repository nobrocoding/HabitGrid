package com.example.ui.wrapped

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.PendingWrappedPrompt
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PlusJakartaSansFontFamily
import java.time.format.TextStyle
import java.util.Locale

/**
 * Automatic Monthly & Yearly Wrapped frosted liquid-glass prompt overlay.
 * Adapts cleanly to all 6 SeedPalettes x Light / Dark / High Contrast modes.
 */
@Composable
fun WrappedPromptDialog(
    prompt: PendingWrappedPrompt,
    onOpenWrapped: () -> Unit,
    onSkip: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val scheme = MaterialTheme.colorScheme
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }

    var visible by remember(prompt) { mutableStateOf(false) }
    LaunchedEffect(prompt) { visible = true }

    BackHandler { onSkip() }

    val cardShape = RoundedCornerShape(30.dp)
    val scrimColor = if (highContrast) {
        Color.Black.copy(alpha = 0.72f)
    } else {
        Color.Black.copy(alpha = if (isDark) 0.56f else 0.42f)
    }
    val glassBaseColor = when {
        highContrast -> scheme.surface
        isDark -> scheme.surfaceContainerHigh.copy(alpha = 0.90f)
        else -> scheme.surface.copy(alpha = 0.94f)
    }
    val cardBorderBrush = when {
        highContrast -> Brush.linearGradient(listOf(scheme.outline, scheme.outline))
        isDark -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                scheme.primary.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                scheme.primary.copy(alpha = 0.22f),
                scheme.outlineVariant.copy(alpha = 0.42f)
            )
        )
    }

    val eyebrowText = when (prompt) {
        is PendingWrappedPrompt.Yearly -> "YEAR IN REVIEW"
        is PendingWrappedPrompt.Monthly -> "MONTHLY RECAP"
    }
    val badgeAccent = if (prompt is PendingWrappedPrompt.Yearly && !highContrast) {
        coinTokens.accent
    } else {
        scheme.primary
    }

    val activeDays = prompt.summary.totalActiveDays
    val completions = prompt.summary.totalCompletions
    val statsLine = buildString {
        append("$completions ${if (completions == 1) "check-in" else "check-ins"}")
        if (activeDays > 0) {
            append(" · $activeDays active ${if (activeDays == 1) "day" else "days"}")
        }
        prompt.summary.overallConsistencyPercent?.let { pct ->
            append(" · $pct%")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSkip
            )
            .padding(horizontal = 22.dp, vertical = 28.dp)
            .testTag("wrapped_prompt_dialog"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(240)) + scaleIn(
                initialScale = 0.90f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .clip(cardShape)
                    .background(glassBaseColor)
                    .then(
                        if (!highContrast) {
                            Modifier.drawWithCache {
                                val topGlow = Brush.radialGradient(
                                    0.0f to badgeAccent.copy(alpha = if (isDark) 0.24f else 0.16f),
                                    0.65f to scheme.tertiary.copy(alpha = if (isDark) 0.10f else 0.06f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                                    radius = size.maxDimension * 0.72f
                                )
                                onDrawBehind { drawRect(topGlow) }
                            }
                        } else Modifier
                    )
                    .border(
                        width = if (highContrast) 1.5.dp else 1.2.dp,
                        brush = cardBorderBrush,
                        shape = cardShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 24.dp, vertical = 26.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Fixed Monochrome Dark HabitGrid app icon with neutral soft circular glow
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .then(
                                if (!highContrast) {
                                    Modifier.drawWithCache {
                                        val r = size.minDimension * 0.5f
                                        val haloColor = if (isDark) Color.White else Color(0xFF1A1D21)
                                        val halo = Brush.radialGradient(
                                            0.0f to haloColor.copy(alpha = if (isDark) 0.22f else 0.14f),
                                            0.58f to haloColor.copy(alpha = if (isDark) 0.08f else 0.05f),
                                            1.0f to Color.Transparent,
                                            center = Offset(size.width / 2f, size.height / 2f),
                                            radius = r
                                        )
                                        onDrawBehind {
                                            drawCircle(
                                                brush = halo,
                                                radius = r,
                                                center = Offset(size.width / 2f, size.height / 2f)
                                            )
                                        }
                                    }
                                } else Modifier
                            )
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF1A1D21),
                            border = BorderStroke(
                                width = if (highContrast) 1.5.dp else 1.dp,
                                color = if (highContrast) scheme.outline else Color.White.copy(alpha = 0.16f)
                            ),
                            shadowElevation = if (highContrast) 0.dp else 8.dp,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_brand_mark),
                                contentDescription = "HabitGrid logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Eyebrow pill
                    Surface(
                        shape = CircleShape,
                        color = if (highContrast) {
                            scheme.secondaryContainer
                        } else {
                            badgeAccent.copy(alpha = if (isDark) 0.18f else 0.12f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (highContrast) scheme.outline else badgeAccent.copy(alpha = 0.32f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (highContrast) scheme.onSecondaryContainer else badgeAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = eyebrowText,
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp,
                                color = if (highContrast) scheme.onSecondaryContainer else badgeAccent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Main prompt headline
                    Text(
                        text = prompt.title,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        letterSpacing = (-0.6).sp,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (prompt.isLateStarter && !prompt.activeWindowSubtitle.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (highContrast) {
                                scheme.surfaceContainerHighest
                            } else {
                                scheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (highContrast) scheme.outline else scheme.primary.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "You started late, but you cooked and kept up.",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = scheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = prompt.activeWindowSubtitle.orEmpty(),
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = scheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Text(
                        text = if (completions > 0) {
                            statsLine
                        } else {
                            "Replay your chapter and kick off the next one fresh."
                        },
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (prompt is PendingWrappedPrompt.Yearly && prompt.alsoSuppressDecemberMonth) {
                        val decName = java.time.Month.DECEMBER.getDisplayName(TextStyle.FULL, Locale.getDefault())
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Your $decName recap is also ready in Stats → Wrapped.",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Button(
                        onClick = onOpenWrapped,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("wrapped_prompt_open_button")
                    ) {
                        Text(
                            text = prompt.primaryButtonLabel,
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    TextButton(
                        onClick = onSkip,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wrapped_prompt_skip_button")
                    ) {
                        Text(
                            text = "Skip",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
