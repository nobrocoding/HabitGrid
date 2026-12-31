package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiGuardrailStatus
import com.example.ai.AiInsightResult
import com.example.ai.GeminiInsightsClient
import com.example.data.local.UserPreferences
import com.example.domain.StatsSnapshot
import com.example.ui.AiInsightUiState
import com.example.ui.theme.LocalHighContrast

@Composable
fun AiInsightsCard(
    preferences: UserPreferences,
    stats: StatsSnapshot,
    aiState: AiInsightUiState,
    onAskGemini: (question: String?) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highContrast = LocalHighContrast.current
    var questionText by remember { mutableStateOf("") }

    val (guardrailStatus, retrySeconds) = remember(
        preferences.aiLocalOnlyMode,
        preferences.aiHasApiKey,
        preferences.aiDailyTokensUsed,
        preferences.aiDailyTokenLimit,
        preferences.aiMonthlyTokensUsed,
        preferences.aiMonthlyTokenLimit,
        preferences.aiRpmLimit,
        preferences.aiRecentRequestTimestamps
    ) {
        GeminiInsightsClient.evaluateGuardrail(preferences)
    }

    val lastResult = aiState.lastResult
    val isGeminiActive = guardrailStatus == AiGuardrailStatus.READY
    val scheme = MaterialTheme.colorScheme
    val compactTokenBadge = when {
        lastResult is AiInsightResult.Success -> lastResult.statusBadge
        lastResult is AiInsightResult.Fallback -> lastResult.statusBadge
        guardrailStatus == AiGuardrailStatus.READY -> {
            val usedK = preferences.aiDailyTokensUsed / 1000
            val limitK = (preferences.aiDailyTokenLimit / 1000).coerceAtLeast(1)
            "Gemini · ${usedK}k/${limitK}k"
        }
        guardrailStatus == AiGuardrailStatus.LOCAL_ONLY -> "Local Only"
        guardrailStatus == AiGuardrailStatus.NO_KEY -> "Local Only"
        guardrailStatus == AiGuardrailStatus.DAILY_LIMIT_REACHED -> "Daily Cap Hit"
        guardrailStatus == AiGuardrailStatus.MONTHLY_LIMIT_REACHED -> "Monthly Cap Hit"
        else -> "Rate (${retrySeconds}s)"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (highContrast) 1.5.dp else 0.75.dp,
            color = if (highContrast) scheme.outline else scheme.primary.copy(alpha = 0.28f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_insights_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isGeminiActive) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (isGeminiActive) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "AI Insight",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                        maxLines = 1
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (isGeminiActive) scheme.primaryContainer.copy(alpha = if (highContrast) 1f else 0.78f)
                    else scheme.surfaceContainer,
                    border = if (highContrast) BorderStroke(1.dp, scheme.outline) else null
                ) {
                    Text(
                        text = compactTokenBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isGeminiActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }
            }

            if (stats.localInsightBullets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    stats.localInsightBullets.forEach { bullet ->
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(visible = lastResult != null) {
                val res = lastResult ?: return@AnimatedVisibility
                Spacer(modifier = Modifier.height(10.dp))
                when (res) {
                    is AiInsightResult.Success -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (highContrast) 1f else 0.72f),
                            border = if (highContrast) BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = res.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${res.tokensUsed} tokens used",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    is AiInsightResult.Fallback -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = res.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (isGeminiActive) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    placeholder = { Text("How am I doing?") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_question_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${preferences.aiDailyTokensUsed}/${preferences.aiDailyTokenLimit} daily tokens",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val q = questionText.trim().takeIf { it.isNotEmpty() }
                            onAskGemini(q)
                        },
                        enabled = !aiState.isLoading,
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_analyze_button")
                    ) {
                        if (aiState.isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (questionText.isBlank()) "Analyze" else "Ask")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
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
                        .height(5.dp)
                        .clip(CircleShape)
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("ai_configure_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Optional Gemini AI Setup")
                    }
                }
            }
        }
    }
}
