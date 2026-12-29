package com.hearth.feature.balances

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.hearth.R
import com.hearth.domain.model.Member
import com.hearth.domain.model.SettlementMethod

@Composable
fun PaymentEditorDialog(
    state: BalancesUiState,
    onDismiss: () -> Unit,
    onFromChange: (String) -> Unit,
    onToChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onMethodChange: (SettlementMethod) -> Unit,
    onUseFullAmount: () -> Unit,
    onSave: () -> Unit,
) {
    val draft = state.paymentDraft
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.balances_payment_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.balances_paid_by),
                    style = MaterialTheme.typography.labelLarge,
                )
                MemberChoices(
                    members = state.members,
                    selectedId = draft.fromMemberId,
                    onSelected = onFromChange,
                )
                Text(
                    text = stringResource(R.string.balances_paid_to),
                    style = MaterialTheme.typography.labelLarge,
                )
                MemberChoices(
                    members = state.members,
                    selectedId = draft.toMemberId,
                    onSelected = onToChange,
                )
                OutlinedTextField(
                    value = draft.amountText,
                    onValueChange = onAmountChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.balances_amount_full_partial)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                TextButton(onClick = onUseFullAmount) {
                    Text(stringResource(R.string.balances_use_full_amount))
                }
                OutlinedTextField(
                    value = draft.dateText,
                    onValueChange = onDateChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.balances_payment_date)) },
                    singleLine = true,
                    isError = !draft.dateValid,
                )
                Text(
                    text = stringResource(R.string.balances_method),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SettlementMethod.entries.forEach { method ->
                        FilterChip(
                            selected = draft.method == method,
                            onClick = { onMethodChange(method) },
                            label = { Text(methodLabel(method)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = draft.note,
                    onValueChange = onNoteChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.balances_note_optional)) },
                    minLines = 2,
                )
                Text(
                    text = stringResource(R.string.balances_record_only),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.errorMessage?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
            ) {
                Text(
                    stringResource(
                        if (state.isSaving) R.string.balances_saving else R.string.balances_record_payment,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSaving) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun MemberChoices(
    members: List<Member>,
    selectedId: String,
    onSelected: (String) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        members.forEach { member ->
            FilterChip(
                selected = member.id == selectedId,
                onClick = { onSelected(member.id) },
                label = { Text(member.name) },
            )
        }
    }
}

@Composable
fun methodLabel(method: SettlementMethod): String = when (method) {
    SettlementMethod.CASH -> stringResource(R.string.balances_method_cash)
    SettlementMethod.BANK_TRANSFER -> stringResource(R.string.balances_method_bank_transfer)
    SettlementMethod.MOBILE_MONEY -> stringResource(R.string.balances_method_mobile_money)
    SettlementMethod.OTHER -> stringResource(R.string.balances_method_other)
}

@Composable
fun ReversalDialog(
    state: BalancesUiState,
    onDismiss: () -> Unit,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.balances_reverse_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.balances_reverse_message))
                OutlinedTextField(
                    value = state.reversalReasonText,
                    onValueChange = onReasonChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.balances_reversal_reason)) },
                    minLines = 2,
                )
                state.errorMessage?.let { error ->
                    Text(text = error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !state.isSaving) {
                Text(stringResource(R.string.balances_confirm_reverse))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSaving) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}
