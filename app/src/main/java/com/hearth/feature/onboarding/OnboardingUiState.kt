package com.hearth.feature.onboarding

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.HouseholdType

/** User-facing error kinds; the screen maps these to strings.xml. */
enum class OnboardingError { EMPTY_HOUSEHOLD_NAME, EMPTY_MEMBER_NAME, GENERIC }

/** Immutable UI state for onboarding (unidirectional data flow). */
data class OnboardingUiState(
    val householdName: String = "",
    val memberName: String = "",
    val selectedCurrency: CurrencyCode = CurrencyCode.USD,
    val selectedType: HouseholdType = HouseholdType.ROOMMATES,
    val isCreating: Boolean = false,
    val error: OnboardingError? = null,
    val genericErrorMessage: String? = null,
    val isCreated: Boolean = false,
)
