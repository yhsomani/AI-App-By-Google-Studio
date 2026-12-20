package com.aistudio.birthdayautopilot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.NextBirthdayResult
import com.aistudio.birthdayautopilot.domain.relationshipCardLabel
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.PersonAvatar
import com.aistudio.birthdayautopilot.ui.components.StatusPill
import com.aistudio.birthdayautopilot.ui.theme.AppTone
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    state: MainUiState.Ready,
    onOpenStudio: (birthdayId: String, personId: String) -> Unit,
) {
    val palette = MaterialTheme.appColors
    val today = remember(state.settings.userTimezone) {
        BirthdayEngine.todayFor(null, state.settings.userTimezone)
    }
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }

    val birthdaysById = remember(state.birthdays) { state.birthdays.associateBy { it.id } }
    val draftsByBirthday = remember(state.drafts) { state.drafts.associateBy { it.birthdayId } }
    val handoffsByBirthday = remember(state.handoffs) {
        state.handoffs.sortedByDescending { it.atMillis }.groupBy { it.birthdayId }.mapValues { it.value.first() }
    }

    val dayCounts = remember(state.people, currentMonth) {
        val map = mutableMapOf<LocalDate, Int>()
        state.people.filter { !it.isDeleted && it.hasResolvableBirthday }.forEach { person ->
            val resolved = BirthdayEngine.resolveBirthdayDateForYear(
                person.birthdayMonth,
                person.birthdayDay,
                currentMonth.year,
                person.leapDayResolution,
            )
            if (resolved != null && resolved.month == currentMonth.month) {
                map[resolved] = (map[resolved] ?: 0) + 1
            }
        }
        map
    }

    val monthTitle = remember(currentMonth) {
        currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    }
    val weekHeaders = listOf("M", "T", "W", "T", "F", "S", "S")
    val firstDayOfMonth = currentMonth.atDay(1)
    val leadingBlanks = firstDayOfMonth.dayOfWeek.value - 1 // Monday = 1 -> 0 blanks
    val totalCells = ((leadingBlanks + currentMonth.lengthOfMonth() + 6) / 7) * 7

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Calendar", style = MaterialTheme.typography.headlineLarge)
                TextButton(
                    onClick = { currentMonth = YearMonth.from(today) },
                    modifier = Modifier.testTag("calendar_today_button"),
                ) {
                    Text("Today")
                }
            }

            AppCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { currentMonth = currentMonth.minusMonths(1) },
                            modifier = Modifier.testTag("calendar_prev_month"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                        )
                        IconButton(
                            onClick = { currentMonth = currentMonth.plusMonths(1) },
                            modifier = Modifier.testTag("calendar_next_month"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekHeaders.forEach { d ->
                            Text(
                                text = d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    for (rowStart in 0 until totalCells step 7) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (offset in 0 until 7) {
                                val cellIndex = rowStart + offset
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum in 1..currentMonth.lengthOfMonth()) {
                                    val date = currentMonth.atDay(dayNum)
                                    val count = dayCounts[date] ?: 0
                                    val isToday = date == today
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isToday -> palette.primaryContainer
                                                    count > 0 -> palette.surfaceAlt
                                                    else -> androidx.compose.ui.graphics.Color.Transparent
                                                },
                                            )
                                            .clickable { selectedDate = date },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isToday || count > 0) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isToday) palette.onPrimaryContainer else palette.textPrimary,
                                            )
                                            if (count > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.primary),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                    }
                }
            }

            val monthBirthdays = dayCounts.entries
                .sortedBy { it.key }
                .flatMap { (date, _) ->
                    BirthdayEngine.birthdaysOnDate(
                        state.people,
                        date,
                        birthdaysById,
                        draftsByBirthday,
                        handoffsByBirthday,
                        userTimezone = state.settings.userTimezone,
                    )
                }

            Text(
                text = if (monthBirthdays.isEmpty()) "No birthdays in $monthTitle" else "${monthBirthdays.size} birthday(s) in $monthTitle",
                style = MaterialTheme.typography.titleSmall,
                color = palette.accent,
                modifier = Modifier.padding(top = 8.dp),
            )

            monthBirthdays.forEach { item ->
                CalendarBirthdayRow(
                    item = item,
                    onClick = { onOpenStudio(item.birthdayId, item.person.id) },
                )
            }
            Spacer(Modifier.height(80.dp))
        }
    }

    selectedDate?.let { date ->
        val dayItems = BirthdayEngine.birthdaysOnDate(
            state.people,
            date,
            birthdaysById,
            draftsByBirthday,
            handoffsByBirthday,
            userTimezone = state.settings.userTimezone,
        )
        ModalBottomSheet(onDismissRequest = { selectedDate = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")),
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (dayItems.isEmpty()) {
                    Text(
                        "No birthdays on this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                } else {
                    dayItems.forEach { item ->
                        CalendarBirthdayRow(
                            item = item,
                            onClick = {
                                selectedDate = null
                                onOpenStudio(item.birthdayId, item.person.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarBirthdayRow(
    item: NextBirthdayResult,
    onClick: () -> Unit,
) {
    val palette = MaterialTheme.appColors
    AppCard(onClick = onClick) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PersonAvatar(name = item.person.name, highlight = item.isToday)
            Column(modifier = Modifier.weight(1f)) {
                Text(item.person.name, style = MaterialTheme.typography.titleMedium)
                val age = item.ageTurning?.let { " · Turning $it" } ?: ""
                Text(
                    "${item.nextDate.format(DateTimeFormatter.ofPattern("MMM d"))}$age · ${relationshipCardLabel(item.person.relationship, item.person.relationshipCloseness)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
            if (item.isCompleted) {
                StatusPill("Sent", AppTone.SUCCESS, icon = Icons.Outlined.CheckCircle)
            } else {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = "Open Message Studio", tint = palette.primary)
            }
        }
    }
}
