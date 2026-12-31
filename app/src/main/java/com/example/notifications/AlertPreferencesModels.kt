package com.example.notifications

enum class AlertDeliveryStyle(val label: String, val shortLabel: String) {
    NOTIFICATION("Notification", "Notify"),
    ALARM("Call-Style Alarm", "Alarm"),
    OFF("Off", "Off");

    companion object {
        fun fromName(name: String?): AlertDeliveryStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NOTIFICATION
    }
}

enum class ExpiryLeadTime(val minutes: Int, val label: String) {
    MIN_30(30, "30m"),
    HOUR_1(60, "1h"),
    HOUR_2(120, "2h");

    companion object {
        fun fromMinutes(minutes: Int?): ExpiryLeadTime =
            entries.firstOrNull { it.minutes == minutes } ?: HOUR_1
    }
}

enum class ItemReminderOverride(val label: String) {
    DEFAULT("Default"),
    NOTIFICATION("Notify"),
    ALARM("Alarm"),
    MUTED("Muted");

    companion object {
        fun fromName(name: String?): ItemReminderOverride =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEFAULT
    }
}

enum class AlarmVisualTheme(val label: String, val description: String) {
    MINIMAL_CALM("Calm", "Single soft aura & frosted glass"),
    BOLD_URGENT("Bold", "Stronger accent contrast & pulse"),
    PURE_BLACK_OLED("OLED", "Pure black high-contrast dark");

    companion object {
        fun fromName(name: String?): AlarmVisualTheme =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MINIMAL_CALM
    }
}

/**
 * Resolves the effective delivery style for a habit or task combining the global default
 * with its optional per-item override.
 */
fun resolveEffectiveAlertStyle(
    globalDefault: AlertDeliveryStyle,
    overrideName: String?
): AlertDeliveryStyle = when (ItemReminderOverride.fromName(overrideName)) {
    ItemReminderOverride.DEFAULT -> globalDefault
    ItemReminderOverride.NOTIFICATION -> AlertDeliveryStyle.NOTIFICATION
    ItemReminderOverride.ALARM -> AlertDeliveryStyle.ALARM
    ItemReminderOverride.MUTED -> AlertDeliveryStyle.OFF
}
