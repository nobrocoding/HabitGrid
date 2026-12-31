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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var audioModeLabel: String = "Ring"
    private var ringerMode: Int = AudioManager.RINGER_MODE_NORMAL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenFlags()

        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
        val habitName = intent.getStringExtra(EXTRA_HABIT_NAME) ?: "Habit Reminder"
        val iconKey = intent.getStringExtra(EXTRA_ICON_KEY) ?: "fitness_center"
        val colorArgb = intent.getLongExtra(EXTRA_COLOR_ARGB, 0xFF2E7D52L)
        val streak = intent.getIntExtra(EXTRA_STREAK, 0)
        val scheduledLabel = intent.getStringExtra(EXTRA_SCHEDULED_LABEL) ?: "Now"
        val isPreview = intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)
        val previewLabel = intent.getStringExtra(EXTRA_PREVIEW_LABEL) ?: "PREVIEW"

        val audioManager = getSystemService(AudioManager::class.java)
        ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        audioModeLabel = when (ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent Mode"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate Mode"
            else -> "Ring Mode"
        }

        val container = AppContainer.get(applicationContext)

        if (!isPreview) {
            lifecycleScope.launch {
                val p = runCatching { container.preferencesRepository.getPreferences() }.getOrNull()
                val ringInSilent = p?.ringAlarmInSilentMode ?: false
                val vibrateEnabled = p?.vibrateWithAlarm ?: true
                startAlarmFeedback(ringerMode, ringInSilent = ringInSilent, vibrateEnabled = vibrateEnabled)
            }
        }

        setContent {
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
                    habitName = habitName,
                    iconKey = iconKey,
                    accentColor = Color(colorArgb),
                    streak = streak,
                    scheduledLabel = scheduledLabel,
                    ringerMode = ringerMode,
                    audioModeLabel = audioModeLabel,
                    isPreview = isPreview,
                    previewLabel = previewLabel,
                    visualTheme = visualTheme,
                    showStreak = prefs.alarmShowStreak,
                    showCoinProgress = prefs.alarmShowReviveCoinProgress,
                    showAmbientGlow = prefs.alarmShowAmbientGlow,
                    defaultRemindLaterMinutes = prefs.alarmRemindLaterMinutes,
                    defaultSnoozeMinutes = prefs.alarmSnoozeMinutes,
                    onCompleteHabit = {
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, habitId)
                        if (!isPreview && habitId > 0L) {
                            lifecycleScope.launch {
                                container.habitRepository.markCompletedToday(habitId)
                                finish()
                            }
                        } else {
                            finish()
                        }
                    },
                    onRemindLater = { minutes ->
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, habitId)
                        if (!isPreview && habitId > 0L) {
                            HabitReminderScheduler.scheduleSnooze(applicationContext, habitId, minutes)
                        }
                        finish()
                    },
                    onSnooze = { minutes ->
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, habitId)
                        if (!isPreview && habitId > 0L) {
                            HabitReminderScheduler.scheduleSnooze(applicationContext, habitId, minutes)
                        }
                        finish()
                    },
                    onSkipConfirmed = {
                        stopAlarmFeedback()
                        HabitReminderScheduler.dismissNotification(applicationContext, habitId)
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
        append("HABIT ALARM · ")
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
                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 0.dp)
            ) {
                Text(
                    text = previewLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    ),
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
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

            // Bottom Cross / X Gesture Hub with dashed diagonal connectors
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle dashed diagonal connector lines radiating from center X to the 4 cards
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        val baseLineColor = if (highContrast) {
                            scheme.outline.copy(alpha = 0.6f)
                        } else if (isDark) {
                            Color.White.copy(alpha = 0.14f)
                        } else {
                            scheme.onSurface.copy(alpha = 0.14f)
                        }
                        val targets = listOf(
                            AlarmQuadrant.COMPLETE to Offset(size.width * 0.23f, size.height * 0.18f),
                            AlarmQuadrant.REMIND_LATER to Offset(size.width * 0.77f, size.height * 0.18f),
                            AlarmQuadrant.SNOOZE to Offset(size.width * 0.23f, size.height * 0.82f),
                            AlarmQuadrant.SKIP_DAY to Offset(size.width * 0.77f, size.height * 0.82f)
                        )
                        targets.forEach { (quad, end) ->
                            val isActive = activeQuadrant == quad
                            drawLine(
                                color = if (isActive) activeAccent.copy(alpha = 0.85f) else baseLineColor,
                                start = center,
                                end = end,
                                strokeWidth = if (isActive) 2.5f else 1.5f,
                                pathEffect = if (isActive) null else dash
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(34.dp)
                        ) {
                            AlarmActionTile(
                                icon = Icons.Rounded.Check,
                                title = "Complete",
                                subtitle = "Log & celebrate",
                                accentColor = completeAccent,
                                highlighted = activeQuadrant == AlarmQuadrant.COMPLETE,
                                onClick = { triggerQuadrant(AlarmQuadrant.COMPLETE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alarm_action_complete")
                            )
                            AlarmActionTile(
                                icon = Icons.Rounded.Schedule,
                                title = "Remind later",
                                subtitle = "In 30 min",
                                accentColor = remindAccent,
                                highlighted = activeQuadrant == AlarmQuadrant.REMIND_LATER,
                                onClick = { triggerQuadrant(AlarmQuadrant.REMIND_LATER) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alarm_action_remind_later")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(34.dp)
                        ) {
                            AlarmActionTile(
                                icon = Icons.Rounded.Notifications,
                                title = "Snooze",
                                subtitle = "10 min",
                                accentColor = snoozeAccent,
                                highlighted = activeQuadrant == AlarmQuadrant.SNOOZE,
                                onClick = { triggerQuadrant(AlarmQuadrant.SNOOZE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alarm_action_snooze")
                            )
                            AlarmActionTile(
                                icon = Icons.Rounded.Lock,
                                title = "Skip day",
                                subtitle = "Needs confirm",
                                accentColor = skipAccent,
                                highlighted = activeQuadrant == AlarmQuadrant.SKIP_DAY,
                                onClick = { triggerQuadrant(AlarmQuadrant.SKIP_DAY) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alarm_action_skip")
                            )
                        }
                    }

                    // Central draggable frosted X handle
                    val handleBg by animateColorAsState(
                        targetValue = when {
                            activeQuadrant != null -> activeAccent
                            highContrast -> scheme.surfaceContainerHighest
                            isDark -> Color(0xFF23252B)
                            else -> Color.White
                        },
                        label = "alarm_handle_bg"
                    )
                    val handleFg = when {
                        activeQuadrant != null && (isDark || highContrast) -> Color.Black
                        activeQuadrant != null -> Color.White
                        else -> scheme.onSurface
                    }
                    Surface(
                        shape = CircleShape,
                        color = handleBg,
                        contentColor = handleFg,
                        border = BorderStroke(
                            width = if (highContrast) 2.dp else 1.dp,
                            color = if (activeQuadrant != null) activeAccent
                            else if (isDark) Color.White.copy(alpha = 0.22f)
                            else scheme.onSurface.copy(alpha = 0.14f)
                        ),
                        shadowElevation = if (highContrast) 0.dp else 10.dp,
                        modifier = Modifier
                            .offset { IntOffset(animatedOffset.x.roundToInt(), animatedOffset.y.roundToInt()) }
                            .size(72.dp)
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = {
                                        isDragging = true
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    },
                                    onDragEnd = {
                                        val selected = activeQuadrant
                                        isDragging = false
                                        dragOffset = Offset.Zero
                                        if (selected != null) triggerQuadrant(selected)
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        dragOffset = Offset.Zero
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffset = Offset(
                                            x = (dragOffset.x + dragAmount.x).coerceIn(-maxDragPx, maxDragPx),
                                            y = (dragOffset.y + dragAmount.y).coerceIn(-maxDragPx, maxDragPx)
                                        )
                                    }
                                )
                            }
                            .testTag("alarm_center_x_handle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Drag toward an alarm action",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Drag X diagonally or tap any pill",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurfaceVariant.copy(alpha = if (highContrast) 1f else 0.78f)
                )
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
                    listOf(5, 10).forEach { mins ->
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
                            Text("$mins min")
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
private fun AlarmActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val scheme = MaterialTheme.colorScheme

    // Calm neutral frosted card at rest; reveals subtle accent tint ONLY when dragged/active
    val targetBg = when {
        highlighted -> accentColor.copy(alpha = if (highContrast) 0.28f else if (isDark) 0.20f else 0.14f)
        highContrast -> scheme.surfaceContainerHigh
        isDark -> Color(0xFF16171B).copy(alpha = 0.92f)
        else -> Color.White.copy(alpha = 0.92f)
    }
    val bg by animateColorAsState(targetValue = targetBg, label = "alarm_tile_bg")
    val borderColor by animateColorAsState(
        targetValue = when {
            highlighted -> accentColor.copy(alpha = if (highContrast) 1f else 0.72f)
            highContrast -> scheme.outline
            isDark -> Color.White.copy(alpha = 0.12f)
            else -> scheme.onSurface.copy(alpha = 0.08f)
        },
        label = "alarm_tile_border"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bg,
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else if (highContrast) 1.5.dp else 0.75.dp,
            color = borderColor
        ),
        shadowElevation = if (highContrast || isDark) 0.dp else if (highlighted) 8.dp else 2.dp,
        modifier = modifier
            .height(92.dp)
            .scale(if (highlighted) 1.04f else 1f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 16.sp
                    ),
                    color = scheme.onSurface,
                    maxLines = 2
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 14.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}
