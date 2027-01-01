package com.example.security

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalHighContrast
import com.example.ui.theme.LocalIsDarkTheme

/**
 * Full-screen theme-matched frosted Lock Overlay drawn over MainActivity content.
 * Completely opaque base prevents habit data from peeking through while locked.
 */
@Composable
fun AppLockOverlay(
    errorMessage: String?,
    onUnlockClick: () -> Unit,
    onUseDevicePinClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val highContrast = LocalHighContrast.current
    val scheme = MaterialTheme.colorScheme

    // Consume back press while locked so the user cannot back out of the lock overlay.
    BackHandler(enabled = true) {}

    val bgBrush = remember(isDark, highContrast, scheme.surface, scheme.primaryContainer) {
        if (highContrast) {
            Brush.verticalGradient(listOf(scheme.surface, scheme.surface))
        } else if (isDark) {
            Brush.verticalGradient(
                listOf(
                    scheme.surface,
                    Color(0xFF0E1110),
                    scheme.surfaceContainerLowest
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    scheme.surface,
                    scheme.primaryContainer.copy(alpha = 0.28f),
                    scheme.surfaceContainerLowest
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = if (highContrast) scheme.surface else scheme.surfaceContainerLow.copy(alpha = if (isDark) 0.88f else 0.92f),
            border = BorderStroke(
                width = if (highContrast) 2.dp else 1.dp,
                color = if (highContrast) scheme.outline else scheme.outlineVariant.copy(alpha = 0.65f)
            ),
            shadowElevation = if (highContrast) 0.dp else 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF1A1D21),
                    border = BorderStroke(
                        width = if (highContrast) 1.5.dp else 1.dp,
                        color = if (highContrast) scheme.outline else Color.White.copy(alpha = 0.14f)
                    ),
                    shadowElevation = if (highContrast) 0.dp else 6.dp,
                    modifier = Modifier.size(72.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_mark),
                        contentDescription = "HabitGrid locked",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Locked",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = scheme.onSurface
                )

                Text(
                    text = "Unlock with biometrics or your device PIN to view your habits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onUnlockClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("app_lock_unlock_button")
                ) {
                    Icon(
                        imageVector = if (!errorMessage.isNullOrBlank()) Icons.Rounded.Fingerprint else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (!errorMessage.isNullOrBlank()) "Try Again" else "Unlock",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (onUseDevicePinClick != null) {
                    OutlinedButton(
                        onClick = onUseDevicePinClick,
                        shape = CircleShape,
                        border = BorderStroke(
                            width = if (highContrast) 1.5.dp else 1.dp,
                            color = if (highContrast) scheme.outline else scheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("app_lock_use_pin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pin,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Use Device PIN",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}
