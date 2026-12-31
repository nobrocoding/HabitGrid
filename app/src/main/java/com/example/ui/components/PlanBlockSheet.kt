package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PlanBlockEntity
import com.example.data.local.TaskEntity
import com.example.domain.PlanAndTasksDomain
import java.time.LocalDate

private val BLOCK_COLORS = listOf(
    0xFF3B82F6L, // Blue
    0xFF10B981L, // Emerald
    0xFFF59E0BL, // Amber
    0xFFEF4444L, // Vermilion
    0xFF8B5CF6L, // Violet
    0xFFEC4899L, // Rose
    0xFF06B6D4L, // Cyan
    0xFF64748BL  // Slate
)

private val DURATION_PRESETS = listOf(15, 30, 45, 60, 90, 120)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanBlockEditorSheet(
    existingBlock: PlanBlockEntity?,
    initialDate: LocalDate,
    initialStartMinutes: Int,
    initialDurationMinutes: Int = 30,
    onDismiss: () -> Unit,
    onSave: (PlanBlockEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existingBlock?.title ?: "") }
    var notes by remember { mutableStateOf(existingBlock?.notes ?: "") }
    var epochDay by remember { mutableLongStateOf(existingBlock?.epochDay ?: initialDate.toEpochDay()) }
    var startMinutes by remember { mutableIntStateOf(existingBlock?.startMinutes ?: initialStartMinutes.coerceIn(0, 23 * 60 + 45)) }
    var durationMinutes by remember { mutableIntStateOf(existingBlock?.durationMinutes ?: initialDurationMinutes.coerceIn(15, 180)) }
    var selectedColor by remember { mutableLongStateOf(existingBlock?.colorArgb ?: BLOCK_COLORS.first()) }
    var isWindDown by remember { mutableStateOf(existingBlock?.isWindDown ?: false) }

    val selectedDate = remember(epochDay) { LocalDate.ofEpochDay(epochDay) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingBlock == null) "New Time Block" else "Edit Time Block",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (existingBlock != null && !existingBlock.isExternalCalendarEvent) {
                    IconButton(
                        onClick = {
                            onDelete(existingBlock.id)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("delete_plan_block_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete block",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (existingBlock?.isReadOnly == true) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Synced from Google Calendar (read-only). Enable Two-Way Sync in Settings → Connected Accounts to push edits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                placeholder = { Text("Deep work, workout, coffee...") },
                singleLine = true,
                enabled = existingBlock?.isReadOnly != true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_block_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = existingBlock?.isReadOnly != true) {
                            DatePickerDialog(
                                context,
                                { _, y, m, d -> epochDay = LocalDate.of(y, m + 1, d).toEpochDay() },
                                selectedDate.year,
                                selectedDate.monthValue - 1,
                                selectedDate.dayOfMonth
                            ).show()
                        }
                        .testTag("plan_block_date_picker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = PlanAndTasksDomain.formatHeaderDate(selectedDate),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = existingBlock?.isReadOnly != true) {
                            TimePickerDialog(
                                context,
                                { _, h, min -> startMinutes = h * 60 + min },
                                startMinutes / 60,
                                startMinutes % 60,
                                false
                            ).show()
                        }
                        .testTag("plan_block_time_picker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = PlanAndTasksDomain.formatMinutesOfDay(startMinutes),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            Text(
                text = "Duration",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DURATION_PRESETS.forEach { preset ->
                    val label = if (preset >= 60) {
                        val h = preset / 60
                        val m = preset % 60
                        if (m > 0) "${h}h ${m}m" else "${h}h"
                    } else "${preset}m"
                    FilterChip(
                        selected = durationMinutes == preset,
                        onClick = { if (existingBlock?.isReadOnly != true) durationMinutes = preset },
                        label = { Text(label, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            Text(
                text = "Color",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BLOCK_COLORS.forEach { argb ->
                    val selected = selectedColor == argb
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = existingBlock?.isReadOnly != true) { selectedColor = argb },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (existingBlock?.isExternalCalendarEvent != true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Mark as Wind Down anchor",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Switch(checked = isWindDown, onCheckedChange = { isWindDown = it })
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                enabled = existingBlock?.isReadOnly != true,
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        val block = (existingBlock ?: PlanBlockEntity(
                            title = "",
                            epochDay = epochDay,
                            startMinutes = startMinutes
                        )).copy(
                            title = title.trim().ifBlank { if (isWindDown) "Wind down" else "Time Block" },
                            notes = notes.trim(),
                            epochDay = epochDay,
                            startMinutes = startMinutes,
                            durationMinutes = durationMinutes,
                            colorArgb = selectedColor,
                            iconKey = if (isWindDown) "wind_down" else (existingBlock?.iconKey ?: "schedule"),
                            isWindDown = isWindDown
                        )
                        onSave(block)
                        onDismiss()
                    },
                    enabled = existingBlock?.isReadOnly != true,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("save_plan_block_button")
                ) {
                    Text(if (existingBlock == null) "Add Block" else "Save", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlotTaskPickerSheet(
    tasks: List<TaskEntity>,
    date: LocalDate,
    startMinutes: Int,
    durationMinutes: Int,
    onDismiss: () -> Unit,
    onPickTask: (TaskEntity) -> Unit,
    onCreateNewTask: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val candidates = remember(tasks) {
        tasks.filter { !it.isCompleted && !it.isDeleted }
            .sortedWith(compareByDescending<TaskEntity> { it.dueEpochDay == null }.thenByDescending { it.isPriority }.thenBy { it.dueEpochDay ?: Long.MAX_VALUE })
    }
    val endMinutes = (startMinutes + durationMinutes.coerceAtLeast(30)).coerceAtMost(24 * 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Schedule a Task",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "${PlanAndTasksDomain.formatHeaderDate(date)} · ${PlanAndTasksDomain.formatMinutesOfDay(startMinutes)} – ${PlanAndTasksDomain.formatMinutesOfDay(endMinutes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (candidates.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Checklist, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Text("No open tasks yet", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Button(onClick = { onDismiss(); onCreateNewTask() }, shape = CircleShape) {
                            Text("Create Task")
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(candidates, key = { it.id }) { task ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPickTask(task)
                                    onDismiss()
                                }
                                .testTag("slot_pick_task_${task.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (task.isPriority) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val sub = task.dueLocalDate()?.let { PlanAndTasksDomain.formatHeaderDate(it) } ?: "Anytime"
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Place",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
