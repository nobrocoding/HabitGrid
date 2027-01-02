package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitEntity
import com.example.data.local.HabitPolarity
import com.example.data.local.HabitTimeOfDay
import com.example.data.local.ScheduleType
import com.example.data.local.TrackingType
import com.example.domain.HabitStackResolver
import com.example.domain.HeatmapGridBuilder
import com.example.domain.UnitCatalog
import com.example.ui.components.IconRegistry
import com.example.ui.components.SheetTopProgressiveBlurOverlay
import com.example.ui.components.UnitAndTargetSection
import com.example.ui.components.bindToScrollState
import com.example.ui.components.icon
import com.example.ui.components.liquidGlassSource
import com.example.ui.components.rememberLiquidGlassBackdrop
import com.example.ui.theme.HabitPalettes
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val editorTimeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val editorDateFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitEditorSheet(
    existingHabit: HabitEntity?,
    allHabits: List<HabitEntity> = emptyList(),
    weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    customUnits: List<String> = emptyList(),
    onAddCustomUnit: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        description: String,
        iconKey: String,
        colorArgb: Long,
        trackingType: TrackingType,
        dailyTarget: Int,
        unit: String,
        scheduledHour: Int?,
        scheduledMinute: Int?,
        scheduledDaysMask: Int,
        reminderEnabled: Boolean,
        scheduleType: ScheduleType,
        scheduleTargetCount: Int,
        polarity: HabitPolarity,
        stackedAfterHabitId: Long?,
        quickStep: Double,
        dailyTargetDecimal: Double?,
        timeOfDay: String,
        scheduleStartEpochDay: Long?
    ) -> Unit,
    onUpdate: (HabitEntity) -> Unit,
    onToggleArchive: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onToggleHidden: ((Long, Boolean) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val view = LocalView.current

    var name by remember(existingHabit) { mutableStateOf(existingHabit?.name ?: "") }
    var description by remember(existingHabit) { mutableStateOf(existingHabit?.description ?: "") }
    var iconKey by remember(existingHabit) { mutableStateOf(existingHabit?.iconKey ?: "fitness_center") }
    var colorArgb by remember(existingHabit) {
        mutableStateOf(existingHabit?.colorArgb ?: HabitPalettes.accentColors.first().argb)
    }
    var polarity by remember(existingHabit) {
        mutableStateOf(existingHabit?.polarity ?: HabitPolarity.BUILD)
    }
    var trackingType by remember(existingHabit) {
        mutableStateOf(existingHabit?.trackingType ?: TrackingType.BINARY)
    }
    var targetText by remember(existingHabit) {
        mutableStateOf(
            if (existingHabit?.trackingType == TrackingType.COUNTABLE) {
                UnitCatalog.formatValue(existingHabit.effectiveDailyTarget())
            } else if (existingHabit?.isQuitHabit == true) "2" else "8"
        )
    }
    var unit by remember(existingHabit) { mutableStateOf(existingHabit?.unit ?: "") }
    var quickStepText by remember(existingHabit) {
        mutableStateOf(
            if (existingHabit?.trackingType == TrackingType.COUNTABLE) {
                UnitCatalog.formatValue(existingHabit.effectiveQuickStep())
            } else "1"
        )
    }

    // Flexible Schedule state
    var scheduleType by remember(existingHabit) {
        mutableStateOf(existingHabit?.scheduleType ?: ScheduleType.DAILY)
    }
    var scheduleTargetCount by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.scheduleTargetCount ?: 3)
    }
    var scheduledDaysMask by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.scheduledDaysMask ?: HabitEntity.ALL_DAYS_MASK)
    }
    var scheduleStartEpochDay by remember(existingHabit) {
        mutableStateOf(
            existingHabit?.scheduleStartEpochDay
                ?: existingHabit?.createdAtEpochDay
                ?: LocalDate.now().toEpochDay()
        )
    }
    var showScheduleStartPicker by remember { mutableStateOf(false) }

    // Pause / Vacation state (only shown when editing existing habit)
    var isPaused by remember(existingHabit) { mutableStateOf(existingHabit?.isPaused ?: false) }
    var pauseUntilEpochDay by remember(existingHabit) { mutableStateOf(existingHabit?.pauseUntilEpochDay) }
    var showPauseDatePicker by remember { mutableStateOf(false) }

    // Habit Stacking ("After X -> Do Y")
    var stackedAfterHabitId by remember(existingHabit) {
        mutableStateOf(existingHabit?.stackedAfterHabitId)
    }
    val eligibleParents = remember(allHabits, existingHabit?.id) {
        HabitStackResolver.eligibleParentHabits(allHabits, existingHabit?.id)
    }
    val activeOtherCount = remember(allHabits, existingHabit?.id) {
        allHabits.count { !it.isArchived && it.id != existingHabit?.id }
    }
    val hiddenDueToCycle = existingHabit != null && eligibleParents.size < activeOtherCount
    val stackPreviewText = remember(allHabits, stackedAfterHabitId, existingHabit?.id, name) {
        HabitStackResolver.previewStackLabel(allHabits, stackedAfterHabitId, existingHabit?.id, name)
    }

    // Reminder state
    var reminderEnabled by remember(existingHabit) { mutableStateOf(existingHabit?.reminderEnabled ?: false) }
    var reminderStyleOverride by remember(existingHabit) { mutableStateOf(existingHabit?.reminderStyleOverride ?: "DEFAULT") }
    var timeOfDay by remember(existingHabit) { mutableStateOf(existingHabit?.timeOfDayBucket() ?: HabitTimeOfDay.ANYTIME) }
    var hasTime by remember(existingHabit) { mutableStateOf(existingHabit?.hasScheduledTime ?: false) }
    var scheduledHour by remember(existingHabit) { mutableIntStateOf(existingHabit?.scheduledHour ?: 8) }
    var scheduledMinute by remember(existingHabit) { mutableIntStateOf(existingHabit?.scheduledMinute ?: 0) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showNameError by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val selectedAccent = Color(colorArgb)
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
                    .padding(horizontal = 24.dp)
                    .padding(top = 34.dp, bottom = 28.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingHabit == null) "New Habit" else "Edit Habit",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = selectedAccent.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = IconRegistry.iconFor(iconKey),
                            contentDescription = null,
                            tint = selectedAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (showNameError && it.isNotBlank()) showNameError = false
                },
                label = { Text(if (polarity == HabitPolarity.QUIT) "What do you want to quit or limit?" else "Habit Name") },
                placeholder = { Text(if (polarity == HabitPolarity.QUIT) "e.g., No Late-Night Snacks" else "e.g., Read 20 Pages") },
                isError = showNameError,
                supportingText = if (showNameError) {
                    { Text("Please enter a name for your habit") }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_name_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                placeholder = { Text("Why this habit matters to you") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_description_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Build vs Quit / Avoid Polarity Toggle
            Text(
                text = "Habit Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                HabitPolarity.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = polarity == option,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            polarity = option
                        },
                        icon = {
                            Icon(
                                imageVector = if (option == HabitPolarity.BUILD) Icons.Rounded.TrendingUp else Icons.Rounded.Block,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, HabitPolarity.entries.size),
                        modifier = Modifier.testTag("habit_polarity_${option.name.lowercase()}")
                    ) {
                        Text(option.label, maxLines = 1)
                    }
                }
            }
            if (polarity == HabitPolarity.QUIT) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (trackingType == TrackingType.BINARY) {
                        "Tap once to log a clean day, or pick Partially Clean / Slip anytime."
                    } else {
                        "Within limit = Fully Clean · up to 150% = Partially Clean · over = Slip."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Icon",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(IconRegistry.options, key = { it.key }) { option ->
                    val isSelected = option.key == iconKey
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) selectedAccent.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        label = "icon_picker_bg"
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = bgColor,
                        border = if (isSelected) BorderStroke(1.5.dp, selectedAccent) else null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                iconKey = option.key
                            }
                            .testTag("icon_option_${option.key}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = option.label,
                                tint = if (isSelected) selectedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Accent Color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(HabitPalettes.accentColors, key = { it.argb }) { swatch ->
                    val isSelected = swatch.argb == colorArgb
                    val ringWidth by animateDpAsState(
                        targetValue = if (isSelected) 3.dp else 0.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "color_ring"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                colorArgb = swatch.argb
                            }
                            .testTag("color_option_${swatch.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(ringWidth, swatch.color, CircleShape)
                                    } else Modifier
                                )
                                .padding(if (isSelected) 5.dp else 0.dp)
                                .clip(CircleShape)
                                .background(swatch.color),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Tracking Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = trackingType == TrackingType.BINARY,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        trackingType = TrackingType.BINARY
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tracking_type_binary")
                ) {
                    Text(if (polarity == HabitPolarity.QUIT) "Zero-Tolerance" else "Yes / No")
                }
                SegmentedButton(
                    selected = trackingType == TrackingType.COUNTABLE,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        trackingType = TrackingType.COUNTABLE
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tracking_type_countable")
                ) {
                    Text(if (polarity == HabitPolarity.QUIT) "Daily Limit" else "Countable")
                }
            }

            AnimatedVisibility(
                visible = trackingType == TrackingType.COUNTABLE,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                UnitAndTargetSection(
                    isQuitHabit = polarity == HabitPolarity.QUIT,
                    targetText = targetText,
                    onTargetTextChange = { targetText = it },
                    selectedUnit = unit,
                    onUnitSelected = { unit = it },
                    quickStepText = quickStepText,
                    onQuickStepTextChange = { quickStepText = it },
                    customUnits = customUnits,
                    onAddCustomUnit = onAddCustomUnit,
                    accentColor = selectedAccent
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Flexible Schedule section
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventRepeat,
                            contentDescription = null,
                            tint = selectedAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Schedule",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(ScheduleType.entries, key = { it.name }) { type ->
                            FilterChip(
                                selected = scheduleType == type,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    scheduleType = type
                                    scheduleTargetCount = when (type) {
                                        ScheduleType.TIMES_PER_WEEK -> scheduleTargetCount.coerceIn(1, 6)
                                        ScheduleType.TIMES_PER_MONTH -> scheduleTargetCount.coerceIn(1, 28)
                                        ScheduleType.INTERVAL -> scheduleTargetCount.coerceIn(2, 90)
                                        else -> scheduleTargetCount
                                    }
                                },
                                label = { Text(type.label, maxLines = 1) },
                                modifier = Modifier.testTag("schedule_type_${type.name.lowercase()}")
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = scheduleType == ScheduleType.SPECIFIC_DAYS,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val orderedDays = remember(weekStartDay) { HeatmapGridBuilder.weekdaySequence(weekStartDay) }
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Text(
                                text = "Choose active days (rest days never break your streak)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                orderedDays.forEach { dow ->
                                    val selected = HabitEntity.isDaySelected(scheduledDaysMask, dow)
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) selectedAccent
                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                scheduledDaysMask = HabitEntity.toggleDayBit(scheduledDaysMask, dow)
                                            }
                                            .testTag("schedule_day_${dow.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = dow.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) Color.White
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = scheduleType == ScheduleType.TIMES_PER_WEEK ||
                            scheduleType == ScheduleType.TIMES_PER_MONTH ||
                            scheduleType == ScheduleType.INTERVAL,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val (minVal, maxVal, unitLabel) = when (scheduleType) {
                            ScheduleType.TIMES_PER_WEEK -> Triple(1, 6, "times / week")
                            ScheduleType.TIMES_PER_MONTH -> Triple(1, 28, "times / month")
                            ScheduleType.INTERVAL -> Triple(2, 90, "days")
                            else -> Triple(1, 1, "")
                        }
                        val prefix = if (scheduleType == ScheduleType.INTERVAL) "Every " else ""
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "$prefix$scheduleTargetCount $unitLabel",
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
                                            scheduleTargetCount = (scheduleTargetCount - 1).coerceAtLeast(minVal)
                                        },
                                        enabled = scheduleTargetCount > minVal,
                                        modifier = Modifier.testTag("schedule_count_dec")
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                                    }
                                    FilledTonalIconButton(
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            scheduleTargetCount = (scheduleTargetCount + 1).coerceAtMost(maxVal)
                                        },
                                        enabled = scheduleTargetCount < maxVal,
                                        modifier = Modifier.testTag("schedule_count_inc")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase")
                                    }
                                }
                            }
                            if (scheduleType == ScheduleType.INTERVAL) {
                                val today = remember { LocalDate.now() }
                                val previewDates = remember(scheduleTargetCount, scheduleStartEpochDay) {
                                    val previewHabit = HabitEntity(
                                        name = "",
                                        createdAtEpochDay = scheduleStartEpochDay,
                                        scheduleType = ScheduleType.INTERVAL,
                                        scheduleTargetCount = scheduleTargetCount.coerceIn(2, 90),
                                        scheduleStartEpochDay = scheduleStartEpochDay
                                    )
                                    previewHabit.nextScheduledDates(from = today, count = 3)
                                }
                                val previewFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
                                val anchorLabel = remember(scheduleStartEpochDay) {
                                    LocalDate.ofEpochDay(scheduleStartEpochDay).format(previewFmt)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Next: ${previewDates.joinToString(", ") { it.format(previewFmt) }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { showScheduleStartPicker = true },
                                        modifier = Modifier.testTag("schedule_start_date_button")
                                    ) {
                                        Text(
                                            text = "Start: $anchorLabel",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = selectedAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (showScheduleStartPicker) {
                        val datePickerState = rememberDatePickerState(
                            initialSelectedDateMillis = LocalDate.ofEpochDay(scheduleStartEpochDay)
                                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                        )
                        DatePickerDialog(
                            onDismissRequest = { showScheduleStartPicker = false },
                            confirmButton = {
                                TextButton(onClick = {
                                    datePickerState.selectedDateMillis?.let { millis ->
                                        scheduleStartEpochDay = Instant.ofEpochMilli(millis)
                                            .atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                                    }
                                    showScheduleStartPicker = false
                                }) {
                                    Text("Set")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showScheduleStartPicker = false }) {
                                    Text("Cancel")
                                }
                            }
                        ) {
                            DatePicker(state = datePickerState)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Habit Stacking ("After X -> Do Y") picker
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = selectedAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Stack After Habit",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Chain this habit into a sequential routine",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (eligibleParents.isEmpty()) {
                        Text(
                            text = if (hiddenDueToCycle) {
                                "No other habits can precede this one without forming a loop."
                            } else {
                                "Create another active habit to build a routine chain."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item(key = "stack_none") {
                                FilterChip(
                                    selected = stackedAfterHabitId == null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        stackedAfterHabitId = null
                                    },
                                    label = { Text("None", maxLines = 1) },
                                    modifier = Modifier.testTag("stack_parent_none")
                                )
                            }
                            items(eligibleParents, key = { it.id }) { candidate ->
                                val candidateAccent = Color(candidate.colorArgb)
                                FilterChip(
                                    selected = stackedAfterHabitId == candidate.id,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        stackedAfterHabitId = candidate.id
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(candidateAccent)
                                        )
                                    },
                                    label = { Text(candidate.name, maxLines = 1) },
                                    modifier = Modifier.testTag("stack_parent_${candidate.id}")
                                )
                            }
                        }

                        if (stackPreviewText != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = selectedAccent.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stackPreviewText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        if (hiddenDueToCycle) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Habits already following this one are hidden to prevent loops.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Pause Habit card when editing an existing habit
            if (existingHabit != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PauseCircleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Pause Habit",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isPaused) {
                                            pauseUntilEpochDay?.let {
                                                "Paused until ${LocalDate.ofEpochDay(it).format(editorDateFmt)}"
                                            } ?: "Streak & reminders frozen until resumed"
                                        } else {
                                            "Freeze streak during illness or travel"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = isPaused,
                                onCheckedChange = { checked ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    isPaused = checked
                                    if (!checked) pauseUntilEpochDay = null
                                },
                                modifier = Modifier.testTag("habit_pause_switch")
                            )
                        }

                        AnimatedVisibility(visible = isPaused) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showPauseDatePicker = true },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("habit_pause_until_button")
                                ) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = pauseUntilEpochDay?.let {
                                            "Until ${LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d"))}"
                                        } ?: "Auto-Resume Date",
                                        maxLines = 1
                                    )
                                }
                                if (pauseUntilEpochDay != null) {
                                    TextButton(onClick = { pauseUntilEpochDay = null }) {
                                        Text("Clear")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Optional Time-of-Day Grouping Pills
            Text(
                text = "Time of Day (optional)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("time_of_day_chip_row")
            ) {
                items(HabitTimeOfDay.editorOrder, key = { it.name }) { bucket ->
                    val selected = timeOfDay == bucket
                    FilterChip(
                        selected = selected,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            timeOfDay = bucket
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = bucket.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = bucket.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("time_of_day_chip_${bucket.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scheduled Reminder & Full-Screen Alarm section
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = selectedAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Scheduled Alarm",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasTime) LocalTime.of(scheduledHour, scheduledMinute).format(editorTimeFmt)
                                    else "Optional full-screen reminder",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                reminderEnabled = enabled
                                if (enabled && !hasTime) hasTime = true
                            },
                            modifier = Modifier.testTag("habit_reminder_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("habit_pick_time_button")
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hasTime) LocalTime.of(scheduledHour, scheduledMinute).format(editorTimeFmt)
                                else "Set Time",
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val previewHabit = HabitEntity(
                                    id = existingHabit?.id ?: 0L,
                                    name = name.ifBlank { "Sample Habit" },
                                    iconKey = iconKey,
                                    colorArgb = colorArgb,
                                    createdAtEpochDay = existingHabit?.createdAtEpochDay ?: 0L,
                                    scheduledHour = scheduledHour,
                                    scheduledMinute = scheduledMinute
                                )
                                HabitAlarmActivity.launchPreview(context, previewHabit, streak = 14)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("habit_preview_alarm_button")
                        ) {
                            Text("Preview", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Reminder Style",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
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
            }

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        showNameError = true
                        return@Button
                    }
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    val parsedDecimalTarget = UnitCatalog.parsePositiveDecimal(targetText) ?: 1.0
                    val parsedIntTarget = parsedDecimalTarget.roundToInt().coerceAtLeast(1)
                    val storedDecimalTarget = if (
                        trackingType == TrackingType.COUNTABLE &&
                        abs(parsedDecimalTarget - parsedIntTarget.toDouble()) >= 0.0001
                    ) parsedDecimalTarget else null
                    val parsedQuickStep = if (trackingType == TrackingType.BINARY) 1.0
                    else UnitCatalog.parsePositiveDecimal(quickStepText) ?: 1.0
                    val trimmedUnit = if (trackingType == TrackingType.BINARY) "" else unit.trim()
                    if (trimmedUnit.isNotEmpty() && !UnitCatalog.isPresetUnit(trimmedUnit)) {
                        onAddCustomUnit(trimmedUnit)
                    }
                    val outHour = if (hasTime) scheduledHour else null
                    val outMinute = if (hasTime) scheduledMinute else null
                    val effectiveDaysMask = if (scheduleType == ScheduleType.SPECIFIC_DAYS) {
                        scheduledDaysMask
                    } else {
                        HabitEntity.ALL_DAYS_MASK
                    }
                    val normalizedScheduleCount = when (scheduleType) {
                        ScheduleType.TIMES_PER_WEEK -> scheduleTargetCount.coerceIn(1, 6)
                        ScheduleType.TIMES_PER_MONTH -> scheduleTargetCount.coerceIn(1, 28)
                        ScheduleType.INTERVAL -> scheduleTargetCount.coerceIn(2, 90)
                        else -> scheduleTargetCount
                    }
                    val normalizedStartEpoch = if (scheduleType == ScheduleType.INTERVAL) {
                        scheduleStartEpochDay
                    } else null
                    val effectiveParentId = stackedAfterHabitId?.takeIf { candidateId ->
                        eligibleParents.any { it.id == candidateId }
                    }
                    if (existingHabit == null) {
                        onCreate(
                            trimmed,
                            description,
                            iconKey,
                            colorArgb,
                            trackingType,
                            parsedIntTarget,
                            trimmedUnit,
                            outHour,
                            outMinute,
                            effectiveDaysMask,
                            reminderEnabled && hasTime,
                            scheduleType,
                            normalizedScheduleCount,
                            polarity,
                            effectiveParentId,
                            parsedQuickStep,
                            storedDecimalTarget,
                            timeOfDay.name,
                            normalizedStartEpoch
                        )
                    } else {
                        val todayEpoch = LocalDate.now().toEpochDay()
                        onUpdate(
                            existingHabit.copy(
                                name = trimmed,
                                description = description.trim(),
                                iconKey = iconKey,
                                colorArgb = colorArgb,
                                trackingType = trackingType,
                                dailyTarget = if (trackingType == TrackingType.BINARY) 1 else parsedIntTarget,
                                dailyTargetDecimal = storedDecimalTarget,
                                quickStep = parsedQuickStep,
                                unit = trimmedUnit,
                                scheduledHour = outHour,
                                scheduledMinute = outMinute,
                                scheduledDaysMask = effectiveDaysMask,
                                reminderEnabled = reminderEnabled && hasTime,
                                scheduleType = scheduleType,
                                scheduleTargetCount = normalizedScheduleCount,
                                scheduleStartEpochDay = normalizedStartEpoch,
                                polarity = polarity,
                                isPaused = isPaused,
                                pausedSinceEpochDay = if (isPaused) (existingHabit.pausedSinceEpochDay ?: todayEpoch) else null,
                                pauseUntilEpochDay = if (isPaused) pauseUntilEpochDay else null,
                                stackedAfterHabitId = effectiveParentId,
                                reminderStyleOverride = reminderStyleOverride,
                                timeOfDay = timeOfDay.name
                            )
                        )
                    }
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = selectedAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_habit_button")
            ) {
                Text(if (existingHabit == null) "Create Habit" else "Save Changes")
            }

            if (existingHabit != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onToggleArchive(existingHabit.id, !existingHabit.isArchived)
                            onDismiss()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("archive_habit_button")
                    ) {
                        Icon(
                            imageVector = if (existingHabit.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (existingHabit.isArchived) "Restore" else "Archive")
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("delete_habit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                if (onToggleHidden != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onToggleHidden(existingHabit.id, !existingHabit.isHidden)
                            onDismiss()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_hide_habit_button")
                    ) {
                        Icon(
                            imageVector = if (existingHabit.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (existingHabit.isHidden) "Unhide from Vault" else "Move to Hidden Vault")
                    }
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

    if (showPauseDatePicker) {
        val initialMillis = (pauseUntilEpochDay ?: LocalDate.now().plusDays(7).toEpochDay()) * 86_400_000L
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPauseDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            pauseUntilEpochDay = picked.toEpochDay()
                        }
                        showPauseDatePicker = false
                    }
                ) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showPauseDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = scheduledHour,
            initialMinute = scheduledMinute
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pick Reminder Time") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scheduledHour = timePickerState.hour
                        scheduledMinute = timePickerState.minute
                        hasTime = true
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("confirm_time_picker")
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog && existingHabit != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Habit?") },
            text = { Text("This will permanently remove \"${existingHabit.name}\" and all of its logged history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(existingHabit.id)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("confirm_delete_habit")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
