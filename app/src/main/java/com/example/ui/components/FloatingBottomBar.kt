package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.example.haptics.HapticsEngine
import com.example.haptics.LocalHapticSettings
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressBounce
import kotlinx.coroutines.launch

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val fabIcon: ImageVector,
    val fabDescription: String
) {
    HABITS(
        label = "Habits",
        selectedIcon = Icons.Rounded.GridView,
        unselectedIcon = Icons.Outlined.GridView,
        fabIcon = Icons.Rounded.Add,
        fabDescription = "New Habit"
    ),
    TASKS(
        label = "Tasks",
        selectedIcon = Icons.Rounded.Checklist,
        unselectedIcon = Icons.Outlined.Checklist,
        fabIcon = Icons.Rounded.AddTask,
        fabDescription = "New Task"
    )
}

/**
 * Heavy-frosted liquid-glass floating bottom pill bar with a single sliding tonal active pill
 * that smoothly expands to show icon + label (strictly clipped mid-motion) paired with a
 * detached rounded-square morphing FAB on the bottom-right, aligned on the exact same midline.
 */
@Composable
fun FloatingBottomNavigationOverlay(
    activeTab: AppTab,
    backdrop: LiquidGlassBackdrop,
    onSelectTab: (AppTab) -> Unit,
    onFabClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val hapticSettings = LocalHapticSettings.current
    val dockScope = rememberCoroutineScope()
    val pillNudge = remember { Animatable(0f) }
    val dockSwitchThresholdPx = with(density) { 24.dp.toPx() }
    val dockMaxNudgePx = with(density) { 8.dp.toPx() }

    val barHeight = 60.dp
    val capsulePadding = 6.dp

    val pillSpring = MotionTokens.spatialDp
    val inactiveSlotWidth = 56.dp
    val activeSlotWidths = mapOf(
        AppTab.HABITS to 120.dp,
        AppTab.TASKS to 116.dp
    )

    val slotWidthHabits by animateDpAsState(
        targetValue = if (activeTab == AppTab.HABITS) activeSlotWidths.getValue(AppTab.HABITS) else inactiveSlotWidth,
        animationSpec = pillSpring,
        label = "slot_w_habits"
    )
    val slotWidthTasks by animateDpAsState(
        targetValue = if (activeTab == AppTab.TASKS) activeSlotWidths.getValue(AppTab.TASKS) else inactiveSlotWidth,
        animationSpec = pillSpring,
        label = "slot_w_tasks"
    )

    val targetPillOffset = when (activeTab) {
        AppTab.HABITS -> 0.dp
        AppTab.TASKS -> slotWidthHabits
    }
    val targetPillWidth = when (activeTab) {
        AppTab.HABITS -> slotWidthHabits
        AppTab.TASKS -> slotWidthTasks
    }

    val barOpacity = when {
        highContrast -> 0.94f
        isDark -> 0.82f
        else -> 0.86f
    }

    val activePillTint = when {
        highContrast -> scheme.primary
        isDark -> scheme.primaryContainer.copy(alpha = 0.94f)
        else -> lerp(scheme.primaryContainer, scheme.primary, 0.14f)
    }
    val activeContentColor = when {
        highContrast -> scheme.onPrimary
        else -> scheme.onPrimaryContainer
    }

    val fabTint = when {
        highContrast -> scheme.primary
        isDark -> scheme.primary.copy(alpha = 0.92f)
        else -> scheme.primary.copy(alpha = 0.92f)
    }
    val fabContentColor = scheme.onPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Heavy-frosted liquid-glass 2-tab capsule
            LiquidGlassSurface(
                backdrop = backdrop,
                shape = CircleShape,
                blurRadius = 30.dp,
                surfaceOpacityOverride = barOpacity,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .height(barHeight)
                    .pointerInput(activeTab) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onDragEnd = {
                                val targetTab = when {
                                    totalDrag >= dockSwitchThresholdPx && activeTab == AppTab.HABITS -> AppTab.TASKS
                                    totalDrag <= -dockSwitchThresholdPx && activeTab == AppTab.TASKS -> AppTab.HABITS
                                    else -> null
                                }
                                if (targetTab != null) {
                                    HapticsEngine.playTick(context, view, hapticSettings)
                                    onSelectTab(targetTab)
                                }
                                totalDrag = 0f
                                dockScope.launch {
                                    pillNudge.animateTo(0f, MotionTokens.bouncyFloat)
                                }
                            },
                            onDragCancel = {
                                totalDrag = 0f
                                dockScope.launch {
                                    pillNudge.animateTo(0f, MotionTokens.bouncyFloat)
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                totalDrag += dragAmount
                                val clampedNudge = (totalDrag * 0.18f).coerceIn(-dockMaxNudgePx, dockMaxNudgePx)
                                dockScope.launch {
                                    pillNudge.snapTo(clampedNudge)
                                }
                            }
                        )
                    }
                    .testTag("floating_bottom_nav_capsule")
            ) {
                Box(
                    modifier = Modifier
                        .padding(capsulePadding)
                        .fillMaxHeight()
                ) {
                    // Single physically sliding filled tonal pill strictly tracking the animated slot geometry
                    Box(
                        modifier = Modifier
                            .offset(x = targetPillOffset)
                            .width(targetPillWidth)
                            .fillMaxHeight()
                            .graphicsLayer { translationX = pillNudge.value }
                            .clip(CircleShape)
                            .background(activePillTint)
                    )

                    Row(
                        modifier = Modifier.fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val tabs = listOf(
                            AppTab.HABITS to slotWidthHabits,
                            AppTab.TASKS to slotWidthTasks
                        )
                        for ((tab, animatedWidth) in tabs) {
                            val isSelected = tab == activeTab
                            val targetW = activeSlotWidths.getValue(tab)
                            val revealFraction = ((animatedWidth - inactiveSlotWidth) / (targetW - inactiveSlotWidth))
                                .coerceIn(0f, 1f)
                            val labelAlpha by animateFloatAsState(
                                targetValue = if (isSelected && revealFraction > 0.25f) 1f else 0f,
                                animationSpec = MotionTokens.snappyFloat,
                                label = "tab_label_alpha_${tab.name}"
                            )
                            val tintColor = if (isSelected) activeContentColor else scheme.onSurfaceVariant
                            val tabInteraction = remember(tab) { MutableInteractionSource() }

                            Box(
                                modifier = Modifier
                                    .width(animatedWidth)
                                    .fillMaxHeight()
                                    .pressBounce(tabInteraction, pressedScale = 0.95f)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = tabInteraction,
                                        indication = ripple(bounded = true),
                                        role = Role.Tab
                                    ) {
                                        if (!isSelected) {
                                            HapticsEngine.playTick(context, view, hapticSettings)
                                            onSelectTab(tab)
                                        }
                                    }
                                    .semantics {
                                        selected = isSelected
                                        contentDescription = tab.label
                                    }
                                    .testTag("nav_tab_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clipToBounds()
                                        .padding(horizontal = (10f + 6f * revealFraction).dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = null,
                                        tint = tintColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    if (revealFraction > 0.08f) {
                                        Spacer(modifier = Modifier.width((6f * revealFraction).dp))
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                lineHeight = 16.sp,
                                                letterSpacing = (-0.1).sp
                                            ),
                                            color = tintColor,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.graphicsLayer {
                                                alpha = labelAlpha * revealFraction
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Detached bottom-right rounded-square heavy-frosted morphing FAB matching the exact capsule height & midline
            val fabInteraction = remember { MutableInteractionSource() }
            LiquidGlassSurface(
                backdrop = backdrop,
                shape = RoundedCornerShape(18.dp),
                blurRadius = 30.dp,
                tintColor = fabTint,
                surfaceOpacityOverride = if (highContrast) 0.98f else 0.92f,
                borderColorOverride = if (highContrast) scheme.onSurface else Color.White,
                shadowElevation = 12.dp,
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(barHeight)
                    .pressBounce(fabInteraction, pressedScale = 0.95f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(
                        interactionSource = fabInteraction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = {
                            HapticsEngine.playTick(context, view, hapticSettings)
                            onFabClick()
                        }
                    )
                    .semantics { contentDescription = activeTab.fabDescription }
                    .testTag("floating_morphing_fab")
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        (fadeIn(MotionTokens.snappyFloat) +
                            scaleIn(
                                initialScale = 0.72f,
                                animationSpec = MotionTokens.bouncyFloat
                            ))
                            .togetherWith(
                                fadeOut(MotionTokens.snappyFloat) +
                                    scaleOut(
                                        targetScale = 0.72f,
                                        animationSpec = MotionTokens.snappyFloat
                                    )
                            )
                    },
                    label = "morphing_fab_icon"
                ) { tab ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.fabIcon,
                            contentDescription = tab.fabDescription,
                            tint = fabContentColor,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }
    }
}
