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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.NextBirthdayResult
import com.aistudio.birthdayautopilot.domain.PersonSearchFilter
import com.aistudio.birthdayautopilot.domain.relationshipCardLabel
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.EmptyStateView
import com.aistudio.birthdayautopilot.ui.components.PersonAvatar
import com.aistudio.birthdayautopilot.ui.components.SectionHeader
import com.aistudio.birthdayautopilot.ui.components.StatusPill
import com.aistudio.birthdayautopilot.ui.theme.AppTone
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    state: MainUiState.Ready,
    onAddPerson: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenPeople: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStudio: (birthdayId: String, personId: String) -> Unit,
    onEditPerson: (personId: String) -> Unit,
    onOpenChat: () -> Unit = {},
    onOpenMusicStudio: () -> Unit = {},
) {
    val palette = MaterialTheme.appColors
    val todayLabel = remember(state.settings.userTimezone) {
        BirthdayEngine.todayFor(null, state.settings.userTimezone)
            .format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
    }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d") }
    var searchQuery by remember { mutableStateOf("") }
    val isSearching = searchQuery.isNotBlank()
    val upcomingByPersonId = remember(state.upcoming) { state.upcoming.associateBy { it.person.id } }
    val searchResults = remember(state.people, searchQuery) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            PersonSearchFilter.filterPeople(
                people = state.people,
                rawQuery = searchQuery,
                includeSecondaryFields = false,
            )
        }
    }
    val statusSummary = when {
        state.actionNeeded.isNotEmpty() -> "${state.actionNeeded.size} need attention soon"
        state.todayCompleted.isNotEmpty() -> "All of today's birthdays sent"
        state.people.isEmpty() -> "Add your first birthday to begin"
        else -> "Everything is calm and on track"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
            ) {
                Surface(
                    color = palette.primary,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = todayLabel.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onPrimary.copy(alpha = 0.8f),
                            )
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("dashboard_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Open settings",
                                    tint = palette.onPrimary,
                                )
                            }
                        }
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.displayMedium,
                            color = palette.onPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${state.people.size} tracked · $statusSummary",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onPrimary.copy(alpha = 0.9f),
                        )
                    }
                }
            }
        }

        if (state.people.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search birthdays by name or phone") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("dashboard_search_clear_button"),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_search_input"),
                    )
                }
            }
        }

        if (isSearching) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    SectionHeader(title = "Matches (${searchResults.size})")
                }
            }
            if (searchResults.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        AppCard {
                            EmptyStateView(
                                icon = Icons.Outlined.Search,
                                title = "No matching birthdays",
                                subtitle = "Try a different name or phone number.",
                                actionLabel = "Clear search",
                                onAction = { searchQuery = "" },
                            )
                        }
                    }
                }
            } else {
                items(searchResults, key = { "search_${it.id}" }) { person ->
                    val upcoming = upcomingByPersonId[person.id]
                    Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        AppCard(
                            onClick = {
                                if (upcoming != null) {
                                    onOpenStudio(upcoming.birthdayId, person.id)
                                } else {
                                    onEditPerson(person.id)
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                PersonAvatar(name = person.name, highlight = upcoming?.daysUntil == 0)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = person.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val dateText = upcoming?.nextDate?.format(dateFmt)
                                        ?: if (!person.hasResolvableBirthday) "Feb 29 · needs setup" else "${person.birthdayMonth}/${person.birthdayDay}"
                                    Text(
                                        text = "${relationshipCardLabel(person.relationship, person.relationshipCloseness)} · $dateText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                    person.phoneNumber?.takeIf { it.isNotBlank() }?.let { phone ->
                                        Text(
                                            text = phone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (PersonSearchFilter.matchesPhone(phone, searchQuery)) palette.primary else palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                StatusPill(
                                    label = upcoming?.let { BirthdayEngine.formatDaysUntil(it.daysUntil) } ?: "Fix",
                                    tone = when {
                                        upcoming == null -> AppTone.WARNING
                                        upcoming.hasDraft -> AppTone.SUCCESS
                                        else -> AppTone.INFO
                                    },
                                )
                            }
                        }
                    }
                }
            }
        } else {

        if (state.leapRepairNeeded.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    Surface(
                        color = palette.warningContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = palette.onWarningContainer,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${state.leapRepairNeeded.size} leap-day birthday needs setup",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.onWarningContainer,
                                )
                                Text(
                                    text = "Choose Feb 28 or Mar 1 for non-leap years.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onWarningContainer,
                                )
                            }
                            TextButton(
                                onClick = { onEditPerson(state.leapRepairNeeded.first().id) },
                            ) {
                                Text("Fix", color = palette.onWarningContainer)
                            }
                        }
                    }
                }
            }
        }

        if (state.people.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    AppCard {
                        EmptyStateView(
                            icon = Icons.Outlined.Cake,
                            title = "No birthdays tracked yet",
                            subtitle = "Add people manually, import from Android Contacts, or bring in a CSV file.",
                            actionLabel = "Add first birthday",
                            onAction = onAddPerson,
                        )
                    }
                }
            }
        }

        if (state.actionNeeded.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    SectionHeader(title = "Action needed (${state.actionNeeded.size})")
                }
            }
            items(state.actionNeeded, key = { "action_${it.birthdayId}" }) { item ->
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    BirthdayActionCard(
                        item = item,
                        dateFmt = dateFmt,
                        onOpenStudio = { onOpenStudio(item.birthdayId, item.person.id) },
                    )
                }
            }
        }

        if (state.todayCompleted.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    SectionHeader(title = "Today's birthdays")
                }
            }
            items(state.todayCompleted, key = { "done_${it.birthdayId}" }) { item ->
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    AppCard(onClick = { onOpenStudio(item.birthdayId, item.person.id) }) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PersonAvatar(name = item.person.name, highlight = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.person.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = relationshipCardLabel(item.person.relationship, item.person.relationshipCloseness),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                            }
                            StatusPill(
                                label = "Sent",
                                tone = AppTone.SUCCESS,
                                icon = Icons.Outlined.CheckCircle,
                            )
                        }
                    }
                }
            }
        }

        if (state.upcomingNext30.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    SectionHeader(
                        title = "Upcoming (next 30 days)",
                        trailing = {
                            TextButton(
                                onClick = onOpenCalendar,
                                modifier = Modifier.testTag("see_all_birthdays_button"),
                            ) {
                                Text("See all birthdays")
                            }
                        },
                    )
                }
            }
            items(state.upcomingNext30.take(5), key = { "up_${it.birthdayId}" }) { item ->
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    AppCard(onClick = { onOpenStudio(item.birthdayId, item.person.id) }) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PersonAvatar(name = item.person.name)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.person.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val ageSuffix = item.ageTurning?.let { " · Turns $it" } ?: ""
                                Text(
                                    text = "${item.nextDate.format(dateFmt)}$ageSuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                            }
                            StatusPill(
                                label = BirthdayEngine.formatDaysUntil(item.daysUntil),
                                tone = if (item.hasDraft) AppTone.SUCCESS else AppTone.INFO,
                            )
                        }
                    }
                }
            }
        }

        }

        item {
            Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                SectionHeader(title = "Quick actions")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onAddPerson,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_add_person_button"),
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Add Person", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenCalendar,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_calendar_button"),
                    ) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Calendar", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onOpenChat,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_ai_chat_button"),
                    ) {
                        Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("AI Chat", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onOpenMusicStudio,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_music_studio_button"),
                    ) {
                        Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Song Studio", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenPeople,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dashboard_people_button"),
                ) {
                    Text("Browse all ${state.people.size} people")
                }
            }
        }
    }
}

@Composable
private fun BirthdayActionCard(
    item: NextBirthdayResult,
    dateFmt: DateTimeFormatter,
    onOpenStudio: () -> Unit,
) {
    val palette = MaterialTheme.appColors
    val pillTone = when {
        item.isHandedOff -> AppTone.WARNING
        item.isToday -> AppTone.DANGER
        item.hasDraft -> AppTone.SUCCESS
        else -> AppTone.WARNING
    }
    val pillLabel = when {
        item.isHandedOff -> "Confirm sent?"
        item.isToday -> "Today"
        item.hasDraft -> "Draft ready"
        else -> BirthdayEngine.formatDaysUntil(item.daysUntil)
    }

    AppCard(onClick = onOpenStudio) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PersonAvatar(name = item.person.name, highlight = item.isToday)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.person.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val ageText = item.ageTurning?.let { " · Turns $it" } ?: ""
                    Text(
                        text = "${relationshipCardLabel(item.person.relationship, item.person.relationshipCloseness)} · ${item.nextDate.format(dateFmt)}$ageText",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
                StatusPill(label = pillLabel, tone = pillTone)
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onOpenStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_studio_${item.person.id}"),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    when {
                        item.isHandedOff -> "Confirm or review message"
                        item.hasDraft -> "Review & send"
                        else -> "Draft message"
                    },
                )
            }
        }
    }
}
