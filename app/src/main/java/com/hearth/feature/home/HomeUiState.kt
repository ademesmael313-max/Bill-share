package com.hearth.feature.home

import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletion
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.RecurringBill

/** Immutable UI state for Home (unidirectional data flow). */
data class HomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val household: Household? = null,
    val members: List<Member> = emptyList(),
    val balances: List<Balance> = emptyList(),
    val chores: List<Chore> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val recurringBills: List<RecurringBill> = emptyList(),
    val choreCompletions: List<ChoreCompletion> = emptyList(),
    val totalSpentMinor: Long = 0L,
    val currentMemberId: String? = null,
) {
    val hasHousehold: Boolean get() = household != null
    val isEmpty: Boolean get() = !isLoading && errorMessage == null && household == null
    val currentMember: Member? get() = members.firstOrNull { it.id == currentMemberId }
        ?: members.firstOrNull()
    val yourBalance: Balance? get() = balances.firstOrNull { it.memberId == currentMember?.id }
}
