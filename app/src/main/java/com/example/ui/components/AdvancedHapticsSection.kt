package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.haptics.HapticAction
import com.example.haptics.HapticPreviewKind
import com.example.haptics.HapticProfile
import com.example.haptics.HapticPulseLength
import com.example.haptics.HapticSettings
import com.example.haptics.HapticsEngine
import com.example.ui.theme.LocalHighContrast
import kotlin.math.roundToInt

data class HapticSettingsCallbacks(
    val onEnabledChange: (Boolean) -> Unit = {},
    val onProfileChange: (HapticProfile) -> Unit = {},
    val onIntensityChange: (Float) -> Unit = {},
    val onPulseLengthChange: (HapticPulseLength) -> Unit = {},
    val onDoublePulseConfirmChange: (Boolean) -> Unit = {},
    val onActionEnabledChange: (HapticAction, Boolean) -> Unit = { _, _ -> }
)

@Composable
fun AdvancedHapticsCard(
    settings: HapticSettings,
    callbacks: HapticSettingsCallbacks,
    sectionBorder: BorderStroke,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current

    val capabilities = remember(context) { HapticsEngine.getCapabilities(context) }
    val systemTouchEnabled = HapticsEngine.isSystemTouchHapticsEnabled(context)
    val hasMotor = capabilities.hasVibrator
    val controlsActive = hasMotor && settings.enabled

    var expanded by remember { mutableStateOf(false) }
    var showFineTuneOverride by remember { mutableStateOf(false) }
    var draftIntensity by remember(settings.intensity) { mutableFloatStateOf(settings.clampedIntensity) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = 460f, dampingRatio = 0.78f),
        label = "advanced_haptics_chevron"
    )
    val dividerColor = if (highContrast) scheme.outlineVariant else scheme.outlineVariant.copy(alpha = 0.45f)
    val percentLabel = "${(draftIntensity * 100f).roundToInt()}%"

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainer,
        border = sectionBorder,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            // Header row: icon + title + active profile summary + expand chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
                    .testTag("advanced_haptics_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (controlsActive) scheme.primaryContainer else scheme.surfaceContainerHighest,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = if (controlsActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Advanced Haptics",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    Text(
                        text = when {
                            !hasMotor -> "No vibration motor detected"
                            !settings.enabled -> "Off · tap to configure"
                            else -> "${settings.profile.label} · $percentLabel"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse Advanced Haptics" else "Expand Advanced Haptics",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(6.dp))

            // Master Toggle always reachable even when collapsed
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = hasMotor) {
                        val next = !settings.enabled
                        callbacks.onEnabledChange(next)
                        if (next) {
                            HapticsEngine.playProfilePreview(context, view, settings.profile, settings.copy(enabled = true))
                        }
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Enable Haptics",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (hasMotor) scheme.onSurface else scheme.onSurfaceVariant
                    )
                    Text(
                        text = "UI taps, tasks, check-ins & celebrations (alarms separate)",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = hasMotor && settings.enabled,
                    enabled = hasMotor,
                    onCheckedChange = { enabled ->
                        callbacks.onEnabledChange(enabled)
                        if (enabled) {
                            HapticsEngine.playProfilePreview(context, view, settings.profile, settings.copy(enabled = true))
                        }
                    },
                    modifier = Modifier.testTag("haptics_switch")
                )
            }

            // Subtle hardware / system setting helper note
            if (!hasMotor || !systemTouchEnabled || capabilities.isBasicMotorMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (!hasMotor || !systemTouchEnabled) {
                        scheme.secondaryContainer.copy(alpha = 0.72f)
                    } else {
                        scheme.surfaceContainerHighest.copy(alpha = 0.72f)
                    },
                    border = if (highContrast) BorderStroke(1.dp, scheme.outline) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                !hasMotor -> "This device doesn't have vibration hardware. Haptic controls are disabled."
                                !systemTouchEnabled -> "System touch vibration is turned off in Android Settings — enable it to feel haptics."
                                else -> "Basic motor mode — using fallback pulses"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .alpha(if (controlsActive) 1f else 0.48f),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HorizontalDivider(color = dividerColor)

                    // Haptic Feel Profile chips
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Haptic Feel Profile",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HapticProfile.entries.forEach { profile ->
                                val selected = settings.profile == profile
                                FilterChip(
                                    selected = selected,
                                    enabled = controlsActive,
                                    onClick = {
                                        callbacks.onProfileChange(profile)
                                        if (profile == HapticProfile.CUSTOM) {
                                            showFineTuneOverride = true
                                        }
                                        HapticsEngine.playProfilePreview(context, view, profile, settings)
                                    },
                                    label = {
                                        Text(
                                            text = profile.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1
                                        )
                                    },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = scheme.primaryContainer,
                                        selectedLabelColor = scheme.onPrimaryContainer
                                    ),
                                    border = if (highContrast) {
                                        BorderStroke(
                                            width = if (selected) 2.dp else 1.25.dp,
                                            color = if (selected) scheme.primary else scheme.outline
                                        )
                                    } else null,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("haptic_profile_${profile.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = settings.profile.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }

                    // Intensity Slider (30% - 100%)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Intensity",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            Surface(
                                shape = CircleShape,
                                color = scheme.primaryContainer.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = percentLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = scheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Slider(
                            value = draftIntensity,
                            enabled = controlsActive,
                            valueRange = HapticSettings.MIN_INTENSITY..HapticSettings.MAX_INTENSITY,
                            onValueChange = { value ->
                                val clamped = value.coerceIn(HapticSettings.MIN_INTENSITY, HapticSettings.MAX_INTENSITY)
                                draftIntensity = clamped
                                HapticsEngine.playIntensityPreview(context, view, settings.copy(intensity = clamped))
                            },
                            onValueChangeFinished = {
                                callbacks.onIntensityChange(draftIntensity)
                                HapticsEngine.playIntensityPreview(context, view, settings.copy(intensity = draftIntensity))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("haptic_intensity_slider")
                        )
                    }

                    // Fine-tune toggle & controls (expanded automatically on Custom)
                    val showFineTune = settings.profile == HapticProfile.CUSTOM || showFineTuneOverride
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = controlsActive) { showFineTuneOverride = !showFineTuneOverride }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Fine-tune feel",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.onSurface
                                )
                            }
                            Text(
                                text = if (showFineTune) "Hide" else "Show",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary
                            )
                        }

                        AnimatedVisibility(visible = showFineTune) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = scheme.surfaceContainerHigh,
                                border = if (highContrast) BorderStroke(1.dp, scheme.outline) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Sharpness / Pulse Length",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = scheme.onSurface
                                    )
                                    SingleChoiceSegmentedButtonRow(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        HapticPulseLength.entries.forEachIndexed { idx, length ->
                                            SegmentedButton(
                                                selected = settings.pulseLength == length,
                                                enabled = controlsActive,
                                                onClick = {
                                                    callbacks.onPulseLengthChange(length)
                                                    if (settings.profile != HapticProfile.CUSTOM) {
                                                        callbacks.onProfileChange(HapticProfile.CUSTOM)
                                                    }
                                                    val preview = settings.copy(
                                                        profile = HapticProfile.CUSTOM,
                                                        pulseLength = length
                                                    )
                                                    HapticsEngine.playQuickPreview(context, view, HapticPreviewKind.RUMBLE, preview)
                                                },
                                                shape = SegmentedButtonDefaults.itemShape(
                                                    index = idx,
                                                    count = HapticPulseLength.entries.size
                                                ),
                                                modifier = Modifier.testTag("haptic_pulse_${length.name.lowercase()}")
                                            ) {
                                                Text(length.label, maxLines = 1)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = controlsActive) {
                                                val next = !settings.doublePulseConfirm
                                                callbacks.onDoublePulseConfirmChange(next)
                                                if (settings.profile != HapticProfile.CUSTOM) {
                                                    callbacks.onProfileChange(HapticProfile.CUSTOM)
                                                }
                                                val preview = settings.copy(
                                                    profile = HapticProfile.CUSTOM,
                                                    doublePulseConfirm = next
                                                )
                                                HapticsEngine.playQuickPreview(context, view, HapticPreviewKind.CHECK, preview)
                                            }
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = "Double-pulse confirmations",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = scheme.onSurface
                                            )
                                            Text(
                                                text = "Two-beat thump on check-ins & task completion",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = settings.doublePulseConfirm,
                                            enabled = controlsActive,
                                            onCheckedChange = { next ->
                                                callbacks.onDoublePulseConfirmChange(next)
                                                if (settings.profile != HapticProfile.CUSTOM) {
                                                    callbacks.onProfileChange(HapticProfile.CUSTOM)
                                                }
                                                val preview = settings.copy(
                                                    profile = HapticProfile.CUSTOM,
                                                    doublePulseConfirm = next
                                                )
                                                HapticsEngine.playQuickPreview(context, view, HapticPreviewKind.CHECK, preview)
                                            },
                                            modifier = Modifier.testTag("haptic_double_pulse_switch")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live Preview Bar
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Live Preview",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HapticPreviewKind.entries.forEach { kind ->
                                val icon = when (kind) {
                                    HapticPreviewKind.TICK -> Icons.Rounded.TouchApp
                                    HapticPreviewKind.CHECK -> Icons.Rounded.CheckCircle
                                    HapticPreviewKind.RUMBLE -> Icons.Rounded.GraphicEq
                                    HapticPreviewKind.MILESTONE -> Icons.Rounded.AutoAwesome
                                }
                                OutlinedButton(
                                    onClick = { HapticsEngine.playQuickPreview(context, view, kind, settings) },
                                    enabled = hasMotor,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("haptic_preview_${kind.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(kind.label, maxLines = 1)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    // Per-Action Controls with inline preview buttons
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Per-Action Controls",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface
                        )
                        HapticAction.entries.forEachIndexed { index, action ->
                            val actionEnabled = settings.isActionEnabled(action)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = controlsActive) {
                                        val next = !actionEnabled
                                        callbacks.onActionEnabledChange(action, next)
                                        if (next) {
                                            HapticsEngine.playActionPreview(context, view, action, settings)
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(
                                        text = action.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = action.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { HapticsEngine.playActionPreview(context, view, action, settings) },
                                    enabled = hasMotor,
                                    modifier = Modifier.testTag("haptic_action_preview_${action.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Preview ${action.label}",
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Switch(
                                    checked = actionEnabled,
                                    enabled = controlsActive,
                                    onCheckedChange = { next ->
                                        callbacks.onActionEnabledChange(action, next)
                                        if (next) {
                                            HapticsEngine.playActionPreview(context, view, action, settings)
                                        }
                                    },
                                    modifier = Modifier.testTag("haptic_action_switch_${action.name.lowercase()}")
                                )
                            }
                            if (index < HapticAction.entries.lastIndex) {
                                HorizontalDivider(color = dividerColor.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }
    }
}
