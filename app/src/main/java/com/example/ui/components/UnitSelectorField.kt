package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.UnitCatalog

/**
 * Type-to-filter M3 unit selector (never a rigid dropdown) with:
 * - Live narrowing over preset + saved custom units
 * - Prominent one-tap `Use "<typed>"` creation option when text is new
 * - Removable selected unit pill for fast clearing/swapping
 * - Optional decimal Daily Goal / Max Limit and Quick-Step Increment controls
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnitAndTargetSection(
    isQuitHabit: Boolean,
    targetText: String,
    onTargetTextChange: (String) -> Unit,
    selectedUnit: String,
    onUnitSelected: (String) -> Unit,
    quickStepText: String,
    onQuickStepTextChange: (String) -> Unit,
    customUnits: List<String>,
    onAddCustomUnit: (String) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var query by remember { mutableStateOf("") }
    var userEditedStep by remember { mutableStateOf(false) }

    val filteredUnits = remember(query, customUnits) {
        UnitCatalog.filterSuggestions(query, customUnits)
    }
    val trimmedQuery = query.trim()
    val showCreateCustom = trimmedQuery.isNotEmpty() && !UnitCatalog.hasExactMatch(trimmedQuery, customUnits)
    val customUnitsLower = remember(customUnits) { customUnits.map { it.trim().lowercase() }.toSet() }
    val stepPresets = remember(selectedUnit) { UnitCatalog.quickStepPresetsFor(selectedUnit) }

    fun commitUnit(unit: String, isCustom: Boolean) {
        val clean = unit.trim()
        if (clean.isEmpty()) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (isCustom || !UnitCatalog.isPresetUnit(clean)) {
            onAddCustomUnit(clean)
        }
        onUnitSelected(clean)
        query = ""
        if (!userEditedStep) {
            val suggested = UnitCatalog.suggestedQuickStepFor(clean)
            onQuickStepTextChange(UnitCatalog.formatValue(suggested))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Daily Goal / Max Limit (decimal-capable)
        OutlinedTextField(
            value = targetText,
            onValueChange = { raw ->
                val filtered = filterDecimalInput(raw, maxLen = 7)
                if (filtered != null) onTargetTextChange(filtered)
            },
            label = { Text(if (isQuitHabit) "Max Limit" else "Daily Goal") },
            placeholder = { Text(if (isQuitHabit) "e.g., 2" else "e.g., 20 or 1.5") },
            suffix = selectedUnit.takeIf { it.isNotBlank() }?.let { unit ->
                {
                    Text(
                        text = UnitCatalog.displayUnit(unit, value = UnitCatalog.parsePositiveDecimal(targetText), maxChars = 10),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("habit_target_input")
        )

        // Type-to-filter Unit card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Unit",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Removable selected unit pill
                    AnimatedVisibility(
                        visible = selectedUnit.isNotBlank(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onUnitSelected("")
                                }
                                .testTag("selected_unit_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = selectedUnit,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = accentColor
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear selected unit",
                                    tint = accentColor,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                // Search / create custom unit field (not a dropdown)
                OutlinedTextField(
                    value = query,
                    onValueChange = { if (it.length <= 24) query = it },
                    placeholder = {
                        Text(
                            if (selectedUnit.isBlank()) "Type to filter or create (e.g., chapters)"
                            else "Swap unit or type a custom one"
                        )
                    },
                    singleLine = true,
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { query = "" }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear unit filter",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (trimmedQuery.isNotEmpty()) {
                                val exactMatch = filteredUnits.firstOrNull {
                                    it.equals(trimmedQuery, ignoreCase = true)
                                }
                                if (exactMatch != null) {
                                    commitUnit(exactMatch, isCustom = false)
                                } else {
                                    commitUnit(trimmedQuery, isCustom = true)
                                }
                            }
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_unit_input")
                )

                // Prominent one-tap custom unit creation row
                AnimatedVisibility(
                    visible = showCreateCustom,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { commitUnit(trimmedQuery, isCustom = true) }
                            .testTag("unit_use_custom")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Use \"$trimmedQuery\"",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accentColor
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "Save custom",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                // Live narrowed suggestion pills (presets + previously saved custom units)
                if (filteredUnits.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        filteredUnits.forEach { candidate ->
                            val isSelected = selectedUnit.equals(candidate, ignoreCase = true)
                            val isCustom = candidate.lowercase() in customUnitsLower
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onUnitSelected("")
                                    } else {
                                        commitUnit(candidate, isCustom = isCustom)
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (isCustom) "$candidate •" else candidate,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor.copy(alpha = 0.18f),
                                    selectedLabelColor = accentColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    selectedBorderColor = accentColor.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.testTag("unit_suggestion_$candidate")
                            )
                        }
                    }
                } else if (!showCreateCustom) {
                    Text(
                        text = "Type a unit name like chapters, liters, or laps to create one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Optional Quick-Step Increment
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quick-Step Increment",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "How much each + / − tap changes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = quickStepText,
                        onValueChange = { raw ->
                            val filtered = filterDecimalInput(raw, maxLen = 6)
                            if (filtered != null) {
                                userEditedStep = true
                                onQuickStepTextChange(filtered)
                            }
                        },
                        singleLine = true,
                        placeholder = { Text("1") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(96.dp)
                            .testTag("habit_quick_step_input")
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(stepPresets) { preset ->
                        val label = UnitCatalog.formatValue(preset)
                        val currentParsed = UnitCatalog.parsePositiveDecimal(quickStepText)
                        val isSelected = currentParsed != null && kotlin.math.abs(currentParsed - preset) < 0.0001
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                userEditedStep = true
                                onQuickStepTextChange(label)
                            },
                            label = {
                                Text(
                                    text = "+$label",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.18f),
                                selectedLabelColor = accentColor
                            ),
                            modifier = Modifier.testTag("quick_step_preset_$label")
                        )
                    }
                }
            }
        }
    }
}

private fun filterDecimalInput(raw: String, maxLen: Int): String? {
    val normalized = raw.replace(',', '.')
    if (normalized.length > maxLen) return null
    var seenDot = false
    for (ch in normalized) {
        when {
            ch.isDigit() -> Unit
            ch == '.' && !seenDot -> seenDot = true
            else -> return null
        }
    }
    return normalized
}
