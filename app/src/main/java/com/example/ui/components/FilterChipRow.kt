package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.haptics.HapticsEngine
import com.example.haptics.LocalHapticSettings
import com.example.ui.HabitFilter
import com.example.ui.theme.LocalHighContrast

@Composable
fun FilterChipRow(
    selectedFilter: HabitFilter,
    allCount: Int,
    activeCount: Int,
    archivedCount: Int,
    onSelectFilter: (HabitFilter) -> Unit,
    modifier: Modifier = Modifier,
    quitCount: Int = 0
) {
    val highContrast = LocalHighContrast.current
    val view = LocalView.current
    val context = LocalContext.current
    val hapticSettings = LocalHapticSettings.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HabitFilter.entries.forEach { filter ->
            if (filter == HabitFilter.QUIT && quitCount == 0 && selectedFilter != HabitFilter.QUIT) {
                return@forEach
            }
            val count = when (filter) {
                HabitFilter.ALL -> allCount
                HabitFilter.ACTIVE -> activeCount
                HabitFilter.QUIT -> quitCount
                HabitFilter.ARCHIVED -> archivedCount
            }
            val selected = selectedFilter == filter
            FilterChip(
                selected = selected,
                onClick = {
                    HapticsEngine.playTick(context, view, hapticSettings)
                    onSelectFilter(filter)
                },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    }
                } else null,
                label = {
                    Text(
                        text = "${filter.label} ($count)",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = if (highContrast) {
                    BorderStroke(
                        width = if (selected) 2.dp else 1.25.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                } else {
                    BorderStroke(
                        width = 0.75.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("filter_chip_${filter.name.lowercase()}")
            )
        }
    }
}
