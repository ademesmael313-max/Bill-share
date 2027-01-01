package com.hearth.feature.balances

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.core.common.newId
import com.hearth.core.common.nowMillis
import com.hearth.domain.logic.BalanceCalculator
import com.hearth.domain.logic.DebtSimplifier
import com.hearth.domain.logic.ExpenseInput
import com.hearth.domain.logic.RecurrenceCalculator
import com.hearth.domain.model.Balance
import com.hearth.domain.model.DebtPayment
import com.hearth.domain.model.MoneyMath
import com.hearth.domain.model.Settlement
import com.hearth.domain.model.SettlementMethod
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BalancesViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val refresh = MutableStateFlow(0)
    private val _uiState = MutableStateFlow(BalancesUiState())
    val uiState: StateFlow<BalancesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                householdRepository.observeHouseholds(),
                settingsRepository.observeActiveHouseholdId(),
                refresh,
            ) { households, activeId, _ ->
                households.firstOrNull { it.id == activeId } ?: households.firstOrNull()
            }.flatMapLatest { household ->
                if (household == null) {
                    flowOf(BalancesUiState(isLoading = false))
                } else {
                    // Keep balances current when this screen is opened, including
                    // occurrences that became due after the app started.
                    householdRepository.syncRecurringBills(
                        household.id,
                        nowMillis(),
                        ZoneId.systemDefault(),
                    )
                    // Each Room emission recomputes all derived values. In particular,
                    // editing an old expense immediately refreshes this screen.
                    combine(
                        householdRepository.observeFinancialMembers(household.id),
                        householdRepository.observeExpenses(household.id),
                        householdRepository.observeSettlements(household.id),
                    ) { members, expenses, settlements ->
                        val breakdowns = BalanceCalculator.computeBreakdowns(
                            expenses = expenses,
                            settlements = settlements,
                            memberIds = members.map { it.id },
                            currencyCode = household.currencyCode,
                        )
                        val balances = breakdowns.map { breakdown ->
                            Balance(
                                memberId = breakdown.memberId,
                                balanceMinor = breakdown.balanceMinor,
                                currencyCode = household.currencyCode,
                            )
                        }
                        BalancesUiState(
                            isLoading = false,
                            household = household,
                            members = members,
                            expenses = expenses,
                            settlements = settlements,
                            balances = balances,
                            breakdowns = breakdowns,
                            suggestions = DebtSimplifier.simplify(balances),
                        )
                    }.catch { error ->
                        emit(
                            BalancesUiState(
                                isLoading = false,
                                household = household,
                                errorMessage = error.message,
                            ),
                        )
                    }
                }
            }.catch { error ->
                emit(BalancesUiState(isLoading = false, errorMessage = error.message))
            }.collect { incoming ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = incoming.isLoading,
                        household = incoming.household,
                        members = incoming.members,
                        expenses = incoming.expenses,
                        settlements = incoming.settlements,
                        balances = incoming.balances,
                        breakdowns = incoming.breakdowns,
                        suggestions = incoming.suggestions,
                        errorMessage = incoming.errorMessage,
                    )
                }
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        refresh.update { it + 1 }
    }

    fun selectMember(memberId: String?) {
        _uiState.update {
            it.copy(selectedMemberId = if (it.selectedMemberId == memberId) null else memberId)
        }
    }

    fun openPaymentEditor(payment: DebtPayment? = null) {
        val state = _uiState.value
        val suggestion = payment ?: state.suggestions.firstOrNull()
        val fromId = suggestion?.fromMemberId
            ?: state.balances.firstOrNull { it.balanceMinor < 0L }?.memberId
            ?: state.members.firstOrNull()?.id.orEmpty()
        val toId = suggestion?.toMemberId
            ?: state.balances.firstOrNull { it.balanceMinor > 0L }?.memberId
            ?: state.members.getOrNull(1)?.id.orEmpty()
        val today = RecurrenceCalculator.dateInZone(nowMillis(), ZoneId.systemDefault())
        val fullAmount = fullPaymentAmount(state, fromId, toId)
        val amount = suggestion?.amountMinor ?: fullAmount
        _uiState.update {
            it.copy(
                paymentEditorOpen = true,
                paymentDraft = PaymentDraft(
                    fromMemberId = fromId,
                    toMemberId = toId,
                    amountText = if (amount > 0L) {
                        ExpenseInput.formatMinorUnits(
                            amount,
                            state.household?.currencyCode?.minorUnits ?: 2,
                        )
                    } else {
                        ""
                    },
                    dateText = today.toString(),
                    dateEpochMillis = RecurrenceCalculator.toEpochMillis(today),
                    dateValid = true,
                ),
                errorMessage = null,
            )
        }
    }

    fun closePaymentEditor() {
        if (_uiState.value.isSaving) return
        _uiState.update {
            it.copy(
                paymentEditorOpen = false,
                paymentDraft = PaymentDraft(),
                errorMessage = null,
            )
        }
    }

    fun onPaymentFromChange(memberId: String) = updatePaymentDraft {
        it.copy(fromMemberId = memberId)
    }

    fun onPaymentToChange(memberId: String) = updatePaymentDraft {
        it.copy(toMemberId = memberId)
    }

    fun onPaymentAmountChange(value: String) = updatePaymentDraft {
        it.copy(amountText = value)
    }

    fun onPaymentDateChange(value: String) {
        val date = runCatching { LocalDate.parse(value.trim()) }.getOrNull()
        updatePaymentDraft {
            it.copy(
                dateText = value,
                dateValid = date != null,
                dateEpochMillis = date?.let(RecurrenceCalculator::toEpochMillis) ?: 0L,
            )
        }
    }

    fun onPaymentNoteChange(value: String) = updatePaymentDraft {
        it.copy(note = value)
    }

    fun onPaymentMethodChange(method: SettlementMethod) = updatePaymentDraft {
        it.copy(method = method)
    }

    fun onUseFullAmount() {
        val state = _uiState.value
        val amount = fullPaymentAmount(state, state.paymentDraft.fromMemberId, state.paymentDraft.toMemberId)
        if (amount <= 0L) return
        updatePaymentDraft {
            it.copy(
                amountText = ExpenseInput.formatMinorUnits(
                    amount,
                    state.household?.currencyCode?.minorUnits ?: 2,
                ),
            )
        }
    }

    fun savePayment() {
        val state = _uiState.value
        if (state.isSaving) return
        val error = paymentError(state)
        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return
        }
        val payment = buildPayment(state) ?: return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = householdRepository.addSettlement(payment)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        paymentEditorOpen = false,
                        paymentDraft = PaymentDraft(),
                        lastRecordedPayment = result.value,
                        snackbarMessage = "Payment recorded — no money was moved",
                        errorMessage = null,
                    )
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun requestReversal(settlementId: String) {
        _uiState.update {
            it.copy(
                reversalCandidateId = settlementId,
                reversalReasonText = "",
                errorMessage = null,
            )
        }
    }

    fun onReversalReasonChange(value: String) {
        _uiState.update { it.copy(reversalReasonText = value, errorMessage = null) }
    }

    fun cancelReversal() {
        if (_uiState.value.isSaving) return
        _uiState.update {
            it.copy(reversalCandidateId = null, reversalReasonText = "")
        }
    }

    fun confirmReversal() {
        val state = _uiState.value
        val settlementId = state.reversalCandidateId ?: return
        if (state.isSaving) return
        val reason = state.reversalReasonText
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = householdRepository.reverseSettlement(settlementId, reason)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        reversalCandidateId = null,
                        reversalReasonText = "",
                        snackbarMessage = "Payment reversed — history kept",
                        errorMessage = null,
                    )
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun dismissSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun updatePaymentDraft(transform: (PaymentDraft) -> PaymentDraft) {
        _uiState.update {
            it.copy(paymentDraft = transform(it.paymentDraft), errorMessage = null)
        }
    }

    private fun paymentError(state: BalancesUiState): String? {
        val household = state.household ?: return "Create a household first."
        val draft = state.paymentDraft
        if (draft.fromMemberId.isBlank() || draft.toMemberId.isBlank() ||
            draft.fromMemberId == draft.toMemberId
        ) {
            return "Choose two different household members."
        }
        if (state.members.none { it.id == draft.fromMemberId } ||
            state.members.none { it.id == draft.toMemberId }
        ) {
            return "Both payment members must belong to this household."
        }
        val amount = ExpenseInput.parseMinorUnits(
            draft.amountText,
            household.currencyCode.minorUnits,
        )
        if (amount == null || amount <= 0L) return "Enter a payment amount greater than zero."
        if (!draft.dateValid || parsePaymentDate(draft) == null) {
            return "Enter a valid payment date in YYYY-MM-DD format."
        }
        return null
    }

    private fun buildPayment(state: BalancesUiState): Settlement? {
        val household = state.household ?: return null
        val draft = state.paymentDraft
        val amount = ExpenseInput.parseMinorUnits(
            draft.amountText,
            household.currencyCode.minorUnits,
        ) ?: return null
        val date = parsePaymentDate(draft) ?: return null
        val now = nowMillis()
        return Settlement(
            id = newId(),
            householdId = household.id,
            fromMemberId = draft.fromMemberId,
            toMemberId = draft.toMemberId,
            amountMinor = amount,
            currencyCode = household.currencyCode,
            createdAt = now,
            updatedAt = now,
            dateEpochMillis = RecurrenceCalculator.toEpochMillis(date),
            note = draft.note.trim().ifEmpty { null },
            method = draft.method,
        )
    }

    private fun parsePaymentDate(draft: PaymentDraft): LocalDate? =
        runCatching { LocalDate.parse(draft.dateText.trim()) }.getOrNull()

    private fun fullPaymentAmount(
        state: BalancesUiState,
        fromMemberId: String,
        toMemberId: String,
    ): Long {
        val from = state.balances.firstOrNull { it.memberId == fromMemberId }?.balanceMinor ?: return 0L
        val to = state.balances.firstOrNull { it.memberId == toMemberId }?.balanceMinor ?: return 0L
        return MoneyMath.minAbsoluteOrNull(from, to) ?: 0L
    }
}
