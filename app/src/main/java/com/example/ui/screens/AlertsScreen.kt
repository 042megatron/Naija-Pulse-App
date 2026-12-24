package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AlertLogEntity
import com.example.data.prefs.ReaderPreferences
import com.example.notifications.NewsNotificationHelper
import com.example.ui.CloudSyncState
import com.example.ui.components.RegionTagPill
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalEditorialColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsScreen(
    preferences: ReaderPreferences,
    alertLogs: List<AlertLogEntity>,
    userDisplayName: String,
    userEmail: String?,
    cloudSyncState: CloudSyncState,
    isAccountBusy: Boolean,
    accountActionError: String?,
    onClearAccountError: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onToggleNigeriaAlerts: (Boolean) -> Unit,
    onToggleGlobalAlerts: (Boolean) -> Unit,
    onToggleTrendAlerts: (Boolean) -> Unit,
    onToggleAutoCache: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onSelectInterval: (Int) -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onSendTestAlert: () -> Unit,
    onClearAlertLogs: () -> Unit,
    onAlertArticleClick: (String) -> Unit,
    onReplayQuickTour: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = LocalEditorialColors.current
    var permissionGranted by remember {
        mutableStateOf(NewsNotificationHelper.hasNotificationPermission(context))
    }
    var keywordInput by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) onSendTestAlert()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .widthIn(max = 820.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "alerts_header") {
            Column {
                Text(
                    text = "Alerts & Account",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Cloud backup, privacy controls & push notification engine",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Reader Account & Cloud Sync Card
        item(key = "account_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Account profile",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "Reader" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when (cloudSyncState) {
                                        is CloudSyncState.Syncing -> Icons.Rounded.CloudSync
                                        else -> Icons.Rounded.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when (cloudSyncState) {
                                        is CloudSyncState.Syncing -> "Syncing…"
                                        is CloudSyncState.Synced -> "Backed up (${cloudSyncState.savedCount})"
                                        is CloudSyncState.Error -> "Offline"
                                        CloudSyncState.Idle -> "Ready"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (!accountActionError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = accountActionError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onClearAccountError,
                                    modifier = Modifier.testTag("dismiss_account_error_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSignOut,
                            enabled = !isAccountBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            enabled = !isAccountBusy,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_account_button")
                        ) {
                            if (isAccountBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete Data", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Permission Card
        item(key = "permission_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (permissionGranted) MaterialTheme.colorScheme.primaryContainer else extended.offlineBadgeBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (permissionGranted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = if (permissionGranted) MaterialTheme.colorScheme.onPrimaryContainer else extended.offlineBadgeText
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (permissionGranted) "Push alerts are active" else "Allow breaking news alerts",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (permissionGranted) MaterialTheme.colorScheme.onPrimaryContainer else extended.offlineBadgeText
                            )
                            Text(
                                text = if (permissionGranted) {
                                    "Monitoring Nigeria & global feeds in the background every ${formatIntervalLabel(preferences.syncIntervalMinutes)}."
                                } else {
                                    "Enable Android notifications to get urgent Nigerian & world headlines instantly."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (permissionGranted) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    extended.offlineBadgeText.copy(alpha = 0.85f)
                                }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("enable_notifications_button")
                            ) {
                                Text(stringResource(R.string.action_enable_notifications))
                            }
                        } else {
                            OutlinedButton(
                                onClick = onSendTestAlert,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("send_test_alert_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_send_test_alert))
                            }
                        }
                    }
                }
            }
        }

        // Alert Channels & Offline Sync Toggles
        item(key = "channels_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Alert Channels",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ToggleRow(
                        title = "Nigeria Breaking News",
                        subtitle = "High-priority politics, economy & urgent local dispatches",
                        checked = preferences.nigeriaAlertsEnabled,
                        testTag = "toggle_nigeria_alerts",
                        onCheckedChange = onToggleNigeriaAlerts
                    )
                    HorizontalDivider(color = extended.hairline, thickness = 0.75.dp)
                    ToggleRow(
                        title = "Global Flash Headlines",
                        subtitle = "Major international developments & Africa updates",
                        checked = preferences.globalAlertsEnabled,
                        testTag = "toggle_global_alerts",
                        onCheckedChange = onToggleGlobalAlerts
                    )
                    HorizontalDivider(color = extended.hairline, thickness = 0.75.dp)
                    ToggleRow(
                        title = "Watchlist & Trend Alerts",
                        subtitle = "Instant pings when your custom keywords make news",
                        checked = preferences.trendAlertsEnabled,
                        testTag = "toggle_trend_alerts",
                        onCheckedChange = onToggleTrendAlerts
                    )
                    HorizontalDivider(color = extended.hairline, thickness = 0.75.dp)
                    ToggleRow(
                        title = "Auto-cache Top Stories",
                        subtitle = "Download full readable text automatically for offline mode",
                        checked = preferences.autoCacheOffline,
                        testTag = "toggle_auto_cache",
                        onCheckedChange = onToggleAutoCache
                    )
                    HorizontalDivider(color = extended.hairline, thickness = 0.75.dp)
                    ToggleRow(
                        title = "Wi-Fi Only Offline Downloads",
                        subtitle = "Preserve mobile data during background full-text caching",
                        checked = preferences.wifiOnlyDownload,
                        testTag = "toggle_wifi_only",
                        onCheckedChange = onToggleWifiOnly
                    )
                }
            }
        }

        // Sync Interval Picker
        item(key = "interval_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Background Check Interval",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(15, 30, 60, 120).forEach { mins ->
                            FilterChip(
                                selected = preferences.syncIntervalMinutes == mins,
                                onClick = { onSelectInterval(mins) },
                                label = { Text(formatIntervalLabel(mins)) },
                                modifier = Modifier.testTag("interval_chip_$mins")
                            )
                        }
                    }
                }
            }
        }

        // Custom Keyword Watchlist
        item(key = "keywords_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Custom Keyword Watch",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Get notified whenever new Nigerian or world headlines mention these topics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = keywordInput,
                            onValueChange = { keywordInput = it },
                            placeholder = { Text("e.g., CBN, Naira, Arsenal") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("watch_keyword_input")
                        )
                        Button(
                            onClick = {
                                if (keywordInput.trim().length >= 2) {
                                    onAddKeyword(keywordInput)
                                    keywordInput = ""
                                }
                            },
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("add_keyword_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_keyword))
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        preferences.watchKeywords.sorted().forEach { kw ->
                            InputChip(
                                selected = true,
                                onClick = { onRemoveKeyword(kw) },
                                label = { Text(kw) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove $kw",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("keyword_chip_$kw")
                            )
                        }
                    }
                }
            }
        }

        // Alert History Log
        item(key = "history_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Alert History",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (alertLogs.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAlertLogs,
                        modifier = Modifier.testTag("clear_alert_logs_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        if (alertLogs.isEmpty()) {
            item(key = "history_empty") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.empty_alerts_history),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(alertLogs, key = { it.id }) { log ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = log.articleId.isNotBlank()) {
                            onAlertArticleClick(log.articleId)
                        }
                        .testTag("alert_log_${log.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RegionTagPill(
                                region = log.region,
                                isBreaking = log.reason.contains("Breaking") || log.reason.contains("Flash")
                            )
                            Text(
                                text = log.reason,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = formatRelativeTime(log.triggeredAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = log.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = log.sourceName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Google Play Data Safety & Privacy Disclosure Card
        item(key = "privacy_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Privacy & Data Safety",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "• Permissions used: Internet, network state, and notifications only. No location, camera, contacts, or broad storage access.\n" +
                            "• Ads & tracking: Zero ad SDKs, zero third-party ad tracking, and no data sold.\n" +
                            "• Account data: Your Google display name, email, saved article links/summaries, and watch keywords are stored privately under your account.\n" +
                            "• Deletion: Tap Delete Data above anytime to permanently delete your account and cloud backups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onReplayQuickTour,
                        modifier = Modifier.testTag("replay_quick_tour_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Swipe,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Replay 5-Step Quick Tour")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete account & saved data?") },
            text = {
                Text(
                    "This permanently deletes your NaijaPulse account, cloud-synced bookmarks, and watch keywords. This action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.testTag("cancel_delete_account_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun formatIntervalLabel(minutes: Int): String = when {
    minutes >= 60 -> "${minutes / 60}h"
    else -> "${minutes}m"
}
