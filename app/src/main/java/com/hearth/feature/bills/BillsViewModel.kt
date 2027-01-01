package com.hearth.feature.bills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.core.common.newId
import com.hearth.core.common.nowMillis
import com.hearth.domain.logic.RecurrenceCalculator
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.ExpenseCategory
import com.hearth.domain.model.RecurrenceFrequency
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.SplitMode
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BillsViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BillsUiState())
    val uiState: StateFlow<BillsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                householdRepository.observeHouseholds(),
                settingsRepository.observeActiveHouseholdId(),
            ) { households, activeId ->
                households.firstOrNull { it.id == activeId } ?: households.firstOrNull()
            }.distinctUntilChangedBy { it?.id }
                .flatMapLatest { household ->
                    if (household == null) {
                        flowOf(BillsUiState(isLoading = false))
                    } else {
                        // This is deliberately idempotent: it also runs after process restart.
                        householdRepository.syncRecurringBills(
                            household.id,
                            nowMillis(),
                            ZoneId.systemDefault(),
                        )
                        combine(
                            householdRepository.observeMembers(household.id),
                            householdRepository.observeExpenses(household.id),
                            householdRepository.observeRecurringBills(household.id),
                        ) { members, expenses, recurringBills ->
                            BillsUiState(
                                isLoading = false,
                                household = household,
                                members = members,
                                expenses = expenses,
                                recurringBills = recurringBills,
                            )
                        }
                    }
                }.catch { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message)
                    }
                    emptyFlow<BillsUiState>()
                }.collect { incoming ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = incoming.isLoading,
                            household = incoming.household,
                            members = incoming.members,
                            expenses = incoming.expenses,
                            recurringBills = incoming.recurringBills,
                        )
                    }
                }
        }
    }

    fun onSearchQueryChange(value: String) {
        _uiState.update { it.copy(searchQuery = value) }
    }

    fun onCategorySelected(category: ExpenseCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun openDetails(expenseId: String) {
        _uiState.update {
            it.copy(selectedExpenseId = expenseId, editorOpen = false, errorMessage = null)
        }
    }

    fun closeDetails() {
        _uiState.update { it.copy(selectedExpenseId = null) }
    }

    fun openCreate() {
        val state = _uiState.value
        val members = state.members
        val today = RecurrenceCalculator.dateInZone(nowMillis(), ZoneId.systemDefault())
        val dateMillis = RecurrenceCalculator.toEpochMillis(today)
        val draft = ExpenseDraft(
            payerId = members.firstOrNull()?.id.orEmpty(),
            participantIds = members.map { it.id },
            dateEpochMillis = dateMillis,
            dateText = today.toString(),
            exactAmountTexts = List(members.size) { "" },
            percentageTexts = defaultPercentages(members.size),
            shareTexts = List(members.size) { "1" },
        )
        _uiState.update {
            it.copy(
                editorOpen = true,
                editingExpenseId = null,
                editingRecurringBillId = null,
                selectedExpenseId = null,
                draft = draft,
                errorMessage = null,
            )
        }
    }

    fun openEdit(expense: Expense) {
        openExpenseEditor(
            expense = expense,
            editingExpenseId = expense.id,
            editingRecurringBillId = null,
            recurrenceEnabled = false,
            recurrenceFrequency = RecurrenceFrequency.WEEKLY,
            customIntervalDays = "30",
        )
    }

    fun openEditRecurringBill(bill: RecurringBill) {
        val expense = Expense(
            id = bill.id,
            householdId = bill.householdId,
            title = bill.title,
            amountMinor = bill.amountMinor,
            currencyCode = bill.currencyCode,
            paidByMemberId = bill.paidByMemberId,
            splitMemberIds = bill.splitMemberIds,
            splitAmountsMinor = bill.splitAmountsMinor,
            splitMode = bill.splitMode,
            category = bill.category,
            note = bill.note,
            dateEpochMillis = bill.nextDueAt,
            createdAt = bill.createdAt,
            updatedAt = bill.updatedAt,
        )
        try {
            openExpenseEditor(
                expense = expense,
                editingExpenseId = null,
                editingRecurringBillId = bill.id,
                recurrenceEnabled = true,
                recurrenceFrequency = bill.frequency,
                customIntervalDays = bill.customIntervalDays?.toString() ?: "30",
            )
        } catch (error: RuntimeException) {
            if (error !is IllegalArgumentException &&
                error !is ArithmeticException &&
                error !is java.time.DateTimeException
            ) {
                throw error
            }
            _uiState.update {
                it.copy(
                    errorMessage = "This recurring template contains invalid stored data. Delete the template instead.",
                )
            }
        }
    }

    private fun openExpenseEditor(
        expense: Expense,
        editingExpenseId: String?,
        editingRecurringBillId: String?,
        recurrenceEnabled: Boolean,
        recurrenceFrequency: RecurrenceFrequency,
        customIntervalDays: String,
    ) {
        val currency = currency()
        val shares = expense.exactShares()
        val exactTexts = shares.map {
            com.hearth.domain.logic.ExpenseInput.formatMinorUnits(
                it.amountMinor,
                currency.minorUnits,
            )
        }
        // Percentage weights are not stored separately; exact amounts are a
        // lossless editing representation for legacy percentage rows.
        val mode = if (expense.splitMode == SplitMode.PERCENTAGES) {
            SplitMode.EXACT_AMOUNTS
        } else {
            expense.splitMode
        }
        val shareTexts = if (mode == SplitMode.SHARES) {
            shares.map { BigDecimal.valueOf(it.amountMinor).toPlainString() }
        } else {
            defaultShares(shares.size)
        }
        val draft = ExpenseDraft(
            amountDigits = expense.amountMinor.toString(),
            title = expense.title,
            category = ExpenseCategory.fromCode(expense.category),
            payerId = expense.paidByMemberId,
            participantIds = expense.splitMemberIds,
            dateEpochMillis = expense.dateEpochMillis,
            dateText = RecurrenceCalculator.fromEpochMillis(expense.dateEpochMillis).toString(),
            note = expense.note.orEmpty(),
            splitMode = mode,
            exactAmountTexts = exactTexts,
            percentageTexts = defaultPercentages(shares.size),
            shareTexts = shareTexts,
            recurrenceEnabled = recurrenceEnabled,
            recurrenceFrequency = recurrenceFrequency,
            customIntervalDays = customIntervalDays,
        )
        _uiState.update {
            it.copy(
                editorOpen = true,
                editingExpenseId = editingExpenseId,
                editingRecurringBillId = editingRecurringBillId,
                selectedExpenseId = null,
                draft = draft,
                errorMessage = null,
            )
        }
    }

    fun closeEditor() {
        _uiState.update {
            it.copy(
                editorOpen = false,
                editingExpenseId = null,
                editingRecurringBillId = null,
                draft = ExpenseDraft(),
                errorMessage = null,
            )
        }
    }

    fun onAmountDigit(digit: String) {
        if (digit !in listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9")) return
        updateDraft { current ->
            val digits = if (current.amountDigits == "0") digit else current.amountDigits + digit
            current.copy(amountDigits = digits.take(18))
        }
    }

    fun onAmountBackspace() {
        updateDraft { it.copy(amountDigits = it.amountDigits.dropLast(1)) }
    }

    fun onAmountClear() {
        updateDraft { it.copy(amountDigits = "") }
    }

    fun onTitleChange(value: String) = updateDraft { it.copy(title = value) }

    fun onCategoryChange(value: ExpenseCategory) = updateDraft { it.copy(category = value) }

    fun onPayerChange(value: String) = updateDraft { it.copy(payerId = value) }

    fun onNoteChange(value: String) = updateDraft { it.copy(note = value) }

    fun onDateTextChange(value: String) {
        val date = runCatching { LocalDate.parse(value.trim()) }.getOrNull()
        updateDraft {
            it.copy(
                dateText = value,
                dateValid = date != null,
                dateEpochMillis = date?.let(RecurrenceCalculator::toEpochMillis) ?: 0L,
            )
        }
    }

    fun onParticipantToggle(memberId: String) {
        updateDraft { current ->
            val participants = if (memberId in current.participantIds) {
                current.participantIds - memberId
            } else {
                current.participantIds + memberId
            }
            val payer = if (memberId == current.payerId && memberId !in participants) {
                participants.firstOrNull().orEmpty()
            } else {
                current.payerId
            }
            current.copy(
                participantIds = participants,
                payerId = payer,
                exactAmountTexts = resize(current.exactAmountTexts, participants.size),
                percentageTexts = resize(current.percentageTexts, participants.size),
                shareTexts = resize(current.shareTexts, participants.size, "1"),
            )
        }
    }

    fun onSplitModeChange(mode: SplitMode) {
        val state = _uiState.value
        val preview = state.draft.splitPreview(currency())
        val exactTexts = if (preview.shares.size == state.draft.participantIds.size) {
            preview.shares.map {
                com.hearth.domain.logic.ExpenseInput.formatMinorUnits(
                    it.amountMinor,
                    currency().minorUnits,
                )
            }
        } else {
            List(state.draft.participantIds.size) { "" }
        }
        updateDraft {
            it.copy(
                splitMode = mode,
                exactAmountTexts = if (mode == SplitMode.EXACT_AMOUNTS) {
                    if (it.exactAmountTexts.size == it.participantIds.size &&
                        it.exactAmountTexts.any(String::isNotBlank)
                    ) it.exactAmountTexts else exactTexts
                } else {
                    resize(it.exactAmountTexts, it.participantIds.size)
                },
                percentageTexts = if (mode == SplitMode.PERCENTAGES) {
                    if (it.percentageTexts.size == it.participantIds.size) {
                        it.percentageTexts
                    } else {
                        defaultPercentages(it.participantIds.size)
                    }
                } else {
                    resize(it.percentageTexts, it.participantIds.size)
                },
                shareTexts = if (mode == SplitMode.SHARES) {
                    if (it.shareTexts.size == it.participantIds.size) {
                        it.shareTexts
                    } else {
                        defaultShares(it.participantIds.size)
                    }
                } else {
                    resize(it.shareTexts, it.participantIds.size, "1")
                },
            )
        }
    }

    fun onExactAmountChange(index: Int, value: String) = updateDraft { draft ->
        if (index !in draft.exactAmountTexts.indices) draft else draft.copy(
            exactAmountTexts = draft.exactAmountTexts.mapIndexed { i, old ->
                if (i == index) value else old
            },
        )
    }

    fun onPercentageChange(index: Int, value: String) = updateDraft { draft ->
        if (index !in draft.percentageTexts.indices) draft else draft.copy(
            percentageTexts = draft.percentageTexts.mapIndexed { i, old ->
                if (i == index) value else old
            },
        )
    }

    fun onShareChange(index: Int, value: String) = updateDraft { draft ->
        if (index !in draft.shareTexts.indices) draft else draft.copy(
            shareTexts = draft.shareTexts.mapIndexed { i, old ->
                if (i == index) value else old
            },
        )
    }

    fun onRecurrenceEnabledChange(enabled: Boolean) =
        updateDraft { it.copy(recurrenceEnabled = enabled) }

    fun onRecurrenceFrequencyChange(frequency: RecurrenceFrequency) =
        updateDraft { it.copy(recurrenceFrequency = frequency) }

    fun onCustomIntervalChange(value: String) = updateDraft { it.copy(customIntervalDays = value) }

    fun saveExpense() {
        val state = _uiState.value
        if (state.isSaving) return
        val editingRecurringBill = state.editingRecurringBillId?.let { id ->
            state.recurringBills.firstOrNull { it.id == id }
        }
        if (state.editingRecurringBillId != null && editingRecurringBill == null) {
            _uiState.update { it.copy(errorMessage = "Recurring bill not found.") }
            return
        }
        val expense = buildExpense(state) ?: run {
            _uiState.update {
                it.copy(errorMessage = "Enter a title, amount, payer, date, and a split that exactly matches the total.")
            }
            return
        }
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val result: Result<Unit> = when {
                editingRecurringBill != null -> {
                    val bill = recurringBillFromExpense(
                        expense = expense,
                        draft = state.draft,
                        existing = editingRecurringBill,
                    )
                    when (val updated = householdRepository.updateRecurringBill(bill)) {
                        is Result.Success -> syncAfterRecurringBillSave(expense.householdId)
                        is Result.Failure -> updated
                    }
                }
                state.draft.recurrenceEnabled && state.editingExpenseId == null -> {
                    val now = nowMillis()
                    val bill = RecurringBill(
                        id = newId(),
                        householdId = expense.householdId,
                        title = expense.title,
                        amountMinor = expense.amountMinor,
                        currencyCode = expense.currencyCode,
                        paidByMemberId = expense.paidByMemberId,
                        splitMemberIds = expense.splitMemberIds,
                        splitAmountsMinor = expense.splitAmountsMinor,
                        splitMode = expense.splitMode,
                        category = expense.category,
                        note = expense.note,
                        startDateEpochMillis = expense.dateEpochMillis,
                        frequency = state.draft.recurrenceFrequency,
                        customIntervalDays = state.draft.customIntervalDays.toIntOrNull(),
                        nextDueAt = expense.dateEpochMillis,
                        createdAt = now,
                        updatedAt = now,
                    )
                    when (val created = householdRepository.createRecurringBill(bill)) {
                        is Result.Success -> syncAfterRecurringBillSave(expense.householdId)
                        is Result.Failure -> created
                    }
                }
                else -> {
                    val saved = if (state.editingExpenseId == null) {
                        householdRepository.addExpense(expense)
                    } else {
                        householdRepository.updateExpense(expense)
                    }
                    when (saved) {
                        is Result.Success -> Result.Success(Unit)
                        is Result.Failure -> saved
                    }
                }
            }
            when (result) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        editorOpen = false,
                        editingExpenseId = null,
                        editingRecurringBillId = null,
                        selectedExpenseId = null,
                        draft = ExpenseDraft(),
                        snackbarMessage = when {
                            editingRecurringBill != null -> "Recurring bill updated"
                            state.draft.recurrenceEnabled -> "Recurring bill saved"
                            else -> "Expense saved"
                        },
                        undoExpenseId = null,
                    )
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    private suspend fun syncAfterRecurringBillSave(householdId: String): Result<Unit> =
        householdRepository.syncRecurringBills(
            householdId,
            nowMillis(),
            ZoneId.systemDefault(),
        )

    private fun recurringBillFromExpense(
        expense: Expense,
        draft: ExpenseDraft,
        existing: RecurringBill,
    ) = RecurringBill(
        id = existing.id,
        householdId = expense.householdId,
        title = expense.title,
        amountMinor = expense.amountMinor,
        currencyCode = expense.currencyCode,
        paidByMemberId = expense.paidByMemberId,
        splitMemberIds = expense.splitMemberIds,
        splitAmountsMinor = expense.splitAmountsMinor,
        splitMode = expense.splitMode,
        category = expense.category,
        note = expense.note,
        // Editing the title, amount, or split must not silently move the
        // monthly anchor (for example, from the 31st to a clamped February day).
        // An explicit due-date change starts a new schedule at that date.
        startDateEpochMillis = if (expense.dateEpochMillis == existing.nextDueAt) {
            existing.startDateEpochMillis
        } else {
            expense.dateEpochMillis
        },
        frequency = draft.recurrenceFrequency,
        customIntervalDays = draft.customIntervalDays.toIntOrNull(),
        nextDueAt = expense.dateEpochMillis,
        createdAt = existing.createdAt,
        updatedAt = nowMillis(),
        deletedAt = existing.deletedAt,
        stoppedAt = existing.stoppedAt,
    )

    fun deleteExpense(expenseId: String) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = householdRepository.deleteExpense(expenseId)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        selectedExpenseId = if (it.selectedExpenseId == expenseId) null else it.selectedExpenseId,
                        undoExpenseId = expenseId,
                        snackbarMessage = "Expense deleted",
                    )
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun stopRecurringBill(recurringBillId: String) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = householdRepository.stopRecurringBill(recurringBillId)) {
                is Result.Success -> _uiState.update {
                    it.copy(isSaving = false, snackbarMessage = "Recurring bill stopped")
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun deleteRecurringBill(recurringBillId: String) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = householdRepository.deleteRecurringBill(recurringBillId)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        editorOpen = if (it.editingRecurringBillId == recurringBillId) {
                            false
                        } else {
                            it.editorOpen
                        },
                        editingRecurringBillId = if (it.editingRecurringBillId == recurringBillId) {
                            null
                        } else {
                            it.editingRecurringBillId
                        },
                        snackbarMessage = "Recurring bill deleted; past expenses kept",
                    )
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun undoDelete() {
        val expenseId = _uiState.value.undoExpenseId ?: return
        viewModelScope.launch {
            when (val result = householdRepository.restoreExpense(expenseId)) {
                is Result.Success -> _uiState.update {
                    it.copy(undoExpenseId = null, snackbarMessage = "Expense restored")
                }
                is Result.Failure -> _uiState.update {
                    it.copy(errorMessage = result.message)
                }
            }
        }
    }

    fun dismissSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null, undoExpenseId = null) }
    }

    private fun buildExpense(state: BillsUiState): Expense? {
        val household = state.household ?: return null
        val draft = state.draft
        val currency = household.currencyCode
        if (!draft.isSaveable(currency)) return null
        val preview = draft.splitPreview(currency)
        if (!preview.isValid || preview.shares.size != draft.participantIds.size) return null
        val existing = state.editingExpenseId?.let { id ->
            state.expenses.firstOrNull { it.id == id }
        }
        val existingRecurringBill = state.editingRecurringBillId?.let { id ->
            state.recurringBills.firstOrNull { it.id == id }
        }
        val now = nowMillis()
        return Expense(
            id = existing?.id ?: existingRecurringBill?.id ?: newId(),
            householdId = household.id,
            title = draft.title.trim(),
            amountMinor = draft.amountMinor() ?: return null,
            currencyCode = currency,
            paidByMemberId = draft.payerId,
            splitMemberIds = draft.participantIds,
            splitAmountsMinor = preview.shares.map { it.amountMinor },
            splitMode = draft.splitMode,
            category = draft.category.code,
            note = draft.note.trim().ifEmpty { null },
            dateEpochMillis = draft.dateEpochMillis,
            createdAt = existing?.createdAt ?: existingRecurringBill?.createdAt ?: now,
            updatedAt = now,
            recurrenceKey = existing?.recurrenceKey,
        )
    }

    private fun currency(): CurrencyCode = _uiState.value.household?.currencyCode ?: CurrencyCode.USD

    private fun updateDraft(transform: (ExpenseDraft) -> ExpenseDraft) {
        _uiState.update { it.copy(draft = transform(it.draft), errorMessage = null) }
    }

    private fun resize(values: List<String>, size: Int, default: String = ""): List<String> =
        List(size) { index -> values.getOrElse(index) { default } }

    private fun defaultPercentages(count: Int): List<String> {
        if (count <= 0) return emptyList()
        if (count == 1) return listOf("100")
        val base = BigDecimal(100).divide(BigDecimal(count), 6, java.math.RoundingMode.DOWN)
        val values = MutableList(count) { base.toPlainString() }
        val assigned = base.multiply(BigDecimal(count - 1))
        values[count - 1] = BigDecimal(100).subtract(assigned).toPlainString()
        return values
    }

    private fun defaultShares(count: Int): List<String> = List(count) { "1" }
}
