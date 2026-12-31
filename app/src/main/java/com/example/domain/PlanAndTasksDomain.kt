package com.example.domain

import com.example.data.local.HabitEntity
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.PlanBlockEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface TimelineNode {
    val sortStartMinutes: Int

    data class BlockNode(val block: PlanBlockEntity) : TimelineNode {
        override val sortStartMinutes: Int get() = block.startMinutes
    }

    data class HabitNode(
        val habitWithLogs: HabitWithLogs,
        val startMinutes: Int,
        val durationMinutes: Int,
        val isCompletedToday: Boolean
    ) : TimelineNode {
        override val sortStartMinutes: Int get() = startMinutes
        val endMinutes: Int get() = (startMinutes + durationMinutes).coerceAtMost(24 * 60)
    }

    data class WindDownNode(
        val startMinutes: Int,
        val label: String = "Wind down"
    ) : TimelineNode {
        override val sortStartMinutes: Int get() = startMinutes
    }

    data class NowMarker(
        val minutesOfDay: Int
    ) : TimelineNode {
        override val sortStartMinutes: Int get() = minutesOfDay
    }

    data class GapSlot(
        val startMinutes: Int,
        val endMinutes: Int
    ) : TimelineNode {
        override val sortStartMinutes: Int get() = startMinutes
        val durationMinutes: Int get() = (endMinutes - startMinutes).coerceAtLeast(0)
    }
}

data class TaskListGroup(
    val list: TaskListEntity,
    val tasks: List<TaskEntity>
)

data class TaskTimelineDaySection(
    val date: LocalDate,
    val isToday: Boolean,
    val isOverdue: Boolean,
    val completedCount: Int,
    val totalCount: Int,
    val listGroups: List<TaskListGroup>,
    val completedTasks: List<TaskEntity>
)

data class AllTasksBuckets(
    val today: List<TaskEntity>,
    val upcoming: List<TaskEntity>,
    val anytime: List<TaskEntity>,
    val completed: List<TaskEntity>
)

object PlanAndTasksDomain {

    const val MIN_GAP_MINUTES = 30
    const val DEFAULT_HABIT_BLOCK_DURATION = 30
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val weekdayHeaderFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    fun weekDatesContaining(selectedDate: LocalDate, weekStartDay: DayOfWeek): List<LocalDate> {
        val diff = Math.floorMod(selectedDate.dayOfWeek.value - weekStartDay.value, 7)
        val start = selectedDate.minusDays(diff.toLong())
        return List(7) { offset -> start.plusDays(offset.toLong()) }
    }

    fun formatHeaderDate(date: LocalDate): String = date.format(weekdayHeaderFormatter)
    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatMinutesOfDay(minutesFromMidnight: Int): String =
        PlanBlockEntity.formatMinutes(minutesFromMidnight)

    fun formatGapDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m gap"
            h > 0 -> "${h}h gap"
            else -> "${m}m gap"
        }
    }

    /**
     * Builds the vertical dashed timeline for [date], combining scheduled habits, local/synced
     * [planBlocks], optional [windDownHour]/[windDownMinute] anchor, free-time gap slots
     * (>= [MIN_GAP_MINUTES]), and a live [TimelineNode.NowMarker] when viewing [today].
     */
    fun buildDayTimeline(
        date: LocalDate,
        today: LocalDate,
        nowTime: LocalTime,
        habitsWithLogs: List<HabitWithLogs>,
        planBlocks: List<PlanBlockEntity>,
        exceptions: List<HabitExceptionEntity>,
        vacationModeEnabled: Boolean,
        vacationSinceEpochDay: Long?,
        windDownEnabled: Boolean,
        windDownHour: Int,
        windDownMinute: Int
    ): List<TimelineNode> {
        val epoch = date.toEpochDay()
        val habitNodes = habitsWithLogs
            .asSequence()
            .filter { !it.habit.isArchived && it.habit.hasScheduledTime }
            .filter { it.habit.isScheduledOnDate(date) }
            .filter { !it.habit.isPausedOn(date, vacationModeEnabled, vacationSinceEpochDay) }
            .filter { !ExceptionResolver.isCoveredByException(it.habit, date, exceptions) }
            .map { hwl ->
                val h = hwl.habit
                val startMin = (h.scheduledHour ?: 9).coerceIn(0, 23) * 60 + (h.scheduledMinute ?: 0).coerceIn(0, 59)
                val log = hwl.logs.firstOrNull { it.epochDay == epoch }
                val done = StreakCalculator.isSatisfiedOnDate(h, date, log, today)
                TimelineNode.HabitNode(
                    habitWithLogs = hwl,
                    startMinutes = startMin,
                    durationMinutes = DEFAULT_HABIT_BLOCK_DURATION,
                    isCompletedToday = done
                )
            }
            .toList()

        val blockNodes = deduplicateTimelineBlocks(planBlocks.filter { it.epochDay == epoch })
            .map { TimelineNode.BlockNode(it) }

        val scheduledItems = mutableListOf<Triple<Int, Int, TimelineNode>>()
        habitNodes.forEach { scheduledItems.add(Triple(it.startMinutes, it.endMinutes, it)) }
        blockNodes.forEach { scheduledItems.add(Triple(it.block.startMinutes, it.block.endMinutes, it)) }

        if (windDownEnabled) {
            val windDownMin = windDownHour.coerceIn(0, 23) * 60 + windDownMinute.coerceIn(0, 59)
            val alreadyHasWindDown = blockNodes.any { it.block.isWindDown }
            if (!alreadyHasWindDown) {
                scheduledItems.add(Triple(windDownMin, (windDownMin + 30).coerceAtMost(24 * 60), TimelineNode.WindDownNode(windDownMin)))
            }
        }

        scheduledItems.sortWith(compareBy<Triple<Int, Int, TimelineNode>> { it.first }.thenBy { it.second })

        val nowMinutes = if (date == today) nowTime.hour * 60 + nowTime.minute else null
        val result = mutableListOf<TimelineNode>()

        if (scheduledItems.isEmpty()) {
            val startGap = if (nowMinutes != null) ((nowMinutes + 14) / 15 * 15).coerceIn(0, 23 * 60) else 9 * 60
            if (nowMinutes != null) result.add(TimelineNode.NowMarker(nowMinutes))
            if (22 * 60 - startGap >= MIN_GAP_MINUTES) {
                result.add(TimelineNode.GapSlot(startGap, 22 * 60))
            }
            return result
        }

        var prevEnd: Int? = null
        var insertedNow = false

        for ((start, end, node) in scheduledItems) {
            if (prevEnd != null && start - prevEnd >= MIN_GAP_MINUTES) {
                if (nowMinutes != null && !insertedNow && nowMinutes in prevEnd..start) {
                    if (nowMinutes - prevEnd >= MIN_GAP_MINUTES) {
                        result.add(TimelineNode.GapSlot(prevEnd, nowMinutes))
                    }
                    result.add(TimelineNode.NowMarker(nowMinutes))
                    insertedNow = true
                    if (start - nowMinutes >= MIN_GAP_MINUTES) {
                        result.add(TimelineNode.GapSlot(nowMinutes, start))
                    }
                } else {
                    result.add(TimelineNode.GapSlot(prevEnd, start))
                }
            } else if (nowMinutes != null && !insertedNow && nowMinutes < start) {
                result.add(TimelineNode.NowMarker(nowMinutes))
                insertedNow = true
            }

            result.add(node)
            prevEnd = maxOf(prevEnd ?: end, end)
        }

        if (nowMinutes != null && !insertedNow) {
            result.add(TimelineNode.NowMarker(nowMinutes))
        }

        return result
    }

    /**
     * Deduplicates overlapping identical events when multiple calendars synced to the phone
     * report the same entry at the same time.
     */
    fun deduplicateTimelineBlocks(blocks: List<PlanBlockEntity>): List<PlanBlockEntity> {
        val grouped = linkedMapOf<Triple<Long, Int, String>, PlanBlockEntity>()
        for (block in blocks) {
            val normalizedTitle = block.title.trim().lowercase(Locale.getDefault())
            val key = Triple(block.epochDay, block.startMinutes, normalizedTitle)
            val existing = grouped[key]
            if (existing == null) {
                grouped[key] = block
            } else {
                val existingIsPhone = existing.externalCalendarId?.startsWith("phone:") == true
                val incomingIsPhone = block.externalCalendarId?.startsWith("phone:") == true
                val preferIncoming = when {
                    existingIsPhone && !incomingIsPhone && block.externalEventId != null -> true
                    !existingIsPhone && incomingIsPhone -> false
                    else -> block.updatedAtMillis >= existing.updatedAtMillis
                }
                if (preferIncoming) grouped[key] = block
            }
        }
        return grouped.values.toList()
    }

    /**
     * Per-record `updatedAtMillis` last-write-wins merge for conflict-free local task merging.
     */
    fun mergeRemoteTask(local: TaskEntity?, remote: TaskEntity): TaskEntity {
        if (local == null) return remote
        return if (remote.updatedAtMillis >= local.updatedAtMillis) {
            remote.copy(id = local.id, listId = local.listId)
        } else {
            local.copy(
                externalTaskId = local.externalTaskId ?: remote.externalTaskId,
                externalListId = local.externalListId ?: remote.externalListId
            )
        }
    }

    fun buildTaskTimelineSections(
        tasks: List<TaskEntity>,
        taskLists: List<TaskListEntity>,
        today: LocalDate,
        upcomingDays: Int = 6,
        selectedListIdFilter: Long? = null,
        priorityOnly: Boolean = false,
        pendingOnly: Boolean = false,
        searchQuery: String = ""
    ): List<TaskTimelineDaySection> {
        val query = searchQuery.trim().lowercase()
        val listsById = taskLists.associateBy { it.id }
        val fallbackList = taskLists.firstOrNull { it.isDefault } ?: TaskListEntity(id = 1L, name = "My Tasks", isDefault = true)

        val filtered = tasks.filter { task ->
            if (task.isDeleted) return@filter false
            if (selectedListIdFilter != null && task.listId != selectedListIdFilter) return@filter false
            if (priorityOnly && !task.isPriority) return@filter false
            if (pendingOnly && task.isCompleted) return@filter false
            if (query.isNotEmpty() && !task.title.lowercase().contains(query) && !task.notes.lowercase().contains(query)) {
                return@filter false
            }
            true
        }

        val todayEpoch = today.toEpochDay()
        val overdueDays = filtered
            .mapNotNull { it.dueEpochDay }
            .filter { it < todayEpoch }
            .distinct()
            .sortedDescending()
            .filter { epoch ->
                filtered.any { it.dueEpochDay == epoch && !it.isCompleted }
            }
            .map { LocalDate.ofEpochDay(it) }

        val futureDays = List(upcomingDays + 1) { offset -> today.plusDays(offset.toLong()) }
        val orderedDates = (overdueDays + futureDays).distinct()

        return orderedDates.map { date ->
            val epoch = date.toEpochDay()
            val dayTasks = filtered.filter { it.dueEpochDay == epoch }
            val activeTasks = dayTasks.filter { !it.isCompleted }
            val completedTasks = dayTasks.filter { it.isCompleted }

            val grouped = activeTasks
                .groupBy { task -> listsById[task.listId] ?: fallbackList }
                .entries
                .sortedBy { it.key.sortOrder }
                .map { (list, items) ->
                    TaskListGroup(
                        list = list,
                        tasks = items.sortedWith(
                            compareByDescending<TaskEntity> { it.isPriority }
                                .thenBy { it.dueMinutes ?: 1440 }
                                .thenBy { it.id }
                        )
                    )
                }

            TaskTimelineDaySection(
                date = date,
                isToday = date == today,
                isOverdue = epoch < todayEpoch,
                completedCount = completedTasks.size,
                totalCount = dayTasks.size,
                listGroups = grouped,
                completedTasks = completedTasks.sortedByDescending { it.completedAtMillis ?: it.updatedAtMillis }
            )
        }
    }

    fun buildAllTasksBuckets(
        tasks: List<TaskEntity>,
        today: LocalDate,
        selectedListIdFilter: Long? = null,
        priorityOnly: Boolean = false,
        searchQuery: String = ""
    ): AllTasksBuckets {
        val query = searchQuery.trim().lowercase()
        val todayEpoch = today.toEpochDay()
        val filtered = tasks.filter { task ->
            if (task.isDeleted) return@filter false
            if (selectedListIdFilter != null && task.listId != selectedListIdFilter) return@filter false
            if (priorityOnly && !task.isPriority) return@filter false
            if (query.isNotEmpty() && !task.title.lowercase().contains(query) && !task.notes.lowercase().contains(query)) {
                return@filter false
            }
            true
        }

        val pending = filtered.filter { !it.isCompleted }
        val completed = filtered.filter { it.isCompleted }
            .sortedByDescending { it.completedAtMillis ?: it.updatedAtMillis }

        val todayItems = pending
            .filter { it.dueEpochDay != null && it.dueEpochDay <= todayEpoch }
            .sortedWith(
                compareBy<TaskEntity> { it.dueEpochDay ?: todayEpoch }
                    .thenByDescending { it.isPriority }
                    .thenBy { it.dueMinutes ?: 1440 }
            )

        val upcomingItems = pending
            .filter { it.dueEpochDay != null && it.dueEpochDay > todayEpoch }
            .sortedWith(
                compareBy<TaskEntity> { it.dueEpochDay ?: Long.MAX_VALUE }
                    .thenByDescending { it.isPriority }
                    .thenBy { it.dueMinutes ?: 1440 }
            )

        val anytimeItems = pending
            .filter { it.dueEpochDay == null }
            .sortedWith(compareByDescending<TaskEntity> { it.isPriority }.thenBy { it.id })

        return AllTasksBuckets(
            today = todayItems,
            upcoming = upcomingItems,
            anytime = anytimeItems,
            completed = completed
        )
    }

    fun defaultQuickTaskList(taskLists: List<TaskListEntity>): TaskListEntity =
        taskLists.firstOrNull { it.isDefault } ?: taskLists.firstOrNull()
            ?: TaskListEntity(id = 1L, name = "My Tasks", isDefault = true)
}
