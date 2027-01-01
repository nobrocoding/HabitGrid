package com.example.widget

import androidx.glance.appwidget.GlanceAppWidget

class HabitWidgetReceiver : BaseHabitGridWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HabitFocusWidget()
}
