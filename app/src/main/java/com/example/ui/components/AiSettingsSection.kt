package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.SecureKeyStore
import com.example.security.AppLockManager
import com.example.security.AuthAvailability
import com.example.security.findFragmentActivity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import com.example.ai.SmartModelSwitcher
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import com.example.ai.AiBillingTier
import com.example.ai.AiLimitPresets
import com.example.ai.AiModelLimitOverride
import com.example.di.AppContainer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.GeminiInsightsClient
import com.example.ai.GeminiModelOption
import com.example.ai.TestModelResult
import com.example.data.local.UserPreferences
import com.example.ui.AiInsightUiState
import com.example.ui.theme.LocalHighContrast

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiSettingsSection(
    preferences: UserPreferences,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onLocalOnlyChange: (Boolean) -> Unit,
    onDailyTokenLimitChange: (Int) -> Unit,
    onMonthlyTokenLimitChange: (Int) -> Unit,
    onRpmLimitChange: (Int) -> Unit,
    onResetUsageCounters: () -> Unit,
    aiState: AiInsightUiState = AiInsightUiState(),
    onSelectModel: (modelId: String, displayName: String) -> Unit = { _, _ -> },
    onRefreshModels: () -> Unit = {},
    onTestModel: (modelId: String) -> Unit = {},
    onSubtleMotivationChange: (Boolean) -> Unit = {}
) {
    val highContrast = LocalHighContrast.current
    val view = LocalView.current
    var apiKeyInput by remember { mutableStateOf("") }
    var customModelInput by remember(preferences.aiSelectedModelId) {
        mutableStateOf(preferences.aiSelectedModelId)
    }
    var showModelPickerSheet by remember { mutableStateOf(false) }

    var dailyLimitInput by remember(preferences.aiDailyTokenLimit) {
        mutableStateOf(preferences.aiDailyTokenLimit.toString())
    }
    var monthlyLimitInput by remember(preferences.aiMonthlyTokenLimit) {
        mutableStateOf(preferences.aiMonthlyTokenLimit.toString())
    }

    val modelList = remember(aiState.availableModels, preferences.aiAvailableModelsCache) {
        GeminiInsightsClient.mergeWithBuiltInCatalog(
            aiState.availableModels.ifEmpty { preferences.aiAvailableModelsCache }
        )
    }

    val sectionBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = sectionBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_settings_section")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onLocalOnlyChange(!preferences.aiLocalOnlyMode)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (preferences.aiLocalOnlyMode) Icons.Rounded.Lock else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Local Only Mode",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (preferences.aiLocalOnlyMode) "Zero network calls. All stats stay offline."
                            else "Optional Gemini API analysis enabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = preferences.aiLocalOnlyMode,
                    onCheckedChange = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onLocalOnlyChange(it)
                    },
                    modifier = Modifier.testTag("ai_local_only_switch")
                )
            }

            val aiMotivationAvailable = preferences.aiHasApiKey && !preferences.aiLocalOnlyMode
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = aiMotivationAvailable) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSubtleMotivationChange(!preferences.subtleMotivationEnabled)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (aiMotivationAvailable) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "AI Motivation Lines",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (aiMotivationAvailable) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            }
                        )
                        Text(
                            text = when {
                                !preferences.aiHasApiKey -> "Requires Gemini API key"
                                preferences.aiLocalOnlyMode -> "Requires Gemini API key · turn off Local Only Mode"
                                else -> "Tailored 1-line nudges powered by your Gemini model"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = aiMotivationAvailable && preferences.subtleMotivationEnabled,
                    enabled = aiMotivationAvailable,
                    onCheckedChange = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSubtleMotivationChange(it)
                    },
                    modifier = Modifier.testTag("ai_motivation_lines_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Your Gemini API Key (Optional)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (preferences.aiHasApiKey) {
                    "Key encrypted via Android Keystore. Never exported unless you opt in."
                } else {
                    "Paste your own key to unlock pattern recognition. Stored encrypted on-device."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Biometric-gated masked saved API key row (always requires BiometricPrompt even if App Lock is OFF)
            if (preferences.aiHasApiKey) {
                val keyCtx = LocalContext.current
                val keyActivity = remember(keyCtx) { keyCtx.findFragmentActivity() }
                val clipboard = LocalClipboardManager.current
                val keyScope = rememberCoroutineScope()
                val keyPrefsRepo = remember(keyCtx) { AppContainer.get(keyCtx.applicationContext).preferencesRepository }
                val lifecycleOwner = LocalLifecycleOwner.current

                var revealedKey by remember { mutableStateOf<String?>(null) }
                var keyRevealNotice by remember { mutableStateOf<String?>(null) }
                var copiedNotice by remember { mutableStateOf(false) }

                // Auto re-mask when leaving Settings or sending the app to background
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            revealedKey = null
                            copiedNotice = false
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        revealedKey = null
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = revealedKey ?: "AIza•••••••••••",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (revealedKey != null) {
                                IconButton(
                                    onClick = {
                                        revealedKey?.let { clipboard.setText(AnnotatedString(it)) }
                                        copiedNotice = true
                                    },
                                    modifier = Modifier.testTag("ai_copy_key_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy API key",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    keyRevealNotice = null
                                    copiedNotice = false
                                    if (revealedKey != null) {
                                        revealedKey = null
                                        return@IconButton
                                    }
                                    val availability = AppLockManager.checkAvailability(keyCtx)
                                    if (availability !is AuthAvailability.Available) {
                                        keyRevealNotice = "Set a screen lock (PIN, pattern, or fingerprint) in Android Settings to reveal your saved key."
                                        return@IconButton
                                    }
                                    val hostActivity = keyActivity ?: keyCtx.findFragmentActivity()
                                    if (hostActivity == null) {
                                        keyRevealNotice = "Unable to access device authentication from this sheet. Please reopen Settings and try again."
                                        return@IconButton
                                    }
                                    AppLockManager.authenticate(
                                        activity = hostActivity,
                                        title = "Reveal Gemini API Key",
                                        subtitle = "Verify your identity to view your saved key",
                                        onSuccess = {
                                            keyScope.launch {
                                                val enc = keyPrefsRepo.getEncryptedApiKey()
                                                val dec = enc?.let { SecureKeyStore.decrypt(it) }
                                                if (!dec.isNullOrBlank()) {
                                                    revealedKey = dec
                                                } else {
                                                    keyRevealNotice = "Unable to decrypt saved key."
                                                }
                                            }
                                        },
                                        onError = { err ->
                                            keyRevealNotice = err
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("ai_reveal_key_button")
                            ) {
                                Icon(
                                    imageVector = if (revealedKey != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (revealedKey != null) "Hide API key" else "Reveal API key",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (copiedNotice) {
                            Text(
                                text = "API key copied",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        keyRevealNotice?.let { notice ->
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text(if (preferences.aiHasApiKey) "Replace saved key" else "AIza...") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_api_key_input")
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSaveApiKey(apiKeyInput)
                        apiKeyInput = ""
                    },
                    enabled = apiKeyInput.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ai_save_key_button")
                ) {
                    Text("Save Key")
                }
                if (preferences.aiHasApiKey) {
                    OutlinedButton(
                        onClick = onClearApiKey,
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_clear_key_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }

            // Customizable Gemini Model Picker (Free, Paid & Custom Model IDs)
            AnimatedVisibility(visible = preferences.aiHasApiKey || !preferences.aiLocalOnlyMode) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Gemini Model",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (highContrast) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Using: ${preferences.aiSelectedModelDisplayName}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = preferences.aiSelectedModelId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { showModelPickerSheet = true },
                                modifier = Modifier.testTag("ai_choose_model_button")
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Browse")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onRefreshModels()
                                showModelPickerSheet = true
                            },
                            enabled = preferences.aiHasApiKey && !aiState.isFetchingModels,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ai_refresh_models_button")
                        ) {
                            if (aiState.isFetchingModels) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Refresh Models", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                val targetId = GeminiInsightsClient.sanitizeModelId(customModelInput)
                                    .ifBlank { preferences.aiSelectedModelId }
                                onTestModel(targetId)
                            },
                            enabled = preferences.aiHasApiKey && !aiState.isTestingModel,
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_test_model_button")
                        ) {
                            if (aiState.isTestingModel) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test", maxLines = 1)
                        }
                    }

                    aiState.modelsFetchMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customModelInput,
                            onValueChange = { customModelInput = it },
                            label = { Text("Custom Model ID") },
                            placeholder = { Text("e.g. gemini-2.5-pro") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_custom_model_input")
                        )
                        Button(
                            onClick = {
                                val cleaned = GeminiInsightsClient.sanitizeModelId(customModelInput)
                                if (cleaned.isNotBlank()) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    val matching = modelList.firstOrNull { it.id == cleaned }
                                    onSelectModel(cleaned, matching?.displayName ?: cleaned)
                                }
                            },
                            enabled = GeminiInsightsClient.sanitizeModelId(customModelInput).isNotBlank() &&
                                GeminiInsightsClient.sanitizeModelId(customModelInput) != preferences.aiSelectedModelId,
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_apply_custom_model_button")
                        ) {
                            Text("Use")
                        }
                    }

                    AnimatedVisibility(visible = aiState.testModelResult != null) {
                        val testResult = aiState.testModelResult ?: return@AnimatedVisibility
                        val (bg, fg, icon, message) = when (testResult) {
                            is TestModelResult.Success -> Quadruple(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                Icons.Rounded.CheckCircle,
                                "${testResult.reply} · ${testResult.latencyMs}ms · ${testResult.tokensUsed} tokens"
                            )
                            is TestModelResult.Failure -> Quadruple(
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                Icons.Rounded.ErrorOutline,
                                testResult.message
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .testTag("ai_test_model_result")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = fg
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val ctx = LocalContext.current
                    val limitScope = rememberCoroutineScope()
                    val prefsRepo = remember(ctx) { AppContainer.get(ctx.applicationContext).preferencesRepository }
                    val billingTier = remember(preferences.aiBillingTierName) {
                        AiBillingTier.fromName(preferences.aiBillingTierName)
                    }
                    val overridesMap = remember(preferences.aiModelOverridesJson) {
                        AiLimitPresets.decodeOverrides(preferences.aiModelOverridesJson)
                    }
                    val usageMap = remember(preferences.aiModelUsageJson) {
                        AiLimitPresets.decodeUsageMap(preferences.aiModelUsageJson)
                    }
                    val activeModelId = preferences.aiSelectedModelId
                    val effectiveLimits = remember(activeModelId, billingTier, overridesMap) {
                        AiLimitPresets.effectiveLimitsFor(activeModelId, billingTier, overridesMap)
                    }
                    val activeUsage = remember(activeModelId, usageMap, preferences.aiDailyTokensUsed, preferences.aiRecentRequestTimestamps) {
                        AiLimitPresets.normalizedUsageFor(activeModelId, usageMap)
                    }
                    val isPaidOnly = remember(activeModelId) { AiLimitPresets.isPaidOnlyModel(activeModelId) }
                    val rpmUsed = maxOf(activeUsage.recentRequestTimestamps.size, preferences.aiRecentRequestTimestamps.size)
                    val rpdUsed = activeUsage.rpdUsed

                    // Compact status badge under selected model
                    Surface(
                        shape = CircleShape,
                        color = if (isPaidOnly && billingTier == AiBillingTier.FREE_TIER) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val badgeText = when {
                            isPaidOnly && billingTier == AiBillingTier.FREE_TIER ->
                                "Paid-only model · switch to Tier 1 or pick a Free model"
                            !preferences.aiEnforceAppLimits || billingTier == AiBillingTier.UNLIMITED ->
                                "Unlimited · No app cap (429 errors still handled safely)"
                            else -> {
                                val rpmLabel = if (effectiveLimits.rpmLimit > 0) "$rpmUsed/${effectiveLimits.rpmLimit} RPM" else "∞ RPM"
                                val rpdLabel = if (effectiveLimits.rpdLimit > 0) "$rpdUsed/${effectiveLimits.rpdLimit} RPD" else "∞ RPD"
                                "${billingTier.label} · $rpmLabel · $rpdLabel"
                            }
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isPaidOnly && billingTier == AiBillingTier.FREE_TIER) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Smart Free-Tier Model Switching (default OFF, Free-Tier text-only models only)
                    preferences.aiLastAutoSwitchedModel?.let { switchedId ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Auto-switched: $switchedId",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Smart Model Switching",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Auto-rotates Free-Tier text models only on cap/429 (never paid models)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.aiSmartSwitchingEnabled,
                            onCheckedChange = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                limitScope.launch { prefsRepo.setAiSmartSwitchingEnabled(enabled) }
                            },
                            modifier = Modifier.testTag("ai_smart_switching_switch")
                        )
                    }

                    AnimatedVisibility(visible = preferences.aiSmartSwitchingEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Smart Switching Exceptions (tap to exclude)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SmartModelSwitcher.FREE_TIER_SWITCH_POOL.forEach { poolId ->
                                    val isExcluded = poolId in preferences.aiExcludedSwitchModels
                                    FilterChip(
                                        selected = isExcluded,
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            val next = if (isExcluded) {
                                                preferences.aiExcludedSwitchModels - poolId
                                            } else {
                                                preferences.aiExcludedSwitchModels + poolId
                                            }
                                            limitScope.launch { prefsRepo.setAiExcludedSwitchModels(next) }
                                        },
                                        label = {
                                            Text(
                                                text = if (isExcluded) "Skip $poolId" else poolId,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Billing Tier / Limit Mode Selector
                    Text(
                        text = "Billing Tier / Limit Mode",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AiBillingTier.entries.forEachIndexed { idx, tier ->
                            SegmentedButton(
                                selected = billingTier == tier,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    limitScope.launch { prefsRepo.setAiBillingTier(tier.name) }
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, AiBillingTier.entries.size),
                                modifier = Modifier.testTag("ai_tier_${tier.name.lowercase()}")
                            ) {
                                Text(tier.shortLabel, maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Enforce App Limits toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Enforce App Limits",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (preferences.aiEnforceAppLimits) "Throttles requests locally using active preset"
                                else "Client-side caps paused (API 429 handled gracefully)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.aiEnforceAppLimits && billingTier != AiBillingTier.UNLIMITED,
                            enabled = billingTier != AiBillingTier.UNLIMITED,
                            onCheckedChange = { enabled ->
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                limitScope.launch { prefsRepo.setAiEnforceAppLimits(enabled) }
                            },
                            modifier = Modifier.testTag("ai_enforce_limits_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Live RPM / RPD progress bars (per-model)
                    if (preferences.aiEnforceAppLimits && billingTier != AiBillingTier.UNLIMITED) {
                        val rpmCap = effectiveLimits.rpmLimit.coerceAtLeast(1)
                        Text(
                            text = if (effectiveLimits.rpmLimit > 0) "RPM: $rpmUsed / ${effectiveLimits.rpmLimit}" else "RPM: $rpmUsed / Unlimited",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { if (effectiveLimits.rpmLimit > 0) (rpmUsed.toFloat() / rpmCap.toFloat()).coerceIn(0f, 1f) else 0f },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                            gapSize = 3.dp,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val rpdCap = effectiveLimits.rpdLimit.coerceAtLeast(1)
                        Text(
                            text = if (effectiveLimits.rpdLimit > 0) "RPD: $rpdUsed / ${effectiveLimits.rpdLimit}" else "RPD: $rpdUsed / Unlimited",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { if (effectiveLimits.rpdLimit > 0) (rpdUsed.toFloat() / rpdCap.toFloat()).coerceIn(0f, 1f) else 0f },
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                            gapSize = 3.dp,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Per-model editable override controls (Custom or editing any model)
                    if (billingTier == AiBillingTier.CUSTOM || overridesMap.containsKey(activeModelId)) {
                        var rpmEdit by remember(activeModelId, effectiveLimits.rpmLimit) { mutableStateOf(effectiveLimits.rpmLimit.toString()) }
                        var tpmEdit by remember(activeModelId, effectiveLimits.tpmLimit) { mutableStateOf(effectiveLimits.tpmLimit.toString()) }
                        var rpdEdit by remember(activeModelId, effectiveLimits.rpdLimit) { mutableStateOf(effectiveLimits.rpdLimit.toString()) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = rpmEdit,
                                onValueChange = { raw ->
                                    if (raw.length <= 5 && raw.all { it.isDigit() }) {
                                        rpmEdit = raw
                                        val v = raw.toIntOrNull() ?: 0
                                        limitScope.launch {
                                            prefsRepo.setAiModelOverride(activeModelId, effectiveLimits.copy(rpmLimit = v))
                                        }
                                    }
                                },
                                label = { Text("RPM") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tpmEdit,
                                onValueChange = { raw ->
                                    if (raw.length <= 8 && raw.all { it.isDigit() }) {
                                        tpmEdit = raw
                                        val v = raw.toIntOrNull() ?: 0
                                        limitScope.launch {
                                            prefsRepo.setAiModelOverride(activeModelId, effectiveLimits.copy(tpmLimit = v))
                                        }
                                    }
                                },
                                label = { Text("TPM") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rpdEdit,
                                onValueChange = { raw ->
                                    if (raw.length <= 6 && raw.all { it.isDigit() }) {
                                        rpdEdit = raw
                                        val v = raw.toIntOrNull() ?: 0
                                        limitScope.launch {
                                            prefsRepo.setAiModelOverride(activeModelId, effectiveLimits.copy(rpdLimit = v))
                                        }
                                    }
                                },
                                label = { Text("RPD (0=∞)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                limitScope.launch {
                                    prefsRepo.setAiModelOverride(activeModelId, null)
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Reset Preset", maxLines = 1, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        OutlinedButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                limitScope.launch { prefsRepo.resetAiModelUsage(activeModelId) }
                                onResetUsageCounters()
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(44.dp).testTag("ai_reset_usage_button")
                        ) {
                            Text("Reset Usage", maxLines = 1, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Quotas vary per project & region — view your exact live limits at aistudio.google.com/rate-limit.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/rate-limit"))
                                    )
                                }
                            }
                            .padding(vertical = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Token Usage Guardrails",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onResetUsageCounters
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

                    // Daily & Monthly token usage progress bars
                    Text(
                        text = "Daily Tokens: ${preferences.aiDailyTokensUsed} / ${preferences.aiDailyTokenLimit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = {
                            (preferences.aiDailyTokensUsed.toFloat() / preferences.aiDailyTokenLimit.toFloat()).coerceIn(0f, 1f)
                        },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        gapSize = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Monthly Tokens: ${preferences.aiMonthlyTokensUsed} / ${preferences.aiMonthlyTokenLimit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = {
                            (preferences.aiMonthlyTokensUsed.toFloat() / preferences.aiMonthlyTokenLimit.toFloat()).coerceIn(0f, 1f)
                        },
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        gapSize = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dailyLimitInput,
                            onValueChange = { raw ->
                                if (raw.length <= 7 && raw.all { it.isDigit() }) {
                                    dailyLimitInput = raw
                                    raw.toIntOrNull()?.takeIf { it >= 100 }?.let(onDailyTokenLimitChange)
                                }
                            },
                            label = { Text("Daily Cap") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyLimitInput,
                            onValueChange = { raw ->
                                if (raw.length <= 8 && raw.all { it.isDigit() }) {
                                    monthlyLimitInput = raw
                                    raw.toIntOrNull()?.takeIf { it >= 500 }?.let(onMonthlyTokenLimitChange)
                                }
                            },
                            label = { Text("Monthly Cap") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Requests Per Minute (RPM Cap)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val rpmOptions = listOf(2, 5, 10, 20)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        rpmOptions.forEachIndexed { index, rpm ->
                            SegmentedButton(
                                selected = preferences.aiRpmLimit == rpm,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onRpmLimitChange(rpm)
                                },
                                shape = SegmentedButtonDefaults.itemShape(index, rpmOptions.size),
                                modifier = Modifier.testTag("ai_rpm_$rpm")
                            ) {
                                Text("$rpm/m", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showModelPickerSheet) {
        GeminiModelPickerSheet(
            models = modelList,
            selectedModelId = preferences.aiSelectedModelId,
            isFetching = aiState.isFetchingModels,
            fetchMessage = aiState.modelsFetchMessage,
            canRefresh = preferences.aiHasApiKey,
            onRefresh = onRefreshModels,
            onSelectModel = { model ->
                onSelectModel(model.id, model.displayName)
                customModelInput = model.id
                showModelPickerSheet = false
            },
            onDismiss = { showModelPickerSheet = false }
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeminiModelPickerSheet(
    models: List<GeminiModelOption>,
    selectedModelId: String,
    isFetching: Boolean,
    fetchMessage: String?,
    canRefresh: Boolean,
    onRefresh: () -> Unit,
    onSelectModel: (GeminiModelOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var customEntry by remember { mutableStateOf("") }
    var tierFilter by remember { mutableStateOf("All") } // "All" | "Free" | "Paid"

    val filtered = remember(models, searchQuery, tierFilter) {
        val q = searchQuery.trim().lowercase()
        models.filter { model ->
            val matchesTier = when (tierFilter) {
                "Free" -> model.isFreeTier == true || model.badges.any { it.equals("Free", ignoreCase = true) }
                "Paid" -> model.isFreeTier == false || model.badges.any { it.equals("Paid", ignoreCase = true) }
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                model.id.lowercase().contains(q) ||
                model.displayName.lowercase().contains(q) ||
                model.description.lowercase().contains(q) ||
                model.badges.any { it.lowercase().contains(q) }
            matchesTier && matchesQuery
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Gemini Model",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onRefresh,
                    enabled = canRefresh && !isFetching
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh available models")
                    }
                }
            }

            fetchMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search models (flash, pro, preview...)") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_model_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf("All", "Free", "Paid")
                options.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = tierFilter == label,
                        onClick = { tierFilter = label },
                        shape = SegmentedButtonDefaults.itemShape(idx, options.size),
                        modifier = Modifier.testTag("ai_model_filter_${label.lowercase()}")
                    ) {
                        Text(label, maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customEntry,
                    onValueChange = { customEntry = it },
                    label = { Text("Custom Model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val cleaned = GeminiInsightsClient.sanitizeModelId(customEntry)
                        if (cleaned.isNotBlank()) {
                            onSelectModel(GeminiModelOption(id = cleaned, displayName = cleaned))
                        }
                    },
                    enabled = GeminiInsightsClient.sanitizeModelId(customEntry).isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Use")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (models.isEmpty()) "No models fetched yet" else "No matching models",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (canRefresh) "Tap Refresh to fetch models enabled for your API key, or enter a Custom Model ID above."
                            else "Save a Gemini API key to fetch available models.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { model ->
                        val isSelected = model.id == selectedModelId
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectModel(model) }
                                .testTag("ai_model_option_${model.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = model.displayName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        model.badges.forEach { badge ->
                                            val badgeBg = when (badge.lowercase()) {
                                                "free" -> MaterialTheme.colorScheme.tertiaryContainer
                                                "paid" -> MaterialTheme.colorScheme.secondaryContainer
                                                "open" -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            }
                                            val badgeFg = when (badge.lowercase()) {
                                                "free" -> MaterialTheme.colorScheme.onTertiaryContainer
                                                "paid" -> MaterialTheme.colorScheme.onSecondaryContainer
                                                "open" -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = badgeBg
                                            ) {
                                                Text(
                                                    text = badge,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = badgeFg,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = model.id,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (model.description.isNotBlank()) {
                                        Text(
                                            text = model.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected model",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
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
