package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.GeminiModelOption
import com.example.domain.UnitCatalog
import com.example.haptics.HapticAction
import com.example.haptics.HapticProfile
import com.example.haptics.HapticPulseLength
import com.example.haptics.HapticSettings
import com.example.widget.WidgetConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "habitgrid_prefs")

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

/**
 * 3-mode view switcher on the Habits screen:
 * - WEEKLY: 7-day interactive weekly tile row
 * - MONTHLY: Current month calendar heatmap
 * - YEARLY: Full-year 52-week contribution heatmap
 */
enum class GridDensity(
    val label: String,
    val weekCount: Int,
    val tileSizeDp: Int,
    val tileSpacingDp: Float
) {
    WEEKLY("Weekly", weekCount = 1, tileSizeDp = 34, tileSpacingDp = 6f),
    MONTHLY("Monthly", weekCount = 5, tileSizeDp = 16, tileSpacingDp = 4f),
    YEARLY("Yearly", weekCount = 52, tileSizeDp = 11, tileSpacingDp = 2.5f);

    companion object {
        fun fromName(name: String?): GridDensity = when (name) {
            "WEEKLY", "WEEK" -> WEEKLY
            "MONTHLY", "HEATMAP", "TWELVE_WEEK", "COMFORT", "MEASURE" -> MONTHLY
            "YEARLY", "TICK", "COMPACT" -> YEARLY
            else -> MONTHLY
        }
    }
}

/**
 * The 6 curated Compass X Material 3 tonal palettes.
 */
enum class SeedPalette(val key: String, val label: String, val description: String) {
    VERMILION("vermilion", "Vermilion", "Warm red-orange"),
    BOTANICAL("botanical", "Botanical", "Organic sage green"),
    COBALT("cobalt", "Cobalt", "Technical royal blue"),
    TERRACOTTA("terracotta", "Terracotta", "Earthy muted clay"),
    ULTRAVIOLET("ultraviolet", "Ultraviolet", "Modern violet indigo"),
    MONOCHROME("monochrome", "Monochrome", "Minimal neutral");

    companion object {
        fun fromKey(key: String?): SeedPalette = when (key) {
            "vermilion" -> VERMILION
            "botanical", "sage" -> BOTANICAL
            "cobalt", "ocean" -> COBALT
            "terracotta" -> TERRACOTTA
            "ultraviolet", "lavender" -> ULTRAVIOLET
            "monochrome" -> MONOCHROME
            else -> BOTANICAL
        }
    }
}

enum class WeekStartDay(val label: String, val shortLabel: String, val dayOfWeek: DayOfWeek) {
    MONDAY("Monday", "Mon", DayOfWeek.MONDAY),
    SUNDAY("Sunday", "Sun", DayOfWeek.SUNDAY),
    SATURDAY("Saturday", "Sat", DayOfWeek.SATURDAY);

    companion object {
        fun fromName(name: String?): WeekStartDay =
            entries.firstOrNull { it.name == name } ?: MONDAY
    }
}

enum class AppLockTimeout(val label: String, val shortLabel: String, val timeoutMillis: Long) {
    IMMEDIATE("Immediately", "Now", 0L),
    ONE_MINUTE("After 1 min", "1m", 60_000L),
    FIVE_MINUTES("After 5 min", "5m", 300_000L),
    FIFTEEN_MINUTES("After 15 min", "15m", 900_000L);

    companion object {
        fun fromName(name: String?): AppLockTimeout =
            entries.firstOrNull { it.name == name } ?: IMMEDIATE
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val seedPalette: SeedPalette = SeedPalette.BOTANICAL,
    val highContrastEnabled: Boolean = false,
    val gridDensity: GridDensity = GridDensity.MONTHLY,
    val weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    val expiryNotificationsEnabled: Boolean = false,
    val celebrationSoundEnabled: Boolean = true,
    val confettiEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hasSeededInitialData: Boolean = false,
    // Optional Gemini API Insights (local-only by default; key stored encrypted via Android Keystore)
    val aiLocalOnlyMode: Boolean = true,
    val aiHasApiKey: Boolean = false,
    val aiDailyTokenLimit: Int = 10_000,
    val aiMonthlyTokenLimit: Int = 100_000,
    val aiDailyTokensUsed: Int = 0,
    val aiMonthlyTokensUsed: Int = 0,
    val aiLastDailyResetEpochDay: Long = LocalDate.now().toEpochDay(),
    val aiLastMonthlyResetYm: String = YearMonth.now().toString(),
    val aiRpmLimit: Int = 5,
    val aiRecentRequestTimestamps: List<Long> = emptyList(),
    // Per-model billing tier presets, custom overrides & enforcement toggle
    val aiBillingTierName: String = "FREE_TIER",
    val aiEnforceAppLimits: Boolean = true,
    val aiModelOverridesJson: String = "{}",
    val aiModelUsageJson: String = "{}",
    // Smart Free-Tier Model Switching (default OFF, strictly Free-Tier text models only)
    val aiSmartSwitchingEnabled: Boolean = false,
    val aiExcludedSwitchModels: Set<String> = emptySet(),
    val aiLastAutoSwitchedModel: String? = null,
    // Customizable Gemini model picker (persisted alongside encrypted key)
    val aiSelectedModelId: String = "gemini-2.5-flash",
    val aiSelectedModelDisplayName: String = "Gemini 2.5 Flash",
    val aiAvailableModelsCache: List<GeminiModelOption> = emptyList(),
    // Global Vacation Mode pauses all active habits at once
    val vacationModeEnabled: Boolean = false,
    val vacationSinceEpochDay: Long? = null,
    // User-created custom units for countable/measurable habits
    val customUnits: List<String> = emptyList(),
    // First-launch Welcome Tour state
    val hasCompletedWelcomeTour: Boolean = false,
    // Biometric / PIN App Lock (device-local only, zero password storage)
    val appLockEnabled: Boolean = false,
    val appLockTimeout: AppLockTimeout = AppLockTimeout.IMMEDIATE,
    val hideRecentsPreview: Boolean = false,
    // Android Quick Settings Tile (up to 3 pinned habit IDs)
    val quickTileHabitIds: List<Long> = emptyList(),
    val quickTileActiveIndex: Int = 0,
    // Automatic Monthly & Yearly Wrapped prompt seen flags ("YYYY-MM" and "YYYY")
    val seenMonthlyWrappedPrompts: Set<String> = emptySet(),
    val seenYearlyWrappedPrompts: Set<String> = emptySet(),
    // AI Motivation Lines (OFF by default, strictly powered by user's Gemini API key)
    val subtleMotivationEnabled: Boolean = false,
    val cachedDailyMotivationLine: String? = null,
    val cachedDailyMotivationEpochDay: Long? = null,
    val cachedDailyMotivationContext: String? = null,
    val lastMotivationLine: String? = null,
    // Optional built-in feature toggles (Settings -> Features)
    val tasksFeatureEnabled: Boolean = true,
    val assistantShortcutsEnabled: Boolean = true,
    // Hidden Vault unlock method & encrypted salted PBKDF2 PIN hash (never exported in backup)
    val vaultUnlockMethodName: String = "BIOMETRIC",
    val vaultHasCustomPin: Boolean = false,
    val vaultPinLength: Int = 4,
    // Notifications & Alarms customization
    val habitReminderStyleName: String = "ALARM",
    val expiryAlertStyleName: String = "NOTIFICATION",
    val expiryLeadMinutes: Int = 60,
    val taskReminderStyleName: String = "NOTIFICATION",
    val ringAlarmInSilentMode: Boolean = false,
    val vibrateWithAlarm: Boolean = true,
    val alarmVisualThemeName: String = "MINIMAL_CALM",
    val alarmShowStreak: Boolean = true,
    val alarmShowReviveCoinProgress: Boolean = true,
    val alarmShowAmbientGlow: Boolean = true,
    val alarmRemindLaterMinutes: Int = 30,
    val alarmSnoozeMinutes: Int = 10,
    // Optional Time-of-Day Grouping (OFF by default)
    val groupHabitsByTimeOfDay: Boolean = false,
    val collapsedTimeOfDaySections: Set<String> = emptySet(),
    val timeOfDayAutoSortPromptShown: Boolean = false,
    // Advanced Haptics customization (never affects Alarms or Streak Expiry notifications)
    val hapticProfileName: String = HapticProfile.RUMBLE.name,
    val hapticIntensity: Float = 0.85f,
    val hapticPulseLengthName: String = HapticPulseLength.BALANCED.name,
    val hapticDoublePulseConfirm: Boolean = true,
    val hapticHabitCheckInEnabled: Boolean = true,
    val hapticTaskCompleteEnabled: Boolean = true,
    val hapticTaskUndoEnabled: Boolean = true,
    val hapticMilestoneEnabled: Boolean = true,
    val hapticDragReorderEnabled: Boolean = true,
    val hapticNavPillsEnabled: Boolean = true,
    val hapticWrappedEnabled: Boolean = true
) {
    fun toHapticSettings(): HapticSettings = HapticSettings(
        enabled = hapticsEnabled,
        profile = HapticProfile.fromName(hapticProfileName),
        intensity = hapticIntensity.coerceIn(HapticSettings.MIN_INTENSITY, HapticSettings.MAX_INTENSITY),
        pulseLength = HapticPulseLength.fromName(hapticPulseLengthName),
        doublePulseConfirm = hapticDoublePulseConfirm,
        habitCheckInEnabled = hapticHabitCheckInEnabled,
        taskCompleteEnabled = hapticTaskCompleteEnabled,
        taskUndoEnabled = hapticTaskUndoEnabled,
        milestoneRewardEnabled = hapticMilestoneEnabled,
        dragReorderEnabled = hapticDragReorderEnabled,
        navAndPillsEnabled = hapticNavPillsEnabled,
        wrappedTransitionsEnabled = hapticWrappedEnabled
    )
}

class PreferencesRepository(
    private val context: Context,
    private val onWidgetPrefsMutated: (suspend () -> Unit)? = null
) {

    private val widgetJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val SEED_PALETTE = stringPreferencesKey("seed_palette")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast_enabled")
        val GRID_DENSITY = stringPreferencesKey("grid_density")
        val WEEK_START_DAY = stringPreferencesKey("week_start_day")
        val EXPIRY_NOTIFICATIONS = booleanPreferencesKey("expiry_notifications_enabled")
        val CELEBRATION_SOUND = booleanPreferencesKey("celebration_sound_enabled")
        val CONFETTI_ENABLED = booleanPreferencesKey("confetti_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAS_SEEDED_INITIAL_DATA = booleanPreferencesKey("has_seeded_initial_data")

        val AI_LOCAL_ONLY = booleanPreferencesKey("ai_local_only_mode")
        val AI_ENCRYPTED_KEY = stringPreferencesKey("ai_encrypted_gemini_key")
        val AI_DAILY_TOKEN_LIMIT = intPreferencesKey("ai_daily_token_limit")
        val AI_MONTHLY_TOKEN_LIMIT = intPreferencesKey("ai_monthly_token_limit")
        val AI_DAILY_TOKENS_USED = intPreferencesKey("ai_daily_tokens_used")
        val AI_MONTHLY_TOKENS_USED = intPreferencesKey("ai_monthly_tokens_used")
        val AI_LAST_DAILY_RESET = longPreferencesKey("ai_last_daily_reset_epoch")
        val AI_LAST_MONTHLY_RESET = stringPreferencesKey("ai_last_monthly_reset_ym")
        val AI_RPM_LIMIT = intPreferencesKey("ai_rpm_limit")
        val AI_RECENT_REQUESTS = stringPreferencesKey("ai_recent_request_timestamps")
        val AI_BILLING_TIER = stringPreferencesKey("ai_billing_tier")
        val AI_ENFORCE_LIMITS = booleanPreferencesKey("ai_enforce_app_limits")
        val AI_MODEL_OVERRIDES_JSON = stringPreferencesKey("ai_model_overrides_json")
        val AI_MODEL_USAGE_JSON = stringPreferencesKey("ai_model_usage_json")
        val AI_SMART_SWITCHING_ENABLED = booleanPreferencesKey("ai_smart_switching_enabled")
        val AI_EXCLUDED_SWITCH_MODELS = stringPreferencesKey("ai_excluded_switch_models")
        val AI_LAST_AUTO_SWITCHED = stringPreferencesKey("ai_last_auto_switched_model")
        fun wrappedAiCopyKey(periodKey: String) = stringPreferencesKey(periodKey)
        val AI_SELECTED_MODEL_ID = stringPreferencesKey("ai_selected_model_id")
        val AI_SELECTED_MODEL_NAME = stringPreferencesKey("ai_selected_model_name")
        val AI_MODELS_CACHE_JSON = stringPreferencesKey("ai_models_cache_json")

        val VACATION_MODE_ENABLED = booleanPreferencesKey("vacation_mode_enabled")
        val VACATION_SINCE_EPOCH = longPreferencesKey("vacation_since_epoch")
        val LAST_DAILY_LOG_EPOCH = longPreferencesKey("last_daily_log_epoch_day")
        val CUSTOM_UNITS_JSON = stringPreferencesKey("custom_units_json")

        val HAS_COMPLETED_WELCOME_TOUR = booleanPreferencesKey("has_completed_welcome_tour")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_TIMEOUT = stringPreferencesKey("app_lock_timeout")
        val HIDE_RECENTS_PREVIEW = booleanPreferencesKey("hide_recents_preview")
        val QUICK_TILE_HABIT_IDS = stringPreferencesKey("quick_tile_habit_ids")
        val QUICK_TILE_ACTIVE_INDEX = intPreferencesKey("quick_tile_active_index")

        const val MONTHLY_WRAPPED_SEEN_PREFIX = "monthly_wrapped_prompt_seen_"
        const val YEARLY_WRAPPED_SEEN_PREFIX = "yearly_wrapped_prompt_seen_"
        fun monthlyWrappedSeen(yearMonthKey: String) = booleanPreferencesKey("$MONTHLY_WRAPPED_SEEN_PREFIX$yearMonthKey")
        fun yearlyWrappedSeen(year: Int) = booleanPreferencesKey("$YEARLY_WRAPPED_SEEN_PREFIX$year")

        val SUBTLE_MOTIVATION_ENABLED = booleanPreferencesKey("subtle_motivation_enabled")
        val CACHED_MOTIVATION_LINE = stringPreferencesKey("cached_daily_motivation_line")
        val CACHED_MOTIVATION_EPOCH = longPreferencesKey("cached_daily_motivation_epoch")
        val CACHED_MOTIVATION_CONTEXT = stringPreferencesKey("cached_daily_motivation_context")
        val LAST_MOTIVATION_LINE = stringPreferencesKey("last_motivation_line")

        val TASKS_FEATURE_ENABLED = booleanPreferencesKey("tasks_feature_enabled")
        val ASSISTANT_SHORTCUTS_ENABLED = booleanPreferencesKey("assistant_shortcuts_enabled")

        val VAULT_UNLOCK_METHOD = stringPreferencesKey("vault_unlock_method")
        val VAULT_PIN_ENCRYPTED_HASH = stringPreferencesKey("vault_pin_encrypted_hash")
        val VAULT_PIN_LENGTH = intPreferencesKey("vault_pin_length")

        val HABIT_REMINDER_STYLE = stringPreferencesKey("habit_reminder_style")
        val EXPIRY_ALERT_STYLE = stringPreferencesKey("expiry_alert_style")
        val EXPIRY_LEAD_MINUTES = intPreferencesKey("expiry_lead_minutes")
        val TASK_REMINDER_STYLE = stringPreferencesKey("task_reminder_style")
        val RING_ALARM_IN_SILENT = booleanPreferencesKey("ring_alarm_in_silent_mode")
        val VIBRATE_WITH_ALARM = booleanPreferencesKey("vibrate_with_alarm")
        val ALARM_VISUAL_THEME = stringPreferencesKey("alarm_visual_theme")
        val ALARM_SHOW_STREAK = booleanPreferencesKey("alarm_show_streak")
        val ALARM_SHOW_REVIVE_COIN = booleanPreferencesKey("alarm_show_revive_coin")
        val ALARM_SHOW_AMBIENT_GLOW = booleanPreferencesKey("alarm_show_ambient_glow")
        val ALARM_REMIND_LATER_MIN = intPreferencesKey("alarm_remind_later_minutes")
        val ALARM_SNOOZE_MIN = intPreferencesKey("alarm_snooze_minutes")

        val GROUP_HABITS_BY_TIME_OF_DAY = booleanPreferencesKey("group_habits_by_time_of_day")
        val COLLAPSED_TIME_OF_DAY_SECTIONS = stringPreferencesKey("collapsed_time_of_day_sections")
        val TIME_OF_DAY_AUTO_SORT_PROMPT_SHOWN = booleanPreferencesKey("time_of_day_auto_sort_prompt_shown")

        val HAPTIC_PROFILE = stringPreferencesKey("haptic_profile")
        val HAPTIC_INTENSITY = floatPreferencesKey("haptic_intensity")
        val HAPTIC_PULSE_LENGTH = stringPreferencesKey("haptic_pulse_length")
        val HAPTIC_DOUBLE_PULSE = booleanPreferencesKey("haptic_double_pulse_confirm")
        val HAPTIC_HABIT_CHECK_IN = booleanPreferencesKey("haptic_habit_check_in")
        val HAPTIC_TASK_COMPLETE = booleanPreferencesKey("haptic_task_complete")
        val HAPTIC_TASK_UNDO = booleanPreferencesKey("haptic_task_undo")
        val HAPTIC_MILESTONE = booleanPreferencesKey("haptic_milestone")
        val HAPTIC_DRAG_REORDER = booleanPreferencesKey("haptic_drag_reorder")
        val HAPTIC_NAV_PILLS = booleanPreferencesKey("haptic_nav_pills")
        val HAPTIC_WRAPPED = booleanPreferencesKey("haptic_wrapped")

        fun widgetHabitId(appWidgetId: Int) = longPreferencesKey("widget_habit_$appWidgetId")
        fun widgetConfigJson(appWidgetId: Int) = stringPreferencesKey("widget_config_$appWidgetId")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val todayEpoch = LocalDate.now().toEpochDay()
        val currentYm = YearMonth.now().toString()
        val storedDailyReset = prefs[Keys.AI_LAST_DAILY_RESET] ?: todayEpoch
        val storedMonthlyReset = prefs[Keys.AI_LAST_MONTHLY_RESET] ?: currentYm
        val dailyUsed = if (storedDailyReset == todayEpoch) (prefs[Keys.AI_DAILY_TOKENS_USED] ?: 0) else 0
        val monthlyUsed = if (storedMonthlyReset == currentYm) (prefs[Keys.AI_MONTHLY_TOKENS_USED] ?: 0) else 0
        val recentTimestamps = prefs[Keys.AI_RECENT_REQUESTS]
            .orEmpty()
            .split(",")
            .mapNotNull { it.trim().toLongOrNull() }

        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.SYSTEM,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            seedPalette = SeedPalette.fromKey(prefs[Keys.SEED_PALETTE]),
            highContrastEnabled = prefs[Keys.HIGH_CONTRAST] ?: false,
            gridDensity = GridDensity.fromName(prefs[Keys.GRID_DENSITY]),
            weekStartDay = WeekStartDay.fromName(prefs[Keys.WEEK_START_DAY]),
            expiryNotificationsEnabled = prefs[Keys.EXPIRY_NOTIFICATIONS] ?: false,
            celebrationSoundEnabled = prefs[Keys.CELEBRATION_SOUND] ?: true,
            confettiEnabled = prefs[Keys.CONFETTI_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hasSeededInitialData = prefs[Keys.HAS_SEEDED_INITIAL_DATA] ?: false,
            aiLocalOnlyMode = prefs[Keys.AI_LOCAL_ONLY] ?: true,
            aiHasApiKey = !prefs[Keys.AI_ENCRYPTED_KEY].isNullOrBlank(),
            aiDailyTokenLimit = (prefs[Keys.AI_DAILY_TOKEN_LIMIT] ?: 10_000).coerceAtLeast(100),
            aiMonthlyTokenLimit = (prefs[Keys.AI_MONTHLY_TOKEN_LIMIT] ?: 100_000).coerceAtLeast(500),
            aiDailyTokensUsed = dailyUsed.coerceAtLeast(0),
            aiMonthlyTokensUsed = monthlyUsed.coerceAtLeast(0),
            aiLastDailyResetEpochDay = todayEpoch,
            aiLastMonthlyResetYm = currentYm,
            aiRpmLimit = (prefs[Keys.AI_RPM_LIMIT] ?: 5).coerceIn(1, 60),
            aiRecentRequestTimestamps = recentTimestamps,
            aiBillingTierName = prefs[Keys.AI_BILLING_TIER] ?: "FREE_TIER",
            aiEnforceAppLimits = prefs[Keys.AI_ENFORCE_LIMITS] ?: true,
            aiModelOverridesJson = prefs[Keys.AI_MODEL_OVERRIDES_JSON] ?: "{}",
            aiModelUsageJson = prefs[Keys.AI_MODEL_USAGE_JSON] ?: "{}",
            aiSmartSwitchingEnabled = prefs[Keys.AI_SMART_SWITCHING_ENABLED] ?: false,
            aiExcludedSwitchModels = prefs[Keys.AI_EXCLUDED_SWITCH_MODELS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet(),
            aiLastAutoSwitchedModel = prefs[Keys.AI_LAST_AUTO_SWITCHED]?.takeIf { it.isNotBlank() },
            aiSelectedModelId = prefs[Keys.AI_SELECTED_MODEL_ID]?.takeIf { it.isNotBlank() } ?: "gemini-2.5-flash",
            aiSelectedModelDisplayName = prefs[Keys.AI_SELECTED_MODEL_NAME]?.takeIf { it.isNotBlank() } ?: "Gemini 2.5 Flash",
            aiAvailableModelsCache = prefs[Keys.AI_MODELS_CACHE_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { widgetJson.decodeFromString<List<GeminiModelOption>>(raw) }.getOrNull()
            }.orEmpty(),
            vacationModeEnabled = prefs[Keys.VACATION_MODE_ENABLED] ?: false,
            vacationSinceEpochDay = prefs[Keys.VACATION_SINCE_EPOCH],
            customUnits = prefs[Keys.CUSTOM_UNITS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { widgetJson.decodeFromString<List<String>>(raw) }.getOrNull()
            }.orEmpty(),
            hasCompletedWelcomeTour = prefs[Keys.HAS_COMPLETED_WELCOME_TOUR] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockTimeout = AppLockTimeout.fromName(prefs[Keys.APP_LOCK_TIMEOUT]),
            hideRecentsPreview = prefs[Keys.HIDE_RECENTS_PREVIEW] ?: false,
            quickTileHabitIds = prefs[Keys.QUICK_TILE_HABIT_IDS]
                .orEmpty()
                .split(",")
                .mapNotNull { it.trim().toLongOrNull() }
                .distinct()
                .take(3),
            quickTileActiveIndex = (prefs[Keys.QUICK_TILE_ACTIVE_INDEX] ?: 0).coerceAtLeast(0),
            seenMonthlyWrappedPrompts = prefs.asMap().entries
                .mapNotNull { (key, value) ->
                    if (key.name.startsWith(Keys.MONTHLY_WRAPPED_SEEN_PREFIX) && value == true) {
                        key.name.removePrefix(Keys.MONTHLY_WRAPPED_SEEN_PREFIX)
                    } else null
                }
                .toSet(),
            seenYearlyWrappedPrompts = prefs.asMap().entries
                .mapNotNull { (key, value) ->
                    if (key.name.startsWith(Keys.YEARLY_WRAPPED_SEEN_PREFIX) && value == true) {
                        key.name.removePrefix(Keys.YEARLY_WRAPPED_SEEN_PREFIX)
                    } else null
                }
                .toSet(),
            subtleMotivationEnabled = prefs[Keys.SUBTLE_MOTIVATION_ENABLED] ?: false,
            cachedDailyMotivationLine = prefs[Keys.CACHED_MOTIVATION_LINE]?.takeIf { it.isNotBlank() },
            cachedDailyMotivationEpochDay = prefs[Keys.CACHED_MOTIVATION_EPOCH],
            cachedDailyMotivationContext = prefs[Keys.CACHED_MOTIVATION_CONTEXT]?.takeIf { it.isNotBlank() },
            lastMotivationLine = prefs[Keys.LAST_MOTIVATION_LINE]?.takeIf { it.isNotBlank() },
            tasksFeatureEnabled = prefs[Keys.TASKS_FEATURE_ENABLED] ?: true,
            assistantShortcutsEnabled = prefs[Keys.ASSISTANT_SHORTCUTS_ENABLED] ?: true,
            vaultUnlockMethodName = prefs[Keys.VAULT_UNLOCK_METHOD] ?: "BIOMETRIC",
            vaultHasCustomPin = !prefs[Keys.VAULT_PIN_ENCRYPTED_HASH].isNullOrBlank(),
            vaultPinLength = (prefs[Keys.VAULT_PIN_LENGTH] ?: 4).coerceIn(4, 6),
            habitReminderStyleName = prefs[Keys.HABIT_REMINDER_STYLE] ?: "ALARM",
            expiryAlertStyleName = prefs[Keys.EXPIRY_ALERT_STYLE] ?: "NOTIFICATION",
            expiryLeadMinutes = (prefs[Keys.EXPIRY_LEAD_MINUTES] ?: 60).coerceIn(15, 180),
            taskReminderStyleName = prefs[Keys.TASK_REMINDER_STYLE] ?: "NOTIFICATION",
            ringAlarmInSilentMode = prefs[Keys.RING_ALARM_IN_SILENT] ?: false,
            vibrateWithAlarm = prefs[Keys.VIBRATE_WITH_ALARM] ?: true,
            alarmVisualThemeName = prefs[Keys.ALARM_VISUAL_THEME] ?: "MINIMAL_CALM",
            alarmShowStreak = prefs[Keys.ALARM_SHOW_STREAK] ?: true,
            alarmShowReviveCoinProgress = prefs[Keys.ALARM_SHOW_REVIVE_COIN] ?: true,
            alarmShowAmbientGlow = prefs[Keys.ALARM_SHOW_AMBIENT_GLOW] ?: true,
            alarmRemindLaterMinutes = (prefs[Keys.ALARM_REMIND_LATER_MIN] ?: 30).coerceIn(5, 180),
            alarmSnoozeMinutes = (prefs[Keys.ALARM_SNOOZE_MIN] ?: 10).coerceIn(1, 60),
            groupHabitsByTimeOfDay = prefs[Keys.GROUP_HABITS_BY_TIME_OF_DAY] ?: false,
            collapsedTimeOfDaySections = prefs[Keys.COLLAPSED_TIME_OF_DAY_SECTIONS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet(),
            timeOfDayAutoSortPromptShown = prefs[Keys.TIME_OF_DAY_AUTO_SORT_PROMPT_SHOWN] ?: false,
            hapticProfileName = HapticProfile.fromName(prefs[Keys.HAPTIC_PROFILE]).name,
            hapticIntensity = (prefs[Keys.HAPTIC_INTENSITY] ?: 0.85f)
                .coerceIn(HapticSettings.MIN_INTENSITY, HapticSettings.MAX_INTENSITY),
            hapticPulseLengthName = HapticPulseLength.fromName(prefs[Keys.HAPTIC_PULSE_LENGTH]).name,
            hapticDoublePulseConfirm = prefs[Keys.HAPTIC_DOUBLE_PULSE] ?: true,
            hapticHabitCheckInEnabled = prefs[Keys.HAPTIC_HABIT_CHECK_IN] ?: true,
            hapticTaskCompleteEnabled = prefs[Keys.HAPTIC_TASK_COMPLETE] ?: true,
            hapticTaskUndoEnabled = prefs[Keys.HAPTIC_TASK_UNDO] ?: true,
            hapticMilestoneEnabled = prefs[Keys.HAPTIC_MILESTONE] ?: true,
            hapticDragReorderEnabled = prefs[Keys.HAPTIC_DRAG_REORDER] ?: true,
            hapticNavPillsEnabled = prefs[Keys.HAPTIC_NAV_PILLS] ?: true,
            hapticWrappedEnabled = prefs[Keys.HAPTIC_WRAPPED] ?: true
        )
    }

    suspend fun getPreferences(): UserPreferences = preferencesFlow.first()

    suspend fun getEncryptedApiKey(): String? = context.dataStore.data.first()[Keys.AI_ENCRYPTED_KEY]

    suspend fun setEncryptedApiKey(encryptedBase64: String?) {
        context.dataStore.edit { prefs ->
            if (encryptedBase64.isNullOrBlank()) {
                prefs.remove(Keys.AI_ENCRYPTED_KEY)
                prefs[Keys.AI_LOCAL_ONLY] = true
            } else {
                prefs[Keys.AI_ENCRYPTED_KEY] = encryptedBase64
            }
        }
    }

    suspend fun setAiLocalOnlyMode(localOnly: Boolean) {
        context.dataStore.edit { it[Keys.AI_LOCAL_ONLY] = localOnly }
    }

    suspend fun setAiDailyTokenLimit(limit: Int) {
        context.dataStore.edit { it[Keys.AI_DAILY_TOKEN_LIMIT] = limit.coerceIn(100, 1_000_000) }
    }

    suspend fun setAiMonthlyTokenLimit(limit: Int) {
        context.dataStore.edit { it[Keys.AI_MONTHLY_TOKEN_LIMIT] = limit.coerceIn(500, 10_000_000) }
    }

    suspend fun setAiRpmLimit(limit: Int) {
        context.dataStore.edit { it[Keys.AI_RPM_LIMIT] = limit.coerceIn(1, 60) }
    }

    suspend fun setAiBillingTier(tierName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_BILLING_TIER] = tierName
            if (tierName == "UNLIMITED") {
                prefs[Keys.AI_ENFORCE_LIMITS] = false
            } else if (tierName == "FREE_TIER") {
                prefs[Keys.AI_ENFORCE_LIMITS] = true
            }
        }
    }

    suspend fun setAiEnforceAppLimits(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_ENFORCE_LIMITS] = enabled }
    }

    suspend fun setAiModelOverride(modelId: String, override: com.example.ai.AiModelLimitOverride?) {
        val key = com.example.ai.GeminiInsightsClient.sanitizeModelId(modelId)
        context.dataStore.edit { prefs ->
            val current = com.example.ai.AiLimitPresets.decodeOverrides(prefs[Keys.AI_MODEL_OVERRIDES_JSON] ?: "{}").toMutableMap()
            if (override == null) current.remove(key) else current[key] = override
            prefs[Keys.AI_MODEL_OVERRIDES_JSON] = com.example.ai.AiLimitPresets.encodeOverrides(current)
        }
    }

    suspend fun resetAiModelUsage(modelId: String) {
        val key = com.example.ai.GeminiInsightsClient.sanitizeModelId(modelId)
        context.dataStore.edit { prefs ->
            val current = com.example.ai.AiLimitPresets.decodeUsageMap(prefs[Keys.AI_MODEL_USAGE_JSON] ?: "{}").toMutableMap()
            current.remove(key)
            prefs[Keys.AI_MODEL_USAGE_JSON] = com.example.ai.AiLimitPresets.encodeUsageMap(current)
            prefs[Keys.AI_DAILY_TOKENS_USED] = 0
            prefs[Keys.AI_MONTHLY_TOKENS_USED] = 0
            prefs[Keys.AI_RECENT_REQUESTS] = ""
            prefs.remove(Keys.AI_LAST_AUTO_SWITCHED)
        }
    }

    suspend fun setAiSmartSwitchingEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_SMART_SWITCHING_ENABLED] = enabled
            if (!enabled) prefs.remove(Keys.AI_LAST_AUTO_SWITCHED)
        }
    }

    suspend fun setAiExcludedSwitchModels(ids: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_EXCLUDED_SWITCH_MODELS] = ids.joinToString(",")
        }
    }

    suspend fun recordAiUsageForModel(
        modelId: String,
        tokensUsed: Int,
        wasAutoSwitched: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val key = com.example.ai.GeminiInsightsClient.sanitizeModelId(modelId)
        val todayEpoch = LocalDate.now().toEpochDay()
        val currentYm = YearMonth.now().toString()
        context.dataStore.edit { prefs ->
            val map = com.example.ai.AiLimitPresets.decodeUsageMap(prefs[Keys.AI_MODEL_USAGE_JSON] ?: "{}").toMutableMap()
            val cur = com.example.ai.AiLimitPresets.normalizedUsageFor(key, map, nowMillis, todayEpoch, currentYm)
            map[key] = cur.copy(
                rpdUsed = cur.rpdUsed + 1,
                dailyTokensUsed = cur.dailyTokensUsed + tokensUsed.coerceAtLeast(0),
                monthlyTokensUsed = cur.monthlyTokensUsed + tokensUsed.coerceAtLeast(0),
                recentRequestTimestamps = (cur.recentRequestTimestamps + nowMillis).takeLast(200)
            )
            prefs[Keys.AI_MODEL_USAGE_JSON] = com.example.ai.AiLimitPresets.encodeUsageMap(map)
            if (wasAutoSwitched) {
                prefs[Keys.AI_LAST_AUTO_SWITCHED] = key
            } else {
                prefs.remove(Keys.AI_LAST_AUTO_SWITCHED)
            }
        }
    }

    suspend fun getWrappedAiCopyJson(periodKey: String): String? =
        context.dataStore.data.first()[Keys.wrappedAiCopyKey(periodKey)]

    suspend fun setWrappedAiCopyJson(periodKey: String, json: String) {
        context.dataStore.edit { it[Keys.wrappedAiCopyKey(periodKey)] = json }
    }

    suspend fun setAiSelectedModel(modelId: String, displayName: String) {
        val cleanedId = modelId.trim().removePrefix("models/")
        if (cleanedId.isBlank()) return
        val label = displayName.trim().ifBlank { cleanedId }
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_SELECTED_MODEL_ID] = cleanedId
            prefs[Keys.AI_SELECTED_MODEL_NAME] = label
        }
    }

    suspend fun setAiAvailableModelsCache(models: List<GeminiModelOption>) {
        val encoded = runCatching { widgetJson.encodeToString(models) }.getOrNull() ?: return
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_MODELS_CACHE_JSON] = encoded
        }
    }

    suspend fun setVacationModeEnabled(enabled: Boolean, todayEpochDay: Long = LocalDate.now().toEpochDay()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VACATION_MODE_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.VACATION_SINCE_EPOCH] = prefs[Keys.VACATION_SINCE_EPOCH] ?: todayEpochDay
            } else {
                prefs.remove(Keys.VACATION_SINCE_EPOCH)
            }
        }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun recordAiUsage(tokensUsed: Int, requestTimestampMillis: Long = System.currentTimeMillis()) {
        val todayEpoch = LocalDate.now().toEpochDay()
        val currentYm = YearMonth.now().toString()
        context.dataStore.edit { prefs ->
            val prevDailyReset = prefs[Keys.AI_LAST_DAILY_RESET] ?: todayEpoch
            val prevMonthlyReset = prefs[Keys.AI_LAST_MONTHLY_RESET] ?: currentYm
            val curDaily = if (prevDailyReset == todayEpoch) (prefs[Keys.AI_DAILY_TOKENS_USED] ?: 0) else 0
            val curMonthly = if (prevMonthlyReset == currentYm) (prefs[Keys.AI_MONTHLY_TOKENS_USED] ?: 0) else 0

            prefs[Keys.AI_LAST_DAILY_RESET] = todayEpoch
            prefs[Keys.AI_LAST_MONTHLY_RESET] = currentYm
            prefs[Keys.AI_DAILY_TOKENS_USED] = (curDaily + tokensUsed.coerceAtLeast(0))
            prefs[Keys.AI_MONTHLY_TOKENS_USED] = (curMonthly + tokensUsed.coerceAtLeast(0))

            val windowCutoff = requestTimestampMillis - 60_000L
            val kept = prefs[Keys.AI_RECENT_REQUESTS]
                .orEmpty()
                .split(",")
                .mapNotNull { it.trim().toLongOrNull() }
                .filter { it >= windowCutoff } + requestTimestampMillis
            prefs[Keys.AI_RECENT_REQUESTS] = kept.joinToString(",")
        }
    }

    suspend fun resetAiUsageCounters() {
        val todayEpoch = LocalDate.now().toEpochDay()
        val currentYm = YearMonth.now().toString()
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_DAILY_TOKENS_USED] = 0
            prefs[Keys.AI_MONTHLY_TOKENS_USED] = 0
            prefs[Keys.AI_LAST_DAILY_RESET] = todayEpoch
            prefs[Keys.AI_LAST_MONTHLY_RESET] = currentYm
            prefs.remove(Keys.AI_RECENT_REQUESTS)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setSeedPalette(palette: SeedPalette) {
        context.dataStore.edit { it[Keys.SEED_PALETTE] = palette.key }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setHighContrastEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setGridDensity(density: GridDensity) {
        context.dataStore.edit { it[Keys.GRID_DENSITY] = density.name }
    }

    suspend fun setWeekStartDay(day: WeekStartDay) {
        context.dataStore.edit { it[Keys.WEEK_START_DAY] = day.name }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setExpiryNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EXPIRY_NOTIFICATIONS] = enabled }
    }

    suspend fun setCelebrationSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CELEBRATION_SOUND] = enabled }
    }

    suspend fun setConfettiEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONFETTI_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setHapticProfile(profile: HapticProfile) {
        context.dataStore.edit { it[Keys.HAPTIC_PROFILE] = profile.name }
    }

    suspend fun setHapticIntensity(intensity: Float) {
        context.dataStore.edit {
            it[Keys.HAPTIC_INTENSITY] = intensity.coerceIn(HapticSettings.MIN_INTENSITY, HapticSettings.MAX_INTENSITY)
        }
    }

    suspend fun setHapticPulseLength(length: HapticPulseLength) {
        context.dataStore.edit { it[Keys.HAPTIC_PULSE_LENGTH] = length.name }
    }

    suspend fun setHapticDoublePulseConfirm(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_DOUBLE_PULSE] = enabled }
    }

    suspend fun setHapticActionEnabled(action: HapticAction, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            when (action) {
                HapticAction.HABIT_CHECK_IN -> prefs[Keys.HAPTIC_HABIT_CHECK_IN] = enabled
                HapticAction.TASK_COMPLETE -> prefs[Keys.HAPTIC_TASK_COMPLETE] = enabled
                HapticAction.TASK_UNDO -> prefs[Keys.HAPTIC_TASK_UNDO] = enabled
                HapticAction.MILESTONE_REWARD -> prefs[Keys.HAPTIC_MILESTONE] = enabled
                HapticAction.DRAG_REORDER -> prefs[Keys.HAPTIC_DRAG_REORDER] = enabled
                HapticAction.NAV_AND_PILLS -> prefs[Keys.HAPTIC_NAV_PILLS] = enabled
                HapticAction.WRAPPED_TRANSITIONS -> prefs[Keys.HAPTIC_WRAPPED] = enabled
            }
        }
    }

    suspend fun applyBackupPreferences(backup: BackupPreferences) {
        context.dataStore.edit { prefs ->
            backup.themeMode?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }?.let {
                    prefs[Keys.THEME_MODE] = it.name
                }
            }
            backup.seedPaletteKey?.let { key ->
                prefs[Keys.SEED_PALETTE] = SeedPalette.fromKey(key).key
            }
            backup.highContrastEnabled?.let { prefs[Keys.HIGH_CONTRAST] = it }
            backup.weekStartDay?.let { name ->
                prefs[Keys.WEEK_START_DAY] = WeekStartDay.fromName(name).name
            }
            backup.gridDensity?.let { name ->
                prefs[Keys.GRID_DENSITY] = GridDensity.fromName(name).name
            }
            backup.celebrationSoundEnabled?.let { prefs[Keys.CELEBRATION_SOUND] = it }
            backup.confettiEnabled?.let { prefs[Keys.CONFETTI_ENABLED] = it }
            backup.hapticsEnabled?.let { prefs[Keys.HAPTICS_ENABLED] = it }
            backup.vacationModeEnabled?.let { enabled ->
                prefs[Keys.VACATION_MODE_ENABLED] = enabled
                if (!enabled) prefs.remove(Keys.VACATION_SINCE_EPOCH)
            }
            backup.aiSelectedModelId?.trim()?.removePrefix("models/")?.takeIf { it.isNotBlank() }?.let { modelId ->
                prefs[Keys.AI_SELECTED_MODEL_ID] = modelId
                prefs[Keys.AI_SELECTED_MODEL_NAME] = modelId
            }
            if (backup.customUnits.isNotEmpty()) {
                val existing = prefs[Keys.CUSTOM_UNITS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { widgetJson.decodeFromString<List<String>>(raw) }.getOrNull()
                }.orEmpty()
                val merged = mergeCustomUnits(existing, backup.customUnits)
                prefs[Keys.CUSTOM_UNITS_JSON] = widgetJson.encodeToString(merged)
            }
            if (backup.quickSettingsTileHabitIds.isNotEmpty()) {
                prefs[Keys.QUICK_TILE_HABIT_IDS] = backup.quickSettingsTileHabitIds
                    .distinct()
                    .take(3)
                    .joinToString(",")
                prefs[Keys.QUICK_TILE_ACTIVE_INDEX] = 0
            }
            backup.tasksFeatureEnabled?.let { prefs[Keys.TASKS_FEATURE_ENABLED] = it }
            backup.assistantShortcutsEnabled?.let { prefs[Keys.ASSISTANT_SHORTCUTS_ENABLED] = it }
            backup.habitReminderStyle?.let { prefs[Keys.HABIT_REMINDER_STYLE] = it }
            backup.expiryAlertStyle?.let { prefs[Keys.EXPIRY_ALERT_STYLE] = it }
            backup.expiryLeadMinutes?.let { prefs[Keys.EXPIRY_LEAD_MINUTES] = it.coerceIn(15, 180) }
            backup.taskReminderStyle?.let { prefs[Keys.TASK_REMINDER_STYLE] = it }
            backup.ringAlarmInSilentMode?.let { prefs[Keys.RING_ALARM_IN_SILENT] = it }
            backup.vibrateWithAlarm?.let { prefs[Keys.VIBRATE_WITH_ALARM] = it }
            backup.alarmVisualTheme?.let { prefs[Keys.ALARM_VISUAL_THEME] = it }
            backup.alarmShowStreak?.let { prefs[Keys.ALARM_SHOW_STREAK] = it }
            backup.alarmShowReviveCoinProgress?.let { prefs[Keys.ALARM_SHOW_REVIVE_COIN] = it }
            backup.alarmShowAmbientGlow?.let { prefs[Keys.ALARM_SHOW_AMBIENT_GLOW] = it }
            backup.alarmRemindLaterMinutes?.let { prefs[Keys.ALARM_REMIND_LATER_MIN] = it.coerceIn(5, 180) }
            backup.alarmSnoozeMinutes?.let { prefs[Keys.ALARM_SNOOZE_MIN] = it.coerceIn(1, 60) }
            backup.groupHabitsByTimeOfDay?.let { prefs[Keys.GROUP_HABITS_BY_TIME_OF_DAY] = it }
        }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setHasCompletedWelcomeTour(completed: Boolean) {
        context.dataStore.edit { it[Keys.HAS_COMPLETED_WELCOME_TOUR] = completed }
    }

    suspend fun setTasksFeatureEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TASKS_FEATURE_ENABLED] = enabled }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setAssistantShortcutsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ASSISTANT_SHORTCUTS_ENABLED] = enabled }
    }

    suspend fun getVaultEncryptedPinHash(): String? =
        context.dataStore.data.first()[Keys.VAULT_PIN_ENCRYPTED_HASH]

    suspend fun setVaultUnlockMethod(methodName: String) {
        context.dataStore.edit { it[Keys.VAULT_UNLOCK_METHOD] = methodName }
    }

    suspend fun setVaultEncryptedPinHash(encryptedHash: String?, pinLength: Int = 4) {
        context.dataStore.edit { prefs ->
            if (encryptedHash.isNullOrBlank()) {
                prefs.remove(Keys.VAULT_PIN_ENCRYPTED_HASH)
                prefs[Keys.VAULT_UNLOCK_METHOD] = "BIOMETRIC"
            } else {
                prefs[Keys.VAULT_PIN_ENCRYPTED_HASH] = encryptedHash
                prefs[Keys.VAULT_PIN_LENGTH] = pinLength.coerceIn(4, 6)
                prefs[Keys.VAULT_UNLOCK_METHOD] = "CUSTOM_PIN"
            }
        }
    }

    suspend fun setHabitReminderStyle(style: String) {
        context.dataStore.edit { it[Keys.HABIT_REMINDER_STYLE] = style }
    }

    suspend fun setExpiryAlertStyle(style: String) {
        context.dataStore.edit {
            it[Keys.EXPIRY_ALERT_STYLE] = style
            it[Keys.EXPIRY_NOTIFICATIONS] = style != "OFF"
        }
    }

    suspend fun setExpiryLeadMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.EXPIRY_LEAD_MINUTES] = minutes.coerceIn(15, 180) }
    }

    suspend fun setTaskReminderStyle(style: String) {
        context.dataStore.edit { it[Keys.TASK_REMINDER_STYLE] = style }
    }

    suspend fun setRingAlarmInSilentMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RING_ALARM_IN_SILENT] = enabled }
    }

    suspend fun setVibrateWithAlarm(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATE_WITH_ALARM] = enabled }
    }

    suspend fun setAlarmVisualTheme(themeName: String) {
        context.dataStore.edit { it[Keys.ALARM_VISUAL_THEME] = themeName }
    }

    suspend fun setAlarmShowStreak(show: Boolean) {
        context.dataStore.edit { it[Keys.ALARM_SHOW_STREAK] = show }
    }

    suspend fun setAlarmShowReviveCoinProgress(show: Boolean) {
        context.dataStore.edit { it[Keys.ALARM_SHOW_REVIVE_COIN] = show }
    }

    suspend fun setAlarmShowAmbientGlow(show: Boolean) {
        context.dataStore.edit { it[Keys.ALARM_SHOW_AMBIENT_GLOW] = show }
    }

    suspend fun setAlarmRemindLaterMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.ALARM_REMIND_LATER_MIN] = minutes.coerceIn(5, 180) }
    }

    suspend fun setAlarmSnoozeMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.ALARM_SNOOZE_MIN] = minutes.coerceIn(1, 60) }
    }

    suspend fun setGroupHabitsByTimeOfDay(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GROUP_HABITS_BY_TIME_OF_DAY] = enabled }
    }

    suspend fun toggleTimeOfDaySectionCollapsed(bucket: HabitTimeOfDay) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.COLLAPSED_TIME_OF_DAY_SECTIONS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (!current.add(bucket.name)) {
                current.remove(bucket.name)
            }
            prefs[Keys.COLLAPSED_TIME_OF_DAY_SECTIONS] = current.sorted().joinToString(",")
        }
    }

    suspend fun setTimeOfDayAutoSortPromptShown(shown: Boolean) {
        context.dataStore.edit { it[Keys.TIME_OF_DAY_AUTO_SORT_PROMPT_SHOWN] = shown }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAppLockTimeout(timeout: AppLockTimeout) {
        context.dataStore.edit { it[Keys.APP_LOCK_TIMEOUT] = timeout.name }
    }

    suspend fun setHideRecentsPreview(hide: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_RECENTS_PREVIEW] = hide }
    }

    suspend fun setQuickTileHabitIds(habitIds: List<Long>) {
        val cleaned = habitIds.filter { it > 0L }.distinct().take(3)
        context.dataStore.edit { prefs ->
            prefs[Keys.QUICK_TILE_HABIT_IDS] = cleaned.joinToString(",")
            val curIdx = prefs[Keys.QUICK_TILE_ACTIVE_INDEX] ?: 0
            prefs[Keys.QUICK_TILE_ACTIVE_INDEX] = if (cleaned.isEmpty()) 0 else curIdx.coerceIn(0, cleaned.lastIndex)
        }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun setQuickTileActiveIndex(index: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUICK_TILE_ACTIVE_INDEX] = index.coerceAtLeast(0)
        }
        onWidgetPrefsMutated?.invoke()
    }

    suspend fun addCustomUnit(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || UnitCatalog.isPresetUnit(trimmed)) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_UNITS_JSON]?.takeIf { it.isNotBlank() }?.let { json ->
                runCatching { widgetJson.decodeFromString<List<String>>(json) }.getOrNull()
            }.orEmpty()
            val updated = mergeCustomUnits(current, listOf(trimmed))
            prefs[Keys.CUSTOM_UNITS_JSON] = widgetJson.encodeToString(updated)
        }
    }

    suspend fun removeCustomUnit(raw: String) {
        val target = raw.trim().lowercase()
        if (target.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_UNITS_JSON]?.takeIf { it.isNotBlank() }?.let { json ->
                runCatching { widgetJson.decodeFromString<List<String>>(json) }.getOrNull()
            }.orEmpty()
            val updated = current.filterNot { it.trim().lowercase() == target }
            prefs[Keys.CUSTOM_UNITS_JSON] = widgetJson.encodeToString(updated)
        }
    }

    private fun mergeCustomUnits(existing: List<String>, incoming: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (u in existing + incoming) {
            val trimmed = u.trim()
            if (trimmed.isEmpty() || UnitCatalog.isPresetUnit(trimmed)) continue
            if (seen.add(trimmed.lowercase())) {
                result.add(trimmed)
            }
        }
        return result
    }

    suspend fun markInitialDataSeeded() {
        context.dataStore.edit { it[Keys.HAS_SEEDED_INITIAL_DATA] = true }
    }

    suspend fun hasSeededInitialData(): Boolean {
        return context.dataStore.data.first()[Keys.HAS_SEEDED_INITIAL_DATA] ?: false
    }

    suspend fun setWidgetHabitId(appWidgetId: Int, habitId: Long) {
        val current = getWidgetConfig(appWidgetId) ?: WidgetConfig(habitId = habitId)
        setWidgetConfig(appWidgetId, current.copy(habitId = habitId))
    }

    suspend fun getWidgetHabitId(appWidgetId: Int): Long? {
        return getWidgetConfig(appWidgetId)?.habitId
    }

    suspend fun setWidgetConfig(appWidgetId: Int, config: WidgetConfig) {
        val encoded = widgetJson.encodeToString(config)
        context.dataStore.edit { prefs ->
            prefs[Keys.widgetHabitId(appWidgetId)] = config.habitId
            prefs[Keys.widgetConfigJson(appWidgetId)] = encoded
        }
    }

    suspend fun getWidgetConfig(appWidgetId: Int): WidgetConfig? {
        val prefs = context.dataStore.data.first()
        val raw = prefs[Keys.widgetConfigJson(appWidgetId)]
        if (!raw.isNullOrBlank()) {
            runCatching { widgetJson.decodeFromString<WidgetConfig>(raw) }
                .getOrNull()
                ?.let { return it }
        }
        val legacyHabitId = prefs[Keys.widgetHabitId(appWidgetId)] ?: return null
        return WidgetConfig(habitId = legacyHabitId)
    }

    suspend fun removeWidgetHabitId(appWidgetId: Int) {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.widgetHabitId(appWidgetId))
            prefs.remove(Keys.widgetConfigJson(appWidgetId))
        }
    }

    suspend fun getLastDailyLogEpochDay(): Long? {
        return context.dataStore.data.first()[Keys.LAST_DAILY_LOG_EPOCH]
    }

    suspend fun setLastDailyLogEpochDay(epochDay: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_DAILY_LOG_EPOCH] = epochDay
        }
    }

    suspend fun markMonthlyWrappedPromptSeen(yearMonth: YearMonth) {
        context.dataStore.edit { prefs ->
            prefs[Keys.monthlyWrappedSeen(yearMonth.toString())] = true
        }
    }

    suspend fun markYearlyWrappedPromptSeen(year: Int, alsoMarkDecemberSeen: Boolean = false) {
        context.dataStore.edit { prefs ->
            prefs[Keys.yearlyWrappedSeen(year)] = true
            if (alsoMarkDecemberSeen) {
                prefs[Keys.monthlyWrappedSeen(YearMonth.of(year, 12).toString())] = true
            }
        }
    }

    suspend fun setSubtleMotivationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SUBTLE_MOTIVATION_ENABLED] = enabled
        }
    }

    suspend fun saveDailyMotivationCache(
        line: String,
        epochDay: Long,
        contextKey: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CACHED_MOTIVATION_LINE] = line
            prefs[Keys.CACHED_MOTIVATION_EPOCH] = epochDay
            prefs[Keys.CACHED_MOTIVATION_CONTEXT] = contextKey
            prefs[Keys.LAST_MOTIVATION_LINE] = line
        }
    }

    suspend fun clearDailyMotivationCache() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CACHED_MOTIVATION_LINE)
            prefs.remove(Keys.CACHED_MOTIVATION_EPOCH)
            prefs.remove(Keys.CACHED_MOTIVATION_CONTEXT)
        }
    }
}
