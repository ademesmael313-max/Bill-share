package com.hearth.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.R
import com.hearth.core.design.component.HearthEmptyState
import com.hearth.core.design.component.HearthErrorState
import com.hearth.core.design.component.HearthLoadingState
import com.hearth.core.design.component.MemberAvatar
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.logic.ChoreCalendar
import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletionType
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.Money
import com.hearth.domain.model.format
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenHousehold: (String) -> Unit,
    onAddExpense: () -> Unit = {},
    onAddChore: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeContent(
        uiState = uiState,
        onOpenSettings = onOpenSettings,
        onOpenHousehold = onOpenHousehold,
        onRetry = viewModel::retry,
        onAddExpense = onAddExpense,
        onAddChore = onAddChore,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onOpenSettings: () -> Unit,
    onOpenHousehold: (String) -> Unit,
    onRetry: () -> Unit,
    onAddExpense: () -> Unit = {},
    onAddChore: () -> Unit = {},
) {
    var quickAddOpen by remember { mutableStateOf(false) }
    val animationsEnabled = rememberAnimationsEnabled()
    val now = remember { System.currentTimeMillis() }
    val today = remember(now) { ChoreCalendar.startOfDay(now) }
    val currentMember = uiState.currentMember
    val yourChores = uiState.chores.filter { chore ->
        val due = chore.nextDueAt
        chore.assignedMemberId == currentMember?.id && due != null &&
            (ChoreCalendar.isToday(due, today) ||
                ChoreCalendar.isOverdueForDate(due, today))
    }
    val upcomingBills = uiState.recurringBills
        .filter { !it.isDeleted && it.nextDueAt >= today }
        .sortedBy { it.nextDueAt }
        .take(3)
    val activities = (
        uiState.expenses.filter { !it.isDeleted }.map { expense ->
            HomeActivity(
                id = "expense_${expense.id}",
                title = expense.title,
                detail = "Expense · ${Money(expense.amountMinor, expense.currencyCode).format()}",
                timestamp = expense.dateEpochMillis,
            )
        } + uiState.choreCompletions.map { completion ->
            val member = uiState.members.firstOrNull { it.id == completion.memberId }
            HomeActivity(
                id = "completion_${completion.id}",
                title = if (completion.type == ChoreCompletionType.DONE) {
                    "Chore completed"
                } else {
                    "Chore skipped"
                },
                detail = "${member?.name ?: completion.memberId} · ${formatDate(completion.performedAtEpochMillis)}",
                timestamp = completion.performedAtEpochMillis,
            )
        }
        ).sortedByDescending { it.timestamp }.take(5)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(uiState.household?.name ?: stringResource(R.string.home_title))
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.nav_settings),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                AnimatedVisibility(
                    visible = quickAddOpen,
                    enter = expandVertically(
                        animationSpec = HearthMotion.standardTween(animationsEnabled),
                    ) + fadeIn(animationSpec = HearthMotion.standardTween(animationsEnabled)),
                ) {
                    Column(
                        modifier = Modifier.padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                quickAddOpen = false
                                onAddExpense()
                            },
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Expense")
                        }
                        Button(
                            onClick = {
                                quickAddOpen = false
                                onAddChore()
                            },
                        ) {
                            Icon(Icons.Filled.TaskAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Chore")
                        }
                    }
                }
                FloatingActionButton(onClick = { quickAddOpen = !quickAddOpen }) {
                    Icon(
                        imageVector = if (quickAddOpen) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = "Quick add",
                    )
                }
            }
        },
    ) { padding ->
        when {
            uiState.isLoading -> {
                HearthLoadingState(
                    message = stringResource(R.string.home_loading),
                    modifier = Modifier.padding(padding),
                )
            }
            uiState.errorMessage != null -> {
                HearthErrorState(
                    title = stringResource(R.string.home_error_title),
                    message = uiState.errorMessage
                        ?: stringResource(R.string.common_error_generic),
                    retryLabel = stringResource(R.string.home_retry),
                    onRetry = onRetry,
                    modifier = Modifier.padding(padding),
                )
            }
            uiState.isEmpty -> {
                HearthEmptyState(
                    title = stringResource(R.string.home_empty_title),
                    subtitle = stringResource(R.string.home_empty_subtitle),
                    modifier = Modifier.padding(padding),
                )
            }
            else -> {
                val homeDescription = stringResource(R.string.a11y_home)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .semantics { contentDescription = homeDescription },
                    contentPadding = PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = 16.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        HomeEntrance(index = 0) {
                            GreetingCard(
                                memberName = currentMember?.name,
                                totalSpentMinor = uiState.totalSpentMinor,
                                currencyCode = uiState.household?.currencyCode ?: CurrencyCode.USD,
                            )
                        }
                    }
                    item {
                        HomeEntrance(index = 1) {
                            YourBalanceCard(uiState.yourBalance)
                        }
                    }
                    item {
                        HomeEntrance(index = 2) {
                            SectionTitle("Your chores today")
                        }
                    }
                    if (yourChores.isEmpty()) {
                        item { Text("Nothing assigned to you today.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(yourChores, key = { it.id }) { chore ->
                            DashboardChoreRow(
                                chore = chore,
                                assignee = uiState.members.firstOrNull { it.id == chore.assignedMemberId },
                            )
                        }
                    }
                    item {
                        HomeEntrance(index = 3) {
                            SectionTitle("Upcoming bills")
                        }
                    }
                    if (upcomingBills.isEmpty()) {
                        item { Text("No upcoming recurring bills.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(upcomingBills, key = { it.id }) { bill ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bill.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = formatDate(bill.nextDueAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(Money(bill.amountMinor, bill.currencyCode).format())
                            }
                        }
                    }
                    item {
                        HomeEntrance(index = 4) {
                            SectionTitle("Recent activity")
                        }
                    }
                    if (activities.isEmpty()) {
                        item { Text("Your shared activity will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(activities, key = { it.id }) { activity ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(activity.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = activity.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        HomeEntrance(index = 5) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Household", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    uiState.household?.let { onOpenHousehold(it.id) }
                                }) {
                                    Icon(Icons.Filled.Group, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Manage members")
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.members.forEach { member ->
                                MemberAvatar(
                                    memberId = member.id,
                                    name = member.name,
                                    colorHex = member.colorHex,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GreetingCard(
    memberName: String?,
    totalSpentMinor: Long,
    currencyCode: CurrencyCode,
) {
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "$greeting${memberName?.let { ", $it" } ?: ""}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Shared spending · ${Money(totalSpentMinor, currencyCode).format()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun YourBalanceCard(balance: Balance?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Your balance", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            if (balance == null) {
                Text("Add a member to see your balance.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(
                    text = when {
                        balance.isSettled -> "Settled up"
                        balance.isOwed -> "You are owed ${balance.money.absoluteOrNull()?.format()
                            ?: "Amount out of range"}"
                        else -> "You owe ${balance.money.absoluteOrNull()?.format()
                            ?: "Amount out of range"}"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = when {
                        balance.isOwed -> MaterialTheme.colorScheme.primary
                        balance.isOwing -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun DashboardChoreRow(chore: Chore, assignee: Member?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberAvatar(
            memberId = chore.assignedMemberId,
            name = assignee?.name ?: chore.assignedMemberId,
            colorHex = assignee?.colorHex,
            size = 36.dp,
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(chore.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${chore.nextDueAt?.let(::formatDate) ?: "Unscheduled"} · ${chore.effortPoints} pts",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class HomeActivity(
    val id: String,
    val title: String,
    val detail: String,
    val timestamp: Long,
)

@Composable
private fun HomeEntrance(
    index: Int,
    content: @Composable () -> Unit,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    var visible by remember(animationsEnabled) { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(index, animationsEnabled) {
        if (!animationsEnabled) {
            visible = true
        } else {
            delay(index * 70L)
            visible = true
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = HearthMotion.standardTween(animationsEnabled)) +
            slideInVertically(
                animationSpec = HearthMotion.standardTween(animationsEnabled),
            ) { it / 4 },
    ) {
        content()
    }
}

private fun formatDate(epochMillis: Long): String =
    LocalDate.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    HearthTheme {
        val members = listOf(
            Member("m1", "h1", "Alex", createdAt = 0L, updatedAt = 0L),
            Member("m2", "h1", "Sam", createdAt = 0L, updatedAt = 0L),
        )
        HomeContent(
            uiState = HomeUiState(
                isLoading = false,
                household = Household("h1", "Maple Street Flat", CurrencyCode.ETB, 0L, 0L),
                members = members,
                balances = listOf(Balance("m1", 2500L, CurrencyCode.ETB)),
                chores = listOf(
                    Chore(
                        id = "c1",
                        householdId = "h1",
                        title = "Wash dishes",
                        frequencyDays = 1,
                        assignedMemberId = "m1",
                        rotationOrder = listOf("m1", "m2"),
                        nextDueAt = System.currentTimeMillis(),
                        createdAt = 0L,
                        updatedAt = 0L,
                    ),
                ),
                totalSpentMinor = 5000L,
                currentMemberId = "m1",
            ),
            onOpenSettings = {},
            onOpenHousehold = {},
            onRetry = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeEmptyPreview() {
    HearthTheme {
        HomeContent(
            uiState = HomeUiState(isLoading = false),
            onOpenSettings = {},
            onOpenHousehold = {},
            onRetry = {},
        )
    }
}
