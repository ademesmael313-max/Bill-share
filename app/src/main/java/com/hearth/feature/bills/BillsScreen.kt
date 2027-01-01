@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
)

package com.hearth.feature.bills

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SharedTransitionScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.R
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.component.AnimatedMoneyText
import com.hearth.core.design.component.EmptyState
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.logic.RecurrenceCalculator
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.ExpenseCategory
import com.hearth.domain.model.Member
import com.hearth.domain.model.RecurrenceFrequency
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.SplitMode
import com.hearth.domain.model.format
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class BillsDestination { LIST, DETAIL, EDITOR }

@Composable
fun BillsScreen(
    initialEditorOpen: Boolean = false,
    onEditorOpened: () -> Unit = {},
    viewModel: BillsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val animationsEnabled = rememberAnimationsEnabled()

    LaunchedEffect(initialEditorOpen, uiState.isLoading, uiState.household?.id) {
        if (initialEditorOpen && !uiState.isLoading && uiState.household != null) {
            viewModel.openCreate()
            onEditorOpened()
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val destination = when {
        uiState.editorOpen -> BillsDestination.EDITOR
        uiState.selectedExpenseId != null -> BillsDestination.DETAIL
        else -> BillsDestination.LIST
    }
    val undoLabel = stringResource(R.string.bills_undo)

    LaunchedEffect(uiState.snackbarMessage, uiState.undoExpenseId) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        val canUndo = uiState.undoExpenseId != null
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (canUndo) undoLabel else null,
            withDismissAction = true,
        )
        when {
            result == SnackbarResult.ActionPerformed && canUndo -> viewModel.undoDelete()
            result == SnackbarResult.Dismissed -> viewModel.dismissSnackbar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (destination) {
                            BillsDestination.LIST -> stringResource(R.string.bills_title)
                            BillsDestination.DETAIL -> stringResource(R.string.bills_details_title)
                            BillsDestination.EDITOR -> stringResource(
                                when {
                                    uiState.editingRecurringBillId != null ->
                                        R.string.bills_edit_recurring_bill
                                    uiState.editingExpenseId == null -> R.string.bills_add_expense
                                    else -> R.string.bills_edit_expense
                                },
                            )
                        },
                    )
                },
                navigationIcon = {
                    if (destination != BillsDestination.LIST) {
                        IconButton(onClick = {
                            if (destination == BillsDestination.EDITOR) viewModel.closeEditor()
                            else viewModel.closeDetails()
                        }) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                            )
                        }
                    }
                },
                actions = {
                    if (destination == BillsDestination.LIST) {
                        IconButton(onClick = viewModel::openCreate) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.bills_add_expense),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(),
            )
        },
        floatingActionButton = {
            if (destination == BillsDestination.LIST && uiState.household != null) {
                FloatingActionButton(onClick = viewModel::openCreate) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.bills_add_expense),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (uiState.isLoading) {
                EmptyState(
                    title = stringResource(R.string.common_loading),
                    subtitle = stringResource(R.string.bills_loading),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                SharedTransitionLayout {
                    val sharedScope = this
                    AnimatedContent(
                        targetState = destination,
                        modifier = Modifier.fillMaxSize(),
                        label = "billsDestination",
                        transitionSpec = {
                            fadeIn(animationSpec = HearthMotion.standardTween(animationsEnabled)) togetherWith
                                fadeOut(animationSpec = HearthMotion.standardTween(animationsEnabled))
                        },
                    ) { target ->
                        val animationScope = this
                        when (target) {
                            BillsDestination.LIST -> BillsListContent(
                                uiState = uiState,
                                sharedScope = sharedScope,
                                animationScope = animationScope,
                                onSearchQueryChange = viewModel::onSearchQueryChange,
                                onCategorySelected = viewModel::onCategorySelected,
                                onOpenExpense = viewModel::openDetails,
                                onEditExpense = viewModel::openEdit,
                                onDeleteExpense = viewModel::deleteExpense,
                                onEditRecurringBill = viewModel::openEditRecurringBill,
                                onStopRecurringBill = viewModel::stopRecurringBill,
                                onDeleteRecurringBill = viewModel::deleteRecurringBill,
                            )
                            BillsDestination.DETAIL -> {
                                val expense = uiState.selectedExpense
                                if (expense == null) {
                                    BillsListContent(
                                        uiState = uiState,
                                        sharedScope = sharedScope,
                                        animationScope = animationScope,
                                        onSearchQueryChange = viewModel::onSearchQueryChange,
                                        onCategorySelected = viewModel::onCategorySelected,
                                        onOpenExpense = viewModel::openDetails,
                                        onEditExpense = viewModel::openEdit,
                                        onDeleteExpense = viewModel::deleteExpense,
                                        onEditRecurringBill = viewModel::openEditRecurringBill,
                                        onStopRecurringBill = viewModel::stopRecurringBill,
                                        onDeleteRecurringBill = viewModel::deleteRecurringBill,
                                    )
                                } else {
                                    val sharedModifier = with(sharedScope) {
                                        Modifier.sharedElement(
                                            rememberSharedContentState("expense-${expense.id}"),
                                            animationScope,
                                        )
                                    }
                                    ExpenseDetailsContent(
                                        expense = expense,
                                        members = uiState.members,
                                        currencyCode = uiState.household?.currencyCode
                                            ?: CurrencyCode.USD,
                                        modifier = sharedModifier,
                                        onBack = viewModel::closeDetails,
                                        onEdit = { viewModel.openEdit(expense) },
                                        onDelete = { viewModel.deleteExpense(expense.id) },
                                    )
                                }
                            }
                            BillsDestination.EDITOR -> ExpenseEditorContent(
                                uiState = uiState,
                                onAmountDigit = viewModel::onAmountDigit,
                                onAmountBackspace = viewModel::onAmountBackspace,
                                onAmountClear = viewModel::onAmountClear,
                                onTitleChange = viewModel::onTitleChange,
                                onCategoryChange = viewModel::onCategoryChange,
                                onPayerChange = viewModel::onPayerChange,
                                onDateChange = viewModel::onDateTextChange,
                                onNoteChange = viewModel::onNoteChange,
                                onParticipantToggle = viewModel::onParticipantToggle,
                                onSplitModeChange = viewModel::onSplitModeChange,
                                onExactAmountChange = viewModel::onExactAmountChange,
                                onPercentageChange = viewModel::onPercentageChange,
                                onShareChange = viewModel::onShareChange,
                                onRecurrenceEnabledChange = viewModel::onRecurrenceEnabledChange,
                                onRecurrenceFrequencyChange = viewModel::onRecurrenceFrequencyChange,
                                onCustomIntervalChange = viewModel::onCustomIntervalChange,
                                onSave = viewModel::saveExpense,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillsListContent(
    uiState: BillsUiState,
    sharedScope: SharedTransitionScope,
    animationScope: AnimatedVisibilityScope,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelected: (ExpenseCategory?) -> Unit,
    onOpenExpense: (String) -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onEditRecurringBill: (RecurringBill) -> Unit,
    onStopRecurringBill: (String) -> Unit,
    onDeleteRecurringBill: (String) -> Unit,
) {
    val groupedExpenses = uiState.filteredExpenses.groupBy {
        YearMonth.from(RecurrenceCalculator.fromEpochMillis(it.dateEpochMillis))
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.bills_search_label)) },
                singleLine = true,
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text(stringResource(R.string.bills_all_categories)) },
                    )
                }
                items(ExpenseCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = { onCategorySelected(category) },
                        label = { Text(categoryLabel(category)) },
                    )
                }
            }
        }
        uiState.errorMessage?.let { error ->
            item { ErrorMessage(error) }
        }
        if (uiState.recurringBills.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.bills_recurring_templates),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }
            items(uiState.recurringBills, key = { "recurring-${it.id}" }) { bill ->
                RecurringBillCard(
                    bill = bill,
                    currencyCode = uiState.household?.currencyCode ?: CurrencyCode.USD,
                    isSaving = uiState.isSaving,
                    onEdit = { onEditRecurringBill(bill) },
                    onStop = { onStopRecurringBill(bill.id) },
                    onDelete = { onDeleteRecurringBill(bill.id) },
                )
            }
        }
        if (groupedExpenses.isEmpty() && uiState.recurringBills.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.bills_empty_title),
                    subtitle = stringResource(R.string.bills_empty_subtitle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                )
            }
        } else {
            groupedExpenses.forEach { (month, expenses) ->
                item(key = "month-$month") {
                    Text(
                        text = month.format(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                    )
                }
                items(expenses, key = { it.id }) { expense ->
                    BillRow(
                        expense = expense,
                        members = uiState.members,
                        currencyCode = uiState.household?.currencyCode ?: CurrencyCode.USD,
                        sharedScope = sharedScope,
                        animationScope = animationScope,
                        onOpen = { onOpenExpense(expense.id) },
                        onEdit = { onEditExpense(expense) },
                        onDelete = { onDeleteExpense(expense.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecurringBillCard(
    bill: RecurringBill,
    currencyCode: CurrencyCode,
    isSaving: Boolean,
    onEdit: () -> Unit,
    onStop: () -> Unit,
    onDelete: () -> Unit,
) {
    val recurrenceText = recurrenceLabel(bill.frequency)
    val nextDueText = stringResource(
        R.string.bills_next_due,
        RecurrenceCalculator.fromEpochMillis(bill.nextDueAt).format(),
    )
    val stoppedText = if (bill.isStopped) stringResource(R.string.bills_stopped) else ""
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = bill.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = buildString {
                            append(recurrenceText)
                            append(" · ")
                            append(nextDueText)
                            if (stoppedText.isNotEmpty()) {
                                append(" · ")
                                append(stoppedText)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedMoneyText(
                    amountMinor = bill.amountMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit, enabled = !isSaving) {
                    Text(stringResource(R.string.bills_edit_recurring_bill))
                }
                if (!bill.isStopped) {
                    TextButton(onClick = onStop, enabled = !isSaving) {
                        Text(stringResource(R.string.bills_stop_recurring))
                    }
                }
                TextButton(onClick = onDelete, enabled = !isSaving) {
                    Text(stringResource(R.string.bills_delete_recurring))
                }
            }
        }
    }
}

@Composable
private fun BillRow(
    expense: Expense,
    members: List<Member>,
    currencyCode: CurrencyCode,
    sharedScope: SharedTransitionScope,
    animationScope: AnimatedVisibilityScope,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val recurrenceText = if (expense.recurrenceKey != null) {
        stringResource(R.string.bills_recurring)
    } else {
        ""
    }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onEdit()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> true
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.bills_edit_expense))
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.bills_delete))
            }
        },
    ) {
        val sharedModifier = with(sharedScope) {
            Modifier.sharedElement(
                rememberSharedContentState("expense-${expense.id}"),
                animationScope,
            )
        }
        Card(
            modifier = sharedModifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onOpen()
            },
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expense.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                    Text(
                        text = buildString {
                            append(memberName(members, expense.paidByMemberId))
                            if (recurrenceText.isNotEmpty()) {
                                append(" · ")
                                append(recurrenceText)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                AnimatedMoneyText(
                    amountMinor = expense.amountMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun ExpenseDetailsContent(
    expense: Expense,
    members: List<Member>,
    currencyCode: CurrencyCode,
    modifier: Modifier,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val categoryText = categoryLabel(ExpenseCategory.fromCode(expense.category))
    val payerText = memberName(members, expense.paidByMemberId)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = expense.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.height(8.dp))
                AnimatedMoneyText(
                    amountMinor = expense.amountMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = "$categoryText · $payerText",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = RecurrenceCalculator.fromEpochMillis(expense.dateEpochMillis)
                        .format(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        expense.note?.takeIf { it.isNotBlank() }?.let { note ->
            Text(text = note, style = MaterialTheme.typography.bodyLarge)
        }
        Text(text = stringResource(R.string.bills_split_title), style = MaterialTheme.typography.titleLarge)
        expense.exactShares().forEach { share ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = memberName(members, share.memberId),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                AnimatedMoneyText(
                    amountMinor = share.amountMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onEdit, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.bills_edit_expense))
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.bills_delete))
            }
        }
        TextButtonBack(onBack)
    }
}

@Composable
private fun TextButtonBack(onBack: () -> Unit) {
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.common_back))
    }
}

@Composable
fun ExpenseEditorContent(
    uiState: BillsUiState,
    onAmountDigit: (String) -> Unit,
    onAmountBackspace: () -> Unit,
    onAmountClear: () -> Unit,
    onTitleChange: (String) -> Unit,
    onCategoryChange: (ExpenseCategory) -> Unit,
    onPayerChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onParticipantToggle: (String) -> Unit,
    onSplitModeChange: (SplitMode) -> Unit,
    onExactAmountChange: (Int, String) -> Unit,
    onPercentageChange: (Int, String) -> Unit,
    onShareChange: (Int, String) -> Unit,
    onRecurrenceEnabledChange: (Boolean) -> Unit,
    onRecurrenceFrequencyChange: (RecurrenceFrequency) -> Unit,
    onCustomIntervalChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    val draft = uiState.draft
    val currencyCode = uiState.household?.currencyCode ?: CurrencyCode.USD
    val preview = draft.splitPreview(currencyCode)
    val amount = draft.amountMinor() ?: 0L
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.bills_amount_label))
                Text(
                    text = if (draft.amountDigits.isEmpty()) "0" else com.hearth.domain.model.Money(
                        amount,
                        currencyCode,
                    ).format(),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Keypad(
                    onDigit = onAmountDigit,
                    onBackspace = onAmountBackspace,
                    onClear = onAmountClear,
                )
            }
        }
        OutlinedTextField(
            value = draft.title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.bills_title_label)) },
            singleLine = true,
        )
        Text(stringResource(R.string.bills_category_label), style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ExpenseCategory.entries, key = { it.name }) { category ->
                FilterChip(
                    selected = draft.category == category,
                    onClick = { onCategoryChange(category) },
                    label = { Text(categoryLabel(category)) },
                )
            }
        }
        Text(stringResource(R.string.bills_payer_label), style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(uiState.members, key = { "payer-${it.id}" }) { member ->
                FilterChip(
                    selected = draft.payerId == member.id,
                    onClick = { onPayerChange(member.id) },
                    label = { Text(member.name) },
                )
            }
        }
        OutlinedTextField(
            value = draft.dateText,
            onValueChange = onDateChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.bills_date_label)) },
            singleLine = true,
            isError = !draft.dateValid,
        )
        OutlinedTextField(
            value = draft.note,
            onValueChange = onNoteChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.bills_note_label)) },
            minLines = 2,
        )
        Text(stringResource(R.string.bills_participants_label), style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(uiState.members, key = { "participant-${it.id}" }) { member ->
                FilterChip(
                    selected = member.id in draft.participantIds,
                    onClick = { onParticipantToggle(member.id) },
                    label = { Text(member.name) },
                )
            }
        }
        Text(stringResource(R.string.bills_split_mode_label), style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SplitMode.entries, key = { it.name }) { mode ->
                FilterChip(
                    selected = draft.splitMode == mode,
                    onClick = { onSplitModeChange(mode) },
                    label = { Text(splitModeLabel(mode)) },
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            draft.participantIds.forEachIndexed { index, memberId ->
                val member = uiState.members.firstOrNull { it.id == memberId }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = member?.name ?: memberId,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    when (draft.splitMode) {
                        SplitMode.EQUAL -> Unit
                        SplitMode.EXACT_AMOUNTS -> OutlinedTextField(
                            value = draft.exactAmountTexts.getOrElse(index) { "" },
                            onValueChange = { onExactAmountChange(index, it) },
                            modifier = Modifier.width(124.dp),
                            label = { Text(stringResource(R.string.bills_amount_short)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        SplitMode.PERCENTAGES -> OutlinedTextField(
                            value = draft.percentageTexts.getOrElse(index) { "" },
                            onValueChange = { onPercentageChange(index, it) },
                            modifier = Modifier.width(104.dp),
                            label = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        SplitMode.SHARES -> OutlinedTextField(
                            value = draft.shareTexts.getOrElse(index) { "" },
                            onValueChange = { onShareChange(index, it) },
                            modifier = Modifier.width(104.dp),
                            label = { Text(stringResource(R.string.bills_shares_short)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                }
                AnimatedMoneyText(
                    amountMinor = preview.shares.getOrNull(index)?.amountMinor ?: 0L,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (draft.amountDigits.isNotEmpty() && !preview.isValid) {
            Text(
                text = stringResource(R.string.bills_split_mismatch),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        val editingRecurringBill = uiState.editingRecurringBillId != null
        if (uiState.editingExpenseId == null || editingRecurringBill) {
            if (!editingRecurringBill) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.bills_repeat_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = draft.recurrenceEnabled,
                        onCheckedChange = onRecurrenceEnabledChange,
                    )
                }
            }
            if (draft.recurrenceEnabled || editingRecurringBill) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RecurrenceFrequency.entries, key = { it.name }) { frequency ->
                        FilterChip(
                            selected = draft.recurrenceFrequency == frequency,
                            onClick = { onRecurrenceFrequencyChange(frequency) },
                            label = { Text(recurrenceLabel(frequency)) },
                        )
                    }
                }
                if (draft.recurrenceFrequency == RecurrenceFrequency.CUSTOM) {
                    OutlinedTextField(
                        value = draft.customIntervalDays,
                        onValueChange = onCustomIntervalChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.bills_custom_interval_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
        }
        uiState.errorMessage?.let { ErrorMessage(it) }
        Button(
            onClick = onSave,
            enabled = draft.isSaveable(currencyCode) && !uiState.isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (uiState.isSaving) {
                    stringResource(R.string.common_saving)
                } else {
                    stringResource(R.string.common_save)
                },
            )
        }
    }
}

@Composable
private fun Keypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { digit ->
                    Button(
                        onClick = { onDigit(digit) },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text(digit, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = onClear, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("C")
            }
            Button(onClick = { onDigit("0") }, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("0", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(
                onClick = onBackspace,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Filled.Backspace, contentDescription = stringResource(R.string.bills_backspace))
            }
        }
    }
}

@Composable
private fun ErrorMessage(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun memberName(members: List<Member>, memberId: String): String =
    members.firstOrNull { it.id == memberId }?.name ?: memberId

@Composable
private fun categoryLabel(category: ExpenseCategory): String = when (category) {
    ExpenseCategory.RENT -> stringResource(R.string.category_rent)
    ExpenseCategory.UTILITIES -> stringResource(R.string.category_utilities)
    ExpenseCategory.GROCERIES -> stringResource(R.string.category_groceries)
    ExpenseCategory.INTERNET -> stringResource(R.string.category_internet)
    ExpenseCategory.OTHER -> stringResource(R.string.category_other)
}

@Composable
private fun splitModeLabel(mode: SplitMode): String = when (mode) {
    SplitMode.EQUAL -> stringResource(R.string.split_equal)
    SplitMode.EXACT_AMOUNTS -> stringResource(R.string.split_exact)
    SplitMode.PERCENTAGES -> stringResource(R.string.split_percentage)
    SplitMode.SHARES -> stringResource(R.string.split_shares)
}

@Composable
private fun recurrenceLabel(frequency: RecurrenceFrequency): String = when (frequency) {
    RecurrenceFrequency.WEEKLY -> stringResource(R.string.recurrence_weekly)
    RecurrenceFrequency.MONTHLY -> stringResource(R.string.recurrence_monthly)
    RecurrenceFrequency.CUSTOM -> stringResource(R.string.recurrence_custom)
}

private fun YearMonth.format(): String =
    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()).format(atDay(1))

private fun java.time.LocalDate.format(): String =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()).format(this)

@Preview(showBackground = true)
@Composable
private fun BillsPreview() {
    HearthTheme {
        // The preview uses the same content components with an empty state.
        EmptyState(
            title = stringResource(R.string.bills_empty_title),
            subtitle = stringResource(R.string.bills_empty_subtitle),
        )
    }
}
