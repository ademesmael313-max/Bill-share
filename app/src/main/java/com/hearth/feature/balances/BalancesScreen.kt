@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearth.feature.balances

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
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.R
import com.hearth.core.design.component.AnimatedMoneyText
import com.hearth.core.design.component.HearthErrorState
import com.hearth.core.design.component.HearthEmptyState
import com.hearth.core.design.component.HearthLoadingState
import com.hearth.core.design.component.MemberAvatar
import com.hearth.domain.logic.RecurrenceCalculator
import com.hearth.domain.model.BalanceBreakdown
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.DebtPayment
import com.hearth.domain.model.Member
import com.hearth.domain.model.Money
import com.hearth.domain.model.Settlement
import com.hearth.domain.model.format
import kotlinx.coroutines.delay

@Composable
fun BalancesScreen(
    onOpenBills: () -> Unit = {},
    viewModel: BalancesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val householdId = uiState.household?.id
    var previousAllSettled by remember(householdId) { mutableStateOf<Boolean?>(null) }
    var celebrationVisible by remember(householdId) { mutableStateOf(false) }
    val allSettled = uiState.allSettled

    LaunchedEffect(uiState.snackbarMessage, uiState.lastRecordedPayment?.id) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message, withDismissAction = true)
        viewModel.dismissSnackbar()
    }

    LaunchedEffect(allSettled, householdId) {
        if (previousAllSettled == false && allSettled) {
            celebrationVisible = true
            delay(2600L)
            celebrationVisible = false
        }
        previousAllSettled = allSettled
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.balances_title)) },
                actions = {
                    IconButton(onClick = onOpenBills) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = stringResource(R.string.balances_edit_bills),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (uiState.household != null) {
                FloatingActionButton(onClick = { viewModel.openPaymentEditor() }) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.balances_record_payment),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            uiState.isLoading -> HearthLoadingState(
                message = stringResource(R.string.balances_loading),
                modifier = Modifier.padding(padding),
            )
            uiState.household == null -> {
                if (uiState.errorMessage != null) {
                    HearthErrorState(
                        title = stringResource(R.string.balances_error_title),
                        message = uiState.errorMessage
                            ?: stringResource(R.string.common_error_generic),
                        retryLabel = stringResource(R.string.balances_retry),
                        onRetry = viewModel::retry,
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    HearthEmptyState(
                        title = stringResource(R.string.balances_empty_title),
                        subtitle = stringResource(R.string.balances_empty_subtitle),
                        modifier = Modifier.padding(padding),
                    )
                }
            }
            else -> BalancesContent(
                uiState = uiState,
                celebrationVisible = celebrationVisible,
                viewModel = viewModel,
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (uiState.paymentEditorOpen) {
        PaymentEditorDialog(
            state = uiState,
            onDismiss = viewModel::closePaymentEditor,
            onFromChange = viewModel::onPaymentFromChange,
            onToChange = viewModel::onPaymentToChange,
            onAmountChange = viewModel::onPaymentAmountChange,
            onDateChange = viewModel::onPaymentDateChange,
            onNoteChange = viewModel::onPaymentNoteChange,
            onMethodChange = viewModel::onPaymentMethodChange,
            onUseFullAmount = viewModel::onUseFullAmount,
            onSave = viewModel::savePayment,
        )
    }
    uiState.reversalCandidate?.let {
        ReversalDialog(
            state = uiState,
            onDismiss = viewModel::cancelReversal,
            onReasonChange = viewModel::onReversalReasonChange,
            onConfirm = viewModel::confirmReversal,
        )
    }
}

@Composable
private fun BalancesContent(
    uiState: BalancesUiState,
    celebrationVisible: Boolean,
    viewModel: BalancesViewModel,
    modifier: Modifier = Modifier,
) {
    val currencyCode = uiState.household?.currencyCode ?: CurrencyCode.USD
    val history = uiState.settlements.sortedByDescending { it.effectiveDateEpochMillis }
    val balancesDescription = stringResource(R.string.a11y_balances)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = balancesDescription },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            CelebrationBanner(visible = celebrationVisible)
        }
        uiState.errorMessage?.let { error ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = error,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = viewModel::retry) {
                        Text(stringResource(R.string.balances_retry))
                    }
                }
            }
        }
        uiState.lastRecordedPayment?.let { payment ->
            val from = uiState.members.firstOrNull { it.id == payment.fromMemberId }
            val to = uiState.members.firstOrNull { it.id == payment.toMemberId }
            if (from != null && to != null) {
                item {
                    RecordedPaymentCard(
                        payment = payment,
                        fromMember = from,
                        toMember = to,
                        currencyCode = currencyCode,
                    )
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.balances_chart_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        item {
            BalanceChart(
                balances = uiState.balances,
                members = uiState.members,
                selectedMemberId = uiState.selectedMemberId,
                onSelectMember = viewModel::selectMember,
            )
        }
        uiState.selectedBreakdown?.let { breakdown ->
            item {
                BalanceBreakdownCard(
                    breakdown = breakdown,
                    memberName = uiState.members.firstOrNull { it.id == breakdown.memberId }?.name
                        ?: breakdown.memberId,
                    currencyCode = currencyCode,
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.balances_suggestions_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (uiState.suggestions.isEmpty()) {
            item {
                Text(
                    text = if (uiState.allSettled) {
                        stringResource(R.string.balances_all_settled)
                    } else {
                        stringResource(R.string.balances_no_suggestions)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(
                items = uiState.suggestions,
                key = { "${it.fromMemberId}:${it.toMemberId}" },
            ) { suggestion ->
                SuggestionCard(
                    suggestion = suggestion,
                    members = uiState.members,
                    currencyCode = currencyCode,
                    onRecord = { viewModel.openPaymentEditor(suggestion) },
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.balances_history_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (history.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.balances_history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(history, key = { it.id }) { settlement ->
                SettlementHistoryCard(
                    settlement = settlement,
                    members = uiState.members,
                    currencyCode = currencyCode,
                    isSaving = uiState.isSaving,
                    onReverse = { viewModel.requestReversal(settlement.id) },
                )
            }
        }
    }
}

@Composable
private fun SuggestionCard(
    suggestion: DebtPayment,
    members: List<Member>,
    currencyCode: CurrencyCode,
    onRecord: () -> Unit,
) {
    val fromName = members.firstOrNull { it.id == suggestion.fromMemberId }?.name
        ?: suggestion.fromMemberId
    val toName = members.firstOrNull { it.id == suggestion.toMemberId }?.name
        ?: suggestion.toMemberId
    val fromMember = members.firstOrNull { it.id == suggestion.fromMemberId }
    val toMember = members.firstOrNull { it.id == suggestion.toMemberId }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (fromMember != null) {
                    MemberAvatar(
                        memberId = fromMember.id,
                        name = fromMember.name,
                        colorHex = fromMember.colorHex,
                        size = 36.dp,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                if (toMember != null) {
                    MemberAvatar(
                        memberId = toMember.id,
                        name = toMember.name,
                        colorHex = toMember.colorHex,
                        size = 36.dp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.balances_who_pays,
                            fromName,
                            toName,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.balances_why_title),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedMoneyText(
                    amountMinor = suggestion.amountMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                text = stringResource(
                    R.string.balances_why_amount,
                    fromName,
                    Money(suggestion.amountMinor, currencyCode).format(),
                    toName,
                    Money(suggestion.debtorBalanceBefore, currencyCode).absoluteOrNull()?.format()
                        ?: "Amount out of range",
                    Money(suggestion.creditorBalanceBefore, currencyCode).format(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.balances_after_amount,
                    Money(suggestion.debtorBalanceAfter, currencyCode).absoluteOrNull()?.format()
                        ?: "Amount out of range",
                    Money(suggestion.creditorBalanceAfter, currencyCode).absoluteOrNull()?.format()
                        ?: "Amount out of range",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRecord) {
                Text(stringResource(R.string.balances_record_payment))
            }
        }
    }
}

@Composable
private fun BalanceBreakdownCard(
    breakdown: BalanceBreakdown,
    memberName: String,
    currencyCode: CurrencyCode,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.balances_breakdown_title, memberName),
                style = MaterialTheme.typography.titleMedium,
            )
            BreakdownLine(
                label = stringResource(R.string.balances_paid),
                amountMinor = breakdown.paidMinor,
                currencyCode = currencyCode,
            )
            BreakdownLine(
                label = stringResource(R.string.balances_owed_share),
                amountMinor = breakdown.owedShareMinor,
                currencyCode = currencyCode,
            )
            BreakdownLine(
                label = stringResource(R.string.balances_payments_made),
                amountMinor = breakdown.paymentsMadeMinor,
                currencyCode = currencyCode,
            )
            BreakdownLine(
                label = stringResource(R.string.balances_payments_received),
                amountMinor = breakdown.paymentsReceivedMinor,
                currencyCode = currencyCode,
            )
            Text(
                text = stringResource(R.string.balances_breakdown_formula),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedMoneyText(
                amountMinor = breakdown.balanceMinor,
                currencyCode = currencyCode,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun BreakdownLine(
    label: String,
    amountMinor: Long,
    currencyCode: CurrencyCode,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = Money(amountMinor, currencyCode).format(),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun RecordedPaymentCard(
    payment: Settlement,
    fromMember: Member,
    toMember: Member,
    currencyCode: CurrencyCode,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.balances_payment_recorded),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.balances_no_money_moved),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PaymentFlowAnimation(
                payment = payment,
                fromMember = fromMember,
                toMember = toMember,
            )
            Text(
                text = stringResource(
                    R.string.balances_payment_summary,
                    fromMember.name,
                    toMember.name,
                    Money(payment.amountMinor, currencyCode).format(),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SettlementHistoryCard(
    settlement: Settlement,
    members: List<Member>,
    currencyCode: CurrencyCode,
    isSaving: Boolean,
    onReverse: () -> Unit,
) {
    val fromName = members.firstOrNull { it.id == settlement.fromMemberId }?.name
        ?: settlement.fromMemberId
    val toName = members.firstOrNull { it.id == settlement.toMemberId }?.name
        ?: settlement.toMemberId
    val date = RecurrenceCalculator.fromEpochMillis(settlement.effectiveDateEpochMillis).toString()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.balances_who_pays, fromName, toName),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(
                            R.string.balances_history_meta,
                            methodLabel(settlement.method),
                            date,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedMoneyText(
                    amountMinor = settlement.amountMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            settlement.note?.let { note ->
                Text(text = note, style = MaterialTheme.typography.bodySmall)
            }
            when {
                settlement.reversedAt != null -> {
                    Text(
                        text = stringResource(R.string.balances_reversed),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    settlement.reversalReason?.let { reason ->
                        Text(
                            text = stringResource(R.string.balances_reversal_reason_shown, reason),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                settlement.deletedAt != null -> Text(
                    text = stringResource(R.string.balances_removed),
                    style = MaterialTheme.typography.bodySmall,
                )
                else -> TextButton(onClick = onReverse, enabled = !isSaving) {
                    Text(stringResource(R.string.balances_reverse))
                }
            }
        }
    }
}
