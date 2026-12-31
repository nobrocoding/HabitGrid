package com.example.data.local

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

object SampleDataSeeder {

    const val SAMPLE_READ_NAME = "Read 20 Pages"
    const val SAMPLE_WORKOUT_NAME = "Workout"
    const val SAMPLE_WATER_NAME = "Drink Water"

    val SAMPLE_NAMES: Set<String> = setOf(
        SAMPLE_READ_NAME,
        SAMPLE_WORKOUT_NAME,
        SAMPLE_WATER_NAME
    )

    suspend fun seedIfFirstLaunch(
        dao: HabitDao,
        prefs: PreferencesRepository,
        today: LocalDate = LocalDate.now()
    ) {
        if (prefs.hasSeededInitialData()) return
        if (dao.getHabitCount() == 0) {
            seedSampleHabits(dao, today)
        }
        prefs.markInitialDataSeeded()
    }

    suspend fun seedSampleHabits(
        dao: HabitDao,
        today: LocalDate = LocalDate.now()
    ) {
        val startDay = today.minusDays(59).toEpochDay()
        val random = Random(42026)
        val zone = ZoneId.systemDefault()

        fun sampleTimeMillis(date: LocalDate, hour: Int, minuteJitter: Int): Long {
            val minute = (minuteJitter.coerceIn(0, 59))
            return date.atTime(LocalTime.of(hour.coerceIn(0, 23), minute))
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        }

        val readId = dao.insertHabit(
            HabitEntity(
                name = SAMPLE_READ_NAME,
                description = "Quiet evening reading before bed",
                iconKey = "menu_book",
                colorArgb = 0xFF3E8E63L, // Sage Emerald
                trackingType = TrackingType.COUNTABLE,
                dailyTarget = 20,
                unit = "pages",
                sortOrder = 0,
                createdAtEpochDay = startDay,
                scheduledHour = 21,
                scheduledMinute = 0,
                scheduledDaysMask = HabitEntity.ALL_DAYS_MASK,
                reminderEnabled = false
            )
        )

        val workoutId = dao.insertHabit(
            HabitEntity(
                name = SAMPLE_WORKOUT_NAME,
                description = "Strength, run, or mobility session",
                iconKey = "fitness_center",
                colorArgb = 0xFFD96B43L, // Terracotta Coral
                trackingType = TrackingType.BINARY,
                dailyTarget = 1,
                unit = "",
                sortOrder = 1,
                createdAtEpochDay = startDay,
                scheduledHour = 18,
                scheduledMinute = 30,
                scheduledDaysMask = 0b0110111, // Mon, Tue, Wed, Fri, Sat
                reminderEnabled = false
            )
        )

        val waterId = dao.insertHabit(
            HabitEntity(
                name = SAMPLE_WATER_NAME,
                description = "Stay hydrated throughout the day",
                iconKey = "water_drop",
                colorArgb = 0xFF2B7BB9L, // Ocean Blue
                trackingType = TrackingType.COUNTABLE,
                dailyTarget = 8,
                unit = "glasses",
                sortOrder = 2,
                createdAtEpochDay = startDay,
                scheduledHour = 9,
                scheduledMinute = 0,
                scheduledDaysMask = HabitEntity.ALL_DAYS_MASK,
                reminderEnabled = false
            )
        )

        val logs = mutableListOf<HabitLogEntity>()
        for (daysAgo in 59 downTo 1) {
            val date = today.minusDays(daysAgo.toLong())
            val epochDay = date.toEpochDay()
            val dow = date.dayOfWeek.value // 1 Mon .. 7 Sun

            // Reading: strong consistency with a recent 12-day streak (~9:15 PM)
            val readCount = when {
                daysAgo <= 12 -> 20 + random.nextInt(0, 12)
                random.nextFloat() < 0.72f -> 20 + random.nextInt(0, 10)
                random.nextFloat() < 0.55f -> random.nextInt(5, 19)
                else -> 0
            }
            if (readCount > 0) {
                logs.add(
                    HabitLogEntity(
                        habitId = readId,
                        epochDay = epochDay,
                        count = readCount,
                        completedAtEpochMillis = sampleTimeMillis(date, 21, random.nextInt(5, 45))
                    )
                )
            }

            // Workout: frequent Mon/Wed/Fri/Sat pattern + current 4-day streak (~6:40 PM)
            val workoutDone = when {
                daysAgo <= 4 -> true
                dow in listOf(1, 3, 5, 6) -> random.nextFloat() < 0.85f
                else -> random.nextFloat() < 0.28f
            }
            if (workoutDone) {
                logs.add(
                    HabitLogEntity(
                        habitId = workoutId,
                        epochDay = epochDay,
                        count = 1,
                        completedAtEpochMillis = sampleTimeMillis(date, 18, random.nextInt(25, 58))
                    )
                )
            }

            // Water: high daily completion with varied partial levels (~2:20 PM)
            val waterCount = when {
                daysAgo <= 7 -> 8 + random.nextInt(0, 2)
                random.nextFloat() < 0.65f -> 8 + random.nextInt(0, 3)
                random.nextFloat() < 0.80f -> random.nextInt(3, 8)
                else -> 0
            }
            if (waterCount > 0) {
                logs.add(
                    HabitLogEntity(
                        habitId = waterId,
                        epochDay = epochDay,
                        count = waterCount,
                        completedAtEpochMillis = sampleTimeMillis(date, 14, random.nextInt(0, 50))
                    )
                )
            }
        }

        // Today starts with realistic partial progress so the user can try check-ins right away
        val todayEpoch = today.toEpochDay()
        logs.add(
            HabitLogEntity(
                habitId = readId,
                epochDay = todayEpoch,
                count = 12,
                completedAtEpochMillis = sampleTimeMillis(today, 20, 45)
            )
        )
        logs.add(
            HabitLogEntity(
                habitId = waterId,
                epochDay = todayEpoch,
                count = 5,
                completedAtEpochMillis = sampleTimeMillis(today, 11, 15)
            )
        )

        dao.upsertLogs(logs)
    }
}
