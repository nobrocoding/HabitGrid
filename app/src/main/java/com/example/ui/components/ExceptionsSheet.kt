package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ExceptionTag
import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.domain.ExceptionResolver
import com.example.ui.theme.LocalHighContrast
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val formDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

private fun exceptionTagIcon(tag: ExceptionTag): ImageVector = when (tag) {
    ExceptionTag.HOLIDAY -> Icons.Rounded.WbSunny
    ExceptionTag.TRIP -> Icons.Rounded.Luggage
    ExceptionTag.SAFARI -> Icons.Rounded.CalendarMonth
    ExceptionTag.SICK -> Icons.Rounded.Healing
    ExceptionTag.CUSTOM -> Icons.Rounded.Shield
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExceptionsSheet(
    exceptions: List<HabitExceptionEntity>,
    activeHabits: List<HabitEntity>,
    today: LocalDate,
    initialEditingException: HabitExceptionEntity? = null,
    onDismiss: () -> Unit,
    onToggleSickToday: () -> Unit,
    onSaveNewException: (
        tag: ExceptionTag,
        customLabel: String,
        startEpochDay: Long,
        endEpochDay: Long,
        appliesToAllActive: Boolean,
        selectedHabitIds: Set<Long>
    ) -> Unit,
    onUpdateException: (HabitExceptionEntity) -> Unit,
    onEndExceptionEarly: (Long) -> Unit,
    onDeleteException: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val highContrast = LocalHighContrast.current
    val view = LocalView.current
    val isSickToday = remember(exceptions, today) { ExceptionResolver.isSickToday(exceptions, today) }
    val habitNamesById = remember(activeHabits) { activeHabits.associate { it.id to it.name } }

    var showForm by remember { mutableStateOf(initialEditingException != null) }
    var editingId by remember { mutableStateOf(initialEditingException?.id) }
    var selectedTag by remember {
        mutableStateOf(
            initialEditingException?.parsedTag()?.takeIf { it != ExceptionTag.SICK } ?: ExceptionTag.HOLIDAY
        )
    }
    var customLabel by remember { mutableStateOf(initialEditingException?.customLabel.orEmpty()) }
    var startDate by remember {
        mutableStateOf(
            initialEditingException?.let { LocalDate.ofEpochDay(it.startEpochDay) } ?: today.plusDays(1)
        )
    }
    var endDate by remember {
        mutableStateOf(
            initialEditingException?.let { LocalDate.ofEpochDay(it.endEpochDay) } ?: today.plusDays(3)
        )
    }
    var appliesToAll by remember { mutableStateOf(initialEditingException?.appliesToAllActive ?: true) }
    var selectedHabitIds by remember {
        mutableStateOf(initialEditingException?.targetHabitIds().orEmpty())
    }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialEditingException) {
        if (initialEditingException != null) {
            showForm = true
            editingId = initialEditingException.id
            selectedTag = initialEditingException.parsedTag().takeIf { it != ExceptionTag.SICK } ?: ExceptionTag.CUSTOM
            customLabel = if (initialEditingException.parsedTag() == ExceptionTag.SICK) {
                "Sick"
            } else {
                initialEditingException.customLabel
            }
            startDate = LocalDate.ofEpochDay(initialEditingException.startEpochDay)
            endDate = LocalDate.ofEpochDay(initialEditingException.endEpochDay)
            appliesToAll = initialEditingException.appliesToAllActive
            selectedHabitIds = initialEditingException.targetHabitIds()
            formError = null
        }
    }

    val resetFormForNew = {
        editingId = null
        selectedTag = ExceptionTag.HOLIDAY
        customLabel = ""
        startDate = today.plusDays(1)
        endDate = today.plusDays(3)
        appliesToAll = true
        selectedHabitIds = emptySet()
        formError = null
        showForm = true
    }

    val beginEdit: (HabitExceptionEntity) -> Unit = { ex ->
        editingId = ex.id
        selectedTag = ex.parsedTag().takeIf { it != ExceptionTag.SICK } ?: ExceptionTag.CUSTOM
        customLabel = if (ex.parsedTag() == ExceptionTag.SICK) "Sick" else ex.customLabel
        startDate = LocalDate.ofEpochDay(ex.startEpochDay)
        endDate = LocalDate.ofEpochDay(ex.endEpochDay)
        appliesToAll = ex.appliesToAllActive
        selectedHabitIds = ex.targetHabitIds()
        formError = null
        showForm = true
    }

    val containerBg = if (highContrast) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = BorderStroke(
        width = if (highContrast) 1.5.dp else 0.75.dp,
        color = if (highContrast) MaterialTheme.colorScheme.outline
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = containerBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Exceptions",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Protect streaks & silence reminders during planned breaks or sick days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("exceptions_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close exceptions")
                }
            }

            // One-tap Sick today toggle (day-by-day, no end date required)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (isSickToday) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
                border = cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggleSickToday()
                    }
                    .testTag("exceptions_sick_today_row")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSickToday) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Healing,
                                contentDescription = null,
                                tint = if (isSickToday) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sick today",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isSickToday) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isSickToday) "Active today · streaks protected & alarms muted"
                            else "One-tap freeze for today only (no end date)",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSickToday) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isSickToday,
                        onCheckedChange = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleSickToday()
                        },
                        modifier = Modifier.testTag("exceptions_sick_today_switch")
                    )
                }
            }

            // Add / Edit Scheduled Exception Form
            AnimatedVisibility(visible = showForm) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exceptions_form_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (editingId != null) "Edit Exception" else "Schedule Exception",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExceptionTag.scheduledChoices.forEach { tag ->
                                FilterChip(
                                    selected = selectedTag == tag,
                                    onClick = {
                                        selectedTag = tag
                                        formError = null
                                    },
                                    label = { Text(tag.label) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = exceptionTagIcon(tag),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("exception_tag_${tag.name.lowercase()}")
                                )
                            }
                        }

                        if (selectedTag == ExceptionTag.CUSTOM) {
                            OutlinedTextField(
                                value = customLabel,
                                onValueChange = {
                                    customLabel = it.take(32)
                                    formError = null
                                },
                                label = { Text("Custom label") },
                                placeholder = { Text("e.g., Family event") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exception_custom_label_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pickingStartDate = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("exception_start_date_button")
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text(
                                        text = "Start",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = startDate.format(formDateFormatter),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { pickingEndDate = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("exception_end_date_button")
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text(
                                        text = "End",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = endDate.format(formDateFormatter),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = appliesToAll,
                                onClick = {
                                    appliesToAll = true
                                    formError = null
                                },
                                label = { Text("All active habits") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exception_scope_all")
                            )
                            FilterChip(
                                selected = !appliesToAll,
                                onClick = {
                                    appliesToAll = false
                                    if (selectedHabitIds.isEmpty()) {
                                        selectedHabitIds = activeHabits.firstOrNull()?.id?.let { setOf(it) }.orEmpty()
                                    }
                                    formError = null
                                },
                                label = { Text("Selected habits") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exception_scope_selected")
                            )
                        }

                        if (!appliesToAll) {
                            if (activeHabits.isEmpty()) {
                                Text(
                                    text = "No active habits available.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    activeHabits.forEach { habit ->
                                        val checked = habit.id in selectedHabitIds
                                        FilterChip(
                                            selected = checked,
                                            onClick = {
                                                selectedHabitIds = if (checked) {
                                                    selectedHabitIds - habit.id
                                                } else {
                                                    selectedHabitIds + habit.id
                                                }
                                                formError = null
                                            },
                                            label = {
                                                Text(
                                                    text = habit.name,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = IconRegistry.iconFor(habit.iconKey),
                                                    contentDescription = null,
                                                    tint = Color(habit.colorArgb),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        formError?.let { error ->
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    showForm = false
                                    editingId = null
                                    formError = null
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("exception_cancel_button")
                            ) {
                                Text("Cancel")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Button(
                                onClick = {
                                    if (selectedTag == ExceptionTag.CUSTOM && customLabel.isBlank()) {
                                        formError = "Enter a label for your custom exception."
                                        return@Button
                                    }
                                    if (!appliesToAll && selectedHabitIds.isEmpty()) {
                                        formError = "Select at least one habit."
                                        return@Button
                                    }
                                    val safeStart = minOf(startDate.toEpochDay(), endDate.toEpochDay())
                                    val safeEnd = maxOf(startDate.toEpochDay(), endDate.toEpochDay())
                                    val existingId = editingId
                                    if (existingId != null) {
                                        val existing = exceptions.firstOrNull { it.id == existingId }
                                        onUpdateException(
                                            HabitExceptionEntity(
                                                id = existingId,
                                                tag = selectedTag.name,
                                                customLabel = if (selectedTag == ExceptionTag.CUSTOM) customLabel.trim() else "",
                                                startEpochDay = safeStart,
                                                endEpochDay = safeEnd,
                                                appliesToAllActive = appliesToAll,
                                                habitIdsCsv = if (appliesToAll) "" else ExceptionResolver.buildHabitIdsCsv(selectedHabitIds),
                                                createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis()
                                            )
                                        )
                                    } else {
                                        onSaveNewException(
                                            selectedTag,
                                            customLabel.trim(),
                                            safeStart,
                                            safeEnd,
                                            appliesToAll,
                                            selectedHabitIds
                                        )
                                    }
                                    showForm = false
                                    editingId = null
                                    formError = null
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("exception_save_button")
                            ) {
                                Text(if (editingId != null) "Update" else "Save")
                            }
                        }
                    }
                }
            }

            if (!showForm) {
                Button(
                    onClick = resetFormForNew,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("exceptions_add_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Scheduled Exception")
                }
            }

            if (exceptions.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    text = "Saved Exceptions",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val todayEpoch = today.toEpochDay()
                exceptions.forEach { ex ->
                    val isActiveNow = ex.coversEpochDay(todayEpoch)
                    val isUpcoming = ex.startEpochDay > todayEpoch
                    val statusBadge = when {
                        isActiveNow -> "Active"
                        isUpcoming -> "Upcoming"
                        else -> "Past"
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isActiveNow) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 0.9f else 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exception_item_${ex.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = exceptionTagIcon(ex.parsedTag()),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ex.displayLabel(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                                    ) {
                                        Text(
                                            text = statusBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = ExceptionResolver.formatDateRange(ex.startEpochDay, ex.endEpochDay, today),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = ExceptionResolver.scopeLabel(ex, habitNamesById),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isActiveNow) {
                                IconButton(
                                    onClick = { onEndExceptionEarly(ex.id) },
                                    modifier = Modifier.testTag("exception_end_${ex.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.StopCircle,
                                        contentDescription = "End exception today",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { beginEdit(ex) },
                                modifier = Modifier.testTag("exception_edit_${ex.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit exception",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteException(ex.id) },
                                modifier = Modifier.testTag("exception_delete_${ex.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete exception",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickingStartDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            startDate = picked
                            if (endDate.isBefore(picked)) endDate = picked
                        }
                        pickingStartDate = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = endDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            endDate = picked
                            if (startDate.isAfter(picked)) startDate = picked
                        }
                        pickingEndDate = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
