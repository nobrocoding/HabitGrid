package com.example.domain

import com.example.data.local.TaskEntity
import com.example.data.local.TaskListEntity
import com.example.data.local.formatTaskMinutes
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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

data class TaskGroupSection(
    val list: TaskListEntity,
    val tasks: List<TaskEntity>,
    val completedCount: Int,
    val totalCount: Int
)

object PlanAndTasksDomain {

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
        formatTaskMinutes(minutesFromMidnight)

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
            if (query.isNotEmpty() && !matchesSearch(task, query)) {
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
            if (query.isNotEmpty() && !matchesSearch(task, query)) {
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

    fun buildTaskGroupSections(
        tasks: List<TaskEntity>,
        taskLists: List<TaskListEntity>,
        priorityOnly: Boolean = false,
        searchQuery: String = ""
    ): List<TaskGroupSection> {
        val query = searchQuery.trim().lowercase()
        val effectiveLists = taskLists.ifEmpty {
            listOf(TaskListEntity(id = 1L, name = "My Tasks", isDefault = true))
        }.sortedWith(compareBy<TaskListEntity> { it.sortOrder }.thenBy { it.id })
        val fallbackListId = effectiveLists.firstOrNull { it.isDefault }?.id ?: effectiveLists.first().id

        val filtered = tasks.filter { task ->
            if (task.isDeleted) return@filter false
            if (priorityOnly && !task.isPriority) return@filter false
            if (query.isNotEmpty() && !matchesSearch(task, query)) return@filter false
            true
        }

        val tasksByList = filtered.groupBy { task ->
            if (effectiveLists.any { it.id == task.listId }) task.listId else fallbackListId
        }

        return effectiveLists.map { list ->
            val items = (tasksByList[list.id] ?: emptyList()).sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.isPriority }
                    .thenBy { it.dueEpochDay ?: Long.MAX_VALUE }
                    .thenBy { it.dueMinutes ?: 1440 }
                    .thenBy { it.id }
            )
            TaskGroupSection(
                list = list,
                tasks = items,
                completedCount = items.count { it.isCompleted },
                totalCount = items.size
            )
        }
    }

    private fun matchesSearch(task: TaskEntity, lowerQuery: String): Boolean {
        if (task.title.lowercase().contains(lowerQuery)) return true
        if (task.notes.lowercase().contains(lowerQuery)) return true
        return task.parsedSubtasks().any { it.title.lowercase().contains(lowerQuery) }
    }

    fun defaultQuickTaskList(taskLists: List<TaskListEntity>): TaskListEntity =
        taskLists.firstOrNull { it.isDefault } ?: taskLists.firstOrNull()
            ?: TaskListEntity(id = 1L, name = "My Tasks", isDefault = true)
}
