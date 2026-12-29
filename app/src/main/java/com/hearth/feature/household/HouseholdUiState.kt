package com.hearth.feature.household

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member

/** User-facing error kinds; the screen maps these to strings.xml. */
enum class HouseholdError { EMPTY_NAME, GENERIC }

/** Immutable UI state for the household / members screen. */
data class HouseholdUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val household: Household? = null,
    val members: List<Member> = emptyList(),
    val newMemberName: String = "",
    val isAdding: Boolean = false,
    val error: HouseholdError? = null,
    val genericErrorMessage: String? = null,
) {
    val currencyCode: CurrencyCode get() = household?.currencyCode ?: CurrencyCode.USD
    val isEmpty: Boolean get() = !isLoading && errorMessage == null && members.isEmpty()
}
