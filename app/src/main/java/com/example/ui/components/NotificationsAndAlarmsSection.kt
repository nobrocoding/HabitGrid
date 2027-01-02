package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserPreferences
import com.example.notifications.AlarmVisualTheme
import com.example.notifications.AlertDeliveryStyle
import com.example.notifications.ExpiryLeadTime
import com.example.notifications.StreakExpiryNotifications
import com.example.ui.screens.HabitAlarmActivity
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme

private enum class AlertPreviewKind {
    EXPIRY,
    HABIT,
    TASK
}

private data class InAppBannerPreview(
    val kind: AlertPreviewKind,
    val title: String,
    val body: String,
    val statusNote: String,
    val icon: ImageVector,
    val showOpenSettings: Boolean = false
)

@Composable
fun NotificationsAndAlarmsSection(
    preferences: UserPreferences,
    onHabitStyleChange: (String) -> Unit,
    onExpiryStyleChange: (String) -> Unit,
    onExpiryLeadMinutesChange: (Int) -> Unit,
    onTaskStyleChange: (String) -> Unit,
    onRingInSilentChange: (Boolean) -> Unit,
    onVibrateWithAlarmChange: (Boolean) -> Unit,
    onAlarmThemeChange: (String) -> Unit,
    onShowStreakChange: (Boolean) -> Unit,
    onShowCoinProgressChange: (Boolean) -> Unit,
    onShowAmbientGlowChange: (Boolean) -> Unit,
    onRemindLaterMinutesChange: (Int) -> Unit,
    onSnoozeMinutesChange: (Int) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val border = if (highContrast) {
        BorderStroke(1.5.dp, scheme.outline)
    } else {
        BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f))
    }

    val habitStyle = AlertDeliveryStyle.fromName(preferences.habitReminderStyleName)
    val expiryStyle = AlertDeliveryStyle.fromName(preferences.expiryAlertStyleName)
    val taskStyle = AlertDeliveryStyle.fromName(preferences.taskReminderStyleName)
    val alarmTheme = AlarmVisualTheme.fromName(preferences.alarmVisualThemeName)

    val leadMinutes = preferences.expiryLeadMinutes.coerceIn(15, 180)
    val expiryLeadShortTitle = when (leadMinutes) {
        30 -> "30-Min"
        60 -> "1-Hour"
        120 -> "2-Hour"
        else -> "$leadMinutes-Min"
    }
    val expiryLeadLabel = when (leadMinutes) {
        60 -> "1 hour"
        120 -> "2 hours"
        else -> "$leadMinutes min"
    }
    val expiryAlarmClockLabel = when (leadMinutes) {
        30 -> "11:30 PM"
        60 -> "11:00 PM"
        120 -> "10:00 PM"
        else -> "$leadMinutes min left"
    }

    var pendingNotificationPreview by remember { mutableStateOf<AlertPreviewKind?>(null) }
    var activeBannerPreview by remember { mutableStateOf<InAppBannerPreview?>(null) }

    fun previewPayloadFor(kind: AlertPreviewKind): PreviewPayload = when (kind) {
        AlertPreviewKind.EXPIRY -> PreviewPayload(
            id = StreakExpiryNotifications.PREVIEW_EXPIRY_NOTIFICATION_ID,
            title = "$expiryLeadLabel left for Morning Run",
            body = "Your 14-day streak expires soon. Complete Morning Run before midnight to protect it.",
            icon = Icons.Rounded.NotificationsActive
        )
        AlertPreviewKind.HABIT -> PreviewPayload(
            id = StreakExpiryNotifications.PREVIEW_HABIT_NOTIFICATION_ID,
            title = "Read 20 Pages · 8:30 AM",
            body = "Time for your scheduled habit. Keep your 21-day streak rolling!",
            icon = Icons.Rounded.Alarm
        )
        AlertPreviewKind.TASK -> PreviewPayload(
            id = StreakExpiryNotifications.PREVIEW_TASK_NOTIFICATION_ID,
            title = "Task due: Buy groceries",
            body = "Scheduled for 6:00 PM. Tap to open Tasks.",
            icon = Icons.Rounded.Checklist
        )
    }

    fun postNotificationPreviewFor(kind: AlertPreviewKind, statusOverride: String? = null) {
        val payload = previewPayloadFor(kind)
        val result = StreakExpiryNotifications.postPreviewNotificationDetailed(
            context = context,
            notificationId = payload.id,
            title = payload.title,
            body = payload.body
        )
        val showSettings = result == StreakExpiryNotifications.PreviewPostResult.APP_NOTIFICATIONS_DISABLED ||
            result == StreakExpiryNotifications.PreviewPostResult.CHANNEL_DISABLED ||
            result == StreakExpiryNotifications.PreviewPostResult.PERMISSION_DENIED ||
            (result == StreakExpiryNotifications.PreviewPostResult.POSTED &&
                !StreakExpiryNotifications.isPreviewChannelHeadsUp(context))
        val note = statusOverride ?: when (result) {
            StreakExpiryNotifications.PreviewPostResult.POSTED -> {
                if (StreakExpiryNotifications.isPreviewChannelHeadsUp(context)) {
                    "Posted to notification shade · safe preview"
                } else {
                    "Posted silently — Alert Previews channel is set below High importance"
                }
            }
            StreakExpiryNotifications.PreviewPostResult.PERMISSION_DENIED ->
                "Notifications permission off · showing in-app preview"
            StreakExpiryNotifications.PreviewPostResult.APP_NOTIFICATIONS_DISABLED ->
                "App notifications are disabled in system settings · showing in-app preview"
            StreakExpiryNotifications.PreviewPostResult.CHANNEL_DISABLED ->
                "Alert Previews channel is muted in system settings · showing in-app preview"
            StreakExpiryNotifications.PreviewPostResult.FAILED ->
                "Could not post to shade · showing in-app preview"
        }
        activeBannerPreview = InAppBannerPreview(
            kind = kind,
            title = payload.title,
            body = payload.body,
            statusNote = note,
            icon = payload.icon,
            showOpenSettings = showSettings
        )
        val toastMsg = when (result) {
            StreakExpiryNotifications.PreviewPostResult.POSTED ->
                if (StreakExpiryNotifications.isPreviewChannelHeadsUp(context)) {
                    "Preview notification posted"
                } else {
                    "Preview posted silently (check channel settings)"
                }
            StreakExpiryNotifications.PreviewPostResult.APP_NOTIFICATIONS_DISABLED ->
                "Enable app notifications in Settings to post preview"
            StreakExpiryNotifications.PreviewPostResult.CHANNEL_DISABLED ->
                "Enable the Alert Previews channel in Settings"
            else -> "Showing in-app notification preview"
        }
        onMessage(toastMsg)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingNotificationPreview
        pendingNotificationPreview = null
        if (pending != null) {
            if (granted) {
                postNotificationPreviewFor(pending)
            } else {
                postNotificationPreviewFor(
                    kind = pending,
                    statusOverride = "Notification permission denied · showing in-app preview"
                )
            }
        }
    }

    fun triggerPreview(kind: AlertPreviewKind, style: AlertDeliveryStyle) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        runCatching {
            when {
                style == AlertDeliveryStyle.ALARM -> {
                    val launched = when (kind) {
                        AlertPreviewKind.EXPIRY -> launchPreviewAlarm(
                            context = context,
                            title = "Morning Run",
                            iconKey = "directions_run",
                            streak = 14,
                            scheduledLabel = expiryAlarmClockLabel,
                            previewLabel = "EXPIRY PREVIEW"
                        )
                        AlertPreviewKind.HABIT -> launchPreviewAlarm(
                            context = context,
                            title = "Read 20 Pages",
                            iconKey = "menu_book",
                            streak = 21,
                            scheduledLabel = "8:30 AM",
                            previewLabel = "HABIT ALARM PREVIEW"
                        )
                        AlertPreviewKind.TASK -> launchPreviewAlarm(
                            context = context,
                            title = "Buy groceries",
                            iconKey = "check_circle",
                            streak = 0,
                            scheduledLabel = "6:00 PM",
                            previewLabel = "TASK ALARM PREVIEW"
                        )
                    }
                    if (launched) {
                        activeBannerPreview = null
                    } else {
                        val payload = previewPayloadFor(kind)
                        activeBannerPreview = InAppBannerPreview(
                            kind = kind,
                            title = payload.title,
                            body = payload.body,
                            statusNote = "Could not open full-screen alarm preview · showing in-app fallback",
                            icon = payload.icon
                        )
                        onMessage("Unable to open alarm preview screen")
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !StreakExpiryNotifications.hasNotificationPermission(context) -> {
                    pendingNotificationPreview = kind
                    val payload = previewPayloadFor(kind)
                    activeBannerPreview = InAppBannerPreview(
                        kind = kind,
                        title = payload.title,
                        body = payload.body,
                        statusNote = if (style == AlertDeliveryStyle.OFF) {
                            "Currently Off · allow notifications to test shade preview"
                        } else {
                            "Allow notifications to also show this in your shade"
                        },
                        icon = payload.icon,
                        showOpenSettings = true
                    )
                    onMessage("Showing in-app preview · allow notifications for shade")
                    runCatching {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                else -> {
                    val offNote = if (style == AlertDeliveryStyle.OFF) {
                        "Currently Off · previewing notification style"
                    } else null
                    postNotificationPreviewFor(kind, statusOverride = offNote)
                }
            }
        }.onFailure {
            onMessage("Unable to preview alert on this device")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Notifications & Alarms",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = scheme.primary
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainer,
            border = border,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Safe Live Previews",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Previews never affect real habits, streaks, or tasks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }

                // 3 clean, full-width, aligned frosted preview cards
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AlertPreviewRowCard(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "$expiryLeadShortTitle Streak Expiry Alert",
                        modeLabel = when (expiryStyle) {
                            AlertDeliveryStyle.NOTIFICATION -> "Notification"
                            AlertDeliveryStyle.ALARM -> "Alarm Pop-Up"
                            AlertDeliveryStyle.OFF -> "Off"
                        },
                        isModeOff = expiryStyle == AlertDeliveryStyle.OFF,
                        isAlarmMode = expiryStyle == AlertDeliveryStyle.ALARM,
                        accentColor = if (expiryStyle == AlertDeliveryStyle.ALARM) scheme.tertiary else scheme.primary,
                        isDark = isDark,
                        highContrast = highContrast,
                        testTag = "preview_expiry_alert_button",
                        onPreviewClick = { triggerPreview(AlertPreviewKind.EXPIRY, expiryStyle) }
                    )

                    AnimatedVisibility(
                        visible = activeBannerPreview?.kind == AlertPreviewKind.EXPIRY,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        activeBannerPreview?.takeIf { it.kind == AlertPreviewKind.EXPIRY }?.let { banner ->
                            InAppNotificationPreviewBanner(
                                preview = banner,
                                isDark = isDark,
                                highContrast = highContrast,
                                onOpenSettings = { openNotificationSettings(context) },
                                onDismiss = { activeBannerPreview = null }
                            )
                        }
                    }

                    AlertPreviewRowCard(
                        icon = Icons.Rounded.Alarm,
                        title = "Scheduled Habit Alarm",
                        modeLabel = when (habitStyle) {
                            AlertDeliveryStyle.NOTIFICATION -> "Notification"
                            AlertDeliveryStyle.ALARM -> "Call-Style Alarm"
                            AlertDeliveryStyle.OFF -> "Off"
                        },
                        isModeOff = habitStyle == AlertDeliveryStyle.OFF,
                        isAlarmMode = habitStyle == AlertDeliveryStyle.ALARM,
                        accentColor = if (habitStyle == AlertDeliveryStyle.ALARM) scheme.tertiary else scheme.primary,
                        isDark = isDark,
                        highContrast = highContrast,
                        testTag = "preview_habit_alarm_button",
                        onPreviewClick = { triggerPreview(AlertPreviewKind.HABIT, habitStyle) }
                    )

                    AnimatedVisibility(
                        visible = activeBannerPreview?.kind == AlertPreviewKind.HABIT,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        activeBannerPreview?.takeIf { it.kind == AlertPreviewKind.HABIT }?.let { banner ->
                            InAppNotificationPreviewBanner(
                                preview = banner,
                                isDark = isDark,
                                highContrast = highContrast,
                                onOpenSettings = { openNotificationSettings(context) },
                                onDismiss = { activeBannerPreview = null }
                            )
                        }
                    }

                    AlertPreviewRowCard(
                        icon = Icons.Rounded.Checklist,
                        title = "Task Reminder",
                        modeLabel = when (taskStyle) {
                            AlertDeliveryStyle.NOTIFICATION -> "Notification"
                            AlertDeliveryStyle.ALARM -> "Call-Style Alarm"
                            AlertDeliveryStyle.OFF -> "Off"
                        },
                        isModeOff = taskStyle == AlertDeliveryStyle.OFF,
                        isAlarmMode = taskStyle == AlertDeliveryStyle.ALARM,
                        accentColor = if (taskStyle == AlertDeliveryStyle.ALARM) scheme.tertiary else scheme.secondary,
                        isDark = isDark,
                        highContrast = highContrast,
                        testTag = "preview_task_reminder_button",
                        onPreviewClick = { triggerPreview(AlertPreviewKind.TASK, taskStyle) }
                    )

                    AnimatedVisibility(
                        visible = activeBannerPreview?.kind == AlertPreviewKind.TASK,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        activeBannerPreview?.takeIf { it.kind == AlertPreviewKind.TASK }?.let { banner ->
                            InAppNotificationPreviewBanner(
                                preview = banner,
                                isDark = isDark,
                                highContrast = highContrast,
                                onOpenSettings = { openNotificationSettings(context) },
                                onDismiss = { activeBannerPreview = null }
                            )
                        }
                    }
                }

                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f))

                // Alert Style Pickers
                AlertStyleRow(
                    label = "Scheduled Habit Reminders",
                    selected = habitStyle,
                    onSelect = { onHabitStyleChange(it.name) }
                )

                AlertStyleRow(
                    label = "Streak Expiry Warning",
                    selected = expiryStyle,
                    onSelect = { onExpiryStyleChange(it.name) }
                )

                if (expiryStyle != AlertDeliveryStyle.OFF) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Expiry warning lead time",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ExpiryLeadTime.entries.forEachIndexed { index, lead ->
                                SegmentedButton(
                                    selected = preferences.expiryLeadMinutes == lead.minutes,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onExpiryLeadMinutesChange(lead.minutes)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index, ExpiryLeadTime.entries.size)
                                ) {
                                    Text(lead.label, maxLines = 1, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                AlertStyleRow(
                    label = "Task Reminders",
                    selected = taskStyle,
                    onSelect = { onTaskStyleChange(it.name) }
                )

                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f))

                // Silent / Vibrate Overrides
                CompactToggleRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = "Ring Alarm in Silent Mode",
                    subtitle = if (preferences.ringAlarmInSilentMode) {
                        "Overrides Silent mode using alarm stream"
                    } else {
                        "Respects Ring, Vibrate, and Silent modes"
                    },
                    checked = preferences.ringAlarmInSilentMode,
                    onCheckedChange = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onRingInSilentChange(it)
                    },
                    testTag = "ring_in_silent_toggle"
                )
                CompactToggleRow(
                    icon = Icons.Rounded.Vibration,
                    title = "Vibrate with Alarm",
                    subtitle = "Pulse haptic waveform on full-screen alarms",
                    checked = preferences.vibrateWithAlarm,
                    onCheckedChange = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onVibrateWithAlarmChange(it)
                    },
                    testTag = "vibrate_with_alarm_toggle"
                )

                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f))

                // Alarm Appearance & Behavior
                Text(
                    text = "Alarm Screen Style",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AlarmVisualTheme.entries.forEachIndexed { index, theme ->
                        SegmentedButton(
                            selected = alarmTheme == theme,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onAlarmThemeChange(theme.name)
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, AlarmVisualTheme.entries.size)
                        ) {
                            Text(theme.label, maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(
                    text = alarmTheme.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )

                CompactSimpleSwitch("Show Current Streak", preferences.alarmShowStreak, onShowStreakChange)
                CompactSimpleSwitch("Show Days to Next Revive Coin", preferences.alarmShowReviveCoinProgress, onShowCoinProgressChange)
                CompactSimpleSwitch("Show Ambient Aura Glow", preferences.alarmShowAmbientGlow, onShowAmbientGlowChange)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Default Remind Later delay",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(15 to "15m", 30 to "30m", 60 to "1h").forEachIndexed { idx, (min, label) ->
                            SegmentedButton(
                                selected = preferences.alarmRemindLaterMinutes == min,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onRemindLaterMinutesChange(min)
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, 3)
                            ) {
                                Text(label, maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Default Snooze duration",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(5 to "5m", 10 to "10m", 15 to "15m").forEachIndexed { idx, (min, label) ->
                            SegmentedButton(
                                selected = preferences.alarmSnoozeMinutes == min,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onSnoozeMinutesChange(min)
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, 3)
                            ) {
                                Text(label, maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class PreviewPayload(
    val id: Int,
    val title: String,
    val body: String,
    val icon: ImageVector
)

@Composable
private fun AlertPreviewRowCard(
    icon: ImageVector,
    title: String,
    modeLabel: String,
    isModeOff: Boolean,
    isAlarmMode: Boolean,
    accentColor: Color,
    isDark: Boolean,
    highContrast: Boolean,
    testTag: String,
    onPreviewClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val cardFill = when {
        highContrast -> scheme.surfaceContainerHigh
        isDark -> scheme.surfaceContainerHigh.copy(alpha = 0.72f)
        else -> scheme.surfaceContainerLowest.copy(alpha = 0.86f)
    }
    val cardBorder = if (highContrast) {
        BorderStroke(1.5.dp, scheme.outline)
    } else {
        BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.5f)
        )
    }
    val pillBg = when {
        isModeOff -> scheme.surfaceContainerHighest
        isAlarmMode -> scheme.tertiaryContainer
        else -> scheme.primaryContainer
    }
    val pillFg = when {
        isModeOff -> scheme.onSurfaceVariant
        isAlarmMode -> scheme.onTertiaryContainer
        else -> scheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardFill,
        border = cardBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = if (highContrast) 0.22f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = pillBg
                ) {
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        ),
                        color = pillFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            FilledTonalButton(
                onClick = onPreviewClick,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Preview",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InAppNotificationPreviewBanner(
    preview: InAppBannerPreview,
    isDark: Boolean,
    highContrast: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (highContrast) scheme.surfaceContainerHighest else scheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.55f),
        border = BorderStroke(
            width = if (highContrast) 1.5.dp else 1.dp,
            color = if (highContrast) scheme.outline else scheme.primary.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("in_app_notification_preview_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = preview.icon,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary
                    ) {
                        Text(
                            text = "[PREVIEW]",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = scheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = preview.title,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = preview.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface.copy(alpha = 0.86f)
                )
                Text(
                    text = preview.statusNote,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurfaceVariant
                )
                if (preview.showOpenSettings) {
                    TextButton(
                        onClick = onOpenSettings,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_notification_settings_button")
                    ) {
                        Text(
                            text = "Open Notification Settings",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_notification_preview_banner")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss preview banner",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AlertStyleRow(
    label: String,
    selected: AlertDeliveryStyle,
    onSelect: (AlertDeliveryStyle) -> Unit
) {
    val view = LocalView.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            AlertDeliveryStyle.entries.forEachIndexed { idx, style ->
                SegmentedButton(
                    selected = selected == style,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelect(style)
                    },
                    shape = SegmentedButtonDefaults.itemShape(idx, AlertDeliveryStyle.entries.size)
                ) {
                    Text(style.shortLabel, maxLines = 1, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CompactToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun CompactSimpleSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openNotificationSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (context.findActivity() == null) {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        context.startActivity(intent)
    }.onFailure {
        runCatching {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
                if (context.findActivity() == null) {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            }
            context.startActivity(fallback)
        }
    }
}

private fun launchPreviewAlarm(
    context: Context,
    title: String,
    iconKey: String,
    streak: Int,
    scheduledLabel: String,
    previewLabel: String
): Boolean {
    val hostActivity = context.findActivity()
    val intent = HabitAlarmActivity.createIntent(
        context = hostActivity ?: context,
        habitId = 0L,
        habitName = title,
        iconKey = iconKey,
        colorArgb = 0xFF2E7D52L,
        streak = streak,
        scheduledLabel = scheduledLabel,
        isPreview = true,
        previewLabel = previewLabel
    ).apply {
        if (hostActivity != null) {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
    }
    return runCatching {
        (hostActivity ?: context).startActivity(intent)
        true
    }.getOrDefault(false)
}
