package com.aistudio.birthdayautopilot.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.CsvImportCandidate
import com.aistudio.birthdayautopilot.domain.LeapDayResolution
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.PersonSearchFilter
import com.aistudio.birthdayautopilot.domain.RelationshipCategory
import com.aistudio.birthdayautopilot.domain.relationshipCardLabel
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.ConfirmActionDialog
import com.aistudio.birthdayautopilot.ui.components.EmptyStateView
import com.aistudio.birthdayautopilot.ui.components.PersonAvatar
import com.aistudio.birthdayautopilot.ui.components.StatusPill
import com.aistudio.birthdayautopilot.ui.theme.AppTone
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(
    state: MainUiState.Ready,
    onAddPerson: () -> Unit,
    onEditPerson: (personId: String) -> Unit,
    onDeletePerson: (Person) -> Unit,
    onOpenStudioForPerson: (birthdayId: String, personId: String) -> Unit,
    onLoadDeviceContacts: suspend () -> List<CsvImportCandidate>,
    onParseCsv: (String) -> Pair<List<CsvImportCandidate>, String?>,
    onImportPeople: (List<Person>) -> Unit,
    onExportCsv: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = MaterialTheme.appColors
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d") }

    var searchQuery by remember { mutableStateOf("") }
    var selectedRelationship by remember { mutableStateOf<RelationshipCategory?>(null) }
    var selectedMonth by remember { mutableStateOf<Int?>(null) }
    var monthMenuExpanded by remember { mutableStateOf(false) }
    var detailPerson by remember { mutableStateOf<Person?>(null) }
    var confirmDeletePerson by remember { mutableStateOf<Person?>(null) }

    var importTitle by remember { mutableStateOf<String?>(null) }
    var importCandidates by remember { mutableStateOf<List<CsvImportCandidate>>(emptyList()) }
    var importError by remember { mutableStateOf<String?>(null) }
    val selectedImportRows = remember { mutableStateMapOf<Int, Boolean>() }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scope.launch {
                val found = onLoadDeviceContacts()
                importTitle = "Import from Android Contacts"
                importCandidates = found
                importError = if (found.isEmpty()) "No contacts with birthdays were found on this device." else null
                selectedImportRows.clear()
                found.forEach { selectedImportRows[it.rowNumber] = !it.isDuplicate }
            }
        } else {
            importTitle = "Contacts permission needed"
            importCandidates = emptyList()
            importError = "Grant Contacts access to scan birthdays from your phone."
        }
    }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Could not open the selected file.")
                    }
                }
                readResult.onSuccess { raw ->
                    val (found, error) = onParseCsv(raw)
                    importTitle = "Review CSV import"
                    importCandidates = found
                    importError = error
                    selectedImportRows.clear()
                    found.forEach { selectedImportRows[it.rowNumber] = !it.isDuplicate }
                }.onFailure { err ->
                    importTitle = "CSV import failed"
                    importCandidates = emptyList()
                    importError = err.localizedMessage ?: "Could not read the selected CSV file."
                    selectedImportRows.clear()
                }
            }
        }
    }

    val filtered = remember(state.people, searchQuery, selectedRelationship, selectedMonth) {
        PersonSearchFilter.filterPeople(
            people = state.people,
            rawQuery = searchQuery,
            relationship = selectedRelationship,
            month = selectedMonth,
            includeSecondaryFields = true,
        )
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("People", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CONTACTS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                scope.launch {
                                    val found = onLoadDeviceContacts()
                                    importTitle = "Import from Android Contacts"
                                    importCandidates = found
                                    importError = if (found.isEmpty()) "No contacts with birthdays were found." else null
                                    selectedImportRows.clear()
                                    found.forEach { selectedImportRows[it.rowNumber] = !it.isDuplicate }
                                }
                            } else {
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            }
                        },
                        modifier = Modifier.testTag("import_contacts_button"),
                    ) {
                        Icon(Icons.Outlined.Contacts, contentDescription = "Import from phone contacts")
                    }
                    IconButton(
                        onClick = { csvPickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                        modifier = Modifier.testTag("import_csv_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = "Import CSV")
                    }
                    IconButton(
                        onClick = onExportCsv,
                        modifier = Modifier.testTag("export_csv_button"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = "Export CSV")
                    }
                    IconButton(
                        onClick = onAddPerson,
                        modifier = Modifier.testTag("people_add_button"),
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = "Add person")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, phone, relationship, or fact") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("people_search_clear_button"),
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
                    .testTag("people_search_input"),
            )

            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    FilterChip(
                        selected = selectedRelationship == null,
                        onClick = { selectedRelationship = null },
                        label = { Text("All") },
                    )
                }
                items(RelationshipCategory.entries) { rel ->
                    FilterChip(
                        selected = selectedRelationship == rel,
                        onClick = { selectedRelationship = if (selectedRelationship == rel) null else rel },
                        label = { Text(rel.displayName) },
                    )
                }
                item {
                    androidx.compose.foundation.layout.Box {
                        FilterChip(
                            selected = selectedMonth != null,
                            onClick = { monthMenuExpanded = true },
                            label = {
                                Text(
                                    selectedMonth?.let {
                                        Month.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                    } ?: "Month",
                                )
                            },
                        )
                        DropdownMenu(
                            expanded = monthMenuExpanded,
                            onDismissRequest = { monthMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("All months") },
                                onClick = {
                                    selectedMonth = null
                                    monthMenuExpanded = false
                                },
                            )
                            (1..12).forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(Month.of(m).getDisplayName(TextStyle.FULL, Locale.getDefault())) },
                                    onClick = {
                                        selectedMonth = m
                                        monthMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (filtered.isEmpty()) {
            AppCard(modifier = Modifier.widthIn(max = 720.dp)) {
                EmptyStateView(
                    icon = Icons.Outlined.PeopleOutline,
                    title = if (state.people.isEmpty()) "No people yet" else "No matching people",
                    subtitle = if (state.people.isEmpty()) {
                        "Add a friend, family member, or colleague to start tracking birthdays."
                    } else {
                        "Try adjusting your search or filter chips."
                    },
                    actionLabel = when {
                        state.people.isEmpty() -> "Add person"
                        searchQuery.isNotBlank() -> "Clear search"
                        else -> null
                    },
                    onAction = when {
                        state.people.isEmpty() -> onAddPerson
                        searchQuery.isNotBlank() -> ({ searchQuery = "" })
                        else -> null
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("people_list"),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { person ->
                    val next = BirthdayEngine.nextOccurrence(person, state.settings.userTimezone)
                    AppCard(onClick = { detailPerson = person }) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PersonAvatar(name = person.name, highlight = next?.second == 0)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val dateText = when {
                                    !person.hasResolvableBirthday -> "Feb 29 · needs repair"
                                    next != null -> next.first.format(dateFmt)
                                    else -> "${person.birthdayMonth}/${person.birthdayDay}"
                                }
                                Text(
                                    text = "${relationshipCardLabel(person.relationship, person.relationshipCloseness)} · $dateText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                if (searchQuery.isNotBlank() && PersonSearchFilter.matchesPhone(person.phoneNumber, searchQuery)) {
                                    Text(
                                        text = person.phoneNumber.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (!person.hasResolvableBirthday) {
                                StatusPill(label = "Fix", tone = AppTone.WARNING)
                            } else if (next != null) {
                                StatusPill(
                                    label = BirthdayEngine.formatDaysUntil(next.second),
                                    tone = when {
                                        next.second == 0 -> AppTone.DANGER
                                        next.second <= 7 -> AppTone.WARNING
                                        else -> AppTone.NEUTRAL
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    detailPerson?.let { person ->
        val next = BirthdayEngine.nextOccurrence(person, state.settings.userTimezone)
        ModalBottomSheet(onDismissRequest = { detailPerson = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PersonAvatar(name = person.name, size = 52.dp, highlight = true)
                    Column {
                        Text(person.name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${person.relationship.displayName} (${person.relationshipCloseness.displayName})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                DetailRow(
                    label = "Birthday",
                    value = when {
                        !person.hasResolvableBirthday -> "Feb 29 · Choose Feb 28 or Mar 1"
                        next != null -> next.first.format(DateTimeFormatter.ofPattern("MMMM d"))
                        else -> "${person.birthdayMonth}/${person.birthdayDay}"
                    },
                )
                person.phoneNumber?.takeIf { it.isNotBlank() }?.let { DetailRow("Phone", it) }
                person.email?.takeIf { it.isNotBlank() }?.let { DetailRow("Email", it) }
                DetailRow("Preferred tone", person.preferredTone.displayName)
                DetailRow("Delivery channel", person.preferredDeliveryChannel.displayName)

                if (person.importantFacts.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Known facts", style = MaterialTheme.typography.titleSmall)
                    person.importantFacts.forEach { fact ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = palette.success,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(fact, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                if (person.hasResolvableBirthday && next != null) {
                    val bId = BirthdayEngine.birthdayIdFor(person.id, next.first.year)
                    Button(
                        onClick = {
                            detailPerson = null
                            onOpenStudioForPerson(bId, person.id)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_open_studio_button"),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Draft Message with AI")
                    }
                }
                OutlinedButton(
                    onClick = {
                        detailPerson = null
                        onEditPerson(person.id)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Edit Details")
                }
                TextButton(
                    onClick = {
                        detailPerson = null
                        confirmDeletePerson = person
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = palette.danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Remove Contact", color = palette.danger)
                }
            }
        }
    }

    confirmDeletePerson?.let { person ->
        ConfirmActionDialog(
            title = "Remove ${person.name}?",
            message = "They will be removed from your birthday list. You can undo right after deleting.",
            confirmLabel = "Remove",
            destructive = true,
            onConfirm = {
                confirmDeletePerson = null
                onDeletePerson(person)
            },
            onDismiss = { confirmDeletePerson = null },
        )
    }

    importTitle?.let { title ->
        ModalBottomSheet(onDismissRequest = { importTitle = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                importError?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.warning)
                }
                if (importCandidates.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(importCandidates, key = { it.rowNumber }) { candidate ->
                            val checked = selectedImportRows[candidate.rowNumber] ?: false
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selectedImportRows[candidate.rowNumber] = it },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.person.name, style = MaterialTheme.typography.titleSmall)
                                    val sub = buildString {
                                        append("${candidate.person.birthdayMonth}/${candidate.person.birthdayDay}")
                                        candidate.person.phoneNumber?.let { append(" · $it") }
                                        candidate.duplicateReason?.let { append(" · $it") }
                                        if (candidate.needsLeapDayRepair) append(" · Leap day (defaults Feb 28)")
                                    }
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val chosen = importCandidates
                                .filter { selectedImportRows[it.rowNumber] == true }
                                .map {
                                    if (it.needsLeapDayRepair && it.person.leapDayResolution == null) {
                                        it.person.copy(leapDayResolution = LeapDayResolution.FEB28)
                                    } else {
                                        it.person
                                    }
                                }
                            importTitle = null
                            if (chosen.isNotEmpty()) onImportPeople(chosen)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        val count = importCandidates.count { selectedImportRows[it.rowNumber] == true }
                        Text("Import $count selected")
                    }
                } else {
                    TextButton(
                        onClick = { importTitle = null },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val palette = MaterialTheme.appColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
