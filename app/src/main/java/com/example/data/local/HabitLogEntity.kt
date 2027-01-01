package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

object QuitCleanStatus {
    const val UNLOGGED = 0
    const val SLIP = 1
    const val PARTIAL = 2
    const val CLEAN = 3

    fun clamp(value: Int): Int = value.coerceIn(UNLOGGED, CLEAN)

    fun label(status: Int): String = when (status) {
        CLEAN -> "Fully Clean"
        PARTIAL -> "Partially Clean"
        SLIP -> "Slip"
        else -> "Unlogged"
    }
}

@Entity(
    tableName = "habit_logs",
    primaryKeys = ["habitId", "epochDay"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["habitId"]), Index(value = ["epochDay"])]
)
data class HabitLogEntity(
    val habitId: Long,
    val epochDay: Long,
    val count: Int,
    val isRevived: Boolean = false,
    val completedAtEpochMillis: Long? = null,
    val decimalCount: Double? = null,
    val note: String? = null,
    val cleanStatus: Int = QuitCleanStatus.UNLOGGED
) {
    fun effectiveCount(): Double = decimalCount ?: count.toDouble()
    fun cleanNote(): String? = note?.trim()?.replace('\n', ' ')?.takeIf { it.isNotEmpty() }
}
