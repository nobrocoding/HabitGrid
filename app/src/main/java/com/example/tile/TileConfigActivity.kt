package com.example.tile

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.local.TrackingType
import com.example.di.AppContainer
import com.example.domain.UnitCatalog
import com.example.ui.components.IconRegistry
import com.example.ui.theme.HabitGridTheme
import com.example.ui.theme.LocalHighContrast
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Configuration screen opened from Settings -> Quick Settings Tile or by long-pressing
 * the HabitGrid tile in the Android Quick Settings shade (QS_TILE_PREFERENCES).
 */
class TileConfigActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = AppContainer.get(applicationContext)

        setContent {
            val preferences by container.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = com.example.data.local.UserPreferences())
            val allHabitsWithLogs by container.habitRepository.habitsWithLogs
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val exceptions by container.habitRepository.exceptions
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val scope = rememberCoroutineScope()
            val view = LocalView.current

            val activeHabits = remember(allHabitsWithLogs) {
                allHabitsWithLogs.filter { !it.habit.isArchived && !it.habit.isHidden }
            }
            val pinnedIds = remember(preferences.quickTileHabitIds, activeHabits) {
                val activeSet = activeHabits.map { it.habit.id }.toSet()
                preferences.quickTileHabitIds.filter { it in activeSet }.take(3)
            }
            val primaryHabitWithLogs = remember(pinnedIds, activeHabits, preferences.quickTileActiveIndex) {
                val resolved = pinnedIds.mapNotNull { id -> activeHabits.firstOrNull { it.habit.id == id } }
                    .ifEmpty { activeHabits.take(1) }
                if (resolved.isEmpty()) null
                else resolved[preferences.quickTileActiveIndex.coerceIn(0, resolved.lastIndex)]
            }

            HabitGridTheme(
                themeMode = preferences.themeMode,
                dynamicColor = preferences.useDynamicColor,
                seedPalette = preferences.seedPalette,
                highContrast = preferences.highContrastEnabled
            ) {
                val highContrast = LocalHighContrast.current
                val today = remember { LocalDate.now() }

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = "Quick Settings Tile",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { finish() },
                                    modifier = Modifier.testTag("qs_config_back")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 600.dp)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                // Live Tile Preview
                                val status = primaryHabitWithLogs?.let {
                                    HabitQuickTileService.resolveTodayStatus(
                                        hwl = it,
                                        today = today,
                                        globalVacationEnabled = preferences.vacationModeEnabled,
                                        globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                                        exceptions = exceptions
                                    )
                                }
                                val isActiveTile = status == HabitQuickTileService.Companion.TileDayStatus.COMPLETED
                                val previewSubtitle = if (primaryHabitWithLogs == null) {
                                    "Create a habit first"
                                } else {
                                    val h = primaryHabitWithLogs.habit
                                    val log = primaryHabitWithLogs.logs.firstOrNull { it.epochDay == today.toEpochDay() }
                                    when (status) {
                                        HabitQuickTileService.Companion.TileDayStatus.PAUSED -> "Paused"
                                        HabitQuickTileService.Companion.TileDayStatus.EXCEPTION -> "Exception"
                                        HabitQuickTileService.Companion.TileDayStatus.REST -> "Rest day"
                                        HabitQuickTileService.Companion.TileDayStatus.COMPLETED ->
                                            if (h.trackingType == TrackingType.BINARY) if (h.isQuitHabit) "Clean" else "Done"
                                            else UnitCatalog.formatProgress(log?.effectiveCount() ?: 0.0, h.effectiveDailyTarget(), h.unit, compact = true)
                                        HabitQuickTileService.Companion.TileDayStatus.PENDING ->
                                            if (h.trackingType == TrackingType.BINARY) if (h.isQuitHabit) "Slipped" else "Tap to log"
                                            else UnitCatalog.formatProgress(log?.effectiveCount() ?: 0.0, h.effectiveDailyTarget(), h.unit, compact = true)
                                        null -> "Ready"
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Tile Preview",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(24.dp),
                                            color = if (isActiveTile) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                                            border = if (highContrast && !isActiveTile) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.GridView,
                                                    contentDescription = null,
                                                    tint = if (isActiveTile) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = primaryHabitWithLogs?.habit?.name ?: "HabitGrid",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isActiveTile) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = previewSubtitle,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isActiveTile) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                                if (pinnedIds.size > 1) {
                                                    TextButton(
                                                        onClick = {
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            val nextIdx = (preferences.quickTileActiveIndex + 1) % pinnedIds.size
                                                            scope.launch {
                                                                container.preferencesRepository.setQuickTileActiveIndex(nextIdx)
                                                                HabitQuickTileService.requestRefresh(applicationContext)
                                                            }
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "Next (${(preferences.quickTileActiveIndex % pinnedIds.size) + 1}/${pinnedIds.size})",
                                                            color = if (isActiveTile) MaterialTheme.colorScheme.onPrimary
                                                            else MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Pin up to 3 habits. Tap the tile in your shade to log instantly — paused, exception, and rest days stay protected. Long-press the tile anytime to open this screen.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (primaryHabitWithLogs != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    val openIntent = Intent(this@TileConfigActivity, MainActivity::class.java).apply {
                                                        putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, primaryHabitWithLogs.habit.id)
                                                        putExtra(MainActivity.EXTRA_OPEN_DETAIL_SHEET, true)
                                                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                                    }
                                                    startActivity(openIntent)
                                                    finish()
                                                },
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("qs_config_open_primary")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Open ${primaryHabitWithLogs.habit.name}")
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Text(
                                    text = "Pinned Habits (${pinnedIds.size}/3)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                                )
                            }

                            if (activeHabits.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "No active habits yet. Create a habit in HabitGrid first, then pin it here.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(18.dp)
                                        )
                                    }
                                }
                            } else {
                                items(activeHabits, key = { it.habit.id }) { hwl ->
                                    val habit = hwl.habit
                                    val pinIndex = pinnedIds.indexOf(habit.id)
                                    val isPinned = pinIndex >= 0
                                    val isPrimary = pinIndex == 0 || (pinnedIds.isEmpty() && activeHabits.firstOrNull()?.habit?.id == habit.id)
                                    val accent = remember(habit.colorArgb) { Color(habit.colorArgb) }

                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (isPinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (highContrast) 1f else 0.45f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            width = if (isPinned) 1.5.dp else if (highContrast) 1.dp else 0.75.dp,
                                            color = if (isPinned) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                val updated = pinnedIds.toMutableList()
                                                if (isPinned) {
                                                    updated.remove(habit.id)
                                                } else if (updated.size < 3) {
                                                    updated.add(habit.id)
                                                } else {
                                                    updated[updated.lastIndex] = habit.id
                                                }
                                                scope.launch {
                                                    container.preferencesRepository.setQuickTileHabitIds(updated)
                                                    HabitQuickTileService.requestRefresh(applicationContext)
                                                }
                                            }
                                            .testTag("qs_pin_habit_${habit.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = accent.copy(alpha = 0.16f),
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = IconRegistry.iconFor(habit.iconKey),
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = habit.name,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (habit.trackingType == TrackingType.BINARY) {
                                                        if (habit.isQuitHabit) "Avoid · 1-tap clean check" else "Binary · 1-tap toggle"
                                                    } else {
                                                        "+${UnitCatalog.formatAmount(habit.effectiveQuickStep(), habit.unit)} per tap · Goal ${UnitCatalog.formatAmount(habit.effectiveDailyTarget(), habit.unit)}"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isPinned && !isPrimary) {
                                                TextButton(
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        val reordered = listOf(habit.id) + pinnedIds.filterNot { it == habit.id }
                                                        scope.launch {
                                                            container.preferencesRepository.setQuickTileHabitIds(reordered)
                                                            container.preferencesRepository.setQuickTileActiveIndex(0)
                                                            HabitQuickTileService.requestRefresh(applicationContext)
                                                        }
                                                    }
                                                ) {
                                                    Text("Make #1")
                                                }
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isPinned) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (isPrimary && isPinned) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Star,
                                                            contentDescription = "Primary tile habit",
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    } else if (isPinned) {
                                                        Text(
                                                            text = "${pinIndex + 1}",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onPrimary
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = Color.Transparent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = { finish() },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("qs_config_done")
                                ) {
                                    Text("Done")
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
