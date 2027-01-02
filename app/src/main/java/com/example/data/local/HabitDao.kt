package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class HabitWithLogs(
    @Embedded val habit: HabitEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "habitId"
    )
    val logs: List<HabitLogEntity>
)

@Dao
interface HabitDao {
    @Transaction
    @Query("SELECT * FROM habits ORDER BY isArchived ASC, sortOrder ASC, id ASC")
    fun observeHabitsWithLogs(): Flow<List<HabitWithLogs>>

    @Transaction
    @Query("SELECT * FROM habits WHERE id = :habitId")
    fun observeHabitWithLogs(habitId: Long): Flow<HabitWithLogs?>

    @Query("SELECT * FROM habits ORDER BY isArchived ASC, sortOrder ASC, id ASC")
    suspend fun getAllHabits(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :habitId")
    suspend fun getHabitById(habitId: Long): HabitEntity?

    @Transaction
    @Query("SELECT * FROM habits WHERE id = :habitId")
    suspend fun getHabitWithLogs(habitId: Long): HabitWithLogs?

    @Query("SELECT * FROM habit_logs")
    suspend fun getAllLogs(): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId")
    suspend fun getLogsForHabit(habitId: Long): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun getLogForDay(habitId: Long, epochDay: Long): HabitLogEntity?

    @Query("SELECT COUNT(*) FROM habits")
    suspend fun getHabitCount(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM habits")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabits(habits: List<HabitEntity>): List<Long>

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("UPDATE habits SET sortOrder = :sortOrder WHERE id = :habitId")
    suspend fun updateHabitSortOrder(habitId: Long, sortOrder: Int)

    @Transaction
    suspend fun reorderHabits(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id ->
            updateHabitSortOrder(id, index)
        }
    }

    @Query("UPDATE habits SET timeOfDay = :timeOfDay WHERE id = :habitId")
    suspend fun updateHabitTimeOfDay(habitId: Long, timeOfDay: String)

    @Query("UPDATE habits SET highestRewardedMilestone = :milestone WHERE id = :habitId AND highestRewardedMilestone < :milestone")
    suspend fun updateHighestRewardedMilestone(habitId: Long, milestone: Int): Int

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteHabitById(habitId: Long)

    @Query("UPDATE habits SET isArchived = :archived WHERE id = :habitId")
    suspend fun setArchived(habitId: Long, archived: Boolean)

    @Query("UPDATE habits SET isHidden = :hidden WHERE id = :habitId")
    suspend fun setHabitHidden(habitId: Long, hidden: Boolean)

    @Query("UPDATE tasks SET isHidden = :hidden, updatedAtMillis = :updatedAt WHERE id = :taskId")
    suspend fun setTaskHidden(taskId: Long, hidden: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE habits SET stackedAfterHabitId = :newParentId WHERE stackedAfterHabitId = :oldParentId")
    suspend fun relinkStackedChildren(oldParentId: Long, newParentId: Long?)

    @Query("UPDATE habits SET stackedAfterHabitId = NULL WHERE id = :habitId")
    suspend fun clearStackedParent(habitId: Long)

    @Transaction
    suspend fun archiveHabitAndRelink(habitId: Long, archived: Boolean) {
        if (archived) {
            val target = getHabitById(habitId)
            relinkStackedChildren(habitId, target?.stackedAfterHabitId)
            clearStackedParent(habitId)
        }
        setArchived(habitId, archived)
    }

    @Transaction
    suspend fun deleteHabitAndRelink(habitId: Long) {
        val target = getHabitById(habitId)
        relinkStackedChildren(habitId, target?.stackedAfterHabitId)
        deleteHabitById(habitId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: HabitLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogs(logs: List<HabitLogEntity>)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun deleteLog(habitId: Long, epochDay: Long)

    @Query("DELETE FROM habit_logs")
    suspend fun deleteAllLogs()

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()

    // Revive Coin Ledger
    @Query("SELECT * FROM revive_coin_transactions ORDER BY timestampMillis DESC, id DESC")
    fun observeCoinTransactions(): Flow<List<ReviveCoinTransactionEntity>>

    @Query("SELECT * FROM revive_coin_transactions ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAllCoinTransactions(): List<ReviveCoinTransactionEntity>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM revive_coin_transactions")
    fun observeCoinBalance(): Flow<Int>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM revive_coin_transactions")
    suspend fun getCoinBalance(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoinTransaction(tx: ReviveCoinTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoinTransactions(txs: List<ReviveCoinTransactionEntity>)

    @Query("DELETE FROM revive_coin_transactions")
    suspend fun deleteAllCoinTransactions()

    @Transaction
    suspend fun reviveMissedDays(
        habitId: Long,
        habitName: String,
        missedEpochDays: List<Long>,
        previousStreak: Int,
        todayEpochDay: Long
    ): Boolean {
        if (missedEpochDays.isEmpty()) return false
        val balance = getCoinBalance()
        if (balance < 1) return false

        val revivedLogs = missedEpochDays.map { epochDay ->
            val existingNote = getLogForDay(habitId, epochDay)?.note
            HabitLogEntity(
                habitId = habitId,
                epochDay = epochDay,
                count = 1,
                isRevived = true,
                note = existingNote
            )
        }
        upsertLogs(revivedLogs)

        val missedLabel = if (missedEpochDays.size == 1) "1 missed day" else "${missedEpochDays.size} missed days"
        insertCoinTransaction(
            ReviveCoinTransactionEntity(
                habitId = habitId,
                habitName = habitName,
                delta = -1,
                milestoneOrStreakDays = previousStreak,
                epochDay = todayEpochDay,
                timestampMillis = System.currentTimeMillis(),
                note = "Revived $previousStreak-day streak ($missedLabel)"
            )
        )
        return true
    }

    // Exceptions (scheduled holidays, trips, safari, custom, and sick days)
    @Query("SELECT * FROM habit_exceptions ORDER BY startEpochDay DESC, createdAtMillis DESC, id DESC")
    fun observeAllExceptions(): Flow<List<HabitExceptionEntity>>

    @Query("SELECT * FROM habit_exceptions ORDER BY startEpochDay DESC, createdAtMillis DESC, id DESC")
    suspend fun getAllExceptions(): List<HabitExceptionEntity>

    @Query("SELECT * FROM habit_exceptions WHERE id = :id")
    suspend fun getExceptionById(id: Long): HabitExceptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertException(exception: HabitExceptionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExceptions(exceptions: List<HabitExceptionEntity>)

    @Update
    suspend fun updateException(exception: HabitExceptionEntity)

    @Query("DELETE FROM habit_exceptions WHERE id = :id")
    suspend fun deleteExceptionById(id: Long)

    @Query("DELETE FROM habit_exceptions")
    suspend fun deleteAllExceptions()

    // Task Lists
    @Query("SELECT * FROM task_lists ORDER BY sortOrder ASC, id ASC")
    fun observeAllTaskLists(): Flow<List<TaskListEntity>>

    @Query("SELECT * FROM task_lists ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllTaskLists(): List<TaskListEntity>

    @Query("SELECT * FROM task_lists WHERE externalListId = :externalId LIMIT 1")
    suspend fun getTaskListByExternalId(externalId: String): TaskListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskList(list: TaskListEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskLists(lists: List<TaskListEntity>)

    @Update
    suspend fun updateTaskList(list: TaskListEntity)

    @Query("DELETE FROM task_lists WHERE id = :id")
    suspend fun deleteTaskListById(id: Long)

    @Query("UPDATE tasks SET listId = :targetListId, updatedAtMillis = :updatedAt WHERE listId = :sourceListId")
    suspend fun moveTasksToList(
        sourceListId: Long,
        targetListId: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM task_lists")
    suspend fun deleteAllTaskLists()

    // Tasks
    @Query("SELECT * FROM tasks WHERE isDeleted = 0 ORDER BY isCompleted ASC, COALESCE(dueEpochDay, 9999999) ASC, COALESCE(dueMinutes, 1440) ASC, isPriority DESC, id ASC")
    fun observeActiveTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY id ASC")
    suspend fun getAllTasksIncludingDeleted(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE externalTaskId = :externalId LIMIT 1")
    suspend fun getTaskByExternalId(externalId: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE repeatSeriesId = :seriesId AND isDeleted = 0 AND isCompleted = 0 ORDER BY id DESC")
    suspend fun getUncompletedTasksInSeries(seriesId: Long): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("UPDATE tasks SET isDeleted = 1, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun softDeleteTask(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks WHERE repeatSeriesId = :seriesId AND id != :excludeTaskId AND isCompleted = 0 AND repeatOccurrenceCount = :targetOccurrenceCount")
    suspend fun deleteSpawnedSeriesTasks(seriesId: Long, excludeTaskId: Long, targetOccurrenceCount: Int): Int

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Transaction
    suspend fun replaceAllData(
        habits: List<HabitEntity>,
        logs: List<HabitLogEntity>,
        transactions: List<ReviveCoinTransactionEntity> = emptyList(),
        exceptions: List<HabitExceptionEntity> = emptyList(),
        taskLists: List<TaskListEntity>? = null,
        tasks: List<TaskEntity>? = null
    ) {
        deleteAllLogs()
        deleteAllHabits()
        deleteAllCoinTransactions()
        deleteAllExceptions()
        if (habits.isNotEmpty()) insertHabits(habits)
        if (logs.isNotEmpty()) upsertLogs(logs)
        if (transactions.isNotEmpty()) insertCoinTransactions(transactions)
        if (exceptions.isNotEmpty()) insertExceptions(exceptions)
        if (taskLists != null) {
            deleteAllTaskLists()
            if (taskLists.isNotEmpty()) insertTaskLists(taskLists)
        }
        if (tasks != null) {
            deleteAllTasks()
            if (tasks.isNotEmpty()) insertTasks(tasks)
        }
    }

    @Transaction
    suspend fun clearAllData() {
        deleteAllLogs()
        deleteAllHabits()
        deleteAllCoinTransactions()
        deleteAllExceptions()
        deleteAllTasks()
        deleteAllTaskLists()
    }
}
