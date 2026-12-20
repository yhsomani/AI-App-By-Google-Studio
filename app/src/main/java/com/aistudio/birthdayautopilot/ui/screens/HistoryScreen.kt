package com.aistudio.birthdayautopilot.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.birthdayautopilot.domain.ActivityEntry
import com.aistudio.birthdayautopilot.domain.DeliveryOutcome
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.EmptyStateView
import com.aistudio.birthdayautopilot.ui.components.PersonAvatar
import com.aistudio.birthdayautopilot.ui.components.StatusPill
import com.aistudio.birthdayautopilot.ui.theme.AppTone
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    state: MainUiState.Ready,
    onOpenStudio: (birthdayId: String, personId: String) -> Unit,
    onCopiedMessage: () -> Unit,
) {
    val palette = MaterialTheme.appColors
    val clipboard = LocalClipboardManager.current
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Text("Activity", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Drafts and delivery handoffs with confirmed send status.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(12.dp))
        }

        if (state.activityEntries.isEmpty()) {
            AppCard(modifier = Modifier.widthIn(max = 720.dp)) {
                EmptyStateView(
                    icon = Icons.Outlined.History,
                    title = "No message activity yet",
                    subtitle = "Draft a birthday wish in Message Studio and your history will appear here.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("history_list"),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.activityEntries, key = { it.draft.id }) { entry ->
                    ActivityCard(
                        entry = entry,
                        fmt = fmt,
                        onCopy = {
                            clipboard.setText(AnnotatedString(entry.draft.body))
                            onCopiedMessage()
                        },
                        onOpenStudio = { onOpenStudio(entry.draft.birthdayId, entry.draft.personId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityCard(
    entry: ActivityEntry,
    fmt: DateFormat,
    onCopy: () -> Unit,
    onOpenStudio: () -> Unit,
) {
    val palette = MaterialTheme.appColors
    val outcome = entry.latestHandoff?.outcome
    val (label, tone) = when (outcome) {
        DeliveryOutcome.CONFIRMED -> "Sent" to AppTone.SUCCESS
        DeliveryOutcome.LAUNCHED -> "Launched (${entry.latestHandoff.channel.displayName})" to AppTone.WARNING
        DeliveryOutcome.COPIED -> "Copied" to AppTone.INFO
        DeliveryOutcome.LAUNCH_FAILED -> "Launch failed" to AppTone.DANGER
        DeliveryOutcome.NOT_SENT -> "Not sent" to AppTone.NEUTRAL
        null -> entry.draft.status.displayName to AppTone.INFO
    }
    val ts = maxOf(entry.draft.updatedAtMillis, entry.latestHandoff?.atMillis ?: 0L)
    val name = entry.person?.name ?: "Contact"

    AppCard(onClick = onOpenStudio) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PersonAvatar(name = name, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (ts > 0L) {
                        Text(fmt.format(Date(ts)), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
                StatusPill(label = label, tone = tone)
            }
            if (entry.draft.body.isNotBlank()) {
                Text(
                    text = entry.draft.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${entry.draft.tone.displayName} · ${entry.draft.length.displayName} · ${entry.draft.providerType.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
                Row {
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy message")
                    }
                    IconButton(onClick = onOpenStudio) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = "Open Message Studio", tint = palette.primary)
                    }
                }
            }
        }
    }
}
