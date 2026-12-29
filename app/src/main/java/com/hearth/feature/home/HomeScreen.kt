package com.hearth.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.hearth.core.design.component.HearthButton
import com.hearth.core.design.component.HearthEmptyState
import com.hearth.core.design.component.HearthErrorState
import com.hearth.core.design.component.HearthLoadingState
import com.hearth.core.design.component.MemberAvatar
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.Money
import com.hearth.domain.model.format

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenHousehold: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeContent(
        uiState = uiState,
        onOpenSettings = onOpenSettings,
        onOpenHousehold = onOpenHousehold,
        onRetry = viewModel::retry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onOpenSettings: () -> Unit,
    onOpenHousehold: (String) -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.household?.name
                            ?: stringResource(R.string.home_title),
                    )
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
                val household = uiState.household
                val activeMemberIds = uiState.members.mapTo(mutableSetOf()) { it.id }
                val visibleBalances = uiState.balances.filter { it.memberId in activeMemberIds }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .semantics {
                            contentDescription = stringResource(R.string.a11y_home)
                        },
                    contentPadding = PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = 16.dp,
                        bottom = 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    item {
                        TotalSpentCard(
                            totalSpentMinor = uiState.totalSpentMinor,
                            currencyCode = household?.currencyCode ?: CurrencyCode.USD,
                        )
                    }
                    item {
                        Text(
                            text = stringResource(R.string.home_balances_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (visibleBalances.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.home_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(visibleBalances, key = { it.memberId }) { balance ->
                            val member = uiState.members.firstOrNull {
                                it.id == balance.memberId
                            }
                            BalanceRow(
                                memberName = member?.name ?: balance.memberId,
                                memberId = balance.memberId,
                                colorHex = member?.colorHex,
                                balance = balance,
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.home_members_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            HearthButton(
                                onClick = {
                                    household?.let { onOpenHousehold(it.id) }
                                },
                                enabled = household != null,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Group,
                                    contentDescription = null,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(text = stringResource(R.string.home_manage_members))
                            }
                        }
                    }
                    item {
                        MemberRow(members = uiState.members)
                    }
                    item {
                        Text(
                            text = stringResource(R.string.home_chores_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (uiState.chores.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.home_no_chores),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(uiState.chores, key = { it.id }) { chore ->
                            val assignee = uiState.members.firstOrNull {
                                it.id == chore.assignedMemberId
                            }
                            ChoreRow(
                                chore = chore,
                                assigneeName = assignee?.name ?: chore.assignedMemberId,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalSpentCard(
    totalSpentMinor: Long,
    currencyCode: CurrencyCode,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.home_total_spent),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = Money(totalSpentMinor, currencyCode).format(),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun BalanceRow(
    memberName: String,
    memberId: String,
    balance: Balance,
    colorHex: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberAvatar(memberId = memberId, name = memberName, colorHex = colorHex)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = memberName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val statusText = when {
                balance.isSettled -> stringResource(R.string.home_settled)
                balance.isOwed -> stringResource(R.string.home_owed)
                else -> stringResource(R.string.home_owes)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = balance.money.abs().format(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum",
            ),
            color = if (balance.isOwed) {
                MaterialTheme.colorScheme.secondary
            } else if (balance.isOwing) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun MemberRow(members: List<Member>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        members.forEach { member ->
            MemberAvatar(
                memberId = member.id,
                name = member.name,
                colorHex = member.colorHex,
            )
        }
    }
}

@Composable
private fun ChoreRow(
    chore: Chore,
    assigneeName: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = chore.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.home_chore_assigned_to, assigneeName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.home_chore_every_days, chore.frequencyDays),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    HearthTheme {
        val members = listOf(
            Member(
                id = "m1",
                householdId = "h1",
                name = "Alex",
                createdAt = 0L,
                updatedAt = 0L,
            ),
            Member(
                id = "m2",
                householdId = "h1",
                name = "Sam",
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )
        HomeContent(
            uiState = HomeUiState(
                isLoading = false,
                household = Household(
                    id = "h1",
                    name = "Maple Street Flat",
                    currencyCode = CurrencyCode.ETB,
                    createdAt = 0L,
                    updatedAt = 0L,
                ),
                members = members,
                balances = listOf(
                    Balance("m1", 2500L, CurrencyCode.ETB),
                    Balance("m2", -2500L, CurrencyCode.ETB),
                ),
                chores = listOf(
                    Chore(
                        id = "c1",
                        householdId = "h1",
                        title = "Wash dishes",
                        frequencyDays = 1,
                        assignedMemberId = "m1",
                        rotationOrder = listOf("m1", "m2"),
                        createdAt = 0L,
                        updatedAt = 0L,
                    ),
                ),
                totalSpentMinor = 5000L,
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
