package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MotionTokens

/**
 * Renders the exact existing segmented row layout with a single physically sliding
 * active indicator pill driven by [MotionTokens.bouncyDp] (or [MotionTokens.spatialDp]).
 */
@Composable
fun SlidingSegmentedTrack(
    selectedIndex: Int,
    itemCount: Int,
    indicatorColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    spacing: Dp = 4.dp,
    indicatorShape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val safeCount = itemCount.coerceAtLeast(1)
        val clampedIndex = selectedIndex.coerceIn(0, safeCount - 1)
        val totalSpacing = spacing * (safeCount - 1)
        val segmentWidth = ((maxWidth - totalSpacing) / safeCount).coerceAtLeast(0.dp)
        val targetOffset = (segmentWidth + spacing) * clampedIndex
        val animatedOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = MotionTokens.bouncyDp,
            label = "sliding_segment_offset"
        )

        Box(
            modifier = Modifier
                .offset(x = animatedOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(indicatorShape)
                .background(indicatorColor)
        )

        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}
