package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import android.view.HapticFeedbackConstants
import com.example.data.local.HabitEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import com.example.data.local.TaskRepeatType
import com.example.data.local.TaskSubtask
import com.example.data.local.encodeTaskSubtasks
import com.example.domain.HeatmapGridBuilder
import com.example.domain.PlanAndTasksDomain
import com.example.domain.TaskRecurrence
import com.example.ui.theme.MotionTokens
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

private enum class TaskRepeatEndMode(val label: String) {
    NEVER("Never"),
    ON_DATE("On date"),
    AFTER_COUNT("After N times")
}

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
    onCreateGroup: ((name: String, colorArgb: Long, onCreated: (Long) -> Unit) -> Unit)? = null,
    initialHidden: Boolean = false,
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY
) {
    val context = LocalContext.current
    val view = LocalView.current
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
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var subtasks by remember(existingTask?.id) {
        mutableStateOf(existingTask?.parsedSubtasks() ?: emptyList())
    }
    var newSubtaskTitle by remember { mutableStateOf("") }

    // Repeating task state
    var repeatType by remember {
        mutableStateOf(existingTask?.parsedRepeatType() ?: TaskRepeatType.NONE)
    }
    var repeatInterval by remember {
        mutableIntStateOf((existingTask?.repeatInterval ?: 2).coerceIn(2, 90))
    }
    var repeatDaysMask by remember {
        mutableIntStateOf(
            existingTask?.repeatDaysMask?.takeIf { it != 0 }
                ?: (1 shl ((dueEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today).dayOfWeek.value - 1))
        )
    }
    var repeatEndMode by remember {
        mutableStateOf(
            when {
                existingTask?.repeatEndEpochDay != null -> TaskRepeatEndMode.ON_DATE
                existingTask?.repeatMaxOccurrences != null -> TaskRepeatEndMode.AFTER_COUNT
                else -> TaskRepeatEndMode.NEVER
            }
        )
    }
    var repeatEndEpochDay by remember {
        mutableStateOf(existingTask?.repeatEndEpochDay ?: today.plusMonths(1).toEpochDay())
    }
    var repeatMaxOccurrences by remember {
        mutableIntStateOf((existingTask?.repeatMaxOccurrences ?: 5).coerceIn(1, 100))
    }

    val sheetScrollState = rememberScrollState()
    val sheetBackdrop = rememberLiquidGlassBackdrop()
    sheetBackdrop.bindToScrollState(sheetScrollState)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSource(sheetBackdrop)
                    .verticalScroll(sheetScrollState)
                    .padding(horizontal = 20.dp)
                    .padding(top = 34.dp, bottom = 28.dp),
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
                text = "Group",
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
                effectiveLists.forEach { list ->
                    FilterChip(
                        selected = listId == list.id,
                        onClick = { listId = list.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(list.colorArgb))
                            )
                        },
                        label = { Text(list.name, fontWeight = FontWeight.SemiBold) }
                    )
                }
                if (onCreateGroup != null) {
                    FilterChip(
                        selected = false,
                        onClick = { showCreateGroupDialog = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("New", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("task_editor_new_group_chip")
                    )
                }
            }

            if (showCreateGroupDialog && onCreateGroup != null) {
                TaskGroupEditorDialog(
                    onDismiss = { showCreateGroupDialog = false },
                    onSave = { groupName, groupColor ->
                        onCreateGroup(groupName, groupColor) { createdId ->
                            listId = createdId
                        }
                    }
                )
            }

            // Follow-up Sub-tasks (required before parent task can be marked done)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sub-tasks",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (subtasks.isNotEmpty()) {
                        val doneCount = subtasks.count { it.isCompleted }
                        Text(
                            text = "$doneCount/${subtasks.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = "Complete all follow-up steps to finish this task.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                subtasks.forEach { sub ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    subtasks = subtasks.map {
                                        if (it.id == sub.id) it.copy(isCompleted = !it.isCompleted) else it
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (sub.isCompleted) MaterialTheme.colorScheme.primary
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = 2.dp,
                                            color = if (sub.isCompleted) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                ) {
                                    if (sub.isCompleted) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Completed",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (sub.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { subtasks = subtasks.filterNot { it.id == sub.id } },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove sub-task",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                val commitNewSubtask = {
                    val trimmed = newSubtaskTitle.trim()
                    if (trimmed.isNotEmpty()) {
                        subtasks = subtasks + TaskSubtask(
                            id = UUID.randomUUID().toString(),
                            title = trimmed,
                            isCompleted = false
                        )
                        newSubtaskTitle = ""
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newSubtaskTitle,
                        onValueChange = { newSubtaskTitle = it },
                        placeholder = { Text("Add a follow-up step...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commitNewSubtask() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("task_subtask_input")
                    )
                    FilledTonalIconButton(
                        onClick = commitNewSubtask,
                        enabled = newSubtaskTitle.trim().isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("task_add_subtask_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add sub-task")
                    }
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

            // Repeating / Recurring Task Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = if (repeatType != TaskRepeatType.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Repeat",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskRepeatType.entries.forEach { option ->
                        FilterChip(
                            selected = repeatType == option,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                repeatType = option
                                if (option != TaskRepeatType.NONE && dueEpochDay == null) {
                                    dueEpochDay = todayEpoch
                                }
                                if (option == TaskRepeatType.WEEKLY && repeatDaysMask == 0) {
                                    val baseDate = dueEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
                                    repeatDaysMask = 1 shl (baseDate.dayOfWeek.value - 1)
                                }
                            },
                            label = { Text(option.label, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("task_repeat_${option.name.lowercase()}")
                        )
                    }
                }

                AnimatedVisibility(
                    visible = repeatType == TaskRepeatType.WEEKLY,
                    enter = expandVertically(MotionTokens.spatialIntSize) + fadeIn(MotionTokens.snappyFloat),
                    exit = shrinkVertically(MotionTokens.spatialIntSize) + fadeOut(MotionTokens.snappyFloat)
                ) {
                    val orderedDays = remember(weekStartDay) { HeatmapGridBuilder.weekdaySequence(weekStartDay) }
                    val accent = selectedColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        orderedDays.forEach { dow ->
                            val selected = HabitEntity.isDaySelected(repeatDaysMask, dow)
                            Surface(
                                shape = CircleShape,
                                color = if (selected) accent else MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        repeatDaysMask = HabitEntity.toggleDayBit(repeatDaysMask, dow)
                                    }
                                    .testTag("task_repeat_day_${dow.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = dow.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = repeatType == TaskRepeatType.EVERY_N_DAYS,
                    enter = expandVertically(MotionTokens.spatialIntSize) + fadeIn(MotionTokens.snappyFloat),
                    exit = shrinkVertically(MotionTokens.spatialIntSize) + fadeOut(MotionTokens.snappyFloat)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Every $repeatInterval days",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    repeatInterval = (repeatInterval - 1).coerceAtLeast(2)
                                },
                                enabled = repeatInterval > 2,
                                modifier = Modifier.testTag("task_repeat_interval_dec")
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease interval")
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    repeatInterval = (repeatInterval + 1).coerceAtMost(90)
                                },
                                enabled = repeatInterval < 90,
                                modifier = Modifier.testTag("task_repeat_interval_inc")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase interval")
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = repeatType != TaskRepeatType.NONE,
                    enter = expandVertically(MotionTokens.spatialIntSize) + fadeIn(MotionTokens.snappyFloat),
                    exit = shrinkVertically(MotionTokens.spatialIntSize) + fadeOut(MotionTokens.snappyFloat)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val previewTask = remember(
                            dueEpochDay,
                            repeatType,
                            repeatInterval,
                            repeatDaysMask,
                            repeatEndMode,
                            repeatEndEpochDay,
                            repeatMaxOccurrences,
                            existingTask?.repeatOccurrenceCount
                        ) {
                            TaskEntity(
                                title = "",
                                dueEpochDay = dueEpochDay ?: todayEpoch,
                                repeatType = repeatType.name,
                                repeatInterval = repeatInterval,
                                repeatDaysMask = if (repeatType == TaskRepeatType.WEEKLY) repeatDaysMask else 0,
                                repeatEndEpochDay = if (repeatEndMode == TaskRepeatEndMode.ON_DATE) repeatEndEpochDay else null,
                                repeatMaxOccurrences = if (repeatEndMode == TaskRepeatEndMode.AFTER_COUNT) repeatMaxOccurrences else null,
                                repeatOccurrenceCount = existingTask?.repeatOccurrenceCount ?: 0
                            )
                        }
                        val nextCaption = remember(previewTask, today) {
                            TaskRecurrence.formatNextDatesCaption(previewTask, today, count = 3)
                        }
                        if (nextCaption != null) {
                            Text(
                                text = nextCaption,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (repeatType == TaskRepeatType.MONTHLY && (dueEpochDay?.let { LocalDate.ofEpochDay(it).dayOfMonth } ?: today.dayOfMonth) >= 29) {
                            Text(
                                text = "Shorter months automatically use the last day of the month.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }

                        Text(
                            text = "Ends",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TaskRepeatEndMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = repeatEndMode == mode,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        repeatEndMode = mode
                                    },
                                    label = { Text(mode.label, maxLines = 1) },
                                    modifier = Modifier.testTag("task_repeat_end_${mode.name.lowercase()}")
                                )
                            }
                        }

                        if (repeatEndMode == TaskRepeatEndMode.ON_DATE) {
                            FilterChip(
                                selected = true,
                                onClick = {
                                    val base = LocalDate.ofEpochDay(repeatEndEpochDay)
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d -> repeatEndEpochDay = LocalDate.of(y, m + 1, d).toEpochDay() },
                                        base.year,
                                        base.monthValue - 1,
                                        base.dayOfMonth
                                    ).show()
                                },
                                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Until ${PlanAndTasksDomain.formatShortDate(LocalDate.ofEpochDay(repeatEndEpochDay))}") },
                                modifier = Modifier.testTag("task_repeat_end_date_picker")
                            )
                        } else if (repeatEndMode == TaskRepeatEndMode.AFTER_COUNT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "After $repeatMaxOccurrences ${if (repeatMaxOccurrences == 1) "time" else "times"}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            repeatMaxOccurrences = (repeatMaxOccurrences - 1).coerceAtLeast(1)
                                        },
                                        enabled = repeatMaxOccurrences > 1
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease count")
                                    }
                                    FilledTonalIconButton(
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            repeatMaxOccurrences = (repeatMaxOccurrences + 1).coerceAtMost(100)
                                        },
                                        enabled = repeatMaxOccurrences < 100
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase count")
                                    }
                                }
                            }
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
                        val isRep = repeatType != TaskRepeatType.NONE
                        val outDueEpoch = if (isRep && dueEpochDay == null) today.toEpochDay() else dueEpochDay
                        val outEndEpoch = if (isRep && repeatEndMode == TaskRepeatEndMode.ON_DATE) repeatEndEpochDay else null
                        val outMaxOcc = if (isRep && repeatEndMode == TaskRepeatEndMode.AFTER_COUNT) repeatMaxOccurrences.coerceIn(1, 100) else null
                        val finalSubtasks = buildList {
                            addAll(subtasks)
                            val pendingSub = newSubtaskTitle.trim()
                            if (pendingSub.isNotEmpty()) {
                                add(
                                    TaskSubtask(
                                        id = UUID.randomUUID().toString(),
                                        title = pendingSub,
                                        isCompleted = false
                                    )
                                )
                            }
                        }
                        val canStayCompleted = (existingTask?.isCompleted == true) &&
                            (finalSubtasks.isEmpty() || finalSubtasks.all { it.isCompleted })
                        val saved = (existingTask ?: TaskEntity(title = "", isHidden = initialHidden)).copy(
                            listId = listId,
                            title = title.trim().ifBlank { "Untitled task" },
                            notes = notes.trim(),
                            dueEpochDay = outDueEpoch,
                            dueMinutes = dueMinutes,
                            isPriority = isPriority,
                            isCompleted = canStayCompleted,
                            completedAtMillis = if (canStayCompleted) existingTask?.completedAtMillis else null,
                            isHidden = existingTask?.isHidden ?: initialHidden,
                            reminderStyleOverride = reminderStyleOverride,
                            colorArgb = selectedColorArgb,
                            repeatType = repeatType.name,
                            repeatInterval = if (repeatType == TaskRepeatType.EVERY_N_DAYS) repeatInterval.coerceIn(2, 90) else 1,
                            repeatDaysMask = if (repeatType == TaskRepeatType.WEEKLY) (repeatDaysMask and HabitEntity.ALL_DAYS_MASK) else 0,
                            repeatEndEpochDay = outEndEpoch,
                            repeatMaxOccurrences = outMaxOcc,
                            repeatOccurrenceCount = if (isRep) (existingTask?.repeatOccurrenceCount ?: 0) else 0,
                            repeatSeriesId = if (isRep) existingTask?.repeatSeriesId else null,
                            subtasksJson = encodeTaskSubtasks(finalSubtasks)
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

            SheetTopProgressiveBlurOverlay(
                backdrop = sheetBackdrop,
                scrollOffsetPx = sheetScrollState.value.toFloat(),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}
