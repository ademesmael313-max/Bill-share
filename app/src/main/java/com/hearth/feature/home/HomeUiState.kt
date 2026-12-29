package com.hearth.feature.home

import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member

/** Immutable UI state for Home (unidirectional data flow). */
data class HomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val household: Household? = null,
    val members: List<Member> = emptyList(),
    val balances: List<Balance> = emptyList(),
    val chores: List<Chore> = emptyList(),
    val totalSpentMinor: Long = 0L,
) {
    val hasHousehold: Boolean get() = household != null
    val isEmpty: Boolean get() = !isLoading && errorMessage == null && household == null
}
