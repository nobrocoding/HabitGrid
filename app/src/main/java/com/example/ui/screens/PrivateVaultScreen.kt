package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.HabitExceptionEntity
import com.example.data.local.HabitWithLogs
import com.example.data.local.TaskEntity
import com.example.data.local.TrackingType
import com.example.data.local.UserPreferences
import com.example.domain.PlanAndTasksDomain
import com.example.domain.StreakCalculator
import com.example.security.AppLockManager
import com.example.security.AuthAvailability
import com.example.security.VaultPinHasher
import com.example.security.VaultUnlockMethod
import com.example.security.findFragmentActivity
import com.example.ui.components.IconRegistry
import com.example.ui.theme.LocalHighContrast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private enum class VaultTab(val label: String) {
    HABITS("Hidden Habits"),
    TASKS("Hidden Tasks")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateVaultScreen(
    isUnlocked: Boolean,
    onUnlockSuccess: () -> Unit,
    onBack: () -> Unit,
    preferences: UserPreferences,
    today: LocalDate,
    exceptions: List<HabitExceptionEntity>,
    hiddenHabits: List<HabitWithLogs>,
    hiddenTasks: List<TaskEntity>,
    onVerifyPin: suspend (String) -> Boolean,
    onSaveCustomPin: suspend (String) -> Boolean,
    onRemoveCustomPin: () -> Unit,
    onSetUnlockMethod: (String) -> Unit,
    onToggleHabitToday: (Long) -> Unit,
    onIncrementHabitToday: (Long) -> Unit,
    onDecrementHabitToday: (Long) -> Unit,
    onUnhideHabit: (Long) -> Unit,
    onToggleTaskCompleted: (Long) -> Unit,
    onUnhideTask: (Long) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onCreateHiddenHabit: () -> Unit,
    onCreateHiddenTask: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val windowInfo = LocalWindowInfo.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current

    val unlockMethod = remember(preferences.vaultUnlockMethodName, preferences.vaultHasCustomPin) {
        val m = VaultUnlockMethod.fromName(preferences.vaultUnlockMethodName)
        if (m == VaultUnlockMethod.CUSTOM_PIN && !preferences.vaultHasCustomPin) {
            VaultUnlockMethod.BIOMETRIC
        } else m
    }
    val deviceAuthAvailability = remember(context, windowInfo.isWindowFocused) {
        AppLockManager.checkAvailability(context)
    }

    var selectedTab by remember { mutableStateOf(VaultTab.HABITS) }
    var showSecuritySheet by remember { mutableStateOf(false) }
    var securitySheetInitialStep by remember { mutableIntStateOf(0) }

    // Trigger biometric prompt only once the Activity window actually has focus
    var biometricError by remember { mutableStateOf<String?>(null) }
    var didAutoPrompt by remember { mutableStateOf(false) }

    fun launchVaultBiometric(deviceCredentialOnly: Boolean = false) {
        biometricError = null
        val availability = AppLockManager.checkAvailability(context)
        if (availability !is AuthAvailability.Available) {
            biometricError = "No phone screen lock is set. Set up a Custom In-App PIN for Private Vault below, or add a screen lock in Android Settings."
            return
        }
        val hostActivity = activity ?: context.findFragmentActivity()
        if (hostActivity == null) {
            biometricError = "Unable to launch phone authentication. Please reopen Private Vault and try again."
            return
        }
        AppLockManager.authenticate(
            activity = hostActivity,
            title = "Unlock Private Vault",
            subtitle = if (deviceCredentialOnly) {
                "Enter your phone PIN, pattern, or password"
            } else {
                "Confirm your identity to access hidden items"
            },
            deviceCredentialOnly = deviceCredentialOnly,
            onSuccess = {
                biometricError = null
                onUnlockSuccess()
            },
            onError = { err -> biometricError = err }
        )
    }

    LaunchedEffect(isUnlocked, unlockMethod, windowInfo.isWindowFocused) {
        if (!isUnlocked &&
            unlockMethod == VaultUnlockMethod.BIOMETRIC &&
            windowInfo.isWindowFocused &&
            !didAutoPrompt &&
            deviceAuthAvailability is AuthAvailability.Available
        ) {
            didAutoPrompt = true
            delay(120L)
            launchVaultBiometric(deviceCredentialOnly = false)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = scheme.surface,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Private Vault",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("vault_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Lock and go back"
                        )
                    }
                },
                actions = {
                    if (isUnlocked) {
                        IconButton(
                            onClick = {
                                securitySheetInitialStep = 0
                                showSecuritySheet = true
                            },
                            modifier = Modifier.testTag("vault_security_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = "Vault security settings"
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (isUnlocked) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            VaultTab.HABITS -> onCreateHiddenHabit()
                            VaultTab.TASKS -> onCreateHiddenTask()
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("vault_add_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (selectedTab == VaultTab.HABITS) "New hidden habit" else "New hidden task"
                    )
                }
            }
        }
    ) { innerPadding ->
        if (!isUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (unlockMethod == VaultUnlockMethod.CUSTOM_PIN) {
                    VaultPinKeypad(
                        title = "Enter Vault Passcode",
                        subtitle = "Exclusive to HabitGrid",
                        expectedLength = preferences.vaultPinLength,
                        onSubmit = { entered ->
                            val ok = onVerifyPin(entered)
                            if (ok) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onUnlockSuccess()
                            }
                            ok
                        }
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = scheme.surfaceContainer,
                        border = BorderStroke(
                            if (highContrast) 1.5.dp else 1.dp,
                            if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_brand_mark),
                                contentDescription = "HabitGrid icon",
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Text(
                                text = "Private Vault Locked",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = scheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = when {
                                    biometricError != null -> biometricError!!
                                    deviceAuthAvailability !is AuthAvailability.Available ->
                                        "Private Vault works independently of App Lock. Set a Custom In-App PIN below or add a phone screen lock."
                                    else -> "Use your phone fingerprint or device PIN to continue. Works independently of App Lock."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (biometricError != null) scheme.error else scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (deviceAuthAvailability is AuthAvailability.Available) {
                                Button(
                                    onClick = { launchVaultBiometric(deviceCredentialOnly = false) },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("vault_biometric_unlock_button")
                                ) {
                                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (biometricError != null) "Try Again" else "Unlock", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { launchVaultBiometric(deviceCredentialOnly = true) },
                                    shape = CircleShape,
                                    border = BorderStroke(
                                        width = if (highContrast) 1.5.dp else 1.dp,
                                        color = if (highContrast) scheme.outline else scheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("vault_use_device_pin_button")
                                ) {
                                    Icon(Icons.Rounded.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Use Device PIN", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        securitySheetInitialStep = 1
                                        showSecuritySheet = true
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("vault_setup_custom_pin_button")
                                ) {
                                    Icon(Icons.Rounded.Pin, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Set Up Custom In-App PIN", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    VaultTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = selectedTab == tab,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                selectedTab = tab
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, VaultTab.entries.size),
                            modifier = Modifier.testTag("vault_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                when (selectedTab) {
                    VaultTab.HABITS -> {
                        if (hiddenHabits.isEmpty()) {
                            VaultEmptyState(
                                title = "No hidden habits",
                                subtitle = "Hide any habit from its edit sheet, or tap + to add one here."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(hiddenHabits, key = { it.habit.id }) { hwl ->
                                    val habit = hwl.habit
                                    val logsMap = remember(hwl.logs) { StreakCalculator.logEntitiesByEpochDay(hwl.logs) }
                                    val todayLog = logsMap[today.toEpochDay()]
                                    val isDone = StreakCalculator.isSatisfied(habit, todayLog)
                                    val streak = StreakCalculator.calculateCurrentStreakFromLogs(
                                        habit = habit,
                                        logsByDay = logsMap,
                                        today = today,
                                        weekStartDay = preferences.weekStartDay.dayOfWeek,
                                        globalVacationEnabled = preferences.vacationModeEnabled,
                                        globalVacationSinceEpochDay = preferences.vacationSinceEpochDay,
                                        exceptions = exceptions
                                    )
                                    val accent = Color(habit.colorArgb)
                                    Surface(
                                        shape = RoundedCornerShape(22.dp),
                                        color = scheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            if (highContrast) 1.5.dp else 1.dp,
                                            if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = IconRegistry.iconFor(habit.iconKey),
                                                    contentDescription = null,
                                                    tint = accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = habit.name,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                                        contentDescription = null,
                                                        tint = if (streak > 0) accent else scheme.onSurfaceVariant,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "$streak day streak",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                        color = scheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (habit.trackingType == TrackingType.COUNTABLE) {
                                                IconButton(onClick = { onDecrementHabitToday(habit.id) }) {
                                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                                                }
                                                IconButton(onClick = { onIncrementHabitToday(habit.id) }) {
                                                    Icon(Icons.Rounded.Add, contentDescription = "Increase")
                                                }
                                            } else {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isDone) accent else scheme.surfaceContainerHigh,
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            onToggleHabitToday(habit.id)
                                                        }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "Toggle done",
                                                            tint = if (isDone) Color.White else scheme.onSurfaceVariant,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            IconButton(
                                                onClick = { onUnhideHabit(habit.id) },
                                                modifier = Modifier.testTag("unhide_habit_${habit.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Visibility,
                                                    contentDescription = "Unhide habit",
                                                    tint = scheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VaultTab.TASKS -> {
                        if (hiddenTasks.isEmpty()) {
                            VaultEmptyState(
                                title = "No hidden tasks",
                                subtitle = "Hide any task from its editor, or tap + to create a private task."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(hiddenTasks, key = { it.id }) { task ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = scheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            if (highContrast) 1.5.dp else 1.dp,
                                            if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { onEditTask(task) }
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
                                                color = if (task.isCompleted) scheme.primary else scheme.surfaceContainerHigh,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        onToggleTaskCompleted(task.id)
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (task.isCompleted) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = scheme.onPrimary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = task.title,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                                                    ),
                                                    color = if (task.isCompleted) scheme.onSurfaceVariant else scheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                task.dueLocalDate()?.let { d ->
                                                    Text(
                                                        text = PlanAndTasksDomain.formatShortDate(d),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = scheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onUnhideTask(task.id) },
                                                modifier = Modifier.testTag("unhide_task_${task.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Visibility,
                                                    contentDescription = "Unhide task",
                                                    tint = scheme.primary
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
        }
    }

    if (showSecuritySheet) {
        VaultSecuritySettingsSheet(
            currentMethod = unlockMethod,
            hasCustomPin = preferences.vaultHasCustomPin,
            initialStep = securitySheetInitialStep,
            onDismiss = {
                showSecuritySheet = false
                securitySheetInitialStep = 0
            },
            onSelectBiometric = {
                onSetUnlockMethod(VaultUnlockMethod.BIOMETRIC.name)
                showSecuritySheet = false
                securitySheetInitialStep = 0
            },
            onRemovePin = {
                onRemoveCustomPin()
                showSecuritySheet = false
                securitySheetInitialStep = 0
            },
            onSaveNewPin = { pin ->
                scope.launch {
                    val saved = onSaveCustomPin(pin)
                    if (saved) {
                        showSecuritySheet = false
                        securitySheetInitialStep = 0
                        onUnlockSuccess()
                    }
                }
            }
        )
    }
}

@Composable
private fun VaultEmptyState(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun VaultPinKeypad(
    title: String,
    subtitle: String,
    expectedLength: Int,
    onSubmit: suspend (String) -> Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var digits by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var cooldownUntilMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isVerifying by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(cooldownUntilMs) {
        while (cooldownUntilMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    val cooldownSecondsLeft = ((cooldownUntilMs - nowMs).coerceAtLeast(0L) / 1000L).toInt()
    val inCooldown = cooldownSecondsLeft > 0

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_brand_mark),
            contentDescription = "HabitGrid icon",
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = scheme.onSurface
            )
            Text(
                text = when {
                    inCooldown -> "Too many attempts · try again in ${cooldownSecondsLeft}s"
                    errorMessage != null -> errorMessage!!
                    else -> subtitle
                },
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (inCooldown || errorMessage != null) scheme.error else scheme.onSurfaceVariant
            )
        }

        // Digit dots with shake animation
        Row(
            modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(expectedLength.coerceIn(4, 6)) { idx ->
                val filled = idx < digits.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                filled -> scheme.primary
                                highContrast -> scheme.outline.copy(alpha = 0.55f)
                                else -> scheme.surfaceContainerHighest
                            }
                        )
                )
            }
        }

        // Frosted numeric keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "DEL")
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { key ->
                        if (key.isEmpty()) {
                            Spacer(modifier = Modifier.size(68.dp))
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    if (highContrast) 1.5.dp else 1.dp,
                                    if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !inCooldown && !isVerifying) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        errorMessage = null
                                        if (key == "DEL") {
                                            if (digits.isNotEmpty()) digits = digits.dropLast(1)
                                        } else if (digits.length < expectedLength) {
                                            digits += key
                                            if (digits.length == expectedLength) {
                                                val candidate = digits
                                                isVerifying = true
                                                scope.launch {
                                                    val ok = onSubmit(candidate)
                                                    isVerifying = false
                                                    if (!ok) {
                                                        digits = ""
                                                        failedAttempts++
                                                        errorMessage = "Incorrect passcode"
                                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                        if (failedAttempts >= VaultPinHasher.MAX_FAILED_ATTEMPTS) {
                                                            cooldownUntilMs = System.currentTimeMillis() + VaultPinHasher.COOLDOWN_MILLIS
                                                            failedAttempts = 0
                                                        }
                                                        shakeOffset.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = keyframes {
                                                                durationMillis = 320
                                                                -18f at 40
                                                                18f at 100
                                                                -12f at 160
                                                                12f at 220
                                                                -6f at 270
                                                                0f at 320
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "DEL") {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Backspace",
                                            tint = scheme.onSurface
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = scheme.onSurface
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultSecuritySettingsSheet(
    currentMethod: VaultUnlockMethod,
    hasCustomPin: Boolean,
    initialStep: Int = 0,
    onDismiss: () -> Unit,
    onSelectBiometric: () -> Unit,
    onRemovePin: () -> Unit,
    onSaveNewPin: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme
    var settingPinStep by remember(initialStep) { mutableIntStateOf(initialStep) } // 0 = menu, 1 = enter, 2 = confirm
    var firstPin by remember { mutableStateOf("") }
    var targetLength by remember { mutableIntStateOf(4) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (settingPinStep == 0) {
                Text(
                    text = "Vault Security",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectBiometric() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = currentMethod == VaultUnlockMethod.BIOMETRIC, onClick = onSelectBiometric)
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = scheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fingerprint / Biometrics", fontWeight = FontWeight.Bold)
                            Text("Uses your phone's secure lock", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { settingPinStep = 1 }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = currentMethod == VaultUnlockMethod.CUSTOM_PIN, onClick = { settingPinStep = 1 })
                        Icon(Icons.Rounded.Pin, contentDescription = null, tint = scheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Exclusive In-App Passcode", fontWeight = FontWeight.Bold)
                            Text(
                                if (hasCustomPin) "Tap to change your 4–6 digit PIN" else "Set a separate 4–6 digit HabitGrid PIN",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (hasCustomPin) {
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    OutlinedButton(
                        onClick = onRemovePin,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Remove PIN & Use Fingerprint", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { settingPinStep = 0; firstPin = "" }) {
                        Text("Back")
                    }
                    if (settingPinStep == 1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(4, 6).forEach { len ->
                                OutlinedButton(
                                    onClick = { targetLength = len },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        "${len}-digit",
                                        fontWeight = if (targetLength == len) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (targetLength == len) scheme.primary else scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                VaultPinKeypad(
                    title = if (settingPinStep == 1) "Create Passcode" else "Confirm Passcode",
                    subtitle = if (settingPinStep == 1) "Choose a $targetLength-digit PIN for Private Vault" else "Re-enter your PIN to confirm",
                    expectedLength = targetLength,
                    onSubmit = { entered ->
                        if (settingPinStep == 1) {
                            firstPin = entered
                            settingPinStep = 2
                            true
                        } else if (entered == firstPin) {
                            onSaveNewPin(entered)
                            true
                        } else {
                            false
                        }
                    }
                )
            }
        }
    }
}
