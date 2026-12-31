package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitEntity
import com.example.domain.ExpiredStreakInfo
import com.example.ui.ClosestMilestoneHint
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

@Composable
fun ReviveStreakDialog(
    habit: HabitEntity,
    expiredInfo: ExpiredStreakInfo,
    coinBalance: Int,
    closestMilestone: ClosestMilestoneHint?,
    onDismiss: () -> Unit,
    onConfirmRevive: () -> Unit
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val tokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val hasCoins = coinBalance >= 1
    val missedCount = expiredInfo.missedEpochDays.size
    val missedDatesSummary = remember(expiredInfo.missedEpochDays) {
        if (expiredInfo.missedEpochDays.size == 1) {
            LocalDate.ofEpochDay(expiredInfo.missedEpochDays.first()).format(shortDayFormatter)
        } else {
            val first = LocalDate.ofEpochDay(expiredInfo.missedEpochDays.first()).format(shortDayFormatter)
            val last = LocalDate.ofEpochDay(expiredInfo.missedEpochDays.last()).format(shortDayFormatter)
            "$first – $last ($missedCount days)"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = tokens.accent
            )
        },
        title = {
            Text(text = "Revive ${expiredInfo.previousStreak}-day streak?")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Restore your streak on \"${habit.name}\". Missed date${if (missedCount > 1) "s" else ""} ($missedDatesSummary) will be marked as revived in amber gold so your history stays honest.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.container,
                    border = if (highContrast) BorderStroke(1.25.dp, tokens.onContainer) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Cost",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.onContainer
                                )
                            }
                            Text(
                                text = "1 Revive Coin",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.onContainer
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Remaining balance",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.onContainer
                            )
                            Text(
                                text = if (hasCoins) "${coinBalance - 1} coin${if (coinBalance - 1 == 1) "" else "s"}"
                                else "0 coins (need 1)",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.onContainer
                            )
                        }
                    }
                }

                if (!hasCoins) {
                    val hint = if (closestMilestone != null) {
                        "Your closest habit (\"${closestMilestone.habitName}\") is ${closestMilestone.progress.daysRemaining} day${if (closestMilestone.progress.daysRemaining == 1) "" else "s"} away from earning a Revive Coin."
                    } else {
                        "Complete any habit for 30 consecutive days to earn your first Revive Coin."
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    onConfirmRevive()
                },
                enabled = hasCoins,
                modifier = Modifier.testTag("confirm_revive_streak_button")
            ) {
                Text("Revive · 1 coin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
