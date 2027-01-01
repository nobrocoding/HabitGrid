package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HabitTimeOfDay
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme

fun HabitTimeOfDay.icon(): ImageVector = when (this) {
    HabitTimeOfDay.MORNING -> Icons.Rounded.WbSunny
    HabitTimeOfDay.AFTERNOON -> Icons.Rounded.LightMode
    HabitTimeOfDay.EVENING -> Icons.Rounded.WbTwilight
    HabitTimeOfDay.NIGHT -> Icons.Rounded.NightsStay
    HabitTimeOfDay.MIDNIGHT -> Icons.Rounded.Bedtime
    HabitTimeOfDay.ANYTIME -> Icons.Rounded.Schedule
}

@Composable
fun TimeOfDaySectionHeader(
    bucket: HabitTimeOfDay,
    completedCount: Int,
    totalCount: Int,
    isCurrentTimeBucket: Boolean,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val view = LocalView.current

    val chevronRotation by animateFloatAsState(
        targetValue = if (isCollapsed) -90f else 0f,
        animationSpec = spring(stiffness = 480f, dampingRatio = 0.78f),
        label = "tod_chevron_${bucket.name}"
    )

    val containerColor = when {
        isCurrentTimeBucket && highContrast -> scheme.primaryContainer
        isCurrentTimeBucket -> scheme.primaryContainer.copy(alpha = if (isDark) 0.34f else 0.48f)
        highContrast -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLow.copy(alpha = if (isDark) 0.80f else 0.90f)
    }
    val borderStroke = when {
        highContrast && isCurrentTimeBucket -> BorderStroke(1.75.dp, scheme.primary)
        highContrast -> BorderStroke(1.25.dp, scheme.outline)
        isCurrentTimeBucket -> BorderStroke(1.dp, scheme.primary.copy(alpha = 0.38f))
        else -> BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.42f))
    }
    val iconTint = if (isCurrentTimeBucket) scheme.primary else scheme.onSurfaceVariant
    val labelColor = if (isCurrentTimeBucket) scheme.onSurface else scheme.onSurface.copy(alpha = 0.92f)
    val allDone = totalCount > 0 && completedCount >= totalCount

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = borderStroke,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onToggleCollapse()
            }
            .testTag("tod_section_header_${bucket.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (isCurrentTimeBucket) scheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f)
                        else scheme.surfaceContainerHighest.copy(alpha = 0.7f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = bucket.icon(),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isCurrentTimeBucket) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(scheme.primary)
                            .testTag("tod_current_dot_${bucket.name.lowercase()}")
                    )
                }
            }

            // Compact completion pill (e.g. 2/3)
            Surface(
                shape = CircleShape,
                color = when {
                    allDone -> scheme.primary
                    isCurrentTimeBucket -> scheme.primary.copy(alpha = if (isDark) 0.24f else 0.16f)
                    else -> scheme.surfaceContainerHighest
                }
            ) {
                Text(
                    text = "$completedCount/$totalCount",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = when {
                        allDone -> scheme.onPrimary
                        isCurrentTimeBucket -> scheme.primary
                        else -> scheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = Modifier
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                        .testTag("tod_section_count_${bucket.name.lowercase()}")
                )
            }

            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = if (isCollapsed) "Expand ${bucket.label}" else "Collapse ${bucket.label}",
                tint = if (isCurrentTimeBucket) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronRotation)
            )
        }
    }
}
