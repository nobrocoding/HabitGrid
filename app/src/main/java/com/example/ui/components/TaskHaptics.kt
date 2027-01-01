package com.example.ui.components

import android.content.Context
import android.view.View
import com.example.haptics.HapticsEngine

/**
 * Compatibility facade delegating task completion & undo haptics to the centralized [HapticsEngine].
 * Does not affect Alarms or Streak Expiry alerts.
 */
object TaskHaptics {

    fun playTaskCompleteRumble(context: Context, view: View, appHapticsEnabled: Boolean) {
        val settings = HapticsEngine.getCurrentSettings().let {
            if (it.enabled == appHapticsEnabled) it else it.copy(enabled = appHapticsEnabled)
        }
        HapticsEngine.playTaskComplete(context, view, settings)
    }

    fun playTaskUndoPulse(context: Context, view: View, appHapticsEnabled: Boolean) {
        val settings = HapticsEngine.getCurrentSettings().let {
            if (it.enabled == appHapticsEnabled) it else it.copy(enabled = appHapticsEnabled)
        }
        HapticsEngine.playTaskUndo(context, view, settings)
    }
}
