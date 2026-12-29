package com.hearth.feature.balances

import com.hearth.domain.model.Balance
import com.hearth.domain.model.BalanceBreakdown
import com.hearth.domain.model.DebtPayment
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.Settlement
import com.hearth.domain.model.SettlementMethod

/** String-based editor values keep parsing and validation in the ViewModel. */
data class PaymentDraft(
    val fromMemberId: String = "",
    val toMemberId: String = "",
    val amountText: String = "",
    val dateText: String = "",
    val dateEpochMillis: Long = 0L,
    val dateValid: Boolean = true,
    val note: String = "",
    val method: SettlementMethod = SettlementMethod.OTHER,
)

data class BalancesUiState(
    val isLoading: Boolean = true,
    val household: Household? = null,
    val members: List<Member> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val settlements: List<Settlement> = emptyList(),
    val balances: List<Balance> = emptyList(),
    val breakdowns: List<BalanceBreakdown> = emptyList(),
    val suggestions: List<DebtPayment> = emptyList(),
    val selectedMemberId: String? = null,
    val paymentEditorOpen: Boolean = false,
    val paymentDraft: PaymentDraft = PaymentDraft(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val lastRecordedPayment: Settlement? = null,
    val reversalCandidateId: String? = null,
    val reversalReasonText: String = "",
) {
    val allSettled: Boolean
        get() = balances.isNotEmpty() && balances.all { it.balanceMinor == 0L }

    val selectedBreakdown: BalanceBreakdown?
        get() = breakdowns.firstOrNull { it.memberId == selectedMemberId }

    val reversalCandidate: Settlement?
        get() = settlements.firstOrNull { it.id == reversalCandidateId }
}
