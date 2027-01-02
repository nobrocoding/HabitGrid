package com.example.ui.wrapped

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.MotionTokens
import kotlin.math.abs
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.data.local.SeedPalette
import com.example.data.local.UserPreferences
import com.example.domain.MilestoneCardData
import com.example.domain.WrappedArchetype
import com.example.domain.WrappedHeatmapCell
import com.example.domain.WrappedPeriod
import com.example.domain.WrappedSummary
import com.example.ui.components.CelebrationFeedback
import com.example.ui.components.CelebrationType
import com.example.ui.components.ConfettiOverlay
import com.example.ui.components.IconRegistry
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Month
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private const val STORY_SLIDE_COUNT = 8
private const val STORY_SLIDE_DURATION_MS = 5600
private val SmoothEaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val CriticallyDampedSlideSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMedium
)

private fun storyGlassFill(highContrast: Boolean, scheme: ColorScheme): Color =
    if (highContrast) scheme.surfaceContainerLow else Color.White.copy(alpha = 0.10f)

private fun storyGlassBorder(highContrast: Boolean, scheme: ColorScheme): BorderStroke = BorderStroke(
    width = if (highContrast) 1.5.dp else 0.85.dp,
    color = if (highContrast) scheme.outline else Color.White.copy(alpha = 0.22f)
)

private fun storyPrimaryInk(highContrast: Boolean, scheme: ColorScheme): Color =
    if (highContrast) scheme.onSurface else Color.White

private fun storyMutedInk(highContrast: Boolean, scheme: ColorScheme): Color =
    if (highContrast) scheme.onSurfaceVariant else Color.White.copy(alpha = 0.74f)

private fun storySubtleInk(highContrast: Boolean, scheme: ColorScheme): Color =
    if (highContrast) scheme.onSurfaceVariant else Color.White.copy(alpha = 0.58f)

private fun storyHeaderLabelForPage(page: Int, summary: WrappedSummary): String = when (page) {
    0 -> "HABITGRID WRAPPED"
    1 -> "TOTAL CHECK-INS"
    2 -> "YOUR RHYTHM"
    3 -> "YOUR PERSONA"
    4 -> "TOP HABIT · MVP"
    5 -> "STREAKS & COMEBACKS"
    6 -> "CONTRIBUTION GRID"
    else -> summary.periodShortLabel.uppercase(Locale.getDefault())
}

private fun archetypeIcon(archetype: WrappedArchetype): ImageVector = when (archetype) {
    WrappedArchetype.NIGHT_OWL -> Icons.Rounded.DarkMode
    WrappedArchetype.EARLY_RISER -> Icons.Rounded.WbSunny
    WrappedArchetype.COMEBACK_KID -> Icons.Rounded.Restore
    WrappedArchetype.WEEKEND_WARRIOR -> Icons.Rounded.Bolt
    WrappedArchetype.STREAK_KEEPER -> Icons.Rounded.LocalFireDepartment
    WrappedArchetype.QUIET_ARCHITECT -> Icons.Rounded.GridView
}

@Composable
fun WrappedStoryOverlay(
    summary: WrappedSummary,
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onShareMessage: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val systemDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val activePalette = preferences.seedPalette

    var sharePalette by remember(activePalette) { mutableStateOf(activePalette) }
    var shareDark by remember(systemDark) { mutableStateOf(systemDark) }
    var isSharing by remember { mutableStateOf(false) }
    var userMuted by remember { mutableStateOf(false) }
    val isRingerNormal = remember(context) { WrappedSoundEngine.isRingerNormal(context) }
    val soundEffectiveOn = !userMuted && preferences.celebrationSoundEnabled && isRingerNormal

    // Optional cached AI-generated Wrapped copy (strictly text-in/text-out, instant local fallback)
    var aiCopy by remember(summary.period.storageKey) { mutableStateOf<com.example.ai.WrappedAiCopy?>(null) }
    var aiRegenTick by remember(summary.period.storageKey) { mutableIntStateOf(0) }
    val aiEnabled = preferences.aiHasApiKey && !preferences.aiLocalOnlyMode
    LaunchedEffect(summary.period.storageKey, aiEnabled, aiRegenTick) {
        if (!aiEnabled) {
            aiCopy = null
            return@LaunchedEffect
        }
        val repo = com.example.di.AppContainer.get(context.applicationContext).preferencesRepository
        val loaded = com.example.ai.WrappedAiCopyGenerator.generateOrLoadCached(
            preferencesRepository = repo,
            summary = summary,
            forceRegenerate = aiRegenTick > 0
        )
        if (loaded != null) {
            aiCopy = loaded
        }
    }

    val scheme = remember(activePalette, systemDark, highContrast) {
        resolveWrappedScheme(activePalette, systemDark, highContrast)
    }

    if (!summary.isUnlocked) {
        WrappedLockedPreviewScreen(
            summary = summary,
            scheme = scheme,
            isDark = systemDark,
            highContrast = highContrast,
            onDismiss = onDismiss
        )
        return
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { STORY_SLIDE_COUNT })
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = CriticallyDampedSlideSpring
    )
    var isPaused by remember { mutableStateOf(false) }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var finalePlayed by remember { mutableStateOf(false) }
    val posterLayer = rememberGraphicsLayer()
    val slideProgressAnim = remember { Animatable(0f) }

    val currentPage by remember { derivedStateOf { pagerState.currentPage } }
    val onDarkCanvas = !highContrast || systemDark || currentPage == STORY_SLIDE_COUNT - 1

    // Single shared GPU clock; read strictly inside the active slide's draw phase (0% off-screen work)
    val meshInfinite = rememberInfiniteTransition(label = "wrapped_mesh_clock")
    val meshPhase by meshInfinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "wrapped_mesh_phase"
    )

    // Per-slide haptics + ringer-aware chimes + finale confetti burst
    LaunchedEffect(currentPage) {
        slideProgressAnim.snapTo(0f)
        if (currentPage == STORY_SLIDE_COUNT - 1) {
            if (!finalePlayed) {
                finalePlayed = true
                if (preferences.confettiEnabled) confettiTrigger++
                com.example.haptics.HapticsEngine.playWrappedSlide(
                    context = context,
                    view = view,
                    isFinale = true,
                    settings = preferences.toHapticSettings()
                )
                WrappedSoundEngine.playFinaleFlourish(context, preferences.celebrationSoundEnabled, userMuted)
            }
        } else {
            if (currentPage > 0) {
                com.example.haptics.HapticsEngine.playWrappedSlide(
                    context = context,
                    view = view,
                    isFinale = false,
                    settings = preferences.toHapticSettings()
                )
            }
            when (currentPage) {
                3, 4, 5 -> WrappedSoundEngine.playRevealChime(context, preferences.celebrationSoundEnabled, userMuted)
                0 -> {}
                else -> WrappedSoundEngine.playSlideTick(context, preferences.celebrationSoundEnabled, userMuted)
            }
        }
    }

    // Guarantee exact 0f page offset once any scroll/animation settles (no stuck sub-pixel peek)
    LaunchedEffect(pagerState.isScrollInProgress, currentPage) {
        if (!pagerState.isScrollInProgress && pagerState.currentPageOffsetFraction.absoluteValue > 0.0001f) {
            pagerState.scrollToPage(pagerState.currentPage)
        }
    }

    // Native 60/120Hz frame-synced auto-advance bar (zero 50ms step jitter, zero root recomposition!)
    LaunchedEffect(currentPage, isPaused, pagerState.isScrollInProgress) {
        if (currentPage >= STORY_SLIDE_COUNT - 1 || isPaused || pagerState.isScrollInProgress) return@LaunchedEffect
        val remaining = (1f - slideProgressAnim.value).coerceIn(0f, 1f)
        if (remaining <= 0f) return@LaunchedEffect
        val durationMs = (STORY_SLIDE_DURATION_MS * remaining).roundToInt().coerceAtLeast(1)
        slideProgressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
        if (currentPage == pagerState.currentPage && currentPage < STORY_SLIDE_COUNT - 1) {
            pagerState.animateScrollToPage(
                page = currentPage + 1,
                animationSpec = CriticallyDampedSlideSpring
            )
        }
    }

    val coinTokens = remember(systemDark, highContrast) { HabitPalettes.coinTokens(systemDark, highContrast) }
    val confettiColors = remember(scheme, coinTokens) {
        listOf(scheme.primary, scheme.tertiary, coinTokens.accent, Color.White)
    }
    val darkVioletScheme = remember(highContrast, scheme) {
        if (highContrast) scheme else resolveWrappedScheme(SeedPalette.ULTRAVIOLET, isDark = true, highContrast = false)
    }
    val darkVermilionScheme = remember(highContrast, scheme) {
        if (highContrast) scheme else resolveWrappedScheme(SeedPalette.VERMILION, isDark = true, highContrast = false)
    }

    val dismissOffsetY = remember { Animatable(0f) }
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val dismissVelocityThresholdPx = with(density) { 900.dp.toPx() }
    val dismissProgress = (dismissOffsetY.value / (dismissThresholdPx * 2.2f)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val y = dismissOffsetY.value.coerceAtLeast(0f)
                val s = lerp(1f, 0.90f, dismissProgress)
                translationY = y
                scaleX = s
                scaleY = s
                shape = RoundedCornerShape(lerp(0f, 28f, dismissProgress).dp)
                clip = y > 1f
            }
            .background(if (highContrast && currentPage < STORY_SLIDE_COUNT - 1) scheme.surface else Color(0xFF0A0B0E))
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var totalDx = 0f
                    var totalDy = 0f
                    var draggingDown = false
                    var cancelled = false
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            break
                        }
                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!draggingDown && !cancelled) {
                            if (abs(totalDx) > touchSlop && abs(totalDx) >= abs(totalDy)) {
                                // Horizontal swipe belongs to HorizontalPager
                                cancelled = true
                            } else if (totalDy > touchSlop && totalDy > abs(totalDx) * 1.35f) {
                                draggingDown = true
                                isPaused = true
                            } else if (totalDy < -touchSlop) {
                                cancelled = true
                            }
                        }

                        if (draggingDown) {
                            change.consume()
                            val targetY = totalDy.coerceAtLeast(0f) * 0.85f
                            scope.launch {
                                dismissOffsetY.snapTo(targetY)
                            }
                        }
                    }

                    if (draggingDown) {
                        val vy = velocityTracker.calculateVelocity().y
                        val currentY = dismissOffsetY.value
                        if (currentY >= dismissThresholdPx || (currentY > dismissThresholdPx * 0.35f && vy >= dismissVelocityThresholdPx)) {
                            com.example.haptics.HapticsEngine.playTick(
                                context = context,
                                view = view,
                                settings = preferences.toHapticSettings()
                            )
                            scope.launch {
                                dismissOffsetY.animateTo(
                                    targetValue = size.height.toFloat().coerceAtLeast(800f),
                                    animationSpec = tween(durationMillis = 190, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f))
                                )
                                onDismiss()
                            }
                        } else {
                            isPaused = false
                            scope.launch {
                                dismissOffsetY.animateTo(0f, MotionTokens.spatialFloat)
                            }
                        }
                    }
                }
            }
            .testTag("wrapped_story_overlay")
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            pageSpacing = 0.dp,
            contentPadding = PaddingValues(0.dp),
            flingBehavior = pagerFlingBehavior,
            userScrollEnabled = true,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .zIndex(0f)
        ) { page ->
            val isActive = currentPage == page

            if (page < STORY_SLIDE_COUNT - 1) {
                val backdrop = remember(page, activePalette, highContrast, scheme) {
                    storySlideBackdrop(page, activePalette, highContrast, scheme)
                }
                val opaqueBase = remember(backdrop, highContrast, scheme) {
                    if (highContrast) scheme.surface else backdrop.base.last().copy(alpha = 1f)
                }
                // Off-screen / paused / dragging slides freeze smoothly at last rendered phase (0% drift work, no snap!)
                val lastPhase = remember { floatArrayOf(0f) }
                val phaseProvider: () -> Float = remember(isActive, isPaused, pagerState) {
                    if (isActive && !isPaused) {
                        {
                            if (!pagerState.isScrollInProgress) {
                                lastPhase[0] = meshPhase
                            }
                            lastPhase[0]
                        }
                    } else {
                        { lastPhase[0] }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer { clip = true }
                        .background(opaqueBase)
                        .animatedMeshBackground(backdrop, highContrast, phaseProvider)
                        .pointerInput(page) {
                            detectTapGestures(
                                onPress = {
                                    val holdJob = scope.launch {
                                        delay(140L)
                                        isPaused = true
                                    }
                                    tryAwaitRelease()
                                    holdJob.cancel()
                                    if (isPaused) isPaused = false
                                },
                                onTap = { offset ->
                                    val goPrev = offset.x < size.width * 0.30f
                                    scope.launch {
                                        val target = when {
                                            goPrev && pagerState.currentPage > 0 -> pagerState.currentPage - 1
                                            !goPrev && pagerState.currentPage < STORY_SLIDE_COUNT - 1 -> pagerState.currentPage + 1
                                            else -> return@launch
                                        }
                                        pagerState.animateScrollToPage(
                                            page = target,
                                            animationSpec = CriticallyDampedSlideSpring
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    when (page) {
                        0 -> OpenerStorySlide(summary, backdrop, scheme, highContrast, isActive)
                        1 -> BigNumberStorySlide(summary, backdrop, scheme, highContrast, isActive)
                        2 -> PowerDayStorySlide(summary, backdrop, scheme, highContrast, isActive)
                        3 -> ArchetypeStorySlide(summary, backdrop, scheme, highContrast, isActive, aiCopy)
                        4 -> MvpHabitStorySlide(summary, backdrop, scheme, darkVioletScheme, highContrast, isActive)
                        5 -> StreaksComebacksStorySlide(summary, backdrop, scheme, highContrast, isActive)
                        6 -> HeatmapWaveStorySlide(summary, backdrop, scheme, darkVermilionScheme, highContrast, isActive)
                    }
                }
            } else {
                // Slide 7 — Finale Gradient Share Poster
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer { clip = true }
                        .background(Color(0xFF0A0B0E))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = 60.dp, bottom = 14.dp, start = 18.dp, end = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.drawWithContent {
                                posterLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(posterLayer)
                            }
                        ) {
                            WrappedSummaryPosterCard(
                                summary = summary,
                                palette = sharePalette,
                                isDark = shareDark,
                                highContrast = highContrast,
                                modifier = Modifier.fillMaxHeight()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ShareThemePickerRow(
                        selectedPalette = sharePalette,
                        isDark = shareDark,
                        onSelectPalette = {
                            if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            sharePalette = it
                        },
                        onToggleDark = {
                            if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            shareDark = it
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        onClick = {
                            if (isSharing) return@Surface
                            isSharing = true
                            if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            }
                            scope.launch {
                                val res = WrappedShareRenderer.captureAndShare(
                                    context = context,
                                    layer = posterLayer,
                                    fileBaseName = "habitgrid_${summary.period.storageKey}",
                                    chooserTitle = "Share ${summary.title}",
                                    shareText = "${summary.title} — ${summary.totalCompletions} habits completed on HabitGrid"
                                )
                                isSharing = false
                                if (res.isFailure) {
                                    onShareMessage("Couldn't export image right now. Please try again.")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .height(52.dp)
                            .testTag("wrapped_share_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            if (isSharing) {
                                CircularProgressIndicator(
                                    color = Color(0xFF14161A),
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = Color(0xFF14161A),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSharing) "Preparing PNG..." else "Share Card",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF14161A),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Top Segmented Progress Bars + Header Label + Frosted Mute Pill + Close (×) Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(10f)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            StoryProgressBarsLeaf(
                slideCount = STORY_SLIDE_COUNT,
                currentPage = currentPage,
                trackColor = if (onDarkCanvas) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.16f),
                activeColor = if (onDarkCanvas) Color.White else scheme.primary,
                progressProvider = { slideProgressAnim.value }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPaused) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Paused",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Text(
                        text = storyHeaderLabelForPage(currentPage, summary),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        color = if (onDarkCanvas) Color.White.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            userMuted = !userMuted
                            if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        },
                        modifier = Modifier.testTag("wrapped_mute_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (onDarkCanvas) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                            border = BorderStroke(
                                width = 0.85.dp,
                                color = if (onDarkCanvas) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (soundEffectiveOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = if (soundEffectiveOn) "Mute Wrapped sound" else "Unmute Wrapped sound",
                                    tint = if (onDarkCanvas) Color.White.copy(alpha = if (soundEffectiveOn) 1f else 0.65f) else scheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            onDismiss()
                        },
                        modifier = Modifier.testTag("wrapped_close_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (onDarkCanvas) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                            border = BorderStroke(
                                width = 0.85.dp,
                                color = if (onDarkCanvas) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Wrapped",
                                    tint = if (onDarkCanvas) Color.White else scheme.onSurface,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (confettiTrigger > 0) {
            ConfettiOverlay(
                triggerKey = confettiTrigger,
                colors = confettiColors,
                onFinished = { confettiTrigger = 0 }
            )
        }
    }
}

/**
 * Isolated GPU-only progress bars: animates [scaleX] from left origin strictly inside graphicsLayer
 * so the parent screen never recomposes or re-measures during the 60/120Hz story timer.
 */
@Composable
private fun StoryProgressBarsLeaf(
    slideCount: Int,
    currentPage: Int,
    trackColor: Color,
    activeColor: Color,
    progressProvider: () -> Float
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(slideCount) { idx ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = when {
                                idx < currentPage -> 1f
                                idx == currentPage && idx == slideCount - 1 -> 1f
                                idx == currentPage -> progressProvider().coerceIn(0f, 1f)
                                else -> 0f
                            }
                        }
                        .clip(CircleShape)
                        .background(activeColor)
                )
            }
        }
    }
}

@Composable
private fun OpenerStorySlide(
    summary: WrappedSummary,
    backdrop: StorySlideBackdrop,
    scheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean
) {
    var beat by remember { mutableIntStateOf(0) }
    LaunchedEffect(isActive) {
        if (isActive) {
            beat = 1
            delay(130)
            beat = 2
            delay(180)
            beat = 3
        }
    }

    val primaryInk = storyPrimaryInk(highContrast, scheme)
    val mutedInk = storyMutedInk(highContrast, scheme)
    val subtleInk = storySubtleInk(highContrast, scheme)
    val periodNoun = if (summary.period is WrappedPeriod.Year) "year" else "month"
    val headlineText = remember(summary.period, summary.totalCompletions, summary.isLateStarter) {
        if (summary.isLateStarter) {
            "You started late,\nbut you cooked\nand kept up."
        } else {
            when (val p = summary.period) {
                is WrappedPeriod.Year -> "Your ${p.year}\nin squares."
                is WrappedPeriod.Month -> {
                    val monthName = Month.of(p.yearMonth.monthValue).getDisplayName(JavaTextStyle.FULL, Locale.getDefault())
                    if (summary.totalCompletions >= 25) "$monthName\nwas loud." else "Your $monthName\nin squares."
                }
            }
        }
    }
    val openerSubtitle = remember(summary, periodNoun) {
        val window = summary.lateStarterSubtitle
        if (summary.isLateStarter && window != null) {
            "$window · You showed up ${summary.totalActiveDays} ${if (summary.totalActiveDays == 1) "day" else "days"}."
        } else {
            "You showed up ${summary.totalActiveDays} active ${if (summary.totalActiveDays == 1) "day" else "days"} this $periodNoun. Let's replay every highlight."
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!highContrast) {
            OpenerAssemblingGridLeaf(
                accentColor = backdrop.accentColor,
                isActive = isActive,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(width = 236.dp, height = 190.dp)
                    .offset(x = 32.dp, y = (-38).dp)
                    .graphicsLayer { rotationZ = -10f }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 78.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Column(horizontalAlignment = Alignment.Start) {
                AnimatedVisibility(
                    visible = beat >= 1,
                    enter = fadeIn(tween(300)) + slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { 24 }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = storyGlassFill(highContrast, scheme),
                        border = storyGlassBorder(highContrast, scheme)
                    ) {
                        Text(
                            text = summary.periodBadge,
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp,
                            color = primaryInk,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                AnimatedVisibility(
                    visible = beat >= 2,
                    enter = fadeIn(tween(340)) + slideInVertically(
                        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) { 40 }
                ) {
                    Text(
                        text = headlineText,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (summary.isLateStarter) 38.sp else 48.sp,
                        lineHeight = if (summary.isLateStarter) 42.sp else 50.sp,
                        letterSpacing = if (summary.isLateStarter) (-1.4).sp else (-1.9).sp,
                        color = primaryInk,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedVisibility(
                    visible = beat >= 3,
                    enter = fadeIn(tween(360)) + slideInVertically(
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    ) { 24 }
                ) {
                    Text(
                        text = openerSubtitle,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 17.sp,
                        lineHeight = 25.sp,
                        color = mutedInk,
                        modifier = Modifier.widthIn(max = 310.dp)
                    )
                }
            }

            Text(
                text = "Tap right to continue →",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = subtleInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OpenerAssemblingGridLeaf(
    accentColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val gridAssemble = remember { Animatable(0f) }
    LaunchedEffect(isActive) {
        if (isActive) {
            gridAssemble.snapTo(0f)
            gridAssemble.animateTo(1f, tween(900, easing = SmoothEaseOutExpo))
        }
    }
    Canvas(modifier = modifier) {
        val cols = 5
        val rows = 4
        val gap = 10.dp.toPx()
        val cell = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * (rows - 1)) / rows)
        val radius = CornerRadius(cell * 0.24f, cell * 0.24f)
        val t = gridAssemble.value
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = r * cols + c
                val delayFrac = (idx / 20f) * 0.55f
                val p = ((t - delayFrac) / 0.45f).coerceIn(0f, 1f)
                if (p <= 0.01f) continue
                val scatterX = (1f - p) * (if (c % 2 == 0) 26f else -22f)
                val scatterY = (1f - p) * (28f + r * 6f)
                val alpha = (0.06f + ((r + c) % 3) * 0.055f) * p
                val sz = cell * (0.5f + 0.5f * p)
                val inset = (cell - sz) / 2f
                drawRoundRect(
                    color = accentColor.copy(alpha = alpha),
                    topLeft = Offset(c * (cell + gap) + inset + scatterX, r * (cell + gap) + inset + scatterY),
                    size = Size(sz, sz),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
private fun BigNumberStorySlide(
    summary: WrappedSummary,
    backdrop: StorySlideBackdrop,
    scheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean
) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(isActive) { if (isActive) revealed = true }

    val intFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    val fullLength = remember(summary.totalCompletions) { intFmt.format(summary.totalCompletions).length }
    val numberFontSize = when {
        fullLength >= 7 -> 46.sp
        fullLength >= 6 -> 54.sp
        fullLength >= 5 -> 62.sp
        fullLength >= 4 -> 72.sp
        else -> 88.sp
    }

    val primaryInk = storyPrimaryInk(highContrast, scheme)
    val mutedInk = storyMutedInk(highContrast, scheme)
    val subtleInk = storySubtleInk(highContrast, scheme)
    val periodLabel = if (summary.period is WrappedPeriod.Year) "Yearly" else "Monthly"
    val highlights = remember(summary.volumeHighlights) { summary.volumeHighlights.take(3) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 78.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            AnimatedCountUpTextLeaf(
                targetValue = summary.totalCompletions,
                isActive = isActive,
                fontSize = numberFontSize,
                color = backdrop.accentColor,
                popOnLand = true
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "habits completed",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 25.sp,
                letterSpacing = (-0.5).sp,
                color = primaryInk,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(26.dp))

            if (highlights.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    highlights.forEachIndexed { idx, vol ->
                        AnimatedVisibility(
                            visible = revealed,
                            enter = fadeIn(tween(340, delayMillis = 160 + idx * 100)) + slideInVertically(
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                            ) { 30 + idx * 12 }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = storyGlassFill(highContrast, scheme),
                                border = storyGlassBorder(highContrast, scheme),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = vol.formattedValue,
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 23.sp,
                                            letterSpacing = (-0.5).sp,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            color = primaryInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = if (idx == 0) "Top measured habit · ${vol.habitName}" else vol.habitName,
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = mutedInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (highContrast) scheme.surfaceContainerHighest
                                        else Color(vol.colorArgb).copy(alpha = 0.26f),
                                        border = BorderStroke(
                                            0.75.dp,
                                            if (highContrast) scheme.outline else Color.White.copy(alpha = 0.22f)
                                        ),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = IconRegistry.iconFor(vol.iconKey),
                                                contentDescription = null,
                                                tint = if (highContrast) scheme.primary else Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn(tween(380, delayMillis = 160)) + slideInVertically(
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    ) { 26 }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StoryGlassStatTile("ACTIVE DAYS", "${summary.totalActiveDays}", primaryInk, subtleInk, highContrast, scheme, Modifier.weight(1f))
                        StoryGlassStatTile("HABITS", "${summary.totalHabitsTracked}", primaryInk, subtleInk, highContrast, scheme, Modifier.weight(1f))
                    }
                }
            }
        }

        Text(
            text = summary.overallConsistencyPercent?.let { "$it% $periodLabel Consistency Score" }
                ?: "${summary.totalActiveDays} active ${if (summary.totalActiveDays == 1) "day" else "days"} logged",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            color = subtleInk,
            maxLines = 1
        )
    }
}

/**
 * Isolated leaf composable for rolling count-up numbers + micro-scale pop.
 * Prevents the rest of the slide from recomposing during 60/120Hz frame ticks.
 */
@Composable
private fun AnimatedCountUpTextLeaf(
    targetValue: Int,
    isActive: Boolean,
    fontSize: TextUnit,
    color: Color,
    suffix: String = "",
    popOnLand: Boolean = false
) {
    val countAnim = remember { Animatable(0f) }
    val popScale = remember { Animatable(1f) }
    val intFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    LaunchedEffect(isActive, targetValue) {
        if (isActive) {
            countAnim.snapTo(0f)
            popScale.snapTo(1f)
            countAnim.animateTo(
                targetValue = targetValue.toFloat(),
                animationSpec = tween(900, easing = SmoothEaseOutExpo)
            )
            if (popOnLand) {
                popScale.animateTo(1.06f, tween(110, easing = SmoothEaseOutExpo))
                popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium))
            }
        }
    }

    Text(
        text = "${intFmt.format(countAnim.value.roundToInt())}$suffix",
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSize,
        lineHeight = fontSize,
        letterSpacing = (-2.6).sp,
        style = TextStyle(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = if (popOnLand) {
            Modifier.graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
        } else Modifier
    )
}

@Composable
private fun PowerDayStorySlide(
    summary: WrappedSummary,
    backdrop: StorySlideBackdrop,
    scheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean
) {
    val maxDayCount = remember(summary.dayOfWeekCounts) {
        (summary.dayOfWeekCounts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    }
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(isActive) { if (isActive) revealed = true }

    val primaryInk = storyPrimaryInk(highContrast, scheme)
    val subtleInk = storySubtleInk(highContrast, scheme)
    val headline = summary.mostProductiveDayLabel?.let { "${it}s hit\ndifferent." } ?: "Finding your\nrhythm."

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 78.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn(tween(320)) + slideInVertically(
                    spring(dampingRatio = Spring.DampingRatioLowBouncy)
                ) { 34 }
            ) {
                Text(
                    text = headline,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 40.sp,
                    lineHeight = 43.sp,
                    letterSpacing = (-1.4).sp,
                    color = primaryInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            if (summary.dayOfWeekCounts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = storyGlassFill(highContrast, scheme),
                    border = storyGlassBorder(highContrast, scheme),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        summary.dayOfWeekCounts.forEachIndexed { idx, (label, count) ->
                            val isPeak = count == maxDayCount && count > 0
                            val targetScale = if (count > 0) (count.toFloat() / maxDayCount.toFloat()).coerceIn(0.24f, 1f) else 0.22f
                            PowerDayBarLeaf(
                                label = label,
                                isPeak = isPeak,
                                targetScale = targetScale,
                                isActive = revealed,
                                delayMs = idx * 45,
                                accentColor = backdrop.accentColor,
                                highContrast = highContrast,
                                scheme = scheme,
                                primaryInk = primaryInk,
                                subtleInk = subtleInk,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn(tween(380, delayMillis = 200)) + slideInVertically(
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) { 24 }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    summary.avgCompletionTimeLabel?.let { avgTime ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = storyGlassFill(highContrast, scheme),
                            border = storyGlassBorder(highContrast, scheme),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = backdrop.accentColor, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = avgTime,
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        color = primaryInk,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Avg time",
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontSize = 11.sp,
                                        color = subtleInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    summary.peakMonthLabel?.let { peakMonth ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = storyGlassFill(highContrast, scheme),
                            border = storyGlassBorder(highContrast, scheme),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = backdrop.accentColor, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = peakMonth.take(3),
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = primaryInk,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${summary.peakMonthCompletions} logs",
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontSize = 11.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        color = subtleInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Calculated 100% locally on-device",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = subtleInk,
            maxLines = 1
        )
    }
}

/**
 * Pure GPU-transform vertical bar leaf (animates scaleY from bottom TransformOrigin — zero layout passes!).
 */
@Composable
private fun PowerDayBarLeaf(
    label: String,
    isPeak: Boolean,
    targetScale: Float,
    isActive: Boolean,
    delayMs: Int,
    accentColor: Color,
    highContrast: Boolean,
    scheme: ColorScheme,
    primaryInk: Color,
    subtleInk: Color,
    modifier: Modifier = Modifier
) {
    val barAnim = remember { Animatable(0.18f) }
    LaunchedEffect(isActive, targetScale) {
        if (isActive) {
            delay(delayMs.toLong())
            barAnim.animateTo(
                targetValue = targetScale,
                animationSpec = tween(durationMillis = 680, easing = SmoothEaseOutExpo)
            )
        }
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .then(
                    if (isPeak && !highContrast) {
                        Modifier.drawWithCache {
                            val glowBrush = Brush.radialGradient(
                                colors = listOf(accentColor.copy(alpha = 0.56f), Color.Transparent),
                                center = Offset(size.width / 2f, size.height * 0.52f),
                                radius = size.maxDimension * 0.92f
                            )
                            onDrawBehind { drawRect(glowBrush) }
                        }
                    } else Modifier
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleY = barAnim.value
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when {
                            isPeak && highContrast -> scheme.primary
                            isPeak -> accentColor
                            highContrast -> scheme.onSurface.copy(alpha = 0.24f)
                            else -> Color.White.copy(alpha = 0.24f)
                        }
                    )
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label.take(1),
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = if (isPeak) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = 12.sp,
            color = if (isPeak) primaryInk else subtleInk
        )
    }
}

@Composable
private fun ArchetypeStorySlide(
    summary: WrappedSummary,
    backdrop: StorySlideBackdrop,
    scheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean,
    aiCopy: com.example.ai.WrappedAiCopy? = null
) {
    val result = summary.archetype
    val persona = result.archetype
    val easeOut = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val density = LocalDensity.current
    val slideOffsetPx = remember(density) { with(density) { 24.dp.toPx() } }

    // GPU-only staggered entrance values — all elements stay permanently laid out (zero re-measure / jump)
    val badgeAlpha = remember { Animatable(0f) }
    val badgeScale = remember { Animatable(0.72f) }
    val eyebrowProgress = remember { Animatable(0f) }
    val titleProgress = remember { Animatable(0f) }
    val descProgress = remember { Animatable(0f) }
    val pillProgress = remember { Animatable(0f) }

    LaunchedEffect(isActive) {
        if (isActive) {
            launch { badgeAlpha.animateTo(1f, tween(280, easing = easeOut)) }
            launch {
                badgeScale.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                )
            }
            launch { eyebrowProgress.animateTo(1f, tween(300, easing = easeOut)) }
            launch {
                delay(90)
                titleProgress.animateTo(1f, tween(340, easing = easeOut))
            }
            launch {
                delay(170)
                descProgress.animateTo(1f, tween(340, easing = easeOut))
            }
            launch {
                delay(250)
                pillProgress.animateTo(1f, tween(340, easing = easeOut))
            }
        }
    }

    val primaryInk = storyPrimaryInk(highContrast, scheme)
    val mutedInk = storyMutedInk(highContrast, scheme)
    val subtleInk = storySubtleInk(highContrast, scheme)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 78.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(152.dp)
                    .graphicsLayer {
                        alpha = badgeAlpha.value
                        scaleX = badgeScale.value
                        scaleY = badgeScale.value
                    }
                    .then(
                        if (!highContrast) {
                            Modifier.drawWithCache {
                                val haloRadius = size.minDimension * 0.5f
                                val halo = Brush.radialGradient(
                                    0.0f to backdrop.accentColor.copy(alpha = 0.42f),
                                    0.56f to backdrop.accentColor.copy(alpha = 0.16f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = haloRadius
                                )
                                onDrawBehind {
                                    drawCircle(
                                        brush = halo,
                                        radius = haloRadius,
                                        center = Offset(size.width / 2f, size.height / 2f)
                                    )
                                }
                            }
                        } else Modifier
                    )
            ) {
                Surface(
                    shape = CircleShape,
                    color = storyGlassFill(highContrast, scheme),
                    border = BorderStroke(
                        width = if (highContrast) 1.5.dp else 1.dp,
                        color = if (highContrast) scheme.outline else backdrop.accentColor.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = archetypeIcon(persona),
                            contentDescription = persona.title,
                            tint = if (highContrast) scheme.primary else backdrop.accentColor,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = aiCopy?.personaBadge ?: persona.badge,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    color = backdrop.accentColor,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = eyebrowProgress.value
                        translationY = (1f - eyebrowProgress.value) * slideOffsetPx
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = aiCopy?.personaTitle ?: persona.title,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    letterSpacing = (-1.3).sp,
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = titleProgress.value
                        translationY = (1f - titleProgress.value) * slideOffsetPx
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = aiCopy?.personaDescription ?: persona.description,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    lineHeight = 25.sp,
                    color = mutedInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 290.dp)
                        .graphicsLayer {
                            alpha = descProgress.value
                            translationY = (1f - descProgress.value) * slideOffsetPx
                        }
                )
                Spacer(modifier = Modifier.height(22.dp))
                Surface(
                    shape = CircleShape,
                    color = storyGlassFill(highContrast, scheme),
                    border = storyGlassBorder(highContrast, scheme),
                    modifier = Modifier.graphicsLayer {
                        alpha = pillProgress.value
                        translationY = (1f - pillProgress.value) * slideOffsetPx
                    }
                ) {
                    Text(
                        text = result.proofLabel,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = primaryInk,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }

        Text(
            text = "Your local habit signature",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = subtleInk,
            maxLines = 1
        )
    }
}

@Composable
private fun MvpHabitStorySlide(
    summary: WrappedSummary,
    backdrop: StorySlideBackdrop,
    scheme: ColorScheme,
    darkVioletScheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean
) {
    val top = summary.topHabit
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(isActive) { if (isActive) revealed = true }

    val primaryInk = storyPrimaryInk(highContrast, scheme)
    val mutedInk = storyMutedInk(highContrast, scheme)
    val subtleInk = storySubtleInk(highContrast, scheme)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 78.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        if (top == null) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "Keep showing up.",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 38.sp,
                    letterSpacing = (-1.2).sp,
                    color = primaryInk
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Log a few more scheduled check-ins to crown your #1 obsession.",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 16.sp,
                    color = mutedInk
                )
            }
        } else {
            val accent = Color(top.habit.colorArgb)
            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn(tween(360)) + slideInVertically(
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) { 30 }
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = storyGlassFill(highContrast, scheme),
                    border = storyGlassBorder(highContrast, scheme),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = revealed,
                            enter = scaleIn(
                                initialScale = 0.5f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                            )
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.28f),
                                border = BorderStroke(
                                    1.dp,
                                    if (highContrast) scheme.outline else Color.White.copy(alpha = 0.28f)
                                ),
                                modifier = Modifier.size(74.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = IconRegistry.iconFor(top.habit.iconKey),
                                        contentDescription = top.habit.name,
                                        tint = if (highContrast) accent else Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = top.habit.name,
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                            lineHeight = 31.sp,
                            letterSpacing = (-0.7).sp,
                            color = primaryInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            AnimatedMetricColumnLeaf(
                                target = top.consistencyPercent,
                                suffix = "%",
                                label = "Consistency",
                                valueColor = backdrop.accentColor,
                                labelColor = mutedInk,
                                isActive = isActive
                            )
                            StoryMetricColumn("${top.longestStreakInPeriod}d", "Best Streak", primaryInk, mutedInk)
                            StoryMetricColumn("${top.completions}", "Check-ins", primaryInk, mutedInk)
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        AnimatedMiniHeatmapLeaf(
                            cells = top.miniGridCells,
                            columns = top.miniGridColumns,
                            accent = if (highContrast) scheme.primary else backdrop.accentColor,
                            scheme = darkVioletScheme,
                            highContrast = highContrast,
                            isActive = isActive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(76.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = "Your #1 most consistent habit",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = subtleInk,
            maxLines = 1
        )
    }
}

@Composable
private fun AnimatedMetricColumnLeaf(
    target: Int,
    suffix: String,
    label: String,
    valueColor: Color,
    labelColor: Color,
    isActive: Boolean
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(isActive, target) {
        if (isActive) {
            anim.snapTo(0f)
            anim.animateTo(target.toFloat(), tween(820, easing = SmoothEaseOutExpo))
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "${anim.value.roundToInt()}$suffix",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = labelColor,
            maxLines = 1
        )
    }
}

@Composable
private fun AnimatedMiniHeatmapLeaf(
    cells: List<WrappedHeatmapCell>,
    columns: Int,
    accent: Color,
    scheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val gridReveal = remember { Animatable(0f) }
    LaunchedEffect(isActive) {
        if (isActive) {
            gridReveal.snapTo(0f)
            delay(160)
            gridReveal.animateTo(1f, tween(980, easing = SmoothEaseOutExpo))
        }
    }
    MiniHabitHeatmapCanvas(
        cells = cells,
        columns = columns,
        accent = accent,
        scheme = scheme,
        isDark = true,
        highContrast = highContrast,
        revealProgress = gridReveal.value,
        modifier = modifier
    )
}

@Composable
private fun StreaksComebacksStorySlide(
    summary: WrappedSummary,
    backdrop: StorySlideBackdrop,
    scheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean
) {
    val coinTokens = remember(highContrast) { HabitPalettes.coinTokens(dark = true, highContrast = highContrast) }
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(isActive) { if (isActive) revealed = true }

    val primaryInk = storyPrimaryInk(highContrast, scheme)
    val mutedInk = storyMutedInk(highContrast, scheme)
    val subtleInk = storySubtleInk(highContrast, scheme)
    val headline = if (summary.revivedDaysCount > 0) "Built for\ncomebacks." else "You stayed\nunbroken."

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 78.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = headline,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 38.sp,
                lineHeight = 41.sp,
                letterSpacing = (-1.3).sp,
                color = primaryInk
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = backdrop.accentColor,
                    modifier = Modifier.size(44.dp)
                )
                AnimatedCountUpTextLeaf(
                    targetValue = summary.bestStreakDays,
                    isActive = isActive,
                    fontSize = 68.sp,
                    color = backdrop.accentColor,
                    suffix = "d",
                    popOnLand = true
                )
            }
            summary.bestStreakHabitName?.let { habitName ->
                Text(
                    text = "Longest run on $habitName",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn(tween(360, delayMillis = 160)) + slideInVertically(
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) { 26 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = storyGlassFill(highContrast, scheme),
                            border = storyGlassBorder(highContrast, scheme),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = coinTokens.accent, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (summary.reviveCoinsEarned > 0) "+${summary.reviveCoinsEarned}" else "0",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = primaryInk
                                )
                                Text(
                                    text = "Coins earned",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 12.sp,
                                    color = subtleInk
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = storyGlassFill(highContrast, scheme),
                            border = storyGlassBorder(highContrast, scheme),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, tint = backdrop.accentColor, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "${summary.reviveCoinsUsed}",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = primaryInk
                                )
                                Text(
                                    text = "Coins spent",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 12.sp,
                                    color = subtleInk
                                )
                            }
                        }
                    }

                    if (summary.protectedExceptionDays > 0) {
                        Surface(
                            shape = CircleShape,
                            color = storyGlassFill(highContrast, scheme),
                            border = storyGlassBorder(highContrast, scheme)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = backdrop.accentColor, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${summary.protectedExceptionDays} protected rest ${if (summary.protectedExceptionDays == 1) "day" else "days"} kept your streak safe",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = if (summary.revivedDaysCount > 0) "${summary.revivedDaysCount} comeback ${if (summary.revivedDaysCount == 1) "day" else "days"} revived"
            else "Every streak held strong",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = subtleInk,
            maxLines = 1
        )
    }
}

@Composable
private fun HeatmapWaveStorySlide(
    summary: WrappedSummary,
    backdrop: StorySlideBackdrop,
    scheme: ColorScheme,
    darkVermilionScheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean
) {
    val coinTokens = remember(highContrast) { HabitPalettes.coinTokens(dark = true, highContrast = highContrast) }
    val primaryInk = storyPrimaryInk(highContrast, scheme)
    val mutedInk = storyMutedInk(highContrast, scheme)
    val subtleInk = storySubtleInk(highContrast, scheme)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 78.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = "Every tile\nwas earned.",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 38.sp,
                lineHeight = 41.sp,
                letterSpacing = (-1.2).sp,
                color = primaryInk
            )
            Spacer(modifier = Modifier.height(22.dp))

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = storyGlassFill(highContrast, scheme),
                border = storyGlassBorder(highContrast, scheme),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    if (summary.isMonthCalendarGrid && summary.monthWeekdayLabels.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            summary.monthWeekdayLabels.forEach { d ->
                                Text(
                                    text = d,
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = mutedInk
                                )
                            }
                        }
                    }
                    FullHeatmapWaveLeaf(
                        columnsOrRows = summary.heatmapColumns,
                        isMonthCalendarGrid = summary.isMonthCalendarGrid,
                        scheme = darkVermilionScheme,
                        highContrast = highContrast,
                        isActive = isActive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (summary.isMonthCalendarGrid) 232.dp else 136.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendSwatch(if (highContrast) scheme.primary else backdrop.accentColor, "Completed", mutedInk)
                        Spacer(modifier = Modifier.width(12.dp))
                        LegendSwatch(coinTokens.revivedTileFill, "Revived", mutedInk)
                        Spacer(modifier = Modifier.width(12.dp))
                        LegendSwatch(darkVermilionScheme.tertiary.copy(alpha = 0.65f), "Exception", mutedInk)
                    }
                }
            }
        }

        Text(
            text = "Swipe for your shareable poster →",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = subtleInk,
            maxLines = 1
        )
    }
}

@Composable
private fun FullHeatmapWaveLeaf(
    columnsOrRows: List<List<WrappedHeatmapCell>>,
    isMonthCalendarGrid: Boolean,
    scheme: ColorScheme,
    highContrast: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val waveProgress = remember { Animatable(0f) }
    LaunchedEffect(isActive) {
        if (isActive) {
            waveProgress.snapTo(0f)
            waveProgress.animateTo(1f, tween(1200, easing = SmoothEaseOutExpo))
        }
    }
    WrappedContributionGridCanvas(
        columnsOrRows = columnsOrRows,
        isMonthCalendarGrid = isMonthCalendarGrid,
        scheme = scheme,
        isDark = true,
        highContrast = highContrast,
        revealProgress = waveProgress.value,
        modifier = modifier
    )
}

@Composable
private fun StoryGlassStatTile(
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color,
    highContrast: Boolean,
    scheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = storyGlassFill(highContrast, scheme),
        border = storyGlassBorder(highContrast, scheme),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text(
                text = label,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                color = labelColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 23.sp,
                letterSpacing = (-0.5).sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun StoryMetricColumn(value: String, label: String, valueColor: Color, labelColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = labelColor,
            maxLines = 1
        )
    }
}

@Composable
private fun WrappedLockedPreviewScreen(
    summary: WrappedSummary,
    scheme: ColorScheme,
    isDark: Boolean,
    highContrast: Boolean,
    onDismiss: () -> Unit
) {
    val progress = (summary.daysLoggedSoFar.toFloat() / summary.unlockTargetDays.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "unlock_ring"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surface)
            .then(
                if (!highContrast) {
                    Modifier.drawWithCache {
                        val glow = Brush.radialGradient(
                            colors = listOf(scheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.36f),
                            radius = size.maxDimension * 0.65f
                        )
                        onDrawBehind { drawRect(glow) }
                    }
                } else Modifier
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("wrapped_locked_preview")
    ) {
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .testTag("wrapped_close_button")
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = scheme.onSurface)
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(116.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 10.dp.toPx()
                    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    val inset = strokeWidth / 2f
                    val sz = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = scheme.onSurface.copy(alpha = 0.10f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = sz,
                        style = stroke
                    )
                    if (animated > 0.01f) {
                        drawArc(
                            color = scheme.primary,
                            startAngle = -90f,
                            sweepAngle = animated * 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = sz,
                            style = stroke
                        )
                    }
                }
                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(34.dp))
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = summary.title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = scheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Log ${summary.daysUntilUnlock} more active ${if (summary.daysUntilUnlock == 1) "day" else "days"} to unlock your full story recap, archetype, heatmap wave, and shareable summary card.",
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = CircleShape,
                color = wrappedGlassColor(scheme, isDark, highContrast),
                border = wrappedGlassBorder(scheme, isDark, highContrast)
            ) {
                Text(
                    text = "${summary.daysLoggedSoFar} of ${summary.unlockTargetDays} active days logged",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun MilestoneCardOverlay(
    data: MilestoneCardData,
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onShareMessage: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val systemDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current

    var sharePalette by remember(preferences.seedPalette) { mutableStateOf(preferences.seedPalette) }
    var shareDark by remember(systemDark) { mutableStateOf(systemDark) }
    var isSharing by remember { mutableStateOf(false) }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    val posterLayer = rememberGraphicsLayer()

    LaunchedEffect(data.habit.id, data.milestoneDays) {
        if (preferences.confettiEnabled) confettiTrigger++
        CelebrationFeedback.triggerFeedback(
            context = context,
            view = view,
            preferences = preferences,
            type = CelebrationType.MILESTONE_COIN_EARNED
        )
    }

    val coinTokens = remember(systemDark, highContrast) { HabitPalettes.coinTokens(systemDark, highContrast) }
    val confettiColors = listOf(HabitPalettes.seedSwatch(sharePalette), coinTokens.accent, Color.White)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0E).copy(alpha = 0.96f))
            .testTag("milestone_card_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = coinTokens.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${data.milestoneDays}-Day Milestone",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("milestone_close_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close milestone card",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.drawWithContent {
                        posterLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(posterLayer)
                    }
                ) {
                    MilestonePosterCard(
                        data = data,
                        palette = sharePalette,
                        isDark = shareDark,
                        highContrast = highContrast,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }

            ShareThemePickerRow(
                selectedPalette = sharePalette,
                isDark = shareDark,
                onSelectPalette = {
                    if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    sharePalette = it
                },
                onToggleDark = {
                    if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    shareDark = it
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = CircleShape,
                color = Color.White,
                onClick = {
                    if (isSharing) return@Surface
                    isSharing = true
                    if (WrappedSoundEngine.isHapticsAllowed(context, preferences.hapticsEnabled)) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    }
                    scope.launch {
                        val res = WrappedShareRenderer.captureAndShare(
                            context = context,
                            layer = posterLayer,
                            fileBaseName = "habitgrid_milestone_${data.milestoneDays}d_${data.habit.name}",
                            chooserTitle = "Share ${data.milestoneDays}-Day Milestone",
                            shareText = "Hit a ${data.milestoneDays}-day streak on ${data.habit.name} with HabitGrid!"
                        )
                        isSharing = false
                        if (res.isFailure) {
                            onShareMessage("Couldn't export image right now. Please try again.")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .height(52.dp)
                    .testTag("milestone_share_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            color = Color(0xFF14161A),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color(0xFF14161A), modifier = Modifier.size(19.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSharing) "Preparing PNG..." else "Share Card",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF14161A)
                    )
                }
            }
        }

        if (confettiTrigger > 0) {
            ConfettiOverlay(
                triggerKey = confettiTrigger,
                colors = confettiColors,
                onFinished = { confettiTrigger = 0 }
            )
        }
    }
}
