package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "revive_coin_transactions")
data class ReviveCoinTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val habitId: Long? = null,
    val habitName: String,
    val delta: Int, // +1 earned, -1 spent
    val milestoneOrStreakDays: Int,
    val epochDay: Long,
    val timestampMillis: Long = System.currentTimeMillis(),
    val note: String
)
