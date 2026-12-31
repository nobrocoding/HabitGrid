package com.example.ui.components

import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.UserPreferences
import com.example.notifications.AlarmVisualTheme
import com.example.notifications.AlertDeliveryStyle
import com.example.notifications.ExpiryLeadTime
import com.example.notifications.StreakExpiryNotifications
import com.example.ui.screens.HabitAlarmActivity
import com.example.ui.theme.LocalHighContrast

@OptIn(ExperimentalLayoutApi::class)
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
    val border = if (highContrast) {
        BorderStroke(1.5.dp, scheme.outline)
    } else {
        BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f))
    }

    val habitStyle = AlertDeliveryStyle.fromName(preferences.habitReminderStyleName)
    val expiryStyle = AlertDeliveryStyle.fromName(preferences.expiryAlertStyleName)
    val taskStyle = AlertDeliveryStyle.fromName(preferences.taskReminderStyleName)
    val alarmTheme = AlarmVisualTheme.fromName(preferences.alarmVisualThemeName)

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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live Preview Actions (safe — never modifies real data)
                Text(
                    text = "Safe Live Previews",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreviewActionChip(
                        label = "Preview Expiry Alert",
                        icon = Icons.Rounded.NotificationsActive,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            runCatching {
                                if (expiryStyle == AlertDeliveryStyle.ALARM) {
                                    launchPreviewAlarm(
                                        context = context,
                                        title = "Morning Run (Preview)",
                                        iconKey = "directions_run",
                                        streak = 14,
                                        scheduledLabel = "11:00 PM",
                                        previewLabel = "EXPIRY PREVIEW"
                                    )
                                } else {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !StreakExpiryNotifications.hasNotificationPermission(context)
                                    ) {
                                        onMessage("Grant notification permission to preview alerts")
                                    } else {
                                        StreakExpiryNotifications.ensureChannel(context)
                                        StreakExpiryNotifications.postWarningNotification(
                                            context = context,
                                            habitId = -999L,
                                            habitName = "Morning Run (Preview)"
                                        )
                                        onMessage("Posted preview expiry notification")
                                    }
                                }
                            }.onFailure {
                                onMessage("Unable to preview alert on this device")
                            }
                        },
                        testTag = "preview_expiry_alert_button"
                    )
                    PreviewActionChip(
                        label = "Preview Habit Alarm",
                        icon = Icons.Rounded.Alarm,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            runCatching {
                                launchPreviewAlarm(
                                    context = context,
                                    title = "Read 20 Pages",
                                    iconKey = "menu_book",
                                    streak = 21,
                                    scheduledLabel = "8:30 AM",
                                    previewLabel = "HABIT ALARM PREVIEW"
                                )
                            }.onFailure {
                                onMessage("Unable to launch alarm preview")
                            }
                        },
                        testTag = "preview_habit_alarm_button"
                    )
                    PreviewActionChip(
                        label = "Preview Task Reminder",
                        icon = Icons.Rounded.Checklist,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            runCatching {
                                if (taskStyle == AlertDeliveryStyle.ALARM) {
                                    launchPreviewAlarm(
                                        context = context,
                                        title = "Buy groceries (Preview)",
                                        iconKey = "check_circle",
                                        streak = 0,
                                        scheduledLabel = "6:00 PM",
                                        previewLabel = "TASK PREVIEW"
                                    )
                                } else {
                                    StreakExpiryNotifications.ensureChannel(context)
                                    StreakExpiryNotifications.postWarningNotification(
                                        context = context,
                                        habitId = -998L,
                                        habitName = "Buy groceries (Task Preview)"
                                    )
                                    onMessage("Posted preview task notification")
                                }
                            }.onFailure {
                                onMessage("Unable to preview task reminder")
                            }
                        },
                        testTag = "preview_task_reminder_button"
                    )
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

@Composable
private fun PreviewActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .height(44.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

private fun launchPreviewAlarm(
    context: Context,
    title: String,
    iconKey: String,
    streak: Int,
    scheduledLabel: String,
    previewLabel: String
) {
    val intent = HabitAlarmActivity.createIntent(
        context = context,
        habitId = -999L,
        habitName = title,
        iconKey = iconKey,
        colorArgb = 0xFF2E7D52L,
        streak = streak,
        scheduledLabel = scheduledLabel,
        isPreview = true,
        previewLabel = previewLabel
    )
    context.startActivity(intent)
}
