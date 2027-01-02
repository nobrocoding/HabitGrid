package com.example.di

import android.content.Context
import com.example.data.HabitRepository
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.tile.HabitQuickTileService
import com.example.widget.WidgetRefreshHelper

class AppContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(
        context = appContext,
        onWidgetPrefsMutated = {
            WidgetRefreshHelper.refreshAllWidgets(appContext)
            HabitQuickTileService.requestRefresh(appContext)
        }
    )
    val habitRepository: HabitRepository = HabitRepository(
        dao = database.habitDao(),
        preferencesRepository = preferencesRepository,
        onDataMutated = {
            WidgetRefreshHelper.refreshAllWidgets(appContext)
            HabitQuickTileService.requestRefresh(appContext)
            runCatching {
                val style = com.example.notifications.AlertDeliveryStyle.fromName(
                    preferencesRepository.getPreferences().taskReminderStyleName
                )
                com.example.notifications.TaskReminderScheduler.syncAllTasks(
                    appContext,
                    database.habitDao().getAllTasksIncludingDeleted(),
                    globalStyle = style
                )
            }
        }
    )

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun get(context: Context): AppContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppContainer(context).also { INSTANCE = it }
            }
        }
    }
}
