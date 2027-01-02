package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class HabitTypeConverters {
    @TypeConverter
    fun fromTrackingType(value: TrackingType): String = value.name

    @TypeConverter
    fun toTrackingType(value: String): TrackingType =
        TrackingType.entries.firstOrNull { it.name == value } ?: TrackingType.BINARY

    @TypeConverter
    fun fromScheduleType(value: ScheduleType): String = value.name

    @TypeConverter
    fun toScheduleType(value: String): ScheduleType =
        ScheduleType.entries.firstOrNull { it.name == value } ?: ScheduleType.DAILY

    @TypeConverter
    fun fromHabitPolarity(value: HabitPolarity): String = value.name

    @TypeConverter
    fun toHabitPolarity(value: String): HabitPolarity =
        HabitPolarity.entries.firstOrNull { it.name == value } ?: HabitPolarity.BUILD
}

@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class,
        ReviveCoinTransactionEntity::class,
        HabitExceptionEntity::class,
        TaskListEntity::class,
        TaskEntity::class
    ],
    version = 17,
    exportSchema = false
)
@TypeConverters(HabitTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN highestRewardedMilestone INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN isRevived INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS revive_coin_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        habitId INTEGER,
                        habitName TEXT NOT NULL,
                        delta INTEGER NOT NULL,
                        milestoneOrStreakDays INTEGER NOT NULL,
                        epochDay INTEGER NOT NULL,
                        timestampMillis INTEGER NOT NULL,
                        note TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN scheduledHour INTEGER")
                db.execSQL("ALTER TABLE habits ADD COLUMN scheduledMinute INTEGER")
                db.execSQL("ALTER TABLE habits ADD COLUMN scheduledDaysMask INTEGER NOT NULL DEFAULT 127")
                db.execSQL("ALTER TABLE habits ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN completedAtEpochMillis INTEGER")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN scheduleType TEXT NOT NULL DEFAULT 'DAILY'")
                db.execSQL("ALTER TABLE habits ADD COLUMN scheduleTargetCount INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE habits ADD COLUMN polarity TEXT NOT NULL DEFAULT 'BUILD'")
                db.execSQL("ALTER TABLE habits ADD COLUMN isPaused INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN pausedSinceEpochDay INTEGER")
                db.execSQL("ALTER TABLE habits ADD COLUMN pauseUntilEpochDay INTEGER")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN stackedAfterHabitId INTEGER")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habit_exceptions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        tag TEXT NOT NULL DEFAULT 'HOLIDAY',
                        customLabel TEXT NOT NULL DEFAULT '',
                        startEpochDay INTEGER NOT NULL,
                        endEpochDay INTEGER NOT NULL,
                        appliesToAllActive INTEGER NOT NULL DEFAULT 1,
                        habitIdsCsv TEXT NOT NULL DEFAULT '',
                        createdAtMillis INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN quickStep REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE habits ADD COLUMN dailyTargetDecimal REAL")
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN decimalCount REAL")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN note TEXT")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS plan_blocks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        epochDay INTEGER NOT NULL,
                        startMinutes INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL DEFAULT 30,
                        colorArgb INTEGER NOT NULL DEFAULT 4282090230,
                        iconKey TEXT NOT NULL DEFAULT 'schedule',
                        isCompleted INTEGER NOT NULL DEFAULT 0,
                        isWindDown INTEGER NOT NULL DEFAULT 0,
                        sourceHabitId INTEGER,
                        sourceTaskId INTEGER,
                        externalCalendarId TEXT,
                        externalEventId TEXT,
                        isReadOnly INTEGER NOT NULL DEFAULT 0,
                        updatedAtMillis INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS task_lists (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        colorArgb INTEGER NOT NULL DEFAULT 4281236818,
                        externalListId TEXT,
                        isDefault INTEGER NOT NULL DEFAULT 0,
                        isSyncEnabled INTEGER NOT NULL DEFAULT 1,
                        sortOrder INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        listId INTEGER NOT NULL DEFAULT 1,
                        title TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        dueEpochDay INTEGER,
                        dueMinutes INTEGER,
                        isPriority INTEGER NOT NULL DEFAULT 0,
                        isCompleted INTEGER NOT NULL DEFAULT 0,
                        completedAtMillis INTEGER,
                        externalTaskId TEXT,
                        externalListId TEXT,
                        updatedAtMillis INTEGER NOT NULL DEFAULT 0,
                        isDeleted INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT INTO task_lists (id, name, colorArgb, isDefault, isSyncEnabled, sortOrder) VALUES (1, 'My Tasks', 4281236818, 1, 1, 0)"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS plan_blocks")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN reminderStyleOverride TEXT NOT NULL DEFAULT 'DEFAULT'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN reminderStyleOverride TEXT NOT NULL DEFAULT 'DEFAULT'")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN colorArgb INTEGER")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN timeOfDay TEXT NOT NULL DEFAULT 'ANYTIME'")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN scheduleStartEpochDay INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatInterval INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatDaysMask INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatEndEpochDay INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatMaxOccurrences INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatOccurrenceCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatSeriesId INTEGER")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN cleanStatus INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN subtasksJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "habitgrid.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
