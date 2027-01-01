package com.example.haptics

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.View
import kotlin.math.roundToInt

/**
 * Centralized tactile feedback engine for HabitGrid interactive UI actions.
 * Alarms and Streak Expiry notifications remain strictly controlled by Notifications & Alarms.
 */
object HapticsEngine {

    private const val SLIDER_PREVIEW_THROTTLE_MS = 95L

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var cachedVibrator: Vibrator? = null

    @Volatile
    private var cachedCapabilities: HapticCapabilities = HapticCapabilities()

    @Volatile
    private var currentSettings: HapticSettings = HapticSettings()

    @Volatile
    private var lastSliderPreviewElapsedMs: Long = 0L

    fun ensureInitialized(context: Context): HapticCapabilities {
        if (initialized) return cachedCapabilities
        synchronized(this) {
            if (initialized) return cachedCapabilities
            val appContext = context.applicationContext
            val vibrator = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            }.getOrNull()

            val hasMotor = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
            val hasAmp = if (hasMotor) {
                runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)
            } else false

            val supportsClick = checkPrimitive(vibrator, hasMotor, Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            }
            val supportsTick = checkPrimitive(vibrator, hasMotor, Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_TICK
            }
            val supportsLowTick = checkPrimitive(vibrator, hasMotor, Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            }
            val supportsSlowRise = checkPrimitive(vibrator, hasMotor, Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
            }
            val supportsThud = checkPrimitive(vibrator, hasMotor, Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_THUD
            }
            val supportsQuickRise = checkPrimitive(vibrator, hasMotor, Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
            }
            val supportsQuickFall = checkPrimitive(vibrator, hasMotor, Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
            }

            cachedVibrator = vibrator?.takeIf { hasMotor }
            cachedCapabilities = HapticCapabilities(
                hasVibrator = hasMotor,
                hasAmplitudeControl = hasAmp,
                supportsClick = supportsClick,
                supportsTick = supportsTick,
                supportsLowTick = supportsLowTick,
                supportsSlowRise = supportsSlowRise,
                supportsThud = supportsThud,
                supportsQuickRise = supportsQuickRise,
                supportsQuickFall = supportsQuickFall
            )
            initialized = true
            return cachedCapabilities
        }
    }

    private inline fun checkPrimitive(
        vibrator: Vibrator?,
        hasMotor: Boolean,
        minSdk: Int,
        primitiveProvider: () -> Int
    ): Boolean {
        if (!hasMotor || vibrator == null || Build.VERSION.SDK_INT < minSdk) return false
        return runCatching {
            vibrator.areAllPrimitivesSupported(primitiveProvider())
        }.getOrDefault(false)
    }

    fun updateSettings(settings: HapticSettings) {
        currentSettings = settings
    }

    fun getCurrentSettings(): HapticSettings = currentSettings

    fun getCapabilities(context: Context): HapticCapabilities = ensureInitialized(context)

    fun isSystemTouchHapticsEnabled(context: Context): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) != 0
        }.getOrDefault(true)
    }

    private fun canVibrate(
        context: Context,
        view: View?,
        settings: HapticSettings,
        action: HapticAction?,
        ignoreEnabledFlags: Boolean = false
    ): Boolean {
        val caps = ensureInitialized(context)
        if (!caps.hasVibrator || cachedVibrator == null) return false
        if (!ignoreEnabledFlags) {
            if (!settings.enabled) return false
            if (action != null && !settings.isActionEnabled(action)) return false
        }
        if (view != null && !view.isHapticFeedbackEnabled) return false
        if (!isSystemTouchHapticsEnabled(context)) return false
        val audioManager = runCatching {
            context.getSystemService(AudioManager::class.java)
        }.getOrNull()
        if (audioManager?.ringerMode == AudioManager.RINGER_MODE_SILENT) return false
        return true
    }

    private fun dispatch(effect: VibrationEffect?) {
        if (effect == null) return
        val vibrator = cachedVibrator ?: return
        runCatching {
            vibrator.cancel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttrs)
            }
        }
    }

    private fun scaleAmp(base: Int, settings: HapticSettings, caps: HapticCapabilities): Int {
        if (!caps.hasAmplitudeControl) return VibrationEffect.DEFAULT_AMPLITUDE
        return (base * settings.clampedIntensity).roundToInt().coerceIn(24, 255)
    }

    private fun scalePrim(base: Float, settings: HapticSettings): Float {
        return (base * settings.clampedIntensity).coerceIn(0.12f, 1.0f)
    }

    private fun scaleDur(baseMs: Long, settings: HapticSettings): Long {
        val mult = if (settings.profile == HapticProfile.CUSTOM) {
            settings.pulseLength.durationMultiplier
        } else {
            when (settings.profile) {
                HapticProfile.CRISP -> 0.78f
                HapticProfile.RUMBLE -> 1.12f
                HapticProfile.EXPRESSIVE -> 1.05f
                HapticProfile.SOFT -> 0.85f
                HapticProfile.CUSTOM -> settings.pulseLength.durationMultiplier
            }
        }
        return (baseMs * mult).roundToInt().coerceAtLeast(8).toLong()
    }

    private fun shouldDoublePulse(settings: HapticSettings): Boolean = when (settings.profile) {
        HapticProfile.CRISP -> false
        HapticProfile.RUMBLE -> true
        HapticProfile.EXPRESSIVE -> true
        HapticProfile.SOFT -> false
        HapticProfile.CUSTOM -> settings.doublePulseConfirm
    }

    // --- Effect Builders ---

    private fun buildTickEffect(caps: HapticCapabilities, settings: HapticSettings): VibrationEffect? = runCatching {
        when {
            settings.profile == HapticProfile.SOFT && caps.supportsLowTick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.36f, settings), 0)
                    .compose()
            }
            settings.profile == HapticProfile.RUMBLE && caps.supportsLowTick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.56f, settings), 0)
                    .compose()
            }
            caps.supportsTick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val base = if (settings.profile == HapticProfile.CRISP) 0.74f else 0.50f
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scalePrim(base, settings), 0)
                    .compose()
            }
            else -> {
                val baseMs = if (settings.profile == HapticProfile.CRISP) 12L else 16L
                val baseAmp = if (settings.profile == HapticProfile.SOFT) 75 else if (settings.profile == HapticProfile.CRISP) 150 else 110
                VibrationEffect.createOneShot(scaleDur(baseMs, settings), scaleAmp(baseAmp, settings, caps))
            }
        }
    }.getOrNull()

    private fun buildCheckEffect(caps: HapticCapabilities, settings: HapticSettings): VibrationEffect? = runCatching {
        val double = shouldDoublePulse(settings)
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                settings.profile == HapticProfile.RUMBLE &&
                caps.supportsLowTick && caps.supportsThud -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.58f, settings), 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scalePrim(0.72f, settings), 22)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                settings.profile == HapticProfile.EXPRESSIVE &&
                caps.supportsClick && caps.supportsQuickRise -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scalePrim(0.62f, settings), 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, scalePrim(0.78f, settings), 18)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.supportsClick -> {
                val comp = VibrationEffect.startComposition()
                    .addPrimitive(
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                        scalePrim(if (settings.profile == HapticProfile.SOFT) 0.48f else 0.78f, settings),
                        0
                    )
                if (double) {
                    val tailPrim = if (caps.supportsThud && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        VibrationEffect.Composition.PRIMITIVE_THUD
                    } else if (caps.supportsTick) {
                        VibrationEffect.Composition.PRIMITIVE_TICK
                    } else {
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    }
                    comp.addPrimitive(tailPrim, scalePrim(0.68f, settings), 26)
                }
                comp.compose()
            }
            double -> {
                val t1 = scaleDur(16L, settings)
                val t2 = scaleDur(28L, settings)
                val a1 = scaleAmp(if (settings.profile == HapticProfile.SOFT) 75 else 115, settings, caps)
                val a2 = scaleAmp(if (settings.profile == HapticProfile.SOFT) 115 else 175, settings, caps)
                VibrationEffect.createWaveform(longArrayOf(0L, t1, 20L, t2), intArrayOf(0, a1, 0, a2), -1)
            }
            else -> {
                val baseAmp = if (settings.profile == HapticProfile.SOFT) 95 else 165
                VibrationEffect.createOneShot(scaleDur(20L, settings), scaleAmp(baseAmp, settings, caps))
            }
        }
    }.getOrNull()

    private fun buildRumbleEffect(caps: HapticCapabilities, settings: HapticSettings): VibrationEffect? = runCatching {
        when {
            settings.profile == HapticProfile.CRISP && caps.supportsClick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val comp = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scalePrim(0.90f, settings), 0)
                if (caps.supportsLowTick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.76f, settings), 20)
                }
                comp.compose()
            }
            settings.profile == HapticProfile.SOFT && caps.supportsLowTick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.45f, settings), 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.55f, settings), 30)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && caps.supportsLowTick && caps.supportsThud -> {
                val comp = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.72f, settings), 0)
                if (shouldDoublePulse(settings)) {
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scalePrim(0.92f, settings), 28)
                } else {
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scalePrim(0.76f, settings), 0)
                }
                comp.compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && caps.supportsSlowRise && caps.supportsThud -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, scalePrim(0.68f, settings), 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scalePrim(0.88f, settings), 18)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.supportsSlowRise && caps.supportsQuickFall -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, scalePrim(0.66f, settings), 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, scalePrim(0.48f, settings), 20)
                    .compose()
            }
            else -> {
                val t1 = scaleDur(22L, settings)
                val t2 = scaleDur(42L, settings)
                val a1 = scaleAmp(if (settings.profile == HapticProfile.SOFT) 65 else 95, settings, caps)
                val a2 = scaleAmp(if (settings.profile == HapticProfile.SOFT) 115 else 172, settings, caps)
                if (shouldDoublePulse(settings)) {
                    VibrationEffect.createWaveform(longArrayOf(0L, t1, 18L, t2), intArrayOf(0, a1, 0, a2), -1)
                } else {
                    VibrationEffect.createOneShot(t2, a2)
                }
            }
        }
    }.getOrNull()

    private fun buildUndoEffect(caps: HapticCapabilities, settings: HapticSettings): VibrationEffect? = runCatching {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && caps.supportsLowTick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scalePrim(0.36f, settings), 0)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.supportsQuickFall -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, scalePrim(0.34f, settings), 0)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.supportsTick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scalePrim(0.32f, settings), 0)
                    .compose()
            }
            else -> {
                VibrationEffect.createOneShot(scaleDur(14L, settings), scaleAmp(68, settings, caps))
            }
        }
    }.getOrNull()

    private fun buildMilestoneEffect(caps: HapticCapabilities, settings: HapticSettings): VibrationEffect? = runCatching {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                caps.supportsQuickRise && caps.supportsThud && caps.supportsClick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scalePrim(0.65f, settings), 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, scalePrim(0.82f, settings), 32)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scalePrim(0.95f, settings), 42)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.supportsQuickRise && caps.supportsClick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scalePrim(0.62f, settings), 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, scalePrim(0.84f, settings), 36)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scalePrim(0.92f, settings), 42)
                    .compose()
            }
            else -> {
                val t1 = scaleDur(18L, settings)
                val t2 = scaleDur(26L, settings)
                val t3 = scaleDur(48L, settings)
                val a1 = scaleAmp(95, settings, caps)
                val a2 = scaleAmp(150, settings, caps)
                val a3 = scaleAmp(215, settings, caps)
                VibrationEffect.createWaveform(
                    longArrayOf(0L, t1, 24L, t2, 26L, t3),
                    intArrayOf(0, a1, 0, a2, 0, a3),
                    -1
                )
            }
        }
    }.getOrNull()

    private fun buildDragGrabEffect(caps: HapticCapabilities, settings: HapticSettings): VibrationEffect? = runCatching {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && caps.supportsThud -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scalePrim(0.68f, settings), 0)
                    .compose()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.supportsClick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scalePrim(0.68f, settings), 0)
                    .compose()
            }
            else -> {
                VibrationEffect.createOneShot(scaleDur(28L, settings), scaleAmp(145, settings, caps))
            }
        }
    }.getOrNull()

    // --- Public Action Dispatchers ---

    fun playTick(
        context: Context,
        view: View? = null,
        settings: HapticSettings = currentSettings,
        isPreview: Boolean = false
    ) {
        if (!canVibrate(context, view, settings, HapticAction.NAV_AND_PILLS, ignoreEnabledFlags = isPreview)) return
        dispatch(buildTickEffect(cachedCapabilities, settings))
    }

    fun playHabitCheck(
        context: Context,
        view: View? = null,
        isCompleting: Boolean,
        settings: HapticSettings = currentSettings
    ) {
        if (!canVibrate(context, view, settings, HapticAction.HABIT_CHECK_IN)) return
        val effect = if (isCompleting) buildCheckEffect(cachedCapabilities, settings) else buildUndoEffect(cachedCapabilities, settings)
        dispatch(effect)
    }

    fun playHabitStep(
        context: Context,
        view: View? = null,
        hitTarget: Boolean,
        settings: HapticSettings = currentSettings
    ) {
        if (!canVibrate(context, view, settings, HapticAction.HABIT_CHECK_IN)) return
        val effect = if (hitTarget) buildCheckEffect(cachedCapabilities, settings) else buildTickEffect(cachedCapabilities, settings)
        dispatch(effect)
    }

    fun playTaskComplete(
        context: Context,
        view: View? = null,
        settings: HapticSettings = currentSettings,
        isPreview: Boolean = false
    ) {
        if (!canVibrate(context, view, settings, HapticAction.TASK_COMPLETE, ignoreEnabledFlags = isPreview)) return
        dispatch(buildRumbleEffect(cachedCapabilities, settings))
    }

    fun playTaskUndo(
        context: Context,
        view: View? = null,
        settings: HapticSettings = currentSettings,
        isPreview: Boolean = false
    ) {
        if (!canVibrate(context, view, settings, HapticAction.TASK_UNDO, ignoreEnabledFlags = isPreview)) return
        dispatch(buildUndoEffect(cachedCapabilities, settings))
    }

    fun playMilestone(
        context: Context,
        view: View? = null,
        settings: HapticSettings = currentSettings,
        isPreview: Boolean = false
    ) {
        if (!canVibrate(context, view, settings, HapticAction.MILESTONE_REWARD, ignoreEnabledFlags = isPreview)) return
        dispatch(buildMilestoneEffect(cachedCapabilities, settings))
    }

    fun playDragGrab(
        context: Context,
        view: View? = null,
        settings: HapticSettings = currentSettings,
        isPreview: Boolean = false
    ) {
        if (!canVibrate(context, view, settings, HapticAction.DRAG_REORDER, ignoreEnabledFlags = isPreview)) return
        dispatch(buildDragGrabEffect(cachedCapabilities, settings))
    }

    fun playDragSnap(
        context: Context,
        view: View? = null,
        settings: HapticSettings = currentSettings,
        isPreview: Boolean = false
    ) {
        if (!canVibrate(context, view, settings, HapticAction.DRAG_REORDER, ignoreEnabledFlags = isPreview)) return
        dispatch(buildTickEffect(cachedCapabilities, settings))
    }

    fun playWrappedSlide(
        context: Context,
        view: View? = null,
        isFinale: Boolean,
        settings: HapticSettings = currentSettings,
        isPreview: Boolean = false
    ) {
        if (!canVibrate(context, view, settings, HapticAction.WRAPPED_TRANSITIONS, ignoreEnabledFlags = isPreview)) return
        val effect = if (isFinale) buildMilestoneEffect(cachedCapabilities, settings) else buildTickEffect(cachedCapabilities, settings)
        dispatch(effect)
    }

    fun playIntensityPreview(
        context: Context,
        view: View? = null,
        settings: HapticSettings
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSliderPreviewElapsedMs < SLIDER_PREVIEW_THROTTLE_MS) return
        lastSliderPreviewElapsedMs = now
        if (!canVibrate(context, view, settings, action = null, ignoreEnabledFlags = true)) return
        dispatch(buildTickEffect(cachedCapabilities, settings))
    }

    fun playProfilePreview(
        context: Context,
        view: View? = null,
        profile: HapticProfile,
        settings: HapticSettings
    ) {
        val previewSettings = settings.copy(profile = profile)
        if (!canVibrate(context, view, previewSettings, action = null, ignoreEnabledFlags = true)) return
        val effect = when (profile) {
            HapticProfile.CRISP -> buildTickEffect(cachedCapabilities, previewSettings)
            HapticProfile.RUMBLE -> buildRumbleEffect(cachedCapabilities, previewSettings)
            HapticProfile.EXPRESSIVE -> buildMilestoneEffect(cachedCapabilities, previewSettings)
            HapticProfile.SOFT -> buildUndoEffect(cachedCapabilities, previewSettings)
            HapticProfile.CUSTOM -> buildCheckEffect(cachedCapabilities, previewSettings)
        }
        dispatch(effect)
    }

    fun playActionPreview(
        context: Context,
        view: View? = null,
        action: HapticAction,
        settings: HapticSettings
    ) {
        when (action) {
            HapticAction.HABIT_CHECK_IN -> {
                if (canVibrate(context, view, settings, null, ignoreEnabledFlags = true)) {
                    dispatch(buildCheckEffect(cachedCapabilities, settings))
                }
            }
            HapticAction.TASK_COMPLETE -> playTaskComplete(context, view, settings, isPreview = true)
            HapticAction.TASK_UNDO -> playTaskUndo(context, view, settings, isPreview = true)
            HapticAction.MILESTONE_REWARD -> playMilestone(context, view, settings, isPreview = true)
            HapticAction.DRAG_REORDER -> playDragGrab(context, view, settings, isPreview = true)
            HapticAction.NAV_AND_PILLS -> playTick(context, view, settings, isPreview = true)
            HapticAction.WRAPPED_TRANSITIONS -> playWrappedSlide(context, view, isFinale = false, settings = settings, isPreview = true)
        }
    }

    fun playQuickPreview(
        context: Context,
        view: View? = null,
        kind: HapticPreviewKind,
        settings: HapticSettings
    ) {
        if (!canVibrate(context, view, settings, action = null, ignoreEnabledFlags = true)) return
        val effect = when (kind) {
            HapticPreviewKind.TICK -> buildTickEffect(cachedCapabilities, settings)
            HapticPreviewKind.CHECK -> buildCheckEffect(cachedCapabilities, settings)
            HapticPreviewKind.RUMBLE -> buildRumbleEffect(cachedCapabilities, settings)
            HapticPreviewKind.MILESTONE -> buildMilestoneEffect(cachedCapabilities, settings)
        }
        dispatch(effect)
    }
}
