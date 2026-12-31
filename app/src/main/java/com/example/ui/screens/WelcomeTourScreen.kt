package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HabitPolarity
import com.example.data.local.SeedPalette
import com.example.data.local.ThemeMode
import com.example.data.local.TrackingType
import com.example.notifications.StreakExpiryNotifications
import com.example.ui.components.IconRegistry
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class WelcomeHabitTemplate(
    val id: String,
    val name: String,
    val subtitle: String,
    val iconKey: String,
    val colorArgb: Long,
    val trackingType: TrackingType,
    val dailyTarget: Int,
    val unit: String,
    val polarity: HabitPolarity = HabitPolarity.BUILD,
    val quickStep: Double = 1.0
)

val DEFAULT_WELCOME_TEMPLATES = listOf(
    WelcomeHabitTemplate(
        id = "drink_water",
        name = "Drink Water",
        subtitle = "8 glasses / day",
        iconKey = "water_drop",
        colorArgb = 0xFF1F6FEB,
        trackingType = TrackingType.COUNTABLE,
        dailyTarget = 8,
        unit = "glasses",
        quickStep = 1.0
    ),
    WelcomeHabitTemplate(
        id = "read_20_pages",
        name = "Read 20 Pages",
        subtitle = "20 pages / day",
        iconKey = "menu_book",
        colorArgb = 0xFF2E7D52,
        trackingType = TrackingType.COUNTABLE,
        dailyTarget = 20,
        unit = "pages",
        quickStep = 5.0
    ),
    WelcomeHabitTemplate(
        id = "workout",
        name = "Workout",
        subtitle = "Daily check-in",
        iconKey = "fitness_center",
        colorArgb = 0xFFD94A2B,
        trackingType = TrackingType.BINARY,
        dailyTarget = 1,
        unit = ""
    ),
    WelcomeHabitTemplate(
        id = "no_sugar",
        name = "No Sugar",
        subtitle = "Avoid habit",
        iconKey = "no_drinks",
        colorArgb = 0xFF6B4EFF,
        trackingType = TrackingType.BINARY,
        dailyTarget = 1,
        unit = "",
        polarity = HabitPolarity.QUIT
    )
)

/**
 * Fast, skippable, offline-first 4-slide Welcome Tour inspired by HabitKit.
 * Uses strict 0dp clipping per slide so adjacent pages never bleed or overlap.
 */
@Composable
fun WelcomeTourScreen(
    selectedThemeMode: ThemeMode,
    selectedSeedPalette: SeedPalette,
    isReplay: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSeedPalette: (SeedPalette) -> Unit,
    onComplete: (selectedTemplates: List<WelcomeHabitTemplate>) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pageCount = 4
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current

    val selectedTemplateIds = remember { mutableStateListOf<String>() }
    var notificationsGranted by remember {
        mutableStateOf(StreakExpiryNotifications.hasNotificationPermission(context))
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    BackHandler(enabled = true) {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        } else if (isReplay) {
            onSkip()
        }
    }

    val bgColor = scheme.surface
    val ambientBrush = remember(scheme.primary, isDark, highContrast) {
        if (highContrast) null
        else Brush.radialGradient(
            colors = listOf(
                scheme.primary.copy(alpha = if (isDark) 0.14f else 0.10f),
                bgColor
            ),
            radius = 1000f
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .then(if (ambientBrush != null) Modifier.background(ambientBrush) else Modifier)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: subtle step label + Skip pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HabitGrid",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = scheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSkip()
                    },
                    modifier = Modifier.testTag("welcome_skip_button")
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            // Strictly clipped 0dp-bleed HorizontalPager
            HorizontalPager(
                state = pagerState,
                pageSpacing = 0.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Transparent)
                        .graphicsLayer { clip = true }
                        .clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    when (page) {
                        0 -> WelcomeIntroSlide()
                        1 -> WelcomeStreaksSlide(isActive = pagerState.currentPage == 1)
                        2 -> WelcomeAlarmsSlide(isActive = pagerState.currentPage == 2)
                        3 -> WelcomePersonalizeSlide(
                            selectedThemeMode = selectedThemeMode,
                            selectedSeedPalette = selectedSeedPalette,
                            notificationsGranted = notificationsGranted,
                            selectedTemplateIds = selectedTemplateIds,
                            onSelectThemeMode = onSelectThemeMode,
                            onSelectSeedPalette = onSelectSeedPalette,
                            onRequestNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    runCatching {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }.onFailure {
                                        notificationsGranted = StreakExpiryNotifications.hasNotificationPermission(context)
                                    }
                                } else {
                                    notificationsGranted = true
                                }
                            },
                            onToggleTemplate = { id ->
                                if (id in selectedTemplateIds) selectedTemplateIds.remove(id)
                                else selectedTemplateIds.add(id)
                            }
                        )
                    }
                }
            }

            // Bottom progress indicator + primary CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pageCount) { index ->
                        val isSelected = pagerState.currentPage == index
                        val width by animateDpAsState(
                            targetValue = if (isSelected) 28.dp else 8.dp,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                            label = "welcome_dot_width"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (isSelected) scheme.primary else scheme.outlineVariant,
                            animationSpec = tween(180),
                            label = "welcome_dot_color"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(width)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                val isLastPage = pagerState.currentPage == pageCount - 1
                Button(
                    onClick = {
                        view.performHapticFeedback(
                            if (isLastPage) HapticFeedbackConstants.CONFIRM
                            else HapticFeedbackConstants.CLOCK_TICK
                        )
                        if (isLastPage) {
                            val chosen = DEFAULT_WELCOME_TEMPLATES.filter { it.id in selectedTemplateIds }
                            onComplete(chosen)
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = pagerState.currentPage + 1,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag(if (isLastPage) "welcome_get_started_button" else "welcome_continue_button")
                ) {
                    Text(
                        text = if (isLastPage) {
                            if (selectedTemplateIds.isEmpty()) "Get Started"
                            else "Get Started (${selectedTemplateIds.size})"
                        } else "Continue",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (!isLastPage) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeIntroSlide() {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val logoScale = remember { Animatable(0.84f) }
    val logoAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 440.dp)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(38.dp),
            color = Color(0xFF1A1D21),
            border = BorderStroke(
                width = if (highContrast) 1.75.dp else 1.dp,
                color = if (highContrast) scheme.outline else Color.White.copy(alpha = 0.14f)
            ),
            shadowElevation = if (highContrast) 0.dp else 16.dp,
            modifier = Modifier
                .size(156.dp)
                .graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha = logoAlpha.value
                }
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_brand_mark),
                contentDescription = "HabitGrid logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(38.dp))
            )
        }

        Spacer(modifier = Modifier.height(34.dp))

        Text(
            text = "Welcome to\nHabitGrid",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = scheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Build consistency, one square at a time. Fast, calm, and 100% private on your device.",
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun WelcomeStreaksSlide(isActive: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val streakAnim = remember { Animatable(24f) }

    LaunchedEffect(isActive) {
        if (isActive) {
            streakAnim.snapTo(24f)
            delay(150)
            streakAnim.animateTo(30f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
        }
    }

    val displayedStreak = streakAnim.value.toInt()
    val hitMilestone = displayedStreak >= 30

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 440.dp)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = scheme.surfaceContainerLow,
            border = BorderStroke(
                width = if (highContrast) 1.75.dp else 1.dp,
                color = if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "$displayedStreak days",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = scheme.onSurface
                    )
                }

                // Mini 30-day progress track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((streakAnim.value / 30f).coerceIn(0f, 1f))
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(if (hitMilestone) coinTokens.accent else scheme.primary)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (hitMilestone) coinTokens.container else scheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = if (highContrast) 1.25.dp else 1.dp,
                        color = if (hitMilestone) coinTokens.accent.copy(alpha = 0.55f) else scheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = null,
                            tint = coinTokens.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (hitMilestone) "+1 Revive Coin earned!" else "${30 - displayedStreak} days to Revive Coin",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (hitMilestone) coinTokens.onContainer else scheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(34.dp))

        Text(
            text = "Streaks &\nRevive Coins",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = scheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Earn a Revive Coin every 30 streak days. If life happens, spend one to save a streak — plus Rest, Sick, and Exception days are always protected.",
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun WelcomeAlarmsSlide(isActive: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(isActive) {
        if (isActive) {
            pulse.snapTo(0.96f)
            pulse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 440.dp)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = scheme.surfaceContainerLow,
            border = BorderStroke(
                width = if (highContrast) 1.75.dp else 1.dp,
                color = if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                }
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = scheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = "7:30 AM · Morning Run",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeBadge(Icons.Rounded.VolumeUp, "Ring")
                    ModeBadge(Icons.Rounded.Vibration, "Vibrate")
                    ModeBadge(Icons.Rounded.NotificationsOff, "Silent")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHighest,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Snooze 10m",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Log Done",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(34.dp))

        Text(
            text = "Call-Style\nHabit Alarms",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = scheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Optional full-screen reminders that always respect your phone's Ring, Vibrate, or Silent mode. Zero noisy spam.",
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ModeBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomePersonalizeSlide(
    selectedThemeMode: ThemeMode,
    selectedSeedPalette: SeedPalette,
    notificationsGranted: Boolean,
    selectedTemplateIds: List<String>,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSeedPalette: (SeedPalette) -> Unit,
    onRequestNotifications: () -> Unit,
    onToggleTemplate: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 480.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Make it yours",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = scheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Everything here is optional — change it anytime in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        // Quick Theme & Mode picker
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            border = if (highContrast) BorderStroke(1.25.dp, scheme.outline) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Theme & Mode",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val active = selectedThemeMode == mode
                        Surface(
                            shape = CircleShape,
                            color = if (active) scheme.primary else scheme.surfaceContainerHigh,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelectThemeMode(mode)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) scheme.onPrimary else scheme.onSurface
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SeedPalette.entries.forEach { palette ->
                        val swatch = remember(palette) { HabitPalettes.seedSwatch(palette) }
                        val selected = selectedSeedPalette == palette
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onSelectSeedPalette(palette)
                                }
                                .testTag("welcome_palette_${palette.key}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .then(
                                        if (selected) Modifier.border(3.dp, scheme.onSurface, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = palette.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Notification permission rationale
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            border = if (highContrast) BorderStroke(1.25.dp, scheme.outline) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = scheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (notificationsGranted) "Reminders enabled" else "Gentle reminders",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    Text(
                        text = if (notificationsGranted) "Streak alerts & habit alarms are ready."
                        else "Only for alarms and 1-hour streak warnings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
                if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onRequestNotifications()
                        },
                        shape = CircleShape,
                        modifier = Modifier.testTag("welcome_allow_notifications")
                    ) {
                        Text("Allow")
                    }
                }
            }
        }

        // Quick-Start Habit Templates
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            border = if (highContrast) BorderStroke(1.25.dp, scheme.outline) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Quick-start habits (optional)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DEFAULT_WELCOME_TEMPLATES.forEach { tpl ->
                        val checked = tpl.id in selectedTemplateIds
                        val accent = Color(tpl.colorArgb)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (checked) accent.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = if (checked) 1.5.dp else 0.75.dp,
                                color = if (checked) accent else scheme.outlineVariant
                            ),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onToggleTemplate(tpl.id)
                            },
                            modifier = Modifier.testTag("welcome_template_${tpl.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = IconRegistry.iconFor(tpl.iconKey),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = tpl.name,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = scheme.onSurface
                                    )
                                    Text(
                                        text = tpl.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                                if (checked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
