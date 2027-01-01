package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import com.example.domain.PlanAndTasksDomain
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    existingTask: TaskEntity?,
    taskLists: List<TaskListEntity>,
    today: LocalDate,
    initialDueEpochDay: Long? = today.toEpochDay(),
    initialDueMinutes: Int? = null,
    initialListId: Long? = null,
    initialTitle: String = "",
    initialNotes: String = "",
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onToggleHidden: ((Long, Boolean) -> Unit)? = null,
    initialHidden: Boolean = false
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveLists = remember(taskLists) {
        taskLists.ifEmpty { listOf(TaskListEntity(id = 1L, name = "My Tasks", isDefault = true)) }
    }

    var title by remember { mutableStateOf(existingTask?.title ?: initialTitle) }
    var notes by remember { mutableStateOf(existingTask?.notes ?: initialNotes) }
    var listId by remember {
        mutableStateOf(
            existingTask?.listId
                ?: initialListId
                ?: effectiveLists.firstOrNull { it.isDefault }?.id
                ?: effectiveLists.first().id
        )
    }
    var dueEpochDay by remember { mutableStateOf(existingTask?.dueEpochDay ?: initialDueEpochDay) }
    var dueMinutes by remember { mutableStateOf(existingTask?.dueMinutes ?: initialDueMinutes) }
    var isPriority by remember { mutableStateOf(existingTask?.isPriority ?: false) }
    var reminderStyleOverride by remember { mutableStateOf(existingTask?.reminderStyleOverride ?: "DEFAULT") }
    var selectedColorArgb by remember { mutableStateOf(existingTask?.colorArgb) }
    var showAddLinkDialog by remember { mutableStateOf(false) }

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
                    text = if (existingTask == null) "New Task" else "Edit Task",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                if (existingTask != null) {
                    IconButton(
                        onClick = {
                            onDelete(existingTask.id)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("delete_task_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                placeholder = { Text("Buy groceries, send email...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input")
            )

            Text(
                text = "List",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                effectiveLists.forEach { list ->
                    FilterChip(
                        selected = listId == list.id,
                        onClick = { listId = list.id },
                        label = { Text(list.name, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            Text(
                text = "Due Date",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val todayEpoch = today.toEpochDay()
            val tomorrowEpoch = today.plusDays(1).toEpochDay()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = dueEpochDay == todayEpoch,
                    onClick = { dueEpochDay = todayEpoch },
                    label = { Text("Today") }
                )
                FilterChip(
                    selected = dueEpochDay == tomorrowEpoch,
                    onClick = { dueEpochDay = tomorrowEpoch },
                    label = { Text("Tomorrow") }
                )
                FilterChip(
                    selected = dueEpochDay == null,
                    onClick = {
                        dueEpochDay = null
                        dueMinutes = null
                    },
                    label = { Text("Anytime") }
                )
                FilterChip(
                    selected = dueEpochDay != null && dueEpochDay != todayEpoch && dueEpochDay != tomorrowEpoch,
                    onClick = {
                        val base = dueEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> dueEpochDay = LocalDate.of(y, m + 1, d).toEpochDay() },
                            base.year,
                            base.monthValue - 1,
                            base.dayOfMonth
                        ).show()
                    },
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        val label = dueEpochDay?.takeIf { it != todayEpoch && it != tomorrowEpoch }
                            ?.let { PlanAndTasksDomain.formatShortDate(LocalDate.ofEpochDay(it)) }
                            ?: "Pick Date"
                        Text(label)
                    }
                )
            }

            if (dueEpochDay != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = dueMinutes != null,
                        onClick = {
                            val current = dueMinutes ?: (9 * 60)
                            TimePickerDialog(
                                context,
                                { _, h, m -> dueMinutes = h * 60 + m },
                                current / 60,
                                current % 60,
                                false
                            ).show()
                        },
                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(dueMinutes?.let { PlanAndTasksDomain.formatMinutesOfDay(it) } ?: "Add time") }
                    )
                    if (dueMinutes != null) {
                        TextButton(onClick = { dueMinutes = null }) {
                            Text("Clear time")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = if (isPriority) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "Priority task",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Switch(checked = isPriority, onCheckedChange = { isPriority = it })
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                placeholder = { Text("Paste a URL or use Add Link...") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                OutlinedButton(
                    onClick = { showAddLinkDialog = true },
                    shape = CircleShape,
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("task_add_link_button")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Add Link", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
            }

            if (showAddLinkDialog) {
                var linkUrl by remember { mutableStateOf("") }
                var linkLabel by remember { mutableStateOf("") }
                var urlError by remember { mutableStateOf<String?>(null) }
                AlertDialog(
                    onDismissRequest = { showAddLinkDialog = false },
                    title = { Text("Add Link") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = linkUrl,
                                onValueChange = { linkUrl = it; urlError = null },
                                label = { Text("Link URL") },
                                placeholder = { Text("https://example.com") },
                                isError = urlError != null,
                                supportingText = urlError?.let { msg -> { Text(msg) } },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = linkLabel,
                                onValueChange = { linkLabel = it },
                                label = { Text("Display Label (optional)") },
                                placeholder = { Text("Docs, Video, Map...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val normalized = com.example.domain.TaskNoteLinks.normalizeSafeHttpUrl(linkUrl)
                                if (normalized == null) {
                                    urlError = "Enter a valid http://, https://, or www. URL"
                                    return@Button
                                }
                                val cleanLabel = linkLabel.trim()
                                val snippet = if (cleanLabel.isNotEmpty()) "[$cleanLabel]($normalized)" else normalized
                                notes = if (notes.isBlank()) snippet else "$notes\n$snippet"
                                showAddLinkDialog = false
                            },
                            shape = CircleShape
                        ) {
                            Text("Insert")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddLinkDialog = false }) { Text("Cancel") }
                    }
                )
            }

            // Compact Color Swatch Row (Default/Theme + curated HabitPalettes.accentColors)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isDefaultSelected = selectedColorArgb == null
                    val defaultColor = MaterialTheme.colorScheme.primary
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { selectedColorArgb = null }
                            .testTag("task_color_default"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .then(
                                    if (isDefaultSelected) Modifier.border(2.5.dp, defaultColor, CircleShape)
                                    else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isDefaultSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Theme default selected",
                                    tint = defaultColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = "Auto",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    com.example.ui.theme.HabitPalettes.accentColors.forEach { swatch ->
                        val isSelected = selectedColorArgb == swatch.argb
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { selectedColorArgb = swatch.argb }
                                .testTag("task_color_${swatch.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .then(
                                        if (isSelected) Modifier.border(2.5.dp, swatch.color, CircleShape)
                                        else Modifier
                                    )
                                    .padding(if (isSelected) 3.dp else 0.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "${swatch.name} selected",
                                        tint = androidx.compose.ui.graphics.Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Per-item Reminder Style override
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Reminder Style",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    com.example.notifications.ItemReminderOverride.entries.forEach { option ->
                        FilterChip(
                            selected = reminderStyleOverride.equals(option.name, ignoreCase = true),
                            onClick = { reminderStyleOverride = option.name },
                            label = { Text(option.label, maxLines = 1, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
            }

            if (existingTask != null && onToggleHidden != null) {
                OutlinedButton(
                    onClick = {
                        onToggleHidden(existingTask.id, !existingTask.isHidden)
                        onDismiss()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("toggle_hide_task_button")
                ) {
                    Icon(
                        imageVector = if (existingTask.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(if (existingTask.isHidden) "Unhide from Vault" else "Move to Hidden Vault")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        val saved = (existingTask ?: TaskEntity(title = "", isHidden = initialHidden)).copy(
                            listId = listId,
                            title = title.trim().ifBlank { "Untitled task" },
                            notes = notes.trim(),
                            dueEpochDay = dueEpochDay,
                            dueMinutes = dueMinutes,
                            isPriority = isPriority,
                            isHidden = existingTask?.isHidden ?: initialHidden,
                            reminderStyleOverride = reminderStyleOverride,
                            colorArgb = selectedColorArgb
                        )
                        onSave(saved)
                        onDismiss()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("save_task_button")
                ) {
                    Text(if (existingTask == null) "Add Task" else "Save", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
