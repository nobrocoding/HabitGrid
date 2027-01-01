package com.example.haptics

import androidx.compose.runtime.compositionLocalOf
import kotlinx.serialization.Serializable

@Serializable
enum class HapticProfile(
    val label: String,
    val description: String
) {
    CRISP("Crisp", "Sharp mechanical ticks"),
    RUMBLE("Rumble", "Warm low-end thud"),
    EXPRESSIVE("Expressive", "Distinct rich patterns"),
    SOFT("Soft", "Gentle minimal pulses"),
    CUSTOM("Custom", "Fine-tuned feel");

    companion object {
        fun fromName(name: String?): HapticProfile =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: RUMBLE
    }
}

@Serializable
enum class HapticPulseLength(
    val label: String,
    val durationMultiplier: Float
) {
    SHORT("Short", 0.72f),
    BALANCED("Balanced", 1.0f),
    DEEP("Deep", 1.38f);

    companion object {
        fun fromName(name: String?): HapticPulseLength =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: BALANCED
    }
}

enum class HapticAction(
    val label: String,
    val subtitle: String
) {
    HABIT_CHECK_IN("Habit check-in & counters", "Toggles and + / − steps"),
    TASK_COMPLETE("Task completion", "Default: warm low-end Rumble"),
    TASK_UNDO("Task undo", "Softer reverse pulse"),
    MILESTONE_REWARD("Milestones & Revive Coins", "Celebratory streak burst"),
    DRAG_REORDER("Drag-to-reorder", "Pickup grab & swap snap ticks"),
    NAV_AND_PILLS("Bottom nav & segmented pills", "Tabs, filters & pill buttons"),
    WRAPPED_TRANSITIONS("Wrapped story transitions", "Slide flips & finale reveal")
}

enum class HapticPreviewKind(val label: String) {
    TICK("Tick"),
    CHECK("Check"),
    RUMBLE("Rumble"),
    MILESTONE("Milestone")
}

data class HapticSettings(
    val enabled: Boolean = true,
    val profile: HapticProfile = HapticProfile.RUMBLE,
    val intensity: Float = 0.85f,
    val pulseLength: HapticPulseLength = HapticPulseLength.BALANCED,
    val doublePulseConfirm: Boolean = true,
    val habitCheckInEnabled: Boolean = true,
    val taskCompleteEnabled: Boolean = true,
    val taskUndoEnabled: Boolean = true,
    val milestoneRewardEnabled: Boolean = true,
    val dragReorderEnabled: Boolean = true,
    val navAndPillsEnabled: Boolean = true,
    val wrappedTransitionsEnabled: Boolean = true
) {
    val clampedIntensity: Float
        get() = intensity.coerceIn(MIN_INTENSITY, MAX_INTENSITY)

    fun isActionEnabled(action: HapticAction): Boolean = when (action) {
        HapticAction.HABIT_CHECK_IN -> habitCheckInEnabled
        HapticAction.TASK_COMPLETE -> taskCompleteEnabled
        HapticAction.TASK_UNDO -> taskUndoEnabled
        HapticAction.MILESTONE_REWARD -> milestoneRewardEnabled
        HapticAction.DRAG_REORDER -> dragReorderEnabled
        HapticAction.NAV_AND_PILLS -> navAndPillsEnabled
        HapticAction.WRAPPED_TRANSITIONS -> wrappedTransitionsEnabled
    }

    companion object {
        const val MIN_INTENSITY = 0.30f
        const val MAX_INTENSITY = 1.00f
    }
}

data class HapticCapabilities(
    val hasVibrator: Boolean = false,
    val hasAmplitudeControl: Boolean = false,
    val supportsClick: Boolean = false,
    val supportsTick: Boolean = false,
    val supportsLowTick: Boolean = false,
    val supportsSlowRise: Boolean = false,
    val supportsThud: Boolean = false,
    val supportsQuickRise: Boolean = false,
    val supportsQuickFall: Boolean = false
) {
    val hasAnyPrimitives: Boolean
        get() = supportsClick || supportsTick || supportsLowTick ||
            supportsSlowRise || supportsThud || supportsQuickRise || supportsQuickFall

    val isBasicMotorMode: Boolean
        get() = hasVibrator && !hasAmplitudeControl && !hasAnyPrimitives
}

val LocalHapticSettings = compositionLocalOf { HapticSettings() }
