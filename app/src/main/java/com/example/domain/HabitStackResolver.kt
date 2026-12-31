package com.example.domain

import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Pure Kotlin helper for resolving Habit Stacking ("After X -> Do Y") chains,
 * preventing circular references, sanitizing backup links, and choosing the next
 * eligible habit to prompt after a completion.
 */
object HabitStackResolver {

    /**
     * Returns true if setting [habitId].stackedAfterHabitId = [candidateParentId]
     * would introduce a self-loop or circular reference within [habits].
     */
    fun wouldCreateCycle(
        habits: List<HabitEntity>,
        habitId: Long,
        candidateParentId: Long?
    ): Boolean {
        if (candidateParentId == null) return false
        if (habitId > 0L && habitId == candidateParentId) return true
        val byId = habits.associateBy { it.id }
        if (candidateParentId !in byId) return false

        val visited = mutableSetOf<Long>()
        if (habitId > 0L) visited.add(habitId)

        var currentId: Long? = candidateParentId
        while (currentId != null) {
            if (!visited.add(currentId)) return true
            currentId = byId[currentId]?.stackedAfterHabitId
        }
        return false
    }

    /**
     * Returns active habits that can safely be selected as the parent ("After X")
     * for [editingHabitId] without creating a cycle.
     */
    fun eligibleParentHabits(
        habits: List<HabitEntity>,
        editingHabitId: Long?
    ): List<HabitEntity> {
        val targetId = editingHabitId ?: -1L
        return habits
            .filter { !it.isArchived }
            .filter { it.id != targetId }
            .filter { candidate -> !wouldCreateCycle(habits, targetId, candidate.id) }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
    }

    /**
     * Returns the direct parent habit name if it exists and is active.
     */
    fun parentNameFor(
        habit: HabitEntity,
        habitsById: Map<Long, HabitEntity>
    ): String? {
        val parentId = habit.stackedAfterHabitId ?: return null
        val parent = habitsById[parentId] ?: return null
        return if (parent.isArchived) null else parent.name
    }

    /**
     * Returns the full ordered habit chain containing [habitId], starting at the root
     * habit and following downstream stacked children deterministically by `(sortOrder, id)`.
     * Only active habits are included unless [includeArchived] is true.
     */
    fun getFullChain(
        habitId: Long,
        habits: List<HabitEntity>,
        includeArchived: Boolean = false
    ): List<HabitEntity> {
        val pool = if (includeArchived) habits else habits.filter { !it.isArchived }
        val byId = pool.associateBy { it.id }
        val target = byId[habitId] ?: return emptyList()

        // Walk upward to root with cycle guard.
        val upVisited = mutableSetOf<Long>()
        var root = target
        while (true) {
            if (!upVisited.add(root.id)) break
            val parentId = root.stackedAfterHabitId ?: break
            val parent = byId[parentId] ?: break
            root = parent
        }

        // Build adjacency list parentId -> sorted children.
        val childrenByParent = pool
            .filter { it.stackedAfterHabitId != null && it.stackedAfterHabitId in byId }
            .groupBy { it.stackedAfterHabitId!! }
            .mapValues { (_, list) -> list.sortedWith(compareBy({ it.sortOrder }, { it.id })) }

        // Traverse deterministically from root in DFS order so linear stacks read 1 -> 2 -> 3.
        val result = mutableListOf<HabitEntity>()
        val visited = mutableSetOf<Long>()
        fun visit(node: HabitEntity) {
            if (!visited.add(node.id)) return
            result.add(node)
            childrenByParent[node.id].orEmpty().forEach(::visit)
        }
        visit(root)
        return result
    }

    /**
     * Finds the next eligible habit stacked after [completedHabitId] to prompt today.
     * Automatically skips habits that are:
     * - archived
     * - paused or in Vacation Mode
     * - not scheduled today (rest day) or period quota already met
     * - already satisfied/completed today (including binary Quit habits that are already clean)
     */
    fun resolveNextDueHabitInChain(
        completedHabitId: Long,
        habits: List<HabitEntity>,
        logsByHabitId: Map<Long, List<HabitLogEntity>>,
        today: LocalDate,
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        globalVacationEnabled: Boolean = false,
        globalVacationSinceEpochDay: Long? = null
    ): HabitEntity? {
        val byId = habits.associateBy { it.id }
        if (completedHabitId !in byId) return null

        val childrenByParent = habits
            .filter { it.stackedAfterHabitId != null && it.stackedAfterHabitId in byId }
            .groupBy { it.stackedAfterHabitId!! }
            .mapValues { (_, list) -> list.sortedWith(compareBy({ it.sortOrder }, { it.id })) }

        val visited = mutableSetOf(completedHabitId)
        val queue = ArrayDeque<Long>()
        childrenByParent[completedHabitId].orEmpty().forEach { child ->
            if (visited.add(child.id)) queue.addLast(child.id)
        }

        val todayEpoch = today.toEpochDay()
        while (queue.isNotEmpty()) {
            val candidateId = queue.removeFirst()
            val candidate = byId[candidateId] ?: continue

            val logs = logsByHabitId[candidateId].orEmpty()
            val logsMap = StreakCalculator.logEntitiesByEpochDay(logs)
            val todayLog = logsMap[todayEpoch]

            val eligible = !candidate.isArchived &&
                !candidate.isQuitHabit &&
                !candidate.isPausedOn(today, globalVacationEnabled, globalVacationSinceEpochDay) &&
                StreakCalculator.isDueToday(
                    habit = candidate,
                    logsByDay = logsMap,
                    today = today,
                    weekStartDay = weekStartDay,
                    globalVacationEnabled = globalVacationEnabled,
                    globalVacationSinceEpochDay = globalVacationSinceEpochDay
                ) &&
                !StreakCalculator.isSatisfiedOnDate(candidate, today, todayLog, today)

            if (eligible) return candidate

            // Skip and advance cleanly to the next habit in the chain.
            childrenByParent[candidateId].orEmpty().forEach { child ->
                if (visited.add(child.id)) queue.addLast(child.id)
            }
        }
        return null
    }

    /**
     * Breaks any dangling references, self-loops, or cycles (e.g., after importing external JSON).
     */
    fun sanitizeStackLinks(habits: List<HabitEntity>): List<HabitEntity> {
        val byId = habits.associateBy { it.id }
        val result = habits.map { it }.toMutableList()
        val workingById = result.associateBy { it.id }.toMutableMap()

        for (i in result.indices) {
            val h = result[i]
            val parentId = h.stackedAfterHabitId ?: continue
            val parent = byId[parentId]
            if (parent == null || parentId == h.id || parent.isArchived || h.isArchived) {
                val cleared = h.copy(stackedAfterHabitId = null)
                result[i] = cleared
                workingById[cleared.id] = cleared
                continue
            }
            // Check cycle against already-kept links
            val visited = mutableSetOf(h.id)
            var cursor: Long? = parentId
            var hasCycle = false
            while (cursor != null) {
                if (!visited.add(cursor)) {
                    hasCycle = true
                    break
                }
                cursor = workingById[cursor]?.stackedAfterHabitId
            }
            if (hasCycle) {
                val cleared = h.copy(stackedAfterHabitId = null)
                result[i] = cleared
                workingById[cleared.id] = cleared
            }
        }
        return result
    }

    /**
     * Formats a preview string like "Drink Water → Stretch → Read 20 Pages".
     */
    fun formatChainPreview(chain: List<HabitEntity>): String =
        chain.joinToString(" → ") { it.name }

    /**
     * Previews what the chain would look like if [candidateName] were stacked after [parentId].
     */
    fun previewStackLabel(
        habits: List<HabitEntity>,
        parentId: Long?,
        editingHabitId: Long?,
        candidateName: String
    ): String? {
        if (parentId == null) return null
        val activeById = habits.filter { !it.isArchived }.associateBy { it.id }
        if (parentId !in activeById) return null
        val displayName = candidateName.trim().ifBlank { "This habit" }
        val upstream = getFullChain(parentId, habits)
            .filter { it.id != editingHabitId }
        val idx = upstream.indexOfFirst { it.id == parentId }
        if (idx < 0) return null
        val prefix = upstream.subList(0, idx + 1).map { it.name }
        val downstream = if (editingHabitId != null && editingHabitId > 0L) {
            val currentChain = getFullChain(editingHabitId, habits)
            val selfIdx = currentChain.indexOfFirst { it.id == editingHabitId }
            if (selfIdx >= 0 && selfIdx + 1 < currentChain.size) {
                currentChain.subList(selfIdx + 1, currentChain.size).map { it.name }
            } else emptyList()
        } else emptyList()
        return (prefix + displayName + downstream).joinToString(" → ")
    }
}
