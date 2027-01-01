package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.data.local.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class CelebrationType {
    ALL_COMPLETE_TODAY,
    MILESTONE_COIN_EARNED,
    STREAK_REVIVED
}

/**
 * Ringer-mode-aware celebration feedback:
 * - Normal / Ring mode: confetti + sound + haptics (respecting user toggles)
 * - Vibrate mode: confetti + haptics (no sound)
 * - Silent mode: visual confetti only (no sound, no vibration)
 */
object CelebrationFeedback {
    suspend fun triggerFeedback(
        context: Context,
        view: View,
        preferences: UserPreferences,
        type: CelebrationType
    ) {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

        val allowHaptics = preferences.hapticsEnabled && ringerMode != AudioManager.RINGER_MODE_SILENT
        val allowSound = preferences.celebrationSoundEnabled && ringerMode == AudioManager.RINGER_MODE_NORMAL

        if (allowHaptics) {
            com.example.haptics.HapticsEngine.playMilestone(
                context = context,
                view = view,
                settings = preferences.toHapticSettings()
            )
        }
        if (allowSound) {
            withContext(Dispatchers.Default) {
                runCatching {
                    val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
                    when (type) {
                        CelebrationType.MILESTONE_COIN_EARNED -> {
                            tone.startTone(ToneGenerator.TONE_PROP_ACK, 120)
                            Thread.sleep(130)
                            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
                        }
                        CelebrationType.STREAK_REVIVED -> {
                            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                        }
                        CelebrationType.ALL_COMPLETE_TODAY -> {
                            tone.startTone(ToneGenerator.TONE_PROP_ACK, 150)
                        }
                    }
                    Thread.sleep(220)
                    tone.release()
                }
            }
        }
    }

    fun performTickHaptic(view: View, enabled: Boolean) {
        if (enabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun performConfirmHaptic(view: View, enabled: Boolean) {
        if (enabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
    }
}

private data class ConfettiParticle(
    val xFraction: Float,
    val startY: Float,
    val velocityY: Float,
    val driftX: Float,
    val wobblePhase: Float,
    val sizeDp: Float,
    val rotationSpeed: Float,
    val colorIndex: Int,
    val isCircle: Boolean
)

/**
 * Lightweight, zero-dependency Compose Canvas confetti burst overlay.
 */
@Composable
fun ConfettiOverlay(
    triggerKey: Int,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    if (triggerKey == 0) return

    val progress = remember(triggerKey) { Animatable(0f) }
    val particles = remember(triggerKey) {
        val rng = Random(triggerKey.toLong() * 31L + 7L)
        List(56) {
            ConfettiParticle(
                xFraction = rng.nextFloat(),
                startY = -rng.nextFloat() * 0.25f,
                velocityY = 0.85f + rng.nextFloat() * 0.85f,
                driftX = (rng.nextFloat() - 0.5f) * 0.28f,
                wobblePhase = rng.nextFloat() * 6.28f,
                sizeDp = 6f + rng.nextFloat() * 6f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 720f,
                colorIndex = rng.nextInt(colors.size.coerceAtLeast(1)),
                isCircle = rng.nextBoolean()
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1900, easing = LinearEasing)
        )
        onFinished()
    }

    val t = progress.value
    val fade = if (t > 0.72f) ((1f - t) / 0.28f).coerceIn(0f, 1f) else 1f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val densityScale = density
        for (p in particles) {
            val baseColor = colors.getOrElse(p.colorIndex) { Color(0xFFF5C85B) }
            val alphaColor = baseColor.copy(alpha = fade)
            val px = (p.xFraction + p.driftX * t + sin(t * 7f + p.wobblePhase) * 0.025f) * w
            val py = (p.startY + p.velocityY * t) * h
            val sz = p.sizeDp * densityScale
            if (py in -sz..(h + sz)) {
                val angle = p.rotationSpeed * t + cos(p.wobblePhase) * 35f
                rotate(degrees = angle, pivot = Offset(px, py)) {
                    if (p.isCircle) {
                        drawCircle(
                            color = alphaColor,
                            radius = sz * 0.45f,
                            center = Offset(px, py)
                        )
                    } else {
                        drawRect(
                            color = alphaColor,
                            topLeft = Offset(px - sz * 0.5f, py - sz * 0.3f),
                            size = Size(sz, sz * 0.6f)
                        )
                    }
                }
            }
        }
    }
}
