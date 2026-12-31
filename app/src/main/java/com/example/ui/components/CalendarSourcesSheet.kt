package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.UserPreferences
import com.example.sync.PhoneCalendarSyncClient
import com.example.ui.theme.LocalHighContrast

/**
 * Clean frosted modal bottom sheet opened by `Plan` -> `Import Calendar`.
 * Strictly zero-login Phone Local Calendar (`CalendarContract`) integration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSourcesSheet(
    preferences: UserPreferences,
    isSyncingPhone: Boolean,
    onDismiss: () -> Unit,
    onTogglePhoneCalendar: (Boolean) -> Unit,
    onTogglePhoneTwoWayWrite: (Boolean) -> Unit,
    onSelectedPhoneCalendarsChange: (Set<String>) -> Unit,
    onSyncPhoneNow: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalHighContrast.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val readPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onTogglePhoneCalendar(true)
        } else {
            onMessage("Calendar permission denied. Enable it in App Settings to show phone events.")
        }
    }

    val writePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onTogglePhoneTwoWayWrite(true)
        } else {
            onMessage("Calendar write permission denied. Phone Calendar stays read-only.")
        }
    }

    val phoneCalendars = remember(preferences.phoneAvailableCalendarsJson) {
        PhoneCalendarSyncClient.parseCalendarCache(preferences.phoneAvailableCalendarsJson)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (highContrast) scheme.surface else scheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Phone Calendar",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Show device events on your Plan timeline",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = scheme.surfaceContainer,
                border = if (highContrast) {
                    BorderStroke(1.5.dp, scheme.outline)
                } else {
                    BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = scheme.primary
                            )
                            Column {
                                Text(
                                    text = "Show Phone Calendar",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = if (preferences.phoneCalendarEnabled) {
                                        preferences.phoneCalendarSyncStatus.ifBlank { "Active on Plan timeline" }
                                    } else {
                                        "Off · local Plan blocks only"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = preferences.phoneCalendarEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    if (PhoneCalendarSyncClient.hasReadPermission(context)) {
                                        onTogglePhoneCalendar(true)
                                    } else {
                                        readPermLauncher.launch(Manifest.permission.READ_CALENDAR)
                                    }
                                } else {
                                    onTogglePhoneCalendar(false)
                                }
                            },
                            modifier = Modifier.testTag("sheet_phone_calendar_toggle")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Reads calendars already synced to your phone — no login needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }

                    if (preferences.phoneCalendarEnabled) {
                        HorizontalDivider(
                            color = scheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Write new Plan blocks back",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = "Optional · uses write permission",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.phoneCalendarTwoWayWriteEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        if (PhoneCalendarSyncClient.hasWritePermission(context)) {
                                            onTogglePhoneTwoWayWrite(true)
                                        } else {
                                            writePermLauncher.launch(Manifest.permission.WRITE_CALENDAR)
                                        }
                                    } else {
                                        onTogglePhoneTwoWayWrite(false)
                                    }
                                },
                                modifier = Modifier.testTag("sheet_phone_calendar_two_way_toggle")
                            )
                        }

                        if (phoneCalendars.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Choose calendars",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.onSurface
                                )
                                phoneCalendars.forEach { cal ->
                                    val idStr = cal.id.toString()
                                    val checked = idStr in preferences.phoneSelectedCalendarIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                val next = if (checked) {
                                                    preferences.phoneSelectedCalendarIds - idStr
                                                } else {
                                                    preferences.phoneSelectedCalendarIds + idStr
                                                }
                                                onSelectedPhoneCalendarsChange(next)
                                            }
                                            .padding(vertical = 4.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->
                                                val next = if (isChecked) {
                                                    preferences.phoneSelectedCalendarIds + idStr
                                                } else {
                                                    preferences.phoneSelectedCalendarIds - idStr
                                                }
                                                onSelectedPhoneCalendarsChange(next)
                                            }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(cal.colorArgb))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cal.displayName,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (cal.accountName.isNotBlank()) {
                                                Text(
                                                    text = cal.accountName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = scheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                if (PhoneCalendarSyncClient.hasReadPermission(context)) {
                                    onSyncPhoneNow()
                                } else {
                                    readPermLauncher.launch(Manifest.permission.READ_CALENDAR)
                                }
                            },
                            enabled = !isSyncingPhone,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sheet_phone_calendar_refresh_btn")
                        ) {
                            if (isSyncingPhone) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Refreshing...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh calendars", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
