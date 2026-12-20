package com.aistudio.birthdayautopilot.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aistudio.birthdayautopilot.data.SubscriptionStatus
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.aistudio.birthdayautopilot.reminders.ReminderAlarmScheduler
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.ConfirmActionDialog
import com.aistudio.birthdayautopilot.ui.components.SectionHeader
import com.aistudio.birthdayautopilot.ui.components.StatusPill
import com.aistudio.birthdayautopilot.ui.theme.AppTone
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState.Ready,
    followSystemTheme: Boolean,
    useDarkTheme: Boolean,
    onChangeTheme: (followSystem: Boolean, dark: Boolean) -> Unit,
    onUpdateSettings: (UserSettings) -> Unit,
    onTestNotification: () -> Unit,
    onExportJson: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: (onError: (String) -> Unit) -> Unit = {},
    isDeletingAccount: Boolean = false,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = MaterialTheme.appColors
    val user = Firebase.auth.currentUser
    val subscription = remember { SubscriptionStatus() }
    var exactAlarmsAllowed by remember { mutableStateOf(ReminderAlarmScheduler.canScheduleExactAlarms(context)) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteConfirmInput by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmsAllowed = ReminderAlarmScheduler.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onUpdateSettings(state.settings.copy(remindersEnabled = true))
        }
    }

    val settings = state.settings

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        containerColor = palette.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionHeader("Google Account & Cloud Sync")
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    user?.displayName?.ifBlank { "Google Account" } ?: "Signed in",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    user?.email ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                            }
                            StatusPill("Synced", AppTone.SUCCESS, icon = Icons.Outlined.CloudDone)
                        }
                        OutlinedButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Sign out")
                        }
                    }
                }

                SectionHeader("Appearance")
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Theme", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = followSystemTheme,
                                onClick = { onChangeTheme(true, useDarkTheme) },
                                label = { Text("System") },
                            )
                            FilterChip(
                                selected = !followSystemTheme && !useDarkTheme,
                                onClick = { onChangeTheme(false, false) },
                                label = { Text("Light") },
                            )
                            FilterChip(
                                selected = !followSystemTheme && useDarkTheme,
                                onClick = { onChangeTheme(false, true) },
                                label = { Text("Dark") },
                            )
                        }
                    }
                }

                SectionHeader("Reminders & Quiet Hours")
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToggleRow(
                            title = "Birthday reminders",
                            subtitle = "Advance nudges ahead of upcoming birthdays",
                            checked = settings.remindersEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@ToggleRow
                                    }
                                }
                                onUpdateSettings(settings.copy(remindersEnabled = enable))
                            },
                        )
                        if (settings.remindersEnabled) {
                            HorizontalDivider()
                            ToggleRow("7 days before", "Early heads-up", settings.approachingEnabled) {
                                onUpdateSettings(settings.copy(approachingEnabled = it))
                            }
                            ToggleRow("2 days before", "Prepare a draft", settings.prepareEnabled) {
                                onUpdateSettings(settings.copy(prepareEnabled = it))
                            }
                            ToggleRow("1 day before", "Final review", settings.readyEnabled) {
                                onUpdateSettings(settings.copy(readyEnabled = it))
                            }
                            ToggleRow("On birthday", "Send reminder", settings.birthdayEnabled) {
                                onUpdateSettings(settings.copy(birthdayEnabled = it))
                            }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Daily reminder time", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "%02d:%02d".format(settings.reminderHour, settings.reminderMinute),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, hourOfDay, minute ->
                                                onUpdateSettings(
                                                    settings.copy(reminderHour = hourOfDay, reminderMinute = minute),
                                                )
                                            },
                                            settings.reminderHour,
                                            settings.reminderMinute,
                                            true,
                                        ).show()
                                    },
                                    modifier = Modifier.testTag("settings_reminder_time_button"),
                                ) {
                                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Change")
                                }
                            }
                            ToggleRow(
                                title = "Quiet hours",
                                subtitle = "Protect ${settings.quietHours.formattedWindow()} from alerts",
                                checked = settings.quietHours.enabled,
                            ) {
                                onUpdateSettings(
                                    settings.copy(quietHours = settings.quietHours.copy(enabled = it)),
                                )
                            }
                            if (settings.quietHours.enabled) {
                                ToggleRow(
                                    title = "Defer until quiet hours end",
                                    subtitle = "Deliver after quiet hours instead of skipping",
                                    checked = settings.quietHours.deferToEnd,
                                ) {
                                    onUpdateSettings(
                                        settings.copy(quietHours = settings.quietHours.copy(deferToEnd = it)),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (exactAlarmsAllowed) "Exact alarms enabled" else "Inexact alarms (battery saver)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (exactAlarmsAllowed) palette.success else palette.warning,
                                )
                                if (!exactAlarmsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    TextButton(
                                        onClick = {
                                            try {
                                                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                                            } catch (_: Exception) {
                                            }
                                        },
                                    ) {
                                        Text("Allow exact")
                                    }
                                }
                            }
                            Button(
                                onClick = onTestNotification,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_notification_button"),
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Send test notification")
                            }
                        }
                    }
                }

                SectionHeader("AI Message Drafting")
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = palette.primary)
                            Text("Gemini via Firebase AI Logic", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            StatusPill("Active", AppTone.SUCCESS)
                        }
                        Text(
                            "Draft generation, tone rewriting, shortening, expanding, translation, and 3-tone variations run directly through Firebase AI Logic with App Check protection. No API key needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }

                SectionHeader("Subscription")
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = palette.warning)
                            Text(subscription.planName, style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            subscription.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }

                SectionHeader("Data & Help")
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_json_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Export data backup (JSON v1)")
                        }
                        OutlinedButton(
                            onClick = onReplayOnboarding,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("replay_onboarding_button"),
                        ) {
                            Icon(Icons.Outlined.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Replay onboarding guide")
                        }
                        Text(
                            "Play-safe build: automatic background SMS is intentionally excluded. You always review and confirm every message send.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                        HorizontalDivider()
                        TextButton(
                            onClick = {
                                deleteConfirmInput = ""
                                deleteError = null
                                showDeleteAccountDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_delete_account_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = palette.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Delete account & all cloud data", color = palette.danger)
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showSignOutDialog) {
        ConfirmActionDialog(
            title = "Sign out?",
            message = "Your birthdays and drafts stay safely synced in your account.",
            confirmLabel = "Sign out",
            destructive = true,
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false },
            title = { Text("Delete account & data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This permanently deletes your contacts, birthdays, message drafts, delivery history, reminders, and account from cloud storage. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = deleteConfirmInput,
                        onValueChange = { deleteConfirmInput = it.uppercase() },
                        label = { Text("Type DELETE to confirm") },
                        singleLine = true,
                        enabled = !isDeletingAccount,
                        modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_input"),
                    )
                    deleteError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = palette.danger)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteError = null
                        onDeleteAccount { err -> deleteError = err }
                    },
                    enabled = deleteConfirmInput.trim() == "DELETE" && !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.danger,
                        contentColor = palette.surface,
                    ),
                    modifier = Modifier.testTag("delete_account_confirm_button"),
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.surface)
                    } else {
                        Text("Delete permanently")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAccountDialog = false },
                    enabled = !isDeletingAccount,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = MaterialTheme.appColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
