package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.HabitWithLogs
import com.example.data.local.UserPreferences
import com.example.data.local.WeekStartDay
import com.example.domain.DailyCompletionPoint
import com.example.domain.DayOfWeekPattern
import com.example.domain.HabitAverageTime
import com.example.domain.MonthlyComparisonPoint
import com.example.domain.RankedHabitStat
import com.example.domain.StatsCalculator
import com.example.domain.StatsSnapshot
import com.example.domain.StreakCalculator
import com.example.ui.AiInsightUiState
import com.example.ui.components.AiInsightsCard
import com.example.ui.components.CleanDaysHeatmapCard
import com.example.ui.components.FloatingLiquidGlassHeader
import com.example.ui.components.IconRegistry
import com.example.ui.components.LiquidGlassCoinPill
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.SlidingSegmentedTrack
import com.example.ui.components.bindToScroll
import com.example.ui.components.liquidGlassSource
import com.example.ui.components.rememberLiquidGlassBackdrop
import com.example.ui.theme.HabitPalettes
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MotionTokens
import com.example.ui.theme.pressBounce
import androidx.compose.foundation.interaction.MutableInteractionSource
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private enum class StatsRange(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    habitsWithLogs: List<HabitWithLogs>,
    today: LocalDate,
    preferences: UserPreferences,
    weekStartDay: WeekStartDay,
    coinBalance: Int,
    aiInsightState: AiInsightUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onHabitClick: (Long) -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSettings: () -> Unit,
    onAskGemini: (StatsSnapshot, String?) -> Unit,
    exceptions: List<com.example.data.local.HabitExceptionEntity> = emptyList(),
    coinTransactions: List<com.example.data.local.ReviveCoinTransactionEntity> = emptyList(),
    onOpenWrapped: (com.example.domain.WrappedSummary) -> Unit = {},
    motivationLine: String? = null,
    onSaveQuitCleanStatus: ((habitId: Long, epochDay: Long, cleanStatus: Int, note: String?) -> Unit)? = null,
    onSaveDayCountDecimal: ((habitId: Long, epochDay: Long, value: Double) -> Unit)? = null,
    onSaveDayNote: ((habitId: Long, epochDay: Long, note: String?) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val backdrop = rememberLiquidGlassBackdrop()
    backdrop.bindToScroll(listState)
    val density = LocalDensity.current
    val view = LocalView.current
    val collapseRangePx = remember(density) { with(density) { 68.dp.toPx() } }
    val scrollFraction by remember(collapseRangePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
        }
    }
    var selectedRange by remember { mutableStateOf(StatsRange.MONTH) }
    var showCleanDaysOnly by remember { mutableStateOf(false) }
    val activeQuitHabits = remember(habitsWithLogs) {
        habitsWithLogs.filter { it.habit.isQuitHabit && !it.habit.isArchived && !it.habit.isHidden }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val highContrast = LocalHighContrast.current
    val isDark = LocalIsDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val coinTokens = remember(isDark, highContrast) { HabitPalettes.coinTokens(isDark, highContrast) }

    val stats = remember(
        habitsWithLogs,
        today,
        weekStartDay,
        exceptions,
        preferences.vacationModeEnabled,
        preferences.vacationSinceEpochDay
    ) {
        StatsCalculator.compute(
            habitsWithLogs = habitsWithLogs,
            today = today,
            weekStartDay = weekStartDay.dayOfWeek,
            exceptions = exceptions,
            globalVacationEnabled = preferences.vacationModeEnabled,
            globalVacationSinceEpochDay = preferences.vacationSinceEpochDay
        )
    }

    val bestCurrentStreak = remember(stats.rankedHabits) {
        stats.rankedHabits.maxOfOrNull { it.currentStreak } ?: 0
    }
    val daysToNextCoin = remember(bestCurrentStreak) {
        val milestone = StreakCalculator.computeMilestoneProgress(bestCurrentStreak)
        (30 - milestone.daysIntoCycle).coerceAtLeast(1)
    }

    val cardBorder = BorderStroke(
        width = if (highContrast) 1.5.dp else 0.75.dp,
        color = if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.65f)
    )
    val tintedCardColor = if (highContrast) {
        scheme.surfaceContainerHigh
    } else {
        scheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.50f)
    }
    val tintedCardBorder = BorderStroke(
        width = if (highContrast) 1.5.dp else 0.75.dp,
        color = if (highContrast) scheme.outline else scheme.primary.copy(alpha = 0.14f)
    )

    val ambientGlowBrush = remember(scheme.primary, isDark, highContrast) {
        if (highContrast) null
        else Brush.radialGradient(
            colors = listOf(
                scheme.primary.copy(alpha = if (isDark) 0.10f else 0.07f),
                Color.Transparent
            ),
            radius = 900f
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = scheme.surface
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (ambientGlowBrush != null) Modifier.background(ambientGlowBrush) else Modifier)
                    .liquidGlassSource(backdrop)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = statusBarTop + 112.dp,
                        bottom = navBarBottom + 36.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!stats.hasActiveHabits) {
                        item(key = "stats_empty") {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = scheme.surfaceContainerLow,
                                border = cardBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp)
                                    .testTag("stats_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 44.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = scheme.primaryContainer,
                                        modifier = Modifier.size(72.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.BarChart,
                                                contentDescription = null,
                                                tint = scheme.onPrimaryContainer,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "No insights yet",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = scheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Add an active habit and log a few days to unlock weekly trends, monthly comparisons, and yearly projections.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        // 0. Toggleable "Clean Days Only" 365-day Quit Heatmap switch
                        if (activeQuitHabits.isNotEmpty()) {
                            item(key = "clean_days_toggle") {
                                Surface(
                                    shape = CircleShape,
                                    color = if (showCleanDaysOnly) scheme.primaryContainer else scheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = if (highContrast) 1.5.dp else 0.75.dp,
                                        color = if (showCleanDaysOnly) scheme.primary.copy(alpha = 0.4f) else scheme.outlineVariant.copy(alpha = 0.65f)
                                    ),
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        showCleanDaysOnly = !showCleanDaysOnly
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("stats_clean_days_only_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Clean Days Only (${activeQuitHabits.size} Quit)",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (showCleanDaysOnly) scheme.onPrimaryContainer else scheme.onSurface
                                        )
                                        androidx.compose.material3.Switch(
                                            checked = showCleanDaysOnly,
                                            onCheckedChange = { checked ->
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                showCleanDaysOnly = checked
                                            },
                                            modifier = Modifier.testTag("stats_clean_days_only_switch")
                                        )
                                    }
                                }
                            }
                        }

                        if (showCleanDaysOnly && activeQuitHabits.isNotEmpty()) {
                            item(key = "clean_days_365_heatmap") {
                                CleanDaysHeatmapCard(
                                    quitHabitsWithLogs = activeQuitHabits,
                                    today = today,
                                    weekStartDay = weekStartDay.dayOfWeek,
                                    globalVacationEnabled = preferences.vacationModeEnabled,
                                    globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                                    exceptions = exceptions,
                                    onSaveQuitCleanStatus = onSaveQuitCleanStatus,
                                    onSaveDayCountDecimal = onSaveDayCountDecimal,
                                    onSaveDayNote = onSaveDayNote,
                                    onHabitClick = onHabitClick
                                )
                            }

                            itemsIndexed(activeQuitHabits, key = { _, hwl -> "quit_stat_${hwl.habit.id}" }) { _, hwl ->
                                val logsMap = remember(hwl.logs) { StreakCalculator.logEntitiesByEpochDay(hwl.logs) }
                                val cleanStreak = remember(hwl, today, weekStartDay, exceptions, preferences.vacationModeEnabled, preferences.vacationSinceEpochDay) {
                                    StreakCalculator.calculateCurrentStreakFromLogs(
                                        habit = hwl.habit,
                                        logsByDay = logsMap,
                                        today = today,
                                        weekStartDay = weekStartDay.dayOfWeek,
                                        globalVacationEnabled = preferences.vacationModeEnabled,
                                        globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                                        exceptions = exceptions
                                    )
                                }
                                val rowAccent = remember(hwl.habit.colorArgb) { Color(hwl.habit.colorArgb) }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = scheme.surfaceContainerLow,
                                    border = cardBorder,
                                    onClick = { onHabitClick(hwl.habit.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = rowAccent.copy(alpha = 0.16f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = IconRegistry.iconFor(hwl.habit.iconKey),
                                                    contentDescription = null,
                                                    tint = rowAccent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = hwl.habit.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = scheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (cleanStreak == 1) "1 day clean" else "$cleanStreak days clean",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = rowAccent
                                        )
                                    }
                                }
                            }
                        } else {
                        // 1. Week / Month / Year Segmented Pill Control
                        item(key = "range_selector") {
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainer,
                                border = BorderStroke(
                                    width = if (highContrast) 1.25.dp else 0.75.dp,
                                    color = if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stats_range_selector")
                            ) {
                                SlidingSegmentedTrack(
                                    selectedIndex = StatsRange.entries.indexOf(selectedRange).coerceAtLeast(0),
                                    itemCount = StatsRange.entries.size,
                                    indicatorColor = scheme.primary,
                                    height = 48.dp,
                                    spacing = 4.dp,
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    StatsRange.entries.forEach { range ->
                                        val selected = selectedRange == range
                                        val interaction = remember(range) { MutableInteractionSource() }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .pressBounce(interaction, pressedScale = 0.96f)
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = interaction,
                                                    indication = androidx.compose.material3.ripple(bounded = true)
                                                ) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    selectedRange = range
                                                }
                                                .testTag("stats_range_${range.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = range.label,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                                ),
                                                color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Hero Consistency Score Card + Compact Revive Coins Card
                        item(key = "kpi_row") {
                            val activeScore: Int? = when (selectedRange) {
                                StatsRange.WEEK -> stats.weeklyScorePercent
                                StatsRange.MONTH -> stats.monthlyScorePercent
                                StatsRange.YEAR -> stats.yearlyScorePercent
                            }
                            val activeDelta: Int? = when (selectedRange) {
                                StatsRange.WEEK -> stats.weekOverWeekDeltaPercent
                                StatsRange.MONTH -> stats.monthScoreDeltaPercent
                                StatsRange.YEAR -> stats.yearOverYearDeltaPercent
                            }
                            val activePeriodLabel = when (selectedRange) {
                                StatsRange.WEEK -> "This Week"
                                StatsRange.MONTH -> "This Month"
                                StatsRange.YEAR -> "Year to Date"
                            }
                            val activeComparisonLabel = when (selectedRange) {
                                StatsRange.WEEK -> "vs last week"
                                StatsRange.MONTH -> "vs ${today.minusMonths(1).month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"
                                StatsRange.YEAR -> "vs ${today.year - 1}"
                            }
                            val activeDone = when (selectedRange) {
                                StatsRange.WEEK -> stats.weeklyTotalCompletions
                                StatsRange.MONTH -> stats.currentMonthCheckIns
                                StatsRange.YEAR -> stats.yearlyTotalCompletions
                            }
                            val activePossible = when (selectedRange) {
                                StatsRange.WEEK -> stats.weeklyPossibleCompletions
                                StatsRange.MONTH -> stats.currentMonthPossibleCompletions
                                StatsRange.YEAR -> stats.yearlyPossibleCompletions
                            }
                            val formattedDone = remember(activeDone) {
                                NumberFormat.getIntegerInstance(Locale.getDefault()).format(activeDone)
                            }
                            val formattedPossible = remember(activePossible) {
                                NumberFormat.getIntegerInstance(Locale.getDefault()).format(activePossible)
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ConsistencyScoreHeroCard(
                                    scorePercent = activeScore,
                                    deltaPercent = activeDelta,
                                    periodLabel = activePeriodLabel,
                                    comparisonLabel = activeComparisonLabel,
                                    progressDetail = if (activePossible <= 0) {
                                        "No scheduled days due yet"
                                    } else {
                                        "$formattedDone of $formattedPossible scheduled"
                                    },
                                    cardColor = tintedCardColor,
                                    cardBorder = tintedCardBorder,
                                    isDark = isDark,
                                    highContrast = highContrast,
                                    motivationLine = motivationLine
                                )

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = scheme.surfaceContainerLow,
                                    border = cardBorder,
                                    onClick = onOpenWallet,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stats_coins_kpi_card")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = coinTokens.accent.copy(alpha = if (highContrast) 0.24f else 0.14f),
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MonetizationOn,
                                                    contentDescription = "Revive Coins",
                                                    tint = coinTokens.accent,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Revive Coins",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = scheme.onSurface,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${daysToNextCoin}d to next milestone coin",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = "$coinBalance",
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // 2b. Frosted-glass HabitGrid Wrapped Entry Card
                        item(key = "wrapped_banner") {
                            val wrappedScope = androidx.compose.runtime.rememberCoroutineScope()
                            var loadingPeriodKey by remember { mutableStateOf<String?>(null) }
                            val wrappedPeriods = remember(habitsWithLogs, today) {
                                com.example.domain.WrappedCalculator.discoverPeriods(habitsWithLogs, today)
                            }
                            WrappedEntryCard(
                                periods = wrappedPeriods,
                                loadingPeriodKey = loadingPeriodKey,
                                cardColor = scheme.surfaceContainerLow,
                                cardBorder = cardBorder,
                                isDark = isDark,
                                highContrast = highContrast,
                                onSelectPeriod = { period ->
                                    if (loadingPeriodKey != null) return@WrappedEntryCard
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    loadingPeriodKey = period.storageKey
                                    val snapshotHabits = habitsWithLogs
                                    val snapshotCoins = coinTransactions
                                    val snapshotExceptions = exceptions
                                    val snapshotWeekStart = weekStartDay.dayOfWeek
                                    val snapshotVacation = preferences.vacationModeEnabled
                                    val snapshotVacationSince = preferences.vacationSinceEpochDay
                                    wrappedScope.launch {
                                        val summary = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                            com.example.domain.WrappedCalculator.compute(
                                                habitsWithLogs = snapshotHabits,
                                                coinTransactions = snapshotCoins,
                                                period = period,
                                                today = today,
                                                weekStartDay = snapshotWeekStart,
                                                exceptions = snapshotExceptions,
                                                globalVacationEnabled = snapshotVacation,
                                                globalVacationSinceEpochDay = snapshotVacationSince
                                            )
                                        }
                                        loadingPeriodKey = null
                                        onOpenWrapped(summary)
                                    }
                                }
                            )
                        }

                        // 3. Weekly Performance / 6-Month Chart Card (Capsule Bars)
                        item(key = "primary_chart_card") {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = scheme.surfaceContainerLow,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    if (selectedRange == StatsRange.YEAR) {
                                        Text(
                                            text = "6-Month Trend",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = scheme.onSurface
                                        )
                                        Text(
                                            text = "Monthly consistency score comparison",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        MonthlyComparisonChart(
                                            months = stats.monthlyHistory,
                                            highContrast = highContrast
                                        )
                                    } else {
                                        Text(
                                            text = "${stats.weeklyTotalCompletions} completions this week",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = scheme.onSurface
                                        )
                                        Text(
                                            text = "Weekly Performance",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(18.dp))
                                        WeeklyCapsuleBarChart(
                                            points = stats.weeklyPoints,
                                            highContrast = highContrast
                                        )
                                    }
                                }
                            }
                        }

                        // 4. Yearly Projection Tonal Card with Smooth Gradient Area Curve
                        item(key = "yearly_projection") {
                            val formattedCheckIns = remember(stats.yearlyProjection.projectedAnnualCheckIns) {
                                NumberFormat.getIntegerInstance(Locale.getDefault())
                                    .format(stats.yearlyProjection.projectedAnnualCheckIns)
                            }
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = tintedCardColor,
                                border = tintedCardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
                                ) {
                                    Text(
                                        text = "Yearly Projection",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = scheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$formattedCheckIns completions",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = scheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = scheme.primary.copy(alpha = if (highContrast) 0.2f else 0.12f)
                                    ) {
                                        Text(
                                            text = "+${stats.yearlyProjection.estimatedReviveCoinsNext12Months} Revive Coins",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = if (highContrast) scheme.onSurface else scheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    ProjectionAreaCurve(
                                        lineColor = scheme.primary,
                                        monthlyHistory = stats.monthlyHistory,
                                        projectedEndRate = stats.yearlyProjection.projectedYearEndRatePercent
                                    )
                                }
                            }
                        }

                        // 5. AI Insight Subtle Glass Card
                        item(key = "ai_insights") {
                            AiInsightsCard(
                                preferences = preferences,
                                stats = stats,
                                aiState = aiInsightState,
                                onAskGemini = { q -> onAskGemini(stats, q) },
                                onOpenSettings = onOpenSettings
                            )
                        }

                        // 6. Optional secondary rhythm card on Month/Week views
                        if (selectedRange != StatsRange.WEEK) {
                            item(key = "time_of_day_patterns") {
                                TimeOfDayPatternsCard(
                                    patterns = stats.dayOfWeekPatterns,
                                    averageTimes = stats.habitAverageTimes,
                                    strongestDay = stats.strongestDayOfWeek?.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                                    weakestDay = stats.weakestDayOfWeek?.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                                    highContrast = highContrast,
                                    cardBorder = cardBorder
                                )
                            }
                        }

                        // 7. Top Habits Clean Ranked List
                        item(key = "breakdown_header") {
                            Text(
                                text = "Top Habits",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                            )
                        }

                        item(key = "top_habits_card") {
                            val sortedRanked = remember(stats.rankedHabits, selectedRange) {
                                stats.rankedHabits.sortedWith(
                                    compareByDescending<RankedHabitStat> { stat ->
                                        when (selectedRange) {
                                            StatsRange.WEEK -> stat.weekConsistencyPercent ?: -1
                                            StatsRange.MONTH -> stat.monthConsistencyPercent ?: -1
                                            StatsRange.YEAR -> stat.yearConsistencyPercent ?: -1
                                        }
                                    }.thenByDescending { it.currentStreak }
                                        .thenBy { it.habitWithLogs.habit.name.lowercase() }
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = scheme.surfaceContainerLow,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    sortedRanked.forEachIndexed { idx, ranked ->
                                        RankedHabitRow(
                                            stat = ranked,
                                            selectedRange = selectedRange,
                                            highContrast = highContrast,
                                            onClick = { onHabitClick(ranked.habitWithLogs.habit.id) }
                                        )
                                        if (idx < sortedRanked.lastIndex) {
                                            HorizontalDivider(
                                                color = scheme.outlineVariant.copy(alpha = if (highContrast) 0.9f else 0.45f),
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }

            // Soft progressive blur + fade scrim strictly behind the status bar / camera cutout
            com.example.ui.components.StatusBarProgressiveBlurScrim(
                backdrop = backdrop,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // 100% transparent floating liquid-glass pill header (zero full-width bar)
            FloatingLiquidGlassHeader(
                backdrop = backdrop,
                title = "Stats",
                scrollFraction = scrollFraction,
                leadingIcon = {
                    LiquidGlassIconButton(
                        backdrop = backdrop,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to habits",
                        onClick = onBack,
                        modifier = Modifier.testTag("stats_back_button")
                    )
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            ) {
                LiquidGlassCoinPill(
                    backdrop = backdrop,
                    balance = coinBalance,
                    onClick = onOpenWallet
                )
                LiquidGlassIconButton(
                    backdrop = backdrop,
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Appearance and settings",
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("stats_settings_button")
                )
            }
        }
    }
}

@Composable
private fun WeeklyCapsuleBarChart(
    points: List<DailyCompletionPoint>,
    highContrast: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        points.forEach { point ->
            val targetFraction = if (point.isFuture) 0f else point.rateFraction
            val animated by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "weekly_capsule_bar"
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(94.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            scheme.surfaceContainer.copy(alpha = if (point.isFuture) 0.5f else 0.95f)
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (animated > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(animated.coerceAtLeast(0.14f))
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (point.isToday || highContrast) scheme.primary
                                    else scheme.primary.copy(alpha = 0.88f)
                                )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = point.label.take(1),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (point.isToday) FontWeight.ExtraBold else FontWeight.Medium
                    ),
                    color = if (point.isToday) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ProjectionAreaCurve(
    lineColor: Color,
    monthlyHistory: List<MonthlyComparisonPoint>,
    projectedEndRate: Int
) {
    val points = remember(monthlyHistory, projectedEndRate) {
        val hist = monthlyHistory.map { (it.completionRatePercent / 100f).coerceIn(0.08f, 1f) }
        val base = if (hist.size >= 3) hist else listOf(0.18f, 0.24f, 0.32f, 0.45f)
        val end = (projectedEndRate / 100f).coerceIn(0.45f, 0.98f)
        base.mapIndexed { idx, v ->
            val ramp = idx.toFloat() / base.size.toFloat()
            (v * 0.45f + ramp * end * 0.65f).coerceIn(0.08f, 0.96f)
        } + listOf(end)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        if (points.size < 2) return@Canvas
        val stepX = size.width / (points.size - 1).toFloat()
        val coords = points.mapIndexed { i, p ->
            androidx.compose.ui.geometry.Offset(
                x = i * stepX,
                y = size.height - (p * (size.height - 6.dp.toPx())) - 3.dp.toPx()
            )
        }
        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val curr = coords[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, size.height)
            lineTo(coords.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.26f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun TimeOfDayPatternsCard(
    patterns: List<DayOfWeekPattern>,
    averageTimes: List<HabitAverageTime>,
    strongestDay: String?,
    weakestDay: String?,
    highContrast: Boolean,
    cardBorder: BorderStroke
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("time_of_day_patterns_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.secondaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = scheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Time-of-Day & Rhythm",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Strongest days & average completion times",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            if (patterns.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    patterns.forEach { p ->
                        val isBest = strongestDay != null && p.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) == strongestDay
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(scheme.surfaceContainer),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                if (p.rateFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(p.rateFraction.coerceAtLeast(0.14f))
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isBest) scheme.primary
                                                else scheme.primary.copy(alpha = if (highContrast) 1f else 0.45f)
                                            )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = p.shortLabel.take(1),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isBest) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (isBest) scheme.primary else scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (strongestDay != null || weakestDay != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = buildString {
                        strongestDay?.let { append("Strongest: $it") }
                        if (strongestDay != null && weakestDay != null) append("  ·  ")
                        weakestDay?.let { append("Most skipped: $it") }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
            }

            if (averageTimes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    averageTimes.forEach { avg ->
                        val accent = Color(avg.colorArgb)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = if (highContrast) 0.24f else 0.14f),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = IconRegistry.iconFor(avg.iconKey),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = avg.habitName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Avg ${avg.formattedTime}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyComparisonChart(
    months: List<MonthlyComparisonPoint>,
    highContrast: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        months.forEach { month ->
            val displayScore = month.consistencyScorePercent
            val animated by animateFloatAsState(
                targetValue = ((displayScore ?: 0) / 100f).coerceIn(0f, 1f),
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "monthly_bar"
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = displayScore?.let { "$it%" } ?: "—",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (month.isCurrentMonth) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.surfaceContainer),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (animated > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(animated.coerceAtLeast(0.08f))
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (month.isCurrentMonth || highContrast) scheme.primary
                                    else scheme.primary.copy(alpha = 0.55f)
                                )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = month.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (month.isCurrentMonth) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (month.isCurrentMonth) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ConsistencyScoreHeroCard(
    scorePercent: Int?,
    deltaPercent: Int?,
    periodLabel: String,
    comparisonLabel: String,
    progressDetail: String,
    cardColor: Color,
    cardBorder: BorderStroke,
    isDark: Boolean,
    highContrast: Boolean,
    motivationLine: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    val targetFraction = ((scorePercent ?: 0) / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "consistency_score_ring"
    )
    val trackColor = if (highContrast) {
        scheme.outline.copy(alpha = 0.35f)
    } else {
        scheme.onSurface.copy(alpha = if (isDark) 0.12f else 0.08f)
    }

    val hasDelta = deltaPercent != null
    val deltaPositive = (deltaPercent ?: 0) >= 0
    val trendPillBg = when {
        !hasDelta -> scheme.surfaceContainerHighest.copy(alpha = if (highContrast) 1f else 0.72f)
        highContrast -> scheme.surfaceContainerHighest
        deltaPositive -> if (isDark) Color(0xFF0E3D28) else Color(0xFFD6F5E3)
        else -> scheme.errorContainer
    }
    val trendPillFg = when {
        !hasDelta -> scheme.onSurfaceVariant
        highContrast -> scheme.onSurface
        deltaPositive -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF0D6B42)
        else -> scheme.onErrorContainer
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cardColor,
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_consistency_hero_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Consistency Score · $periodLabel",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = scorePercent?.let { "$it%" } ?: "—",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.testTag("stats_consistency_value")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = progressDetail,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!motivationLine.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        AnimatedContent(
                            targetState = motivationLine,
                            transitionSpec = {
                                fadeIn(animationSpec = MotionTokens.snappyFloat) togetherWith
                                    fadeOut(animationSpec = MotionTokens.snappyFloat)
                            },
                            label = "stats_motivation_crossfade"
                        ) { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = scheme.onSurfaceVariant.copy(alpha = if (highContrast) 1f else 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("stats_motivation_line")
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = CircleShape,
                    color = trendPillBg,
                    modifier = Modifier.testTag("stats_consistency_delta_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        if (deltaPercent != null) {
                            Icon(
                                imageVector = if (deltaPositive) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                                contentDescription = null,
                                tint = trendPillFg,
                                modifier = Modifier.size(14.dp)
                            )
                            val sign = if (deltaPercent > 0) "+" else if (deltaPercent < 0) "-" else ""
                            Text(
                                text = "$sign${abs(deltaPercent)}% $comparisonLabel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = trendPillFg,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = if (scorePercent == null) "Rest or protected days excluded" else "No prior data $comparisonLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = trendPillFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(86.dp)
                    .testTag("stats_consistency_ring")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 10.dp.toPx()
                    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    val inset = strokeWidth / 2f
                    val arcSize = androidx.compose.ui.geometry.Size(
                        width = size.width - strokeWidth,
                        height = size.height - strokeWidth
                    )
                    val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                    if (animatedFraction > 0.005f) {
                        drawArc(
                            color = scheme.primary,
                            startAngle = -90f,
                            sweepAngle = animatedFraction * 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = stroke
                        )
                    }
                }
                Icon(
                    imageVector = when {
                        scorePercent == null -> Icons.Rounded.BarChart
                        deltaPercent != null && deltaPercent < 0 -> Icons.Rounded.TrendingDown
                        else -> Icons.Rounded.TrendingUp
                    },
                    contentDescription = null,
                    tint = if (scorePercent != null) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun RankedHabitRow(
    stat: RankedHabitStat,
    selectedRange: StatsRange,
    highContrast: Boolean,
    onClick: () -> Unit
) {
    val habit = stat.habitWithLogs.habit
    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }
    val scheme = MaterialTheme.colorScheme
    val displayScore = when (selectedRange) {
        StatsRange.WEEK -> stat.weekConsistencyPercent
        StatsRange.MONTH -> stat.monthConsistencyPercent
        StatsRange.YEAR -> stat.yearConsistencyPercent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("stats_habit_row_${habit.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = if (highContrast) 0.25f else 0.14f),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = IconRegistry.iconFor(habit.iconKey),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = habit.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val unitSubtitle = remember(stat) {
                val h = stat.habitWithLogs.habit
                if (h.trackingType == com.example.data.local.TrackingType.COUNTABLE && stat.currentMonthLoggedValue > 0.0) {
                    val amount = com.example.domain.UnitCatalog.formatAmount(stat.currentMonthLoggedValue, h.unit, maxChars = 14)
                    val streakPrefix = if (stat.currentStreak > 0) "${stat.currentStreak}d streak · " else ""
                    "$streakPrefix$amount this month"
                } else if (stat.currentStreak > 0) {
                    "${stat.currentStreak}d streak · Best ${stat.longestStreak}d"
                } else null
            }
            if (unitSubtitle != null) {
                Text(
                    text = unitSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = displayScore?.let { "$it%" } ?: "—",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (displayScore != null) scheme.primary else scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WrappedEntryCard(
    periods: List<com.example.domain.WrappedPeriodOption>,
    loadingPeriodKey: String?,
    cardColor: Color,
    cardBorder: BorderStroke,
    isDark: Boolean,
    highContrast: Boolean,
    onSelectPeriod: (com.example.domain.WrappedPeriod) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val primaryPeriods = remember(periods) { periods.filter { it.isCurrent }.take(2) }
    val pastPeriods = remember(periods) { periods.filter { !it.isCurrent } }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (highContrast) cardColor else scheme.primaryContainer.copy(alpha = if (isDark) 0.28f else 0.36f),
        border = BorderStroke(
            width = if (highContrast) 1.5.dp else 0.75.dp,
            color = if (highContrast) scheme.outline else scheme.primary.copy(alpha = 0.20f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_wrapped_banner")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1A1D21),
                    border = BorderStroke(
                        width = if (highContrast) 1.25.dp else 0.75.dp,
                        color = if (highContrast) scheme.outline else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.size(44.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_mark),
                        contentDescription = "HabitGrid logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HabitGrid Wrapped",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = scheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "Replay your streaks, rhythm & shareable poster",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (primaryPeriods.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    primaryPeriods.forEachIndexed { idx, opt ->
                        val isFilled = idx == 1 || primaryPeriods.size == 1
                        val isLoading = loadingPeriodKey == opt.period.storageKey
                        Surface(
                            shape = CircleShape,
                            color = if (isFilled) scheme.primary else scheme.surfaceContainerLowest.copy(alpha = if (highContrast) 1f else 0.85f),
                            border = if (isFilled) null else cardBorder,
                            onClick = { onSelectPeriod(opt.period) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stats_wrapped_open_${opt.period.storageKey}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = if (isFilled) scheme.onPrimary else scheme.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isFilled) scheme.onPrimary else scheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (pastPeriods.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(pastPeriods.size) { index ->
                        val opt = pastPeriods[index]
                        val isPastLoading = loadingPeriodKey == opt.period.storageKey
                        Surface(
                            shape = CircleShape,
                            color = scheme.surfaceContainerLowest.copy(alpha = if (highContrast) 1f else 0.75f),
                            border = cardBorder,
                            onClick = { onSelectPeriod(opt.period) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stats_wrapped_past_${opt.period.storageKey}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                if (isPastLoading) {
                                    CircularProgressIndicator(
                                        color = scheme.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
