package com.aistudio.birthdayautopilot.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.DeliveryChannel
import com.aistudio.birthdayautopilot.domain.LeapDayResolution
import com.aistudio.birthdayautopilot.domain.MessageTone
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.PersonInputValidator
import com.aistudio.birthdayautopilot.domain.PersonValidationErrors
import com.aistudio.birthdayautopilot.domain.RelationshipCategory
import com.aistudio.birthdayautopilot.domain.RelationshipCloseness
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.ConfirmActionDialog
import com.aistudio.birthdayautopilot.ui.theme.appColors
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonFormScreen(
    existingPerson: Person?,
    onSave: (Person) -> Unit,
    onBack: () -> Unit,
) {
    val palette = MaterialTheme.appColors
    var name by remember { mutableStateOf(existingPerson?.name ?: "") }
    var month by remember { mutableIntStateOf(existingPerson?.birthdayMonth ?: 1) }
    var day by remember { mutableIntStateOf(existingPerson?.birthdayDay ?: 1) }
    var birthYearText by remember { mutableStateOf(existingPerson?.birthYear?.toString() ?: "") }
    var leapDayResolution by remember { mutableStateOf(existingPerson?.leapDayResolution) }
    var relationship by remember { mutableStateOf(existingPerson?.relationship ?: RelationshipCategory.FRIEND) }
    var closeness by remember { mutableStateOf(existingPerson?.relationshipCloseness ?: RelationshipCloseness.CASUAL) }
    var phone by remember { mutableStateOf(existingPerson?.phoneNumber ?: "") }
    var email by remember { mutableStateOf(existingPerson?.email ?: "") }
    var tone by remember { mutableStateOf(existingPerson?.preferredTone ?: MessageTone.WARM) }
    var channel by remember { mutableStateOf(existingPerson?.preferredDeliveryChannel ?: DeliveryChannel.WHATSAPP) }
    var language by remember { mutableStateOf(existingPerson?.preferredLanguage ?: "en") }
    var timezone by remember { mutableStateOf(existingPerson?.timezone ?: "") }
    var notes by remember { mutableStateOf(existingPerson?.notes ?: "") }
    var factInput by remember { mutableStateOf("") }
    val facts = remember { mutableStateListOf<String>().apply { addAll(existingPerson?.importantFacts ?: emptyList()) } }

    var showMoreDetails by remember { mutableStateOf(existingPerson != null) }
    var monthExpanded by remember { mutableStateOf(false) }
    var dayExpanded by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf(PersonValidationErrors()) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val factsSnapshot = facts.toList()
    val isDirty = remember(
        name,
        month,
        day,
        birthYearText,
        leapDayResolution,
        phone,
        email,
        notes,
        factsSnapshot,
        relationship,
        closeness,
        tone,
        channel,
        language,
        timezone,
    ) {
        if (existingPerson == null) {
            name.isNotBlank() ||
                phone.isNotBlank() ||
                email.isNotBlank() ||
                birthYearText.isNotBlank() ||
                timezone.isNotBlank() ||
                notes.isNotBlank() ||
                factsSnapshot.isNotEmpty()
        } else {
            name != existingPerson.name ||
                month != existingPerson.birthdayMonth ||
                day != existingPerson.birthdayDay ||
                birthYearText != (existingPerson.birthYear?.toString() ?: "") ||
                leapDayResolution != existingPerson.leapDayResolution ||
                phone != (existingPerson.phoneNumber ?: "") ||
                email != (existingPerson.email ?: "") ||
                notes != existingPerson.notes ||
                relationship != existingPerson.relationship ||
                closeness != existingPerson.relationshipCloseness ||
                tone != existingPerson.preferredTone ||
                channel != existingPerson.preferredDeliveryChannel ||
                language != existingPerson.preferredLanguage ||
                timezone != (existingPerson.timezone ?: "") ||
                factsSnapshot != existingPerson.importantFacts
        }
    }

    val requestBack = {
        if (isDirty) showDiscardDialog = true else onBack()
    }
    BackHandler(onBack = requestBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existingPerson == null) "Add Person" else "Edit Person") },
                navigationIcon = {
                    IconButton(onClick = requestBack, modifier = Modifier.testTag("form_back_button")) {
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (errors.name != null) errors = errors.copy(name = null)
                    },
                    label = { Text("Full name *") },
                    isError = errors.name != null,
                    supportingText = errors.name?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("person_name_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { monthExpanded = true },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("person_month_picker"),
                        ) {
                            Text(Month.of(month).getDisplayName(TextStyle.FULL, Locale.getDefault()))
                        }
                        DropdownMenu(expanded = monthExpanded, onDismissRequest = { monthExpanded = false }) {
                            (1..12).forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(Month.of(m).getDisplayName(TextStyle.FULL, Locale.getDefault())) },
                                    onClick = {
                                        month = m
                                        val maxD = if (m == 2) 29 else BirthdayEngine.daysInMonth(m, 2024)
                                        if (day > maxD) day = maxD
                                        monthExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(0.7f)) {
                        OutlinedButton(
                            onClick = { dayExpanded = true },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("person_day_picker"),
                        ) {
                            Text("Day $day")
                        }
                        DropdownMenu(expanded = dayExpanded, onDismissRequest = { dayExpanded = false }) {
                            val maxD = if (month == 2) 29 else BirthdayEngine.daysInMonth(month, 2024)
                            (1..maxD).forEach { d ->
                                DropdownMenuItem(
                                    text = { Text("$d") },
                                    onClick = {
                                        day = d
                                        dayExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                if (month == 2 && day == 29) {
                    AppCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Leap-day birthday", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Choose which day to celebrate in non-leap years:",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LeapDayResolution.entries.forEach { res ->
                                    FilterChip(
                                        selected = leapDayResolution == res,
                                        onClick = {
                                            leapDayResolution = res
                                            if (errors.leapDay != null) errors = errors.copy(leapDay = null)
                                        },
                                        label = { Text(res.displayName) },
                                    )
                                }
                            }
                            errors.leapDay?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = palette.danger)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = birthYearText,
                    onValueChange = {
                        if (it.length <= 4) {
                            birthYearText = it.filter { ch -> ch.isDigit() }
                            if (errors.birthYear != null) errors = errors.copy(birthYear = null)
                        }
                    },
                    label = { Text("Birth year (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = errors.birthYear != null,
                    supportingText = errors.birthYear?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("person_year_input"),
                )

                Text("Relationship", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelationshipCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = relationship == cat,
                            onClick = { relationship = cat },
                            label = { Text(cat.displayName) },
                        )
                    }
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        if (errors.phone != null) errors = errors.copy(phone = null)
                    },
                    label = { Text("Phone number (for WhatsApp / SMS)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = errors.phone != null,
                    supportingText = errors.phone?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("person_phone_input"),
                )

                TextButton(
                    onClick = { showMoreDetails = !showMoreDetails },
                    modifier = Modifier.align(Alignment.Start),
                ) {
                    Icon(
                        if (showMoreDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(if (showMoreDetails) "Hide personalization details" else "More details (tone, facts, channel)")
                }

                if (showMoreDetails) {
                    Text("Closeness", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RelationshipCloseness.entries.forEach { c ->
                            FilterChip(
                                selected = closeness == c,
                                onClick = { closeness = c },
                                label = { Text(c.displayName) },
                            )
                        }
                    }

                    Text("Preferred tone", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MessageTone.entries.forEach { t ->
                            FilterChip(
                                selected = tone == t,
                                onClick = { tone = t },
                                label = { Text(t.displayName) },
                            )
                        }
                    }

                    Text("Preferred channel", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeliveryChannel.entries.forEach { ch ->
                            FilterChip(
                                selected = channel == ch,
                                onClick = { channel = ch },
                                label = { Text(ch.displayName) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            if (errors.email != null) errors = errors.copy(email = null)
                        },
                        label = { Text("Email (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        isError = errors.email != null,
                        supportingText = errors.email?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = language,
                            onValueChange = { language = it.take(10) },
                            label = { Text("Language") },
                            placeholder = { Text("en") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f),
                        )
                        OutlinedTextField(
                            value = timezone,
                            onValueChange = {
                                timezone = it.take(64)
                                if (errors.timezone != null) errors = errors.copy(timezone = null)
                            },
                            label = { Text("Timezone (optional)") },
                            placeholder = { Text("America/New_York") },
                            isError = errors.timezone != null,
                            supportingText = errors.timezone?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Text("Personal facts for AI", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = factInput,
                            onValueChange = { factInput = it.take(PersonInputValidator.MAX_FACT_LENGTH) },
                            placeholder = { Text("e.g. Loves trail running") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("person_fact_input"),
                        )
                        IconButton(
                            onClick = {
                                val trimmed = factInput.trim()
                                if (trimmed.isNotEmpty() && facts.size < PersonInputValidator.MAX_FACTS_COUNT) {
                                    facts.add(trimmed)
                                    factInput = ""
                                }
                            },
                            modifier = Modifier.testTag("add_fact_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add fact")
                        }
                    }
                    if (facts.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            facts.forEachIndexed { idx, f ->
                                InputChip(
                                    selected = false,
                                    onClick = { facts.removeAt(idx) },
                                    label = { Text(f) },
                                    trailingIcon = {
                                        Icon(Icons.Outlined.Close, contentDescription = "Remove fact", modifier = Modifier.size(14.dp))
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(PersonInputValidator.MAX_NOTES_LENGTH) },
                        label = { Text("Notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val validation = PersonInputValidator.validate(
                            name = name,
                            month = month,
                            day = day,
                            birthYearText = birthYearText,
                            leapDayResolution = leapDayResolution,
                            phone = phone,
                            email = email,
                            notes = notes,
                            facts = facts.toList(),
                            timezone = timezone,
                        )
                        errors = validation
                        if (!validation.isValid) return@Button

                        val person = (existingPerson ?: Person()).copy(
                            name = name.trim(),
                            birthdayMonth = month,
                            birthdayDay = day,
                            birthYear = birthYearText.trim().toIntOrNull(),
                            leapDayResolution = if (month == 2 && day == 29) leapDayResolution else null,
                            relationship = relationship,
                            relationshipCloseness = closeness,
                            phoneNumber = phone.trim().ifBlank { null },
                            email = email.trim().ifBlank { null },
                            preferredTone = tone,
                            preferredDeliveryChannel = channel,
                            preferredLanguage = language.trim().ifBlank { "en" },
                            timezone = timezone.trim().ifBlank { null },
                            importantFacts = facts.toList(),
                            notes = notes,
                        )
                        onSave(person)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_person_button"),
                ) {
                    Text(if (existingPerson == null) "Save birthday" else "Save changes")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showDiscardDialog) {
        ConfirmActionDialog(
            title = "Discard changes?",
            message = "You have unsaved edits to this contact.",
            confirmLabel = "Discard",
            dismissLabel = "Keep editing",
            destructive = true,
            onConfirm = {
                showDiscardDialog = false
                onBack()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }
}
