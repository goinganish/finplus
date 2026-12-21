package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material3.LinearProgressIndicator
import com.example.BuildConfig
import com.example.domain.FinanceAnalytics
import com.example.ui.FinanceDashboardState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.update.AppUpdateManager
import com.example.update.GitHubReleaseInfo
import com.example.update.UpdateCheckState
import com.example.update.UpdateInstallState
import com.example.widget.FinPulseWidgetProvider
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: FinanceDashboardState,
    userEmail: String?,
    hasNotificationPermission: Boolean,
    screenPrivacyEnabled: Boolean,
    appLockEnabled: Boolean,
    isDeviceSecure: Boolean,
    updateCheckState: UpdateCheckState,
    updateInstallState: UpdateInstallState,
    autoCheckUpdates: Boolean,
    hasGitHubToken: Boolean,
    onToggleScreenPrivacy: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onUpdateAlertThreshold: (Long) -> Unit,
    onUpdateDailyReport: (Boolean, Long, Long) -> Unit,
    onOpenDailyReportPreview: () -> Unit,
    onSendTestDailyNotification: () -> Unit,
    onWidgetPinFeedback: (String) -> Unit,
    onSyncWidgetNow: () -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onManualCheckForUpdate: () -> Unit,
    onInstallUpdateInApp: (GitHubReleaseInfo) -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onGrantInstallPermission: (GitHubReleaseInfo, String) -> Unit,
    onLaunchReadyInstall: (GitHubReleaseInfo, String) -> Unit,
    onDownloadUpdateInBrowser: (GitHubReleaseInfo) -> Unit,
    onOpenReleasesPage: () -> Unit,
    onSaveGitHubToken: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val settings = state.settings

    var thresholdSlider by remember(settings.alertThresholdPercent) {
        mutableFloatStateOf(settings.alertThresholdPercent.toFloat())
    }
    var showTimePicker by remember { mutableStateOf(false) }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = settings.dailyReportHour.toInt(),
            initialMinute = settings.dailyReportMinute.toInt(),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Daily Report Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateDailyReport(
                            settings.dailyReportEnabled,
                            timeState.hour.toLong(),
                            timeState.minute.toLong()
                        )
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("confirm_report_time_btn")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Settings & Alerts",
                style = MaterialTheme.typography.headlineLarge
            )
        }

        // Account Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = settings.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Privacy & Data Security Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Privacy & Data Security",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Your ledger is strictly isolated to your Google account and wiped locally on sign-out.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Screen Privacy",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Hide balances in Recent Apps and block screenshots",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = screenPrivacyEnabled,
                            onCheckedChange = onToggleScreenPrivacy,
                            modifier = Modifier.testTag("toggle_screen_privacy_switch")
                        )
                    }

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
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Require Device Lock",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (isDeviceSecure) {
                                        "Require PIN, pattern, or biometrics when opening FinPulse"
                                    } else {
                                        "Set a screen lock in Android Settings to enable"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = appLockEnabled && isDeviceSecure,
                            onCheckedChange = onToggleAppLock,
                            modifier = Modifier.testTag("toggle_app_lock_switch")
                        )
                    }

                    Text(
                        text = "Active protections: Per-user cloud isolation • Encrypted local token • Private lock-screen notifications • Local backups disabled",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 9 PM Nightly Daily Report Settings Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Nightly Daily Report",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Scheduled for ${FinanceAnalytics.formatTime12Hour(settings.dailyReportHour.toInt(), settings.dailyReportMinute.toInt())} daily",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.dailyReportEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateDailyReport(
                                    enabled,
                                    settings.dailyReportHour,
                                    settings.dailyReportMinute
                                )
                            },
                            modifier = Modifier.testTag("toggle_daily_report_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("change_report_time_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(FinanceAnalytics.formatTime12Hour(settings.dailyReportHour.toInt(), settings.dailyReportMinute.toInt()))
                        }
                        FilledTonalButton(
                            onClick = onOpenDailyReportPreview,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_daily_report_btn")
                        ) {
                            Text("View Today")
                        }
                    }

                    TextButton(
                        onClick = {
                            if (!hasNotificationPermission) {
                                onRequestNotificationPermission()
                            } else {
                                onSendTestDailyNotification()
                            }
                        },
                        modifier = Modifier.testTag("send_test_report_notification_btn")
                    ) {
                        Text(
                            if (hasNotificationPermission) "Send Test 9 PM Push Notification"
                            else "Allow Notifications to Test 9 PM Push"
                        )
                    }
                }
            }
        }

        // Budget Limit Warning Threshold Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Budget Alert Threshold",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "${thresholdSlider.roundToLong()}%",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Send push alerts when any category reaches ${thresholdSlider.roundToLong()}% of its monthly limit or exceeds 100%.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Slider(
                        value = thresholdSlider,
                        onValueChange = { thresholdSlider = it },
                        onValueChangeFinished = {
                            onUpdateAlertThreshold(thresholdSlider.roundToLong().coerceIn(50L, 95L))
                        },
                        valueRange = 50f..95f,
                        modifier = Modifier.testTag("alert_threshold_slider")
                    )

                    if (!hasNotificationPermission) {
                        Button(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("settings_enable_push_btn")
                        ) {
                            Text("Enable Push Notifications")
                        }
                    }
                }
            }
        }

        // Home Screen Quick-Add Widget Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Home Screen Quick-Add Gadget",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = "Pin the FinPulse widget to your home screen to view your synced monthly safe balance, monthly spend, and today's target with one-tap quick add.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    val manager = AppWidgetManager.getInstance(context)
                                    val provider = ComponentName(context, FinPulseWidgetProvider::class.java)
                                    if (manager.isRequestPinAppWidgetSupported) {
                                        manager.requestPinAppWidget(provider, null, null)
                                        onWidgetPinFeedback("Pin widget dialog opened")
                                    } else {
                                        onWidgetPinFeedback("Long-press your home screen -> Widgets -> FinPulse Quick Add")
                                    }
                                } else {
                                    onWidgetPinFeedback("Long-press your home screen -> Widgets -> FinPulse Quick Add")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pin_widget_button")
                        ) {
                            Text("Add Widget")
                        }
                        OutlinedButton(
                            onClick = onSyncWidgetNow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("sync_widget_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Sync widget now",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                    }
                }
            }
        }

        // GitHub App Updates Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "App Updates",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Check automatically",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Automatically check GitHub Releases when opening FinPulse",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoCheckUpdates,
                            onCheckedChange = onToggleAutoCheckUpdates,
                            modifier = Modifier.testTag("toggle_auto_update_switch")
                        )
                    }

                    val statusText = when {
                        updateInstallState is UpdateInstallState.Downloading -> {
                            val pct = updateInstallState.progress?.let { "${(it * 100f).roundToInt()}% • " }.orEmpty()
                            val downloaded = AppUpdateManager.formatBytes(updateInstallState.downloadedBytes)
                            val total = if (updateInstallState.totalBytes > 0L) {
                                " / ${AppUpdateManager.formatBytes(updateInstallState.totalBytes)}"
                            } else ""
                            "Downloading ${updateInstallState.release.releaseTitle}... $pct$downloaded$total"
                        }
                        updateInstallState is UpdateInstallState.NeedsInstallPermission ->
                            "Update downloaded & verified. Allow FinPulse to install apps in Android Settings to finish."
                        updateInstallState is UpdateInstallState.ReadyToInstall ->
                            "${updateInstallState.release.releaseTitle} verified and ready to install."
                        updateInstallState is UpdateInstallState.Error ->
                            updateInstallState.message
                        updateCheckState is UpdateCheckState.Idle ->
                            "Source: GitHub (${BuildConfig.GITHUB_REPO})"
                        updateCheckState is UpdateCheckState.Checking ->
                            "Checking GitHub for the latest release..."
                        updateCheckState is UpdateCheckState.UpToDate ->
                            "You're up to date (v${updateCheckState.currentVersionName})."
                        updateCheckState is UpdateCheckState.UpdateAvailable ->
                            "New version available: ${updateCheckState.release.releaseTitle} (${updateCheckState.release.publishedAtLabel})"
                        updateCheckState is UpdateCheckState.PrivateRepoRequired ->
                            updateCheckState.message
                        updateCheckState is UpdateCheckState.Error ->
                            updateCheckState.message
                        else -> "Source: GitHub (${BuildConfig.GITHUB_REPO})"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            updateInstallState is UpdateInstallState.Error -> MaterialTheme.colorScheme.error
                            updateInstallState is UpdateInstallState.Downloading ||
                                updateInstallState is UpdateInstallState.ReadyToInstall ||
                                updateInstallState is UpdateInstallState.NeedsInstallPermission -> MaterialTheme.colorScheme.primary
                            updateCheckState is UpdateCheckState.UpdateAvailable -> MaterialTheme.colorScheme.primary
                            updateCheckState is UpdateCheckState.PrivateRepoRequired ||
                                updateCheckState is UpdateCheckState.Error -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    if (updateInstallState is UpdateInstallState.Downloading) {
                        val progress = updateInstallState.progress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_update_progress_bar")
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_update_progress_bar")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (updateInstallState) {
                            is UpdateInstallState.Downloading -> {
                                OutlinedButton(
                                    onClick = onCancelUpdateDownload,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cancel_update_download_button")
                                ) {
                                    Text("Cancel Download")
                                }
                            }
                            is UpdateInstallState.NeedsInstallPermission -> {
                                Button(
                                    onClick = {
                                        onGrantInstallPermission(
                                            updateInstallState.release,
                                            updateInstallState.apkFilePath
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("grant_install_permission_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InstallMobile,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Allow & Install")
                                }
                            }
                            is UpdateInstallState.ReadyToInstall -> {
                                Button(
                                    onClick = {
                                        onLaunchReadyInstall(
                                            updateInstallState.release,
                                            updateInstallState.apkFilePath
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("install_ready_apk_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InstallMobile,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Install Now")
                                }
                            }
                            is UpdateInstallState.Error -> {
                                Button(
                                    onClick = { onInstallUpdateInApp(updateInstallState.release) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("retry_install_update_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                                OutlinedButton(
                                    onClick = { onDownloadUpdateInBrowser(updateInstallState.release) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("fallback_browser_update_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open in browser",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Browser")
                                }
                            }
                            UpdateInstallState.Idle -> {
                                OutlinedButton(
                                    onClick = onManualCheckForUpdate,
                                    enabled = updateCheckState !is UpdateCheckState.Checking,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("check_for_update_button")
                                ) {
                                    if (updateCheckState is UpdateCheckState.Checking) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Checking...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Check Update")
                                    }
                                }

                                if (updateCheckState is UpdateCheckState.UpdateAvailable) {
                                    Button(
                                        onClick = { onInstallUpdateInApp(updateCheckState.release) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("download_update_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.InstallMobile,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Install Update")
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = onOpenReleasesPage,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("open_releases_page_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Open GitHub Releases",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Releases")
                                    }
                                }
                            }
                        }
                    }

                    // Optional private-repo GitHub token setup
                    var showTokenEditor by remember(updateCheckState) {
                        mutableStateOf(updateCheckState is UpdateCheckState.PrivateRepoRequired)
                    }
                    var tokenInput by remember { mutableStateOf("") }

                    TextButton(
                        onClick = { showTokenEditor = !showTokenEditor },
                        modifier = Modifier.testTag("toggle_github_token_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (hasGitHubToken) "Private Repo Token Saved (Update / Clear)"
                            else "Private Repo? Add Read-Only GitHub Token"
                        )
                    }

                    if (showTokenEditor) {
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text("GitHub Token (Contents: Read)") },
                            placeholder = { Text("github_pat_...") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_token_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onSaveGitHubToken(tokenInput)
                                    tokenInput = ""
                                    showTokenEditor = false
                                },
                                enabled = tokenInput.trim().isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_github_token_btn")
                            ) {
                                Text("Save & Check")
                            }
                            if (hasGitHubToken) {
                                OutlinedButton(
                                    onClick = {
                                        onSaveGitHubToken("")
                                        tokenInput = ""
                                        showTokenEditor = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("clear_github_token_btn")
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Currency Selector
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Currency Symbol",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf("$", "€", "£", "₹", "रु", "¥").forEach { sym ->
                            FilterChip(
                                selected = settings.currencySymbol == sym,
                                onClick = { onUpdateCurrency(sym) },
                                label = { Text(sym, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("currency_chip_$sym")
                            )
                        }
                    }
                }
            }
        }
    }
}
