package com.example.ui.screens

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.local.HabitEntity
import com.example.di.AppContainer
import com.example.notifications.HabitReminderScheduler
import com.example.ui.components.IconRegistry
import com.example.ui.theme.HabitGridTheme
import com.example.ui.theme.LocalHighContrast
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.sp
import com.example.domain.StreakCalculator
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AlarmQuadrant {
    COMPLETE,        // Top-Left of X
    REMIND_LATER,    // Top-Right of X
    SNOOZE,          // Bottom-Left of X
    SKIP_DAY         // Bottom-Right of X
}

class HabitAlarmActivity : ComponentActivity() {

    private data class AlarmPayload(
        val habitId: Long,
        val habitName: String,
        val iconKey: String,
        val colorArgb: Long,
        val streak: Int,
        val scheduledLabel: String,
        val isPreview: Boolean,
        val previewLabel: String
    )

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var audioModeLabel: String = "Ring"
    private var ringerMode: Int = AudioManager.RINGER_MODE_NORMAL
    private val payloadState = mutableStateOf(
        AlarmPayload(
            habitId = -1L,
            habitName = "Habit Reminder",
            iconKey = "fitness_center",
            colorArgb = 0xFF2E7D52L,
            streak = 0,
            scheduledLabel = "Now",
            isPreview = false,
            previewLabel = "PREVIEW"
        )
    )

    private fun extractPayload(src: Intent): AlarmPayload = AlarmPayload(
        habitId = src.getLongExtra(EXTRA_HABIT_ID, -1L),
        habitName = src.getStringExtra(EXTRA_HABIT_NAME) ?: "Habit Reminder",
        iconKey = src.getStringExtra(EXTRA_ICON_KEY) ?: "fitness_center",
        colorArgb = src.getLongExtra(EXTRA_COLOR_ARGB, 0xFF2E7D52L),
        streak = src.getIntExtra(EXTRA_STREAK, 0),
        scheduledLabel = src.getStringExtra(EXTRA_SCHEDULED_LABEL) ?: "Now",
        isPreview = src.getBooleanExtra(EXTRA_IS_PREVIEW, false),
        previewLabel = src.getStringExtra(EXTRA_PREVIEW_LABEL) ?: "PREVIEW"
    )

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val updated = extractPayload(intent)
        payloadState.value = updated
        stopAlarmFeedback()
        if (!updated.isPreview) {
            val container = AppContainer.get(applicationContext)
            lifecycleScope.launch {
                val p = runCatching { container.preferencesRepository.getPreferences() }.getOrNull()
                startAlarmFeedback(
                    ringerMode,
                    ringInSilent = p?.ringAlarmInSilentMode ?: false,
                    vibrateEnabled = p?.vibrateWithAlarm ?: true
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenFlags()

        val initialPayload = extractPayload(intent)
        payloadState.value = initialPayload

        val audioManager = getSystemService(AudioManager::class.java)
        ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        audioModeLabel = when (ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent Mode"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate Mode"
            else -> "Ring Mode"
        }

        val container = AppContainer.get(applicationContext)

        if (!initialPayload.isPreview) {
            lifecycleScope.launch {
                val p = runCatching { container.preferencesRepository.getPreferences() }.getOrNull()
                val ringInSilent = p?.ringAlarmInSilentMode ?: false
                val vibrateEnabled = p?.vibrateWithAlarm ?: true
                startAlarmFeedback(ringerMode, ringInSilent = ringInSilent, vibrateEnabled = vibrateEnabled)
            }
        }

        setContent {
            val payload by payloadState
            val prefs by container.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.local.UserPreferences()
            )
            val visualTheme = com.example.notifications.AlarmVisualTheme.fromName(prefs.alarmVisualThemeName)
            HabitGridTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.useDynamicColor,
                seedPalette = prefs.seedPalette,
                highContrast = prefs.highContrastEnabled
            ) {
                HabitAlarmScreen(
                    habitName = payload.habitName,
                    iconKey = payload.iconKey,
                    accentColor = Color(payload.colorArgb),
                    streak = payload.streak,
                    scheduledLabel = payload.scheduledLabel,
                    ringerMode = ringerMode,
                    audioModeLabel = audioModeLabel,
                    isPreview = payload.isPreview,
                    previewLabel = payload.previewLabel,
                    visualTheme = visualTheme,
                    showStreak = prefs.alarmShowStreak,
                    showCoinProgress = prefs.alarmShowReviveCoinProgress,
                    showAmbientGlow = prefs.alarmShowAmbientGlow,
                    defaultRemindLaterMinutes = prefs.alarmRemindLaterMinutes,
                    defaultSnoozeMinutes = prefs.alarmSnoozeMinutes,
                    onCompleteHabit = {
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, payload.habitId)
                        if (!payload.isPreview && payload.habitId > 0L) {
                            lifecycleScope.launch {
                                container.habitRepository.markCompletedToday(payload.habitId)
                                finish()
                            }
                        } else {
                            finish()
                        }
                    },
                    onRemindLater = { minutes ->
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, payload.habitId)
                        if (!payload.isPreview && payload.habitId > 0L) {
                            HabitReminderScheduler.scheduleSnooze(applicationContext, payload.habitId, minutes)
                        }
                        finish()
                    },
                    onSnooze = { minutes ->
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, payload.habitId)
                        if (!payload.isPreview && payload.habitId > 0L) {
                            HabitReminderScheduler.scheduleSnooze(applicationContext, payload.habitId, minutes)
                        }
                        finish()
                    },
                    onSkipConfirmed = {
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, payload.habitId)
                        finish()
                    }
                )
            }
        }
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguard = getSystemService(KeyguardManager::class.java)
            keyguard?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }

    private fun startAlarmFeedback(
        mode: Int,
        ringInSilent: Boolean = false,
        vibrateEnabled: Boolean = true
    ) {
        when (mode) {
            AudioManager.RINGER_MODE_SILENT -> {
                if (ringInSilent) {
                    if (vibrateEnabled) startVibration()
                    playAlarmRingtone()
                }
                // Otherwise strictly visual only: zero sound, zero vibration
            }
            AudioManager.RINGER_MODE_VIBRATE -> {
                if (vibrateEnabled) startVibration()
                if (ringInSilent) playAlarmRingtone()
            }
            else -> {
                if (vibrateEnabled) startVibration()
                playAlarmRingtone()
            }
        }
    }

    private fun playAlarmRingtone() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(applicationContext, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
        }
    }

    private fun startVibration() {
        runCatching {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
            val pattern = longArrayOf(0, 500, 400, 500, 900)
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopAlarmFeedback() {
        runCatching { ringtone?.stop() }
        runCatching { vibrator?.cancel() }
        ringtone = null
        vibrator = null
    }

    override fun onDestroy() {
        stopAlarmFeedback()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_HABIT_ID = "alarm_habit_id"
        const val EXTRA_HABIT_NAME = "alarm_habit_name"
        const val EXTRA_ICON_KEY = "alarm_icon_key"
        const val EXTRA_COLOR_ARGB = "alarm_color_argb"
        const val EXTRA_STREAK = "alarm_streak"
        const val EXTRA_SCHEDULED_LABEL = "alarm_scheduled_label"
        const val EXTRA_IS_PREVIEW = "alarm_is_preview"
        const val EXTRA_PREVIEW_LABEL = "alarm_preview_label"

        fun createIntent(
            context: Context,
            habitId: Long,
            habitName: String,
            iconKey: String,
            colorArgb: Long,
            streak: Int,
            scheduledLabel: String,
            isPreview: Boolean,
            previewLabel: String = "PREVIEW"
        ): Intent = Intent(context, HabitAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_ICON_KEY, iconKey)
            putExtra(EXTRA_COLOR_ARGB, colorArgb)
            putExtra(EXTRA_STREAK, streak)
            putExtra(EXTRA_SCHEDULED_LABEL, scheduledLabel)
            putExtra(EXTRA_IS_PREVIEW, isPreview)
            putExtra(EXTRA_PREVIEW_LABEL, previewLabel)
        }

        fun launchPreview(context: Context, habit: HabitEntity, streak: Int) {
            runCatching {
                context.startActivity(
                    createIntent(
                        context = context,
                        habitId = habit.id,
                        habitName = habit.name,
                        iconKey = habit.iconKey,
                        colorArgb = habit.colorArgb,
                        streak = streak,
                        scheduledLabel = habit.formattedScheduledTime() ?: "07:00 AM",
                        isPreview = true
                    )
                )
            }
        }
    }
}

@Composable
private fun HabitAlarmScreen(
    habitName: String,
    iconKey: String,
    accentColor: Color,
    streak: Int,
    scheduledLabel: String,
    ringerMode: Int,
    audioModeLabel: String,
    isPreview: Boolean,
    previewLabel: String = "PREVIEW",
    visualTheme: com.example.notifications.AlarmVisualTheme = com.example.notifications.AlarmVisualTheme.MINIMAL_CALM,
    showStreak: Boolean = true,
    showCoinProgress: Boolean = true,
    showAmbientGlow: Boolean = true,
    defaultRemindLaterMinutes: Int = 30,
    defaultSnoozeMinutes: Int = 10,
    onCompleteHabit: () -> Unit,
    onRemindLater: (Int) -> Unit,
    onSnooze: (Int) -> Unit,
    onSkipConfirmed: () -> Unit
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { 58.dp.toPx() }
    val maxDragPx = with(density) { 104.dp.toPx() }

    val milestone = remember(streak) { StreakCalculator.computeMilestoneProgress(streak) }
    val daysToCoin = (30 - milestone.daysIntoCycle).coerceAtLeast(1)

    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    var showRemindPicker by remember { mutableStateOf(false) }
    var showSnoozePicker by remember { mutableStateOf(false) }
    var showSkipConfirm by remember { mutableStateOf(false) }

    val activeQuadrant = remember(dragOffset) {
        if (kotlin.math.abs(dragOffset.x) < thresholdPx * 0.55f &&
            kotlin.math.abs(dragOffset.y) < thresholdPx * 0.55f
        ) {
            null
        } else {
            when {
                dragOffset.x < 0 && dragOffset.y < 0 -> AlarmQuadrant.COMPLETE
                dragOffset.x >= 0 && dragOffset.y < 0 -> AlarmQuadrant.REMIND_LATER
                dragOffset.x < 0 && dragOffset.y >= 0 -> AlarmQuadrant.SNOOZE
                else -> AlarmQuadrant.SKIP_DAY
            }
        }
    }

    val animatedOffset by animateOffsetAsState(
        targetValue = if (isDragging) dragOffset else Offset.Zero,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "alarm_drag_offset"
    )

    val pulse = rememberInfiniteTransition(label = "alarm_pulse")
    val ring1Scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring1"
    )
    val ring1Alpha by pulse.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.06f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring1_alpha"
    )
    val ring2Scale by pulse.animateFloat(
        initialValue = 1.12f,
        targetValue = 1.46f,
        animationSpec = infiniteRepeatable(tween(2200, delayMillis = 350, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring2"
    )
    val ring2Alpha by pulse.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.03f,
        animationSpec = infiniteRepeatable(tween(2200, delayMillis = 350, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring2_alpha"
    )

    // Single calm ambient glow matched to the active theme palette (no neon / dual-color glows)
    val glowColor = if (isDark) accentColor else scheme.primary
    val baseGlassFill = when {
        highContrast -> scheme.surfaceContainerHigh
        isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.82f)
    }
    val baseHairline = when {
        highContrast -> scheme.outline
        isDark -> Color.White.copy(alpha = 0.12f)
        else -> scheme.onSurface.copy(alpha = 0.10f)
    }

    val completeAccent = when {
        highContrast -> scheme.primary
        isDark -> Color(0xFF34D399)
        else -> Color(0xFF0E9F6E)
    }
    val remindAccent = when {
        highContrast -> scheme.secondary
        isDark -> Color(0xFF60A5FA)
        else -> Color(0xFF2563EB)
    }
    val snoozeAccent = when {
        highContrast -> scheme.tertiary
        isDark -> Color(0xFFFBBF24)
        else -> Color(0xFFD97706)
    }
    val skipAccent = when {
        highContrast -> scheme.error
        isDark -> Color(0xFFF87171)
        else -> Color(0xFFDC2626)
    }

    val activeAccent = when (activeQuadrant) {
        AlarmQuadrant.COMPLETE -> completeAccent
        AlarmQuadrant.REMIND_LATER -> remindAccent
        AlarmQuadrant.SNOOZE -> snoozeAccent
        AlarmQuadrant.SKIP_DAY -> skipAccent
        null -> glowColor
    }

    fun triggerQuadrant(quadrant: AlarmQuadrant) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        when (quadrant) {
            AlarmQuadrant.COMPLETE -> onCompleteHabit()
            AlarmQuadrant.REMIND_LATER -> showRemindPicker = true
            AlarmQuadrant.SNOOZE -> showSnoozePicker = true
            AlarmQuadrant.SKIP_DAY -> showSkipConfirm = true
        }
    }

    val modeDotColor = when (ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> scheme.onSurfaceVariant
        AudioManager.RINGER_MODE_VIBRATE -> snoozeAccent
        else -> scheme.onSurface
    }
    val modePillText = buildString {
        if (isPreview) append("PREVIEW · ")
        val kindLabel = when {
            isPreview && previewLabel.contains("EXPIRY", ignoreCase = true) -> "EXPIRY ALERT"
            isPreview && previewLabel.contains("TASK", ignoreCase = true) -> "TASK REMINDER"
            else -> "HABIT ALARM"
        }
        append(kindLabel)
        append(" · ")
        append(audioModeLabel.uppercase())
    }

    val isOled = visualTheme == com.example.notifications.AlarmVisualTheme.PURE_BLACK_OLED
    val isBold = visualTheme == com.example.notifications.AlarmVisualTheme.BOLD_URGENT
    val bgColor = if (isOled) Color.Black else scheme.background
    val fgColor = if (isOled) Color.White else scheme.onBackground
    val glowAlpha = when {
        !showAmbientGlow || highContrast || isOled -> 0f
        isBold -> if (isDark) 0.26f else 0.18f
        else -> if (isDark) 0.14f else 0.10f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                if (glowAlpha > 0f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = glowAlpha),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height * 0.42f),
                            radius = size.minDimension * 0.92f
                        )
                    )
                }
            }
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("habit_alarm_overlay")
    ) {
        if (isPreview) {
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer,
                border = BorderStroke(if (highContrast) 1.5.dp else 1.dp, scheme.primary.copy(alpha = 0.72f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 0.dp)
                    .testTag("alarm_preview_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = previewLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        ),
                        color = scheme.onPrimaryContainer,
                        maxLines = 1
                    )
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header: Large tight-tracked clock + frosted mode pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp)
            ) {
                Text(
                    text = scheduledLabel,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 62.sp,
                        lineHeight = 66.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2.2).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.onBackground,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = CircleShape,
                    color = baseGlassFill,
                    border = BorderStroke(if (highContrast) 1.25.dp else 0.75.dp, baseHairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(modeDotColor)
                        )
                        Text(
                            text = modePillText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = scheme.onSurface.copy(alpha = if (highContrast) 1f else 0.78f),
                            maxLines = 1
                        )
                    }
                }
            }

            // Center Hero: Pulsing Rounded-Square Frosted Icon Badge + Bold Title + Streak/Coin Line
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(184.dp)
                ) {
                    if (!highContrast) {
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .scale(ring2Scale)
                                .clip(RoundedCornerShape(36.dp))
                                .background(Color.Transparent)
                                .drawBehind {
                                    drawRoundRect(
                                        color = scheme.onSurface.copy(alpha = ring2Alpha),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(36.dp.toPx()),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }
                        )
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .scale(ring1Scale)
                                .clip(RoundedCornerShape(32.dp))
                                .drawBehind {
                                    drawRoundRect(
                                        color = scheme.onSurface.copy(alpha = ring1Alpha),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(32.dp.toPx()),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (highContrast) scheme.surfaceContainerHigh
                        else if (isDark) Color.White.copy(alpha = 0.08f)
                        else Color.White.copy(alpha = 0.90f),
                        border = BorderStroke(
                            width = if (highContrast) 2.dp else 1.dp,
                            color = if (highContrast) scheme.outline
                            else if (isDark) Color.White.copy(alpha = 0.16f)
                            else scheme.onSurface.copy(alpha = 0.08f)
                        ),
                        shadowElevation = if (highContrast || isDark) 0.dp else 6.dp,
                        modifier = Modifier.size(104.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = IconRegistry.iconFor(iconKey),
                                contentDescription = null,
                                tint = scheme.onSurface,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = habitName,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.0).sp
                    ),
                    color = scheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                val metaText = when {
                    showStreak && showCoinProgress && streak > 0 -> "$streak day streak · $daysToCoin days to coin"
                    showStreak && streak > 0 -> "$streak day streak"
                    showCoinProgress && streak > 0 -> "$daysToCoin days to Revive Coin"
                    showStreak -> "Start your streak today"
                    else -> ""
                }
                if (metaText.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (highContrast) scheme.primary else Color(0xFFF59E0B),
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isOled) Color.White.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Option A: Hero "Slide to Complete" frosted pill track + 3 equal frosted secondary pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SlideToCompleteTrack(
                    accentColor = if (highContrast) scheme.primary else completeAccent,
                    baseGlassFill = baseGlassFill,
                    baseHairline = baseHairline,
                    highContrast = highContrast,
                    isDark = isDark || isOled,
                    onComplete = { triggerQuadrant(AlarmQuadrant.COMPLETE) }
                )

                val laterLabel = if (defaultRemindLaterMinutes == 60) "1h" else "${defaultRemindLaterMinutes} min"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryAlarmPill(
                        title = "Later",
                        subtitle = laterLabel,
                        titleColor = if (isOled) Color.White else scheme.onSurface,
                        subtitleColor = if (isOled) Color.White.copy(alpha = 0.65f) else scheme.onSurfaceVariant,
                        fillColor = baseGlassFill,
                        borderColor = baseHairline,
                        highContrast = highContrast,
                        onClick = { triggerQuadrant(AlarmQuadrant.REMIND_LATER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("alarm_action_remind_later")
                    )
                    SecondaryAlarmPill(
                        title = "Snooze",
                        subtitle = "$defaultSnoozeMinutes min",
                        titleColor = if (isOled) Color.White else scheme.onSurface,
                        subtitleColor = if (isOled) Color.White.copy(alpha = 0.65f) else scheme.onSurfaceVariant,
                        fillColor = baseGlassFill,
                        borderColor = baseHairline,
                        highContrast = highContrast,
                        onClick = { triggerQuadrant(AlarmQuadrant.SNOOZE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("alarm_action_snooze")
                    )
                    SecondaryAlarmPill(
                        title = "Skip",
                        subtitle = "Confirm",
                        titleColor = skipAccent,
                        subtitleColor = if (isOled) Color.White.copy(alpha = 0.65f) else scheme.onSurfaceVariant,
                        fillColor = baseGlassFill,
                        borderColor = if (highContrast) skipAccent.copy(alpha = 0.8f) else baseHairline,
                        highContrast = highContrast,
                        onClick = { triggerQuadrant(AlarmQuadrant.SKIP_DAY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("alarm_action_skip")
                    )
                }
            }
        }
    }

    // Remind Me Later Picker
    if (showRemindPicker) {
        AlertDialog(
            onDismissRequest = { showRemindPicker = false },
            containerColor = scheme.surfaceContainerLow,
            icon = { Icon(Icons.Rounded.Schedule, contentDescription = null, tint = remindAccent) },
            title = { Text("Remind Me Later", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Pick when to bring this habit alarm back:",
                        color = scheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 60).forEach { mins ->
                            FilledTonalButton(
                                onClick = {
                                    showRemindPicker = false
                                    onRemindLater(mins)
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("remind_delay_$mins")
                            ) {
                                Text(if (mins == 60) "1h" else "${mins}m", maxLines = 1)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRemindPicker = false }) { Text("Cancel") }
            }
        )
    }

    // Snooze Picker
    if (showSnoozePicker) {
        AlertDialog(
            onDismissRequest = { showSnoozePicker = false },
            containerColor = scheme.surfaceContainerLow,
            icon = { Icon(Icons.Rounded.Alarm, contentDescription = null, tint = snoozeAccent) },
            title = { Text("Quick Snooze", style = MaterialTheme.typography.titleLarge) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(5, 10, 15).forEach { mins ->
                        FilledTonalButton(
                            onClick = {
                                showSnoozePicker = false
                                onSnooze(mins)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("snooze_delay_$mins")
                        ) {
                            Text("${mins}m", maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSnoozePicker = false }) { Text("Cancel") }
            }
        )
    }

    // Explicit Skip Confirmation Dialog
    if (showSkipConfirm) {
        AlertDialog(
            onDismissRequest = { showSkipConfirm = false },
            containerColor = scheme.surfaceContainerLow,
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = skipAccent) },
            title = { Text("Skip for Today?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    if (streak > 0) "Skipping \"$habitName\" leaves today incomplete and puts your $streak-day streak at risk."
                    else "Are you sure you want to dismiss \"$habitName\" for the rest of today?",
                    color = scheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSkipConfirm = false
                        onSkipConfirmed()
                    },
                    modifier = Modifier.testTag("confirm_alarm_skip")
                ) {
                    Text("Skip Today", color = skipAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSkipConfirm = false }) {
                    Text("Keep Alarm")
                }
            }
        )
    }
}

@Composable
private fun SlideToCompleteTrack(
    accentColor: Color,
    baseGlassFill: Color,
    baseHairline: Color,
    highContrast: Boolean,
    isDark: Boolean,
    onComplete: () -> Unit
) {
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val trackHeight = 68.dp
    val thumbSize = 54.dp
    val thumbPadding = 7.dp

    var rawDragPx by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var firedHalfwayHaptic by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(trackHeight)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Complete") {
                        if (!completed) {
                            completed = true
                            onComplete()
                        }
                        true
                    }
                )
            }
            .testTag("alarm_action_complete")
    ) {
        val maxTravelPx = remember(maxWidth, density) {
            with(density) { (maxWidth - thumbSize - thumbPadding * 2).coerceAtLeast(0.dp).toPx() }
        }
        val animatedDragPx by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (isDragging || completed) rawDragPx else 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "slide_complete_offset"
        )
        val fraction = if (maxTravelPx > 0f) (animatedDragPx / maxTravelPx).coerceIn(0f, 1f) else 0f

        Surface(
            shape = CircleShape,
            color = baseGlassFill,
            border = BorderStroke(
                width = if (highContrast) 1.5.dp else 1.dp,
                color = if (fraction > 0.1f) accentColor.copy(alpha = (0.3f + fraction * 0.6f).coerceIn(0f, 1f)) else baseHairline
            ),
            shadowElevation = if (highContrast || isDark) 0.dp else 6.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Subtle accent sweep fill inside the track as the user slides right
                Box(
                    modifier = Modifier
                        .fillMaxWidth((fraction * 0.92f).coerceIn(0f, 1f))
                        .height(trackHeight)
                        .background(accentColor.copy(alpha = if (highContrast) 0.28f else 0.16f))
                )

                // Centered "Slide to Complete" label fading out smoothly as thumb crosses
                Text(
                    text = "Slide to Complete",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = if (isDark) Color.White else scheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = 36.dp)
                        .graphicsLayer {
                            alpha = (1f - fraction * 1.45f).coerceIn(0f, 1f)
                        }
                )

                // Left solid accent thumb handle with soft ambient glow
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = thumbPadding)
                        .offset { IntOffset(animatedDragPx.roundToInt(), 0) }
                        .size(thumbSize)
                        .drawBehind {
                            if (!highContrast) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(accentColor.copy(alpha = 0.45f), Color.Transparent),
                                        radius = size.minDimension * 0.95f
                                    ),
                                    radius = size.minDimension * 0.95f
                                )
                            }
                        }
                        .clip(CircleShape)
                        .background(accentColor)
                        .pointerInput(maxTravelPx) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    isDragging = true
                                    firedHalfwayHaptic = false
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                },
                                onDragEnd = {
                                    val ratio = if (maxTravelPx > 0f) rawDragPx / maxTravelPx else 0f
                                    isDragging = false
                                    if (ratio >= 0.82f && !completed) {
                                        completed = true
                                        rawDragPx = maxTravelPx
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                        onComplete()
                                    } else {
                                        rawDragPx = 0f
                                    }
                                },
                                onDragCancel = {
                                    isDragging = false
                                    rawDragPx = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    rawDragPx = (rawDragPx + dragAmount).coerceIn(0f, maxTravelPx)
                                    val ratio = if (maxTravelPx > 0f) rawDragPx / maxTravelPx else 0f
                                    if (!firedHalfwayHaptic && ratio >= 0.5f) {
                                        firedHalfwayHaptic = true
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                }
                            )
                        }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Slide right to complete",
                        tint = if (isDark) Color(0xFF06160D) else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryAlarmPill(
    title: String,
    subtitle: String,
    titleColor: Color,
    subtitleColor: Color,
    fillColor: Color,
    borderColor: Color,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = fillColor,
        border = BorderStroke(if (highContrast) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = titleColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = subtitleColor,
                maxLines = 1
            )
        }
    }
}
