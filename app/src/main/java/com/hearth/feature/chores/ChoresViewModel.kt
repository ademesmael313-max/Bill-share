package com.hearth.feature.chores

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.core.common.newId
import com.hearth.core.common.nowMillis
import com.hearth.domain.logic.RecurrenceCalculator
import com.hearth.domain.model.Chore
import com.hearth.domain.model.MemberAway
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
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChoresViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChoresUiState())
    val uiState: StateFlow<ChoresUiState> = _uiState.asStateFlow()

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
                        flowOf(ChoresUiState(isLoading = false))
                    } else {
                        combine(
                            householdRepository.observeMembers(household.id),
                            householdRepository.observeChores(household.id),
                            householdRepository.observeChoreCompletions(household.id),
                            householdRepository.observeAwayPeriods(household.id),
                        ) { members, chores, completions, awayPeriods ->
                            ChoresUiState(
                                isLoading = false,
                                household = household,
                                members = members,
                                chores = chores,
                                completions = completions,
                                awayPeriods = awayPeriods,
                            )
                        }
                    }
                }.catch { error ->
                    _uiState.value = ChoresUiState(
                        isLoading = false,
                        errorMessage = error.message,
                    )
                    emptyFlow<ChoresUiState>()
                }.collect { state ->
                    _uiState.value = state
                }
        }
    }

    fun createChore(
        name: String,
        icon: String,
        frequencyDays: Int,
        participantIds: List<String>,
        startDateEpochMillis: Long,
        effortPoints: Int,
    ) {
        val household = _uiState.value.household ?: return
        if (participantIds.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Choose at least one participant")
            return
        }
        val now = nowMillis()
        val start = if (startDateEpochMillis > 0L) startDateEpochMillis else now
        val chore = Chore(
            id = newId(),
            householdId = household.id,
            title = name.trim(),
            icon = icon,
            frequencyDays = frequencyDays,
            participants = participantIds,
            rotationOrder = participantIds,
            assignedMemberId = participantIds.first(),
            startDateEpochMillis = start,
            nextDueAt = start,
            effortPoints = effortPoints,
            createdAt = now,
            updatedAt = now,
        )
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            when (val result = householdRepository.addChore(chore)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    notice = "Chore created",
                )
                is Result.Failure -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = result.message,
                )
            }
        }
    }

    fun markDone(choreId: String, performedByMemberId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            when (val result = householdRepository.markChoreDone(
                choreId = choreId,
                performedByMemberId = performedByMemberId,
                atEpochMillis = nowMillis(),
            )) {
                is Result.Success -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    notice = "Done — the next turn is assigned",
                )
                is Result.Failure -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = result.message,
                )
            }
        }
    }

    fun skipChore(choreId: String, skippedForMemberId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            when (val result = householdRepository.skipChore(
                choreId = choreId,
                skippedForMemberId = skippedForMemberId,
                atEpochMillis = nowMillis(),
            )) {
                is Result.Success -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    notice = "Occurrence skipped",
                )
                is Result.Failure -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = result.message,
                )
            }
        }
    }

    fun swapChoreTurns(choreId: String, firstMemberId: String, secondMemberId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            when (val result = householdRepository.swapChoreTurns(
                choreId, firstMemberId, secondMemberId,
            )) {
                is Result.Success -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    notice = "Turns swapped",
                )
                is Result.Failure -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = result.message,
                )
            }
        }
    }

    fun addAwayPeriod(memberId: String, startDateText: String, endDateText: String) {
        val household = _uiState.value.household ?: return
        val start = runCatching { LocalDate.parse(startDateText.trim()) }.getOrNull()
        val end = runCatching { LocalDate.parse(endDateText.trim()) }.getOrNull()
        if (start == null || end == null || start.isAfter(end)) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Enter a valid away date range (YYYY-MM-DD)",
            )
            return
        }
        val now = nowMillis()
        val period = MemberAway(
            id = newId(),
            householdId = household.id,
            memberId = memberId,
            startDateEpochMillis = RecurrenceCalculator.toEpochMillis(start),
            endDateEpochMillis = RecurrenceCalculator.toEpochMillis(end),
            createdAt = now,
            updatedAt = now,
        )
        viewModelScope.launch {
            when (val result = householdRepository.addAwayPeriod(period)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    notice = "Away period saved",
                )
                is Result.Failure -> _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = result.message,
                )
            }
        }
    }

    fun deleteAwayPeriod(awayPeriodId: String) {
        viewModelScope.launch {
            householdRepository.deleteAwayPeriod(awayPeriodId, nowMillis())
        }
    }

    fun dismissMessage() {
        _uiState.value = _uiState.value.copy(errorMessage = null, notice = null)
    }
}
