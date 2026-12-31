package com.example.navigation

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import com.example.MainActivity
import com.example.R

/**
 * Keeps Android OS entry points (Share Sheet alias and dynamic launcher shortcuts)
 * synchronized with user preferences in Settings -> Features.
 */
object AppIntegrationManager {

    private const val SHARE_ALIAS_NAME = "com.example.ShareToTaskAlias"
    private const val SHORTCUT_NEW_TASK = "dyn_new_task"
    private const val SHORTCUT_NEW_HABIT = "dyn_new_habit"
    private const val SHORTCUT_STATS = "dyn_stats"

    fun sync(
        context: Context,
        tasksEnabled: Boolean,
        assistantEnabled: Boolean
    ) {
        val appCtx = context.applicationContext
        syncShareSheetAlias(appCtx, enabled = tasksEnabled && assistantEnabled)
        syncDynamicShortcuts(appCtx, tasksEnabled = tasksEnabled, assistantEnabled = assistantEnabled)
    }

    private fun syncShareSheetAlias(context: Context, enabled: Boolean) {
        runCatching {
            val pm = context.packageManager
            val component = ComponentName(context, SHARE_ALIAS_NAME)
            val desired = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (pm.getComponentEnabledSetting(component) != desired) {
                pm.setComponentEnabledSetting(
                    component,
                    desired,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    private fun syncDynamicShortcuts(
        context: Context,
        tasksEnabled: Boolean,
        assistantEnabled: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        runCatching {
            val shortcutManager = context.getSystemService(ShortcutManager::class.java) ?: return
            if (!assistantEnabled) {
                shortcutManager.removeAllDynamicShortcuts()
                return
            }

            val shortcuts = buildList {
                if (tasksEnabled) {
                    add(
                        buildShortcut(
                            context = context,
                            id = SHORTCUT_NEW_TASK,
                            shortLabel = context.getString(R.string.shortcut_new_task_short),
                            longLabel = context.getString(R.string.shortcut_new_task_long),
                            uri = "habitgrid://tasks/add"
                        )
                    )
                }
                add(
                    buildShortcut(
                        context = context,
                        id = SHORTCUT_NEW_HABIT,
                        shortLabel = context.getString(R.string.shortcut_new_habit_short),
                        longLabel = context.getString(R.string.shortcut_new_habit_long),
                        uri = "habitgrid://habits/new"
                    )
                )
                add(
                    buildShortcut(
                        context = context,
                        id = SHORTCUT_STATS,
                        shortLabel = context.getString(R.string.shortcut_stats_short),
                        longLabel = context.getString(R.string.shortcut_stats_long),
                        uri = "habitgrid://stats"
                    )
                )
            }
            shortcutManager.dynamicShortcuts = shortcuts
        }
    }

    private fun buildShortcut(
        context: Context,
        id: String,
        shortLabel: String,
        longLabel: String,
        uri: String
    ): ShortcutInfo {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, MainActivity::class.java)
        return ShortcutInfo.Builder(context, id)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
    }
}
