package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ExpiredStreakInfo
import com.example.domain.MilestoneProgress
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme

/**
 * Compact tonal M3 Revive Coin balance pill for the Top App Bar.
 */
@Composable
fun ReviveCoinPill(
    balance: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val tokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }

    Surface(
        shape = CircleShape,
        color = tokens.container,
        border = if (highContrast) {
            BorderStroke(1.5.dp, tokens.onContainer)
        } else {
            BorderStroke(0.75.dp, tokens.accent.copy(alpha = 0.28f))
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .testTag("revive_coin_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = "Revive Coins: $balance",
                tint = tokens.accent,
                modifier = Modifier.size(18.dp)
            )
            AnimatedContent(
                targetState = balance,
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { it / 2 } + fadeIn())
                        .togetherWith(slideOutVertically { -it / 2 } + fadeOut())
                },
                label = "coin_balance_roll"
            ) { displayed ->
                Text(
                    text = "$displayed",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.onContainer,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Friendly, non-punishing "Revive Streak" banner shown when an active habit misses a day.
 */
@Composable
fun ReviveStreakBanner(
    expiredInfo: ExpiredStreakInfo,
    coinBalance: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current
    val tokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }
    val hasCoins = coinBalance >= 1

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.container,
        border = BorderStroke(
            width = if (highContrast) 1.5.dp else 0.75.dp,
            color = if (highContrast) tokens.onContainer else tokens.accent.copy(alpha = 0.35f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .testTag("revive_streak_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = tokens.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Revive ${expiredInfo.previousStreak}-day streak",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val missedLabel = if (expiredInfo.missedEpochDays.size == 1) "1 missed day"
                else "${expiredInfo.missedEpochDays.size} missed days"
                Text(
                    text = if (hasCoins) "$missedLabel · 1 coin" else "$missedLabel · Need 1 coin",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.onContainer.copy(alpha = if (highContrast) 1f else 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = CircleShape,
                color = tokens.onContainer.copy(alpha = 0.12f)
            ) {
                Text(
                    text = if (hasCoins) "Revive" else "View",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.onContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Compact progress bar showing progress toward the next 30-day Revive Coin milestone.
 */
@Composable
fun MilestoneProgressBar(
    progress: MilestoneProgress,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val tokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MonetizationOn,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${progress.daysIntoCycle} / 30 days to next Revive Coin",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Goal ${progress.nextMilestone}d",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress.progressFraction },
            color = tokens.accent,
            trackColor = if (highContrast) MaterialTheme.colorScheme.surfaceContainerHighest
            else tokens.container,
            strokeCap = StrokeCap.Round,
            gapSize = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )
    }
}
