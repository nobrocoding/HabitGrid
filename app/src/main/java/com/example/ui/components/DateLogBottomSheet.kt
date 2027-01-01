package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitEntity
import com.example.data.local.TrackingType
import com.example.domain.UnitCatalog
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateLogBottomSheet(
    habit: HabitEntity,
    epochDay: Long,
    initialCount: Int,
    onDismiss: () -> Unit,
    onSaveCount: (Int) -> Unit,
    initialDecimalValue: Double? = null,
    onSaveDecimalValue: ((Double) -> Unit)? = null,
    initialNote: String? = null,
    onSaveNote: ((String?) -> Unit)? = null,
    initialCleanStatus: Int = com.example.data.local.QuitCleanStatus.UNLOGGED,
    onSaveQuitCleanStatus: ((Int, String?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val date = remember(epochDay) { LocalDate.ofEpochDay(epochDay) }
    val isToday = date == LocalDate.now()
    val dateLabel = remember(date, isToday) {
        if (isToday) "Today · ${date.format(fullDateFormatter)}" else date.format(fullDateFormatter)
    }

    val startValue = (initialDecimalValue ?: initialCount.toDouble()).coerceAtLeast(0.0)
    val targetValue = habit.effectiveDailyTarget()
    val stepValue = habit.effectiveQuickStep()
    var currentValue by remember(epochDay, startValue) { mutableDoubleStateOf(startValue) }
    var textInput by remember(epochDay, startValue) { mutableStateOf(UnitCatalog.formatValue(startValue)) }
    var noteInput by remember(epochDay, initialNote) { mutableStateOf(initialNote.orEmpty()) }
    var selectedCleanStatus by remember(epochDay, initialCleanStatus) { mutableStateOf(initialCleanStatus) }

    fun saveValueAndNote(value: Double) {
        val clean = ((value.coerceAtLeast(0.0)) * 10_000.0).roundToInt() / 10_000.0
        if (onSaveDecimalValue != null) {
            onSaveDecimalValue(clean)
        } else {
            onSaveCount(clean.roundToInt())
        }
        onSaveNote?.invoke(noteInput.trim().replace('\n', ' ').take(140).takeIf { it.isNotEmpty() })
    }

    fun applyValue(value: Double) {
        val clean = ((value.coerceAtLeast(0.0)) * 10_000.0).roundToInt() / 10_000.0
        currentValue = clean
        textInput = UnitCatalog.formatValue(clean)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = IconRegistry.iconFor(habit.iconKey),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (habit.isQuitHabit && habit.trackingType == TrackingType.BINARY) {
                Text(
                    text = "How did this day go?",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val slipSelected = selectedCleanStatus == com.example.data.local.QuitCleanStatus.SLIP
                    val partialSelected = selectedCleanStatus == com.example.data.local.QuitCleanStatus.PARTIAL
                    val cleanSelected = selectedCleanStatus == com.example.data.local.QuitCleanStatus.CLEAN
                    val chipModifier = Modifier
                        .weight(1f)
                        .height(52.dp)

                    Surface(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            selectedCleanStatus = com.example.data.local.QuitCleanStatus.SLIP
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (slipSelected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            if (slipSelected) 1.5.dp else 0.75.dp,
                            if (slipSelected) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = chipModifier.testTag("date_log_quit_slip")
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Slip",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (slipSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            selectedCleanStatus = com.example.data.local.QuitCleanStatus.PARTIAL
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (partialSelected) accent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            if (partialSelected) 1.5.dp else 0.75.dp,
                            if (partialSelected) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = chipModifier.testTag("date_log_quit_partial")
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Partial",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (partialSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (partialSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            selectedCleanStatus = com.example.data.local.QuitCleanStatus.CLEAN
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (cleanSelected) accent else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (cleanSelected) null else androidx.compose.foundation.BorderStroke(
                            0.75.dp,
                            MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = chipModifier.testTag("date_log_quit_clean")
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Clean",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (cleanSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (selectedCleanStatus == com.example.data.local.QuitCleanStatus.SLIP) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No shame — every day is a fresh start tomorrow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onSaveNote != null || onSaveQuitCleanStatus != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { raw ->
                            noteInput = raw.replace('\n', ' ').take(140)
                        },
                        label = { Text("1-line note (optional)") },
                        placeholder = { Text("Trigger, win, or quick reflection") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (noteInput.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { noteInput = "" },
                                    modifier = Modifier.testTag("date_log_note_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear note"
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        supportingText = { Text("${noteInput.length}/140") },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("date_log_note_input")
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            val cleanedNote = noteInput.trim().replace('\n', ' ').take(140).takeIf { it.isNotEmpty() }
                            if (onSaveQuitCleanStatus != null) {
                                onSaveQuitCleanStatus(com.example.data.local.QuitCleanStatus.UNLOGGED, cleanedNote)
                            } else {
                                saveValueAndNote(0.0)
                            }
                            onDismiss()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("date_log_quit_clear")
                    ) {
                        Text("Clear")
                    }
                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            val cleanedNote = noteInput.trim().replace('\n', ' ').take(140).takeIf { it.isNotEmpty() }
                            val targetStatus = if (selectedCleanStatus == com.example.data.local.QuitCleanStatus.UNLOGGED) {
                                com.example.data.local.QuitCleanStatus.CLEAN
                            } else selectedCleanStatus
                            if (onSaveQuitCleanStatus != null) {
                                onSaveQuitCleanStatus(targetStatus, cleanedNote)
                            } else {
                                saveValueAndNote(if (targetStatus == com.example.data.local.QuitCleanStatus.SLIP) 1.0 else 0.0)
                            }
                            onDismiss()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("date_log_quit_save")
                    ) {
                        Text("Save Status")
                    }
                }
            } else if (habit.trackingType == TrackingType.BINARY) {
                val completed = currentValue >= 0.9999
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            saveValueAndNote(0.0)
                            onDismiss()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("date_log_missed_button")
                    ) {
                        Text("Not Done")
                    }
                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            saveValueAndNote(1.0)
                            onDismiss()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (completed) accent else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("date_log_done_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (completed) "Completed" else "Mark Done")
                    }
                }
                if (onSaveNote != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { raw ->
                            noteInput = raw.replace('\n', ' ').take(140)
                        },
                        label = { Text("1-line note (optional)") },
                        placeholder = { Text("e.g., Ran outdoors with Sam") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (noteInput.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { noteInput = "" },
                                    modifier = Modifier.testTag("date_log_note_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear note"
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        supportingText = {
                            Text("${noteInput.length}/140")
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("date_log_note_input")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSaveNote(noteInput.trim().replace('\n', ' ').take(140).takeIf { it.isNotEmpty() })
                            onDismiss()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("date_log_save_note_only")
                    ) {
                        Text("Save Note Only")
                    }
                }
            } else {
                val unitLabel = UnitCatalog.displayUnit(habit.unit, value = currentValue, maxChars = 16)
                val targetLabel = UnitCatalog.formatAmount(targetValue, habit.unit, maxChars = 14)
                val stepLabel = UnitCatalog.formatValue(stepValue)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                if (currentValue > 0.0) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    applyValue(currentValue - stepValue)
                                }
                            },
                            enabled = currentValue > 0.0,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            ),
                            modifier = Modifier.testTag("date_log_decrement")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease by $stepLabel")
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${UnitCatalog.formatValue(currentValue)} / ${UnitCatalog.formatValue(targetValue)}",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (currentValue + 0.0001 >= targetValue && !habit.isQuitHabit) accent
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (unitLabel.isNotBlank()) unitLabel else "Goal: $targetLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FilledTonalIconButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                applyValue(currentValue + stepValue)
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = accent.copy(alpha = 0.2f),
                                contentColor = accent
                            ),
                            modifier = Modifier.testTag("date_log_increment")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase by $stepLabel")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = textInput,
                    onValueChange = { raw ->
                        val normalized = raw.replace(',', '.')
                        if (normalized.length <= 8 && normalized.count { it == '.' } <= 1 &&
                            normalized.all { it.isDigit() || it == '.' }
                        ) {
                            textInput = normalized
                            val parsed = UnitCatalog.parseNonNegativeDecimal(normalized)
                            if (parsed != null) {
                                currentValue = parsed
                            } else if (normalized.isEmpty()) {
                                currentValue = 0.0
                            }
                        }
                    },
                    label = { Text("Exact value") },
                    suffix = unitLabel.takeIf { it.isNotBlank() }?.let { u ->
                        {
                            Text(
                                text = u,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = accent
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("date_log_exact_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            applyValue(0.0)
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear")
                    }
                    OutlinedButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            applyValue(targetValue)
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (habit.isQuitHabit) "At Limit" else "Hit Goal")
                    }
                }

                if (onSaveNote != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { raw ->
                            noteInput = raw.replace('\n', ' ').take(140)
                        },
                        label = { Text("1-line note (optional)") },
                        placeholder = { Text("e.g., Afternoon refill") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (noteInput.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { noteInput = "" },
                                    modifier = Modifier.testTag("date_log_note_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear note"
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        supportingText = {
                            Text("${noteInput.length}/140")
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("date_log_note_input")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        saveValueAndNote(currentValue)
                        onDismiss()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("date_log_save_button")
                ) {
                    Text("Save Entry")
                }
            }
        }
    }
}
