package com.hearth.feature.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.hearth.core.design.component.AvatarStack
import com.hearth.core.design.component.HearthButton
import com.hearth.core.design.component.HearthButtonSpinner
import com.hearth.core.design.component.HearthEmptyState
import com.hearth.core.design.component.HearthErrorState
import com.hearth.core.design.component.HearthLoadingState
import com.hearth.core.design.component.HearthTextButton
import com.hearth.core.design.component.MemberAvatar
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.model.Balance
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.model.Member
import com.hearth.domain.model.format

@Composable
fun HouseholdScreen(
    householdId: String,
    onBack: () -> Unit,
    viewModel: HouseholdViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HouseholdContent(
        uiState = uiState,
        onBack = onBack,
        onNewMemberNameChange = viewModel::onNewMemberNameChange,
        onAddMember = viewModel::addMember,
        onRemoveMember = viewModel::removeMember,
        onRetry = viewModel::retry,
        onEditMember = viewModel::startEditing,
        onEditingNameChange = viewModel::onEditingNameChange,
        onSaveMember = viewModel::saveMember,
        onCancelEdit = viewModel::cancelEditing,
        onArchiveMember = viewModel::archiveMember,
        onRestoreMember = viewModel::restoreMember,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseholdContent(
    uiState: HouseholdUiState,
    onBack: () -> Unit,
    onNewMemberNameChange: (String) -> Unit,
    onAddMember: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onRetry: () -> Unit,
    onEditMember: (String) -> Unit = {},
    onEditingNameChange: (String) -> Unit = {},
    onSaveMember: () -> Unit = {},
    onCancelEdit: () -> Unit = {},
    onArchiveMember: (String) -> Unit = {},
    onRestoreMember: (String) -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.household?.name
                            ?: stringResource(R.string.household_title),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        when {
            uiState.isLoading -> {
                HearthLoadingState(
                    message = stringResource(R.string.common_loading),
                    modifier = Modifier.padding(padding),
                )
            }
            uiState.errorMessage != null -> {
                HearthErrorState(
                    title = stringResource(R.string.home_error_title),
                    message = uiState.errorMessage
                        ?: stringResource(R.string.common_error_generic),
                    retryLabel = stringResource(R.string.common_retry),
                    onRetry = onRetry,
                    modifier = Modifier.padding(padding),
                )
            }
            else -> {
                val activeMembers = uiState.members.filter { !it.isArchived }
                val householdDescription = stringResource(R.string.a11y_household)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .semantics {
                            contentDescription = householdDescription
                        },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = 16.dp,
                        bottom = 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.household_currency_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${uiState.currencyCode.code} (${uiState.currencyCode.symbol}) · ${
                                stringResource(
                                    if (uiState.household?.type == HouseholdType.FAMILY) {
                                        R.string.onboarding_type_family
                                    } else {
                                        R.string.onboarding_type_roommates
                                    },
                                )
                            }",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (activeMembers.isNotEmpty()) {
                        item {
                            AvatarStack(members = activeMembers)
                        }
                    }
                    item {
                        Text(
                            text = stringResource(R.string.household_members_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (uiState.isEmpty) {
                        item {
                            HearthEmptyState(
                                title = stringResource(R.string.household_empty_title),
                                subtitle = stringResource(R.string.household_empty_subtitle),
                            )
                        }
                    } else {
                        items(uiState.members, key = { it.id }) { member ->
                            MemberManagementRow(
                                member = member,
                                balance = uiState.balanceFor(member.id),
                                isBusy = uiState.busyMemberId == member.id,
                                isEditing = uiState.editingMemberId == member.id,
                                editingName = uiState.editingName,
                                isSaving = uiState.isSaving,
                                onEdit = { onEditMember(member.id) },
                                onEditingNameChange = onEditingNameChange,
                                onSave = onSaveMember,
                                onCancelEdit = onCancelEdit,
                                onArchive = { onArchiveMember(member.id) },
                                onRestore = { onRestoreMember(member.id) },
                                onRemove = { onRemoveMember(member.id) },
                            )
                        }
                    }
                    item {
                        Column {
                            Text(
                                text = stringResource(R.string.household_add_member_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = uiState.newMemberName,
                                onValueChange = onNewMemberNameChange,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(stringResource(R.string.household_add_member_hint))
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                            )
                            Spacer(Modifier.height(12.dp))
                            HearthButton(
                                onClick = onAddMember,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !uiState.isAdding,
                            ) {
                                if (uiState.isAdding) {
                                    HearthButtonSpinner()
                                } else {
                                    Text(stringResource(R.string.household_add_member_button))
                                }
                            }
                            if (uiState.error != null) {
                                Spacer(Modifier.height(8.dp))
                                val errorText = when (uiState.error) {
                                    HouseholdError.EMPTY_NAME ->
                                        stringResource(R.string.household_error_empty_name)
                                    HouseholdError.BALANCE_NOT_ZERO ->
                                        stringResource(R.string.household_balance_not_zero)
                                    HouseholdError.RECURRING_BILLS ->
                                        stringResource(R.string.household_recurring_bills_error)
                                    HouseholdError.GENERIC, null ->
                                        uiState.genericErrorMessage
                                            ?: stringResource(R.string.household_error_generic)
                                }
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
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
private fun MemberManagementRow(
    member: Member,
    balance: Balance?,
    isBusy: Boolean,
    isEditing: Boolean,
    editingName: String,
    isSaving: Boolean,
    onEdit: () -> Unit,
    onEditingNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancelEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MemberAvatar(
                memberId = member.id,
                name = member.name,
                colorHex = member.colorHex,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = memberBalanceText(balance, member.isArchived),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isBusy) HearthButtonSpinner()
        }
        if (isEditing) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = editingName,
                onValueChange = onEditingNameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.household_add_member_label)) },
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(4.dp))
            Row {
                HearthButton(onClick = onSave, enabled = !isSaving) {
                    if (isSaving) HearthButtonSpinner()
                    else Text(stringResource(R.string.household_save_member))
                }
                Spacer(Modifier.width(8.dp))
                HearthTextButton(onClick = onCancelEdit, enabled = !isSaving) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        } else {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HearthTextButton(onClick = onEdit) {
                    Text(stringResource(R.string.household_edit_member))
                }
                if (member.isArchived) {
                    HearthTextButton(onClick = onRestore) {
                        Text(stringResource(R.string.household_restore_member))
                    }
                } else {
                    HearthTextButton(onClick = onArchive) {
                        Text(stringResource(R.string.household_archive_member))
                    }
                }
                HearthTextButton(onClick = onRemove) {
                    Text(stringResource(R.string.household_remove_member))
                }
            }
        }
    }
}

@Composable
private fun memberBalanceText(balance: Balance?, isArchived: Boolean): String {
    if (isArchived) return stringResource(R.string.household_archived)
    if (balance == null || balance.isSettled) {
        return stringResource(R.string.household_balance_settled)
    }
    val amount = balance.money.absoluteOrNull()?.format() ?: "Amount out of range"
    return if (balance.isOwed) {
        "$amount ${stringResource(R.string.household_balance_owed)}"
    } else {
        "$amount ${stringResource(R.string.household_balance_owes)}"
    }
}

@Preview(showBackground = true)
@Composable
private fun HouseholdPreview() {
    HearthTheme {
        HouseholdContent(
            uiState = HouseholdUiState(
                isLoading = false,
                household = Household(
                    id = "h1",
                    name = "Maple Street Flat",
                    currencyCode = CurrencyCode.ETB,
                    createdAt = 0L,
                    updatedAt = 0L,
                ),
                members = listOf(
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
                ),
                balances = listOf(
                    Balance("m1", 2500L, CurrencyCode.ETB),
                    Balance("m2", -2500L, CurrencyCode.ETB),
                ),
            ),
            onBack = {},
            onNewMemberNameChange = {},
            onAddMember = {},
            onRemoveMember = {},
            onRetry = {},
        )
    }
}
