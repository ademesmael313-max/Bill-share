@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearth.feature.chores

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.R
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.component.EmptyState
import com.hearth.core.design.component.MemberAvatar
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.logic.ChoreCalendar
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletion
import com.hearth.domain.model.ChoreCompletionType
import com.hearth.domain.model.Member
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun ChoresScreen(
    initialCreateOpen: Boolean = false,
    onCreateOpened: () -> Unit = {},
    viewModel: ChoresViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var createOpen by remember { mutableStateOf(false) }
    var awayOpen by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    var selectedDate by remember { mutableStateOf(ChoreCalendar.startOfDay(now)) }
    var selectedTab by remember { mutableStateOf(ChoreTab.TODAY) }

    LaunchedEffect(initialCreateOpen, uiState.isLoading, uiState.household?.id) {
        if (initialCreateOpen && !uiState.isLoading && uiState.household != null) {
            createOpen = true
            onCreateOpened()
        }
    }

    ChoresContent(
        uiState = uiState,
        selectedDate = selectedDate,
        selectedTab = selectedTab,
        createOpen = createOpen,
        awayOpen = awayOpen,
        onSelectedDateChange = { selectedDate = ChoreCalendar.startOfDay(it) },
        onTabSelected = { selectedTab = it },
        onCreateDismiss = { createOpen = false },
        onCreate = { name, icon, frequency, participants, start, effort ->
            viewModel.createChore(name, icon, frequency, participants, start, effort)
            createOpen = false
        },
        onAwayDismiss = { awayOpen = false },
        onAwaySave = { memberId, start, end ->
            viewModel.addAwayPeriod(memberId, start, end)
            awayOpen = false
        },
        onDone = viewModel::markDone,
        onSkip = viewModel::skipChore,
        onSwap = viewModel::swapChoreTurns,
        onDeleteAway = viewModel::deleteAwayPeriod,
        onAddChore = { createOpen = true },
        onAddAway = { awayOpen = true },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoresContent(
    uiState: ChoresUiState,
    selectedDate: Long,
    selectedTab: ChoreTab,
    createOpen: Boolean,
    awayOpen: Boolean,
    onSelectedDateChange: (Long) -> Unit,
    onTabSelected: (ChoreTab) -> Unit,
    onCreateDismiss: () -> Unit,
    onCreate: (String, String, Int, List<String>, Long, Int) -> Unit,
    onAwayDismiss: () -> Unit,
    onAwaySave: (String, String, String) -> Unit,
    onDone: (String, String) -> Unit,
    onSkip: (String, String) -> Unit,
    onSwap: (String, String, String) -> Unit,
    onDeleteAway: (String) -> Unit,
    onAddChore: () -> Unit,
    onAddAway: () -> Unit,
) {
    val today = remember { ChoreCalendar.startOfDay(System.currentTimeMillis()) }
    val calendarDays = remember(today) { ChoreCalendar.nextSevenDays(today) }
    val referenceDate = ChoreCalendar.startOfDay(selectedDate)
    val visibleChores = uiState.chores.filter { chore ->
        val due = chore.nextDueAt
        when (selectedTab) {
            ChoreTab.TODAY -> due != null && ChoreCalendar.isSameDay(due, referenceDate)
            ChoreTab.THIS_WEEK -> ChoreCalendar.isInNextDays(due, referenceDate, 7)
            ChoreTab.OVERDUE -> ChoreCalendar.isOverdueForDate(due, today)
        }
    }.sortedBy { it.nextDueAt ?: Long.MAX_VALUE }

    val choresDescription = stringResource(R.string.a11y_chores)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.chores_title)) },
                actions = {
                    IconButton(onClick = onAddAway) {
                        Icon(
                            imageVector = Icons.Filled.EventAvailable,
                            contentDescription = "Add member away period",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (uiState.household != null && uiState.members.isNotEmpty()) {
                FloatingActionButton(onClick = onAddChore) {
                    Icon(Icons.Filled.Add, contentDescription = "Add chore")
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .semantics { contentDescription = choresDescription },
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(calendarDays, key = { it }) { day ->
                    val date = ChoreCalendar.localDate(day)
                    val selected = ChoreCalendar.isSameDay(day, referenceDate)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectedDateChange(day) },
                        label = {
                            Text(
                                text = date.format(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())),
                            )
                        },
                    )
                }
            }
            TabRow(selectedTabIndex = selectedTab.ordinal) {
                Tab(
                    selected = selectedTab == ChoreTab.TODAY,
                    onClick = { onTabSelected(ChoreTab.TODAY) },
                    text = { Text("Today") },
                )
                Tab(
                    selected = selectedTab == ChoreTab.THIS_WEEK,
                    onClick = { onTabSelected(ChoreTab.THIS_WEEK) },
                    text = { Text("This week") },
                )
                Tab(
                    selected = selectedTab == ChoreTab.OVERDUE,
                    onClick = { onTabSelected(ChoreTab.OVERDUE) },
                    text = { Text("Overdue") },
                )
            }
            uiState.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            uiState.notice?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (uiState.isLoading) {
                EmptyState(
                    title = stringResource(R.string.common_loading),
                    subtitle = "Loading your chores…",
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (uiState.household == null) {
                EmptyState(
                    title = stringResource(R.string.chores_empty_title),
                    subtitle = stringResource(R.string.chores_empty_subtitle),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (visibleChores.isEmpty()) {
                        item {
                            EmptyState(
                                title = "No chores in this view",
                                subtitle = "Choose another tab or add a recurring chore.",
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            )
                        }
                    } else {
                        items(visibleChores, key = { it.id }) { chore ->
                            ChoreCard(
                                chore = chore,
                                members = uiState.members,
                                completions = uiState.completions.filter { it.choreId == chore.id },
                                enabled = !uiState.isSaving,
                                onDone = onDone,
                                onSkip = onSkip,
                                onSwap = onSwap,
                            )
                        }
                    }
                    if (uiState.awayPeriods.isNotEmpty()) {
                        item {
                            Text(
                                text = "Away periods",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                        items(uiState.awayPeriods, key = { it.id }) { period ->
                            val member = uiState.members.firstOrNull { it.id == period.memberId }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member?.name ?: period.memberId)
                                    Text(
                                        text = "${formatDate(period.startDateEpochMillis)} – ${formatDate(period.endDateEpochMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { onDeleteAway(period.id) }) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (createOpen) {
        ChoreEditorDialog(
            members = uiState.members,
            onDismiss = onCreateDismiss,
            onSave = onCreate,
        )
    }
    if (awayOpen) {
        AwayPeriodDialog(
            members = uiState.members,
            onDismiss = onAwayDismiss,
            onSave = onAwaySave,
        )
    }
}

@Composable
private fun ChoreCard(
    chore: Chore,
    members: List<Member>,
    completions: List<ChoreCompletion>,
    enabled: Boolean,
    onDone: (String, String) -> Unit,
    onSkip: (String, String) -> Unit,
    onSwap: (String, String, String) -> Unit,
) {
    var doneDialogOpen by remember { mutableStateOf(false) }
    var swapDialogOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var showCheck by remember { mutableStateOf(false) }
    val assignee = members.firstOrNull { it.id == chore.assignedMemberId }
    val animationsEnabled = rememberAnimationsEnabled()

    LaunchedEffect(showCheck, animationsEnabled) {
        if (showCheck) {
            delay(if (animationsEnabled) 550L else 0L)
            showCheck = false
        }
    }

    AnimatedContent(
        targetState = chore.assignedMemberId,
        modifier = Modifier.fillMaxWidth(),
        label = "choreCardRotation",
        transitionSpec = {
            slideInHorizontally(
                animationSpec = HearthMotion.standardTween(animationsEnabled),
            ) { it / 4 } + fadeIn(
                animationSpec = HearthMotion.standardTween(animationsEnabled),
            ) togetherWith
                slideOutHorizontally(
                    animationSpec = HearthMotion.standardTween(animationsEnabled),
                ) { -it / 4 } + fadeOut(
                    animationSpec = HearthMotion.standardTween(animationsEnabled),
                )
        },
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        MemberAvatar(
                            memberId = chore.assignedMemberId,
                            name = assignee?.name ?: chore.assignedMemberId,
                            colorHex = assignee?.colorHex,
                        )
                        if (showCheck) {
                            SelfDrawingCheckmark(
                                active = true,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(32.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(chore.title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${chore.icon} · ${chore.effortPoints} effort point${if (chore.effortPoints == 1) "" else "s"} · every ${chore.frequencyDays} day(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = chore.nextDueAt?.let(::formatDate) ?: "Unscheduled",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOverdueForDisplay(chore)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Assigned to ${assignee?.name ?: chore.assignedMemberId}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Button(
                        onClick = { doneDialogOpen = true },
                        enabled = enabled,
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Done")
                    }
                    OutlinedButton(
                        onClick = { onSkip(chore.id, chore.assignedMemberId) },
                        enabled = enabled,
                    ) { Text("Skip") }
                    TextButton(onClick = { swapDialogOpen = true }, enabled = enabled) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Swap")
                    }
                    TextButton(onClick = { historyOpen = !historyOpen }) {
                        Text(if (historyOpen) "Hide history" else "History")
                    }
                }
                if (historyOpen) {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        if (completions.isEmpty()) {
                            Text("No completions recorded yet.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            completions.take(8).forEach { completion ->
                                val member = members.firstOrNull { it.id == completion.memberId }
                                Text(
                                    text = "${if (completion.type == ChoreCompletionType.DONE) "Done" else "Skipped"} by ${member?.name ?: completion.memberId} · ${formatDate(completion.performedAtEpochMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (doneDialogOpen) {
        DoneDialog(
            chore = chore,
            members = members,
            onDismiss = { doneDialogOpen = false },
            onConfirm = { performerId ->
                showCheck = true
                onDone(chore.id, performerId)
                doneDialogOpen = false
            },
        )
    }
    if (swapDialogOpen) {
        SwapDialog(
            chore = chore,
            members = members,
            onDismiss = { swapDialogOpen = false },
            onConfirm = { first, second ->
                onSwap(chore.id, first, second)
                swapDialogOpen = false
            },
        )
    }
}

// Kept as a composable-free predicate so overdue styling uses calendar days.
private fun isOverdueForDisplay(chore: Chore): Boolean =
    chore.nextDueAt != null && ChoreCalendar.isOverdueForDate(
        chore.nextDueAt,
        System.currentTimeMillis(),
    )

@Composable
private fun DoneDialog(
    chore: Chore,
    members: List<Member>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var performer by remember { mutableStateOf(chore.assignedMemberId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Who completed ${chore.title}?") },
        text = {
            MemberDropdown(
                members = members,
                selectedId = performer,
                onSelected = { performer = it },
                label = "Completed by",
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(performer) }) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SwapDialog(
    chore: Chore,
    members: List<Member>,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    val participants = members.filter { it.id in chore.effectiveRotationOrder }
    var first by remember { mutableStateOf(chore.effectiveRotationOrder.getOrElse(0) { "" }) }
    var second by remember { mutableStateOf(chore.effectiveRotationOrder.getOrElse(1) { "" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Swap turns") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MemberDropdown(participants, first, { first = it }, "First member")
                MemberDropdown(participants, second, { second = it }, "Second member")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(first, second) },
                enabled = first.isNotBlank() && second.isNotBlank() && first != second,
            ) { Text("Swap turns") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ChoreEditorDialog(
    members: List<Member>,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, List<String>, Long, Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("chore") }
    var frequency by remember { mutableStateOf("7") }
    var effort by remember { mutableStateOf(1) }
    var participants by remember { mutableStateOf(members.map { it.id }) }
    var startDate by remember {
        mutableStateOf(LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.ISO_LOCAL_DATE))
    }
    val startEpochMillis = remember(startDate) {
        runCatching {
            ChoreCalendar.startOfDay(
                LocalDate.parse(startDate)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli(),
            )
        }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create chore") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it },
                    label = { Text("Icon") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = frequency,
                    onValueChange = { frequency = it.filter(Char::isDigit) },
                    label = { Text("Every N days") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text("Start date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..3).forEach { points ->
                        FilterChip(
                            selected = effort == points,
                            onClick = { effort = points },
                            label = { Text("$points") },
                        )
                    }
                }
                Text("Participants and rotation order", style = MaterialTheme.typography.titleSmall)
                members.forEach { member ->
                    val index = participants.indexOf(member.id)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = index >= 0,
                            onCheckedChange = { checked ->
                                participants = if (checked) {
                                    if (member.id in participants) participants else participants + member.id
                                } else {
                                    participants - member.id
                                }
                            },
                        )
                        Text(member.name, modifier = Modifier.weight(1f))
                        if (index > 0) {
                            IconButton(onClick = {
                                val reordered = participants.toMutableList()
                                val value = reordered[index]
                                reordered[index] = reordered[index - 1]
                                reordered[index - 1] = value
                                participants = reordered
                            }) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move earlier")
                            }
                        }
                        if (index >= 0 && index < participants.lastIndex) {
                            IconButton(onClick = {
                                val reordered = participants.toMutableList()
                                val value = reordered[index]
                                reordered[index] = reordered[index + 1]
                                reordered[index + 1] = value
                                participants = reordered
                            }) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move later")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        icon,
                        frequency.toIntOrNull() ?: 0,
                        participants,
                        startEpochMillis ?: 0L,
                        effort,
                    )
                },
                enabled = name.isNotBlank() && icon.isNotBlank() && startEpochMillis != null &&
                    frequency.toIntOrNull()?.let { it >= 1 } == true && participants.isNotEmpty(),
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AwayPeriodDialog(
    members: List<Member>,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var memberId by remember { mutableStateOf(members.firstOrNull()?.id.orEmpty()) }
    var start by remember { mutableStateOf(LocalDate.now(ZoneOffset.UTC).toString()) }
    var end by remember { mutableStateOf(LocalDate.now(ZoneOffset.UTC).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Member away") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MemberDropdown(members, memberId, { memberId = it }, "Member")
                OutlinedTextField(
                    value = start,
                    onValueChange = { start = it },
                    label = { Text("Start date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = end,
                    onValueChange = { end = it },
                    label = { Text("End date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(memberId, start, end) }, enabled = memberId.isNotBlank()) {
                Text("Save away period")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MemberDropdown(
    members: List<Member>,
    selectedId: String,
    onSelected: (String) -> Unit,
    label: String,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = members.firstOrNull { it.id == selectedId }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("$label: ${selected?.name ?: selectedId.ifBlank { "Choose member" }}")
        }
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            members.forEach { member ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(member.name) },
                    onClick = {
                        onSelected(member.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** A checkmark whose two strokes draw themselves when a chore is completed. */
@Composable
private fun SelfDrawingCheckmark(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = HearthMotion.quickTween<Float>(animationsEnabled),
        label = "checkmarkProgress",
    )
    val checkColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val first = Offset(size.width * 0.18f, size.height * 0.52f)
        val middle = Offset(size.width * 0.43f, size.height * 0.76f)
        val last = Offset(size.width * 0.84f, size.height * 0.24f)
        val firstProgress = (progress / 0.4f).coerceIn(0f, 1f)
        val secondProgress = ((progress - 0.4f) / 0.6f).coerceIn(0f, 1f)
        drawLine(
            color = checkColor,
            start = first,
            end = first.lerp(middle, firstProgress),
            strokeWidth = size.minDimension * 0.1f,
            cap = StrokeCap.Round,
        )
        if (secondProgress > 0f) {
            drawLine(
                color = checkColor,
                start = middle,
                end = middle.lerp(last, secondProgress),
                strokeWidth = size.minDimension * 0.1f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun Offset.lerp(target: Offset, fraction: Float): Offset = Offset(
    x + (target.x - x) * fraction,
    y + (target.y - y) * fraction,
)

private fun formatDate(epochMillis: Long): String =
    LocalDate.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))

@Preview(showBackground = true)
@Composable
private fun ChoresPreview() {
    HearthTheme {
        ChoresContent(
            uiState = ChoresUiState(isLoading = false),
            selectedDate = System.currentTimeMillis(),
            selectedTab = ChoreTab.TODAY,
            createOpen = false,
            awayOpen = false,
            onSelectedDateChange = {},
            onTabSelected = {},
            onCreateDismiss = {},
            onCreate = { _, _, _, _, _, _ -> },
            onAwayDismiss = {},
            onAwaySave = { _, _, _ -> },
            onDone = { _, _ -> },
            onSkip = { _, _ -> },
            onSwap = { _, _, _ -> },
            onDeleteAway = {},
            onAddChore = {},
            onAddAway = {},
        )
    }
}
