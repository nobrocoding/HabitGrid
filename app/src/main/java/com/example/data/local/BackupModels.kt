package com.example.data.local

import kotlinx.serialization.Serializable

@Serializable
data class HabitBackupPayload(
    val version: Int = 11,
    val exportedAtIso: String,
    val habits: List<BackupHabit> = emptyList(),
    val logs: List<BackupLog> = emptyList(),
    val coinTransactions: List<BackupCoinTransaction> = emptyList(),
    val exceptions: List<BackupException> = emptyList(),
    val taskLists: List<BackupTaskList> = emptyList(),
    val tasks: List<BackupTask> = emptyList(),
    val preferences: BackupPreferences? = null,
    /** Never populated unless the user explicitly opts in during export. OAuth tokens are never exported. */
    val exportedGeminiApiKey: String? = null
)

@Serializable
data class BackupPreferences(
    val themeMode: String? = null,
    val seedPaletteKey: String? = null,
    val highContrastEnabled: Boolean? = null,
    val weekStartDay: String? = null,
    val gridDensity: String? = null,
    val celebrationSoundEnabled: Boolean? = null,
    val confettiEnabled: Boolean? = null,
    val hapticsEnabled: Boolean? = null,
    val vacationModeEnabled: Boolean? = null,
    val aiSelectedModelId: String? = null,
    val customUnits: List<String> = emptyList(),
    val quickSettingsTileHabitIds: List<Long> = emptyList(),
    val tasksFeatureEnabled: Boolean? = null,
    val assistantShortcutsEnabled: Boolean? = null,
    val habitReminderStyle: String? = null,
    val expiryAlertStyle: String? = null,
    val expiryLeadMinutes: Int? = null,
    val taskReminderStyle: String? = null,
    val ringAlarmInSilentMode: Boolean? = null,
    val vibrateWithAlarm: Boolean? = null,
    val alarmVisualTheme: String? = null,
    val alarmShowStreak: Boolean? = null,
    val alarmShowReviveCoinProgress: Boolean? = null,
    val alarmShowAmbientGlow: Boolean? = null,
    val alarmRemindLaterMinutes: Int? = null,
    val alarmSnoozeMinutes: Int? = null,
    val groupHabitsByTimeOfDay: Boolean? = null
)

@Serializable
data class BackupHabit(
    val id: Long,
    val name: String,
    val description: String = "",
    val iconKey: String = "check_circle",
    val colorArgb: Long = 0xFF2E7D52L,
    val trackingType: TrackingType = TrackingType.BINARY,
    val dailyTarget: Int = 1,
    val unit: String = "",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtIsoDate: String,
    val highestRewardedMilestone: Int = 0,
    val scheduledHour: Int? = null,
    val scheduledMinute: Int? = null,
    val scheduledDaysMask: Int = HabitEntity.ALL_DAYS_MASK,
    val reminderEnabled: Boolean = false,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val scheduleTargetCount: Int = 3,
    val polarity: HabitPolarity = HabitPolarity.BUILD,
    val isPaused: Boolean = false,
    val pausedSinceIsoDate: String? = null,
    val pauseUntilIsoDate: String? = null,
    val stackedAfterHabitId: Long? = null,
    val quickStep: Double = 1.0,
    val dailyTargetDecimal: Double? = null,
    val isHidden: Boolean = false,
    val reminderStyleOverride: String = "DEFAULT",
    val timeOfDay: String = HabitTimeOfDay.ANYTIME.name,
    val scheduleStartIsoDate: String? = null
)

@Serializable
data class BackupLog(
    val habitId: Long,
    val isoDate: String,
    val count: Int,
    val isRevived: Boolean = false,
    val completedAtEpochMillis: Long? = null,
    val decimalCount: Double? = null,
    val note: String? = null,
    val cleanStatus: Int = 0
)

@Serializable
data class BackupCoinTransaction(
    val id: Long = 0L,
    val habitId: Long? = null,
    val habitName: String,
    val delta: Int,
    val milestoneOrStreakDays: Int,
    val isoDate: String,
    val timestampMillis: Long,
    val note: String
)

@Serializable
data class BackupException(
    val id: Long = 0L,
    val tag: String = ExceptionTag.HOLIDAY.name,
    val customLabel: String = "",
    val startIsoDate: String,
    val endIsoDate: String,
    val appliesToAllActive: Boolean = true,
    val habitIds: List<Long> = emptyList(),
    val createdAtMillis: Long = 0L
)

@Serializable
data class BackupTaskList(
    val id: Long = 0L,
    val name: String,
    val colorArgb: Long = 0xFF2E7D52L,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
data class BackupTask(
    val id: Long = 0L,
    val listId: Long = 1L,
    val title: String,
    val notes: String = "",
    val dueIsoDate: String? = null,
    val dueMinutes: Int? = null,
    val isPriority: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val updatedAtMillis: Long = 0L,
    val isHidden: Boolean = false,
    val reminderStyleOverride: String = "DEFAULT",
    val colorArgb: Long? = null,
    val repeatType: String = TaskRepeatType.NONE.name,
    val repeatInterval: Int = 1,
    val repeatDaysMask: Int = 0,
    val repeatEndIsoDate: String? = null,
    val repeatMaxOccurrences: Int? = null,
    val repeatOccurrenceCount: Int = 0,
    val repeatSeriesId: Long? = null,
    val subtasksJson: String = "[]"
)
