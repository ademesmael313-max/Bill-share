package com.hearth.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.domain.model.ActivityEvent
import com.hearth.domain.repository.HouseholdAccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val accountRepository: HouseholdAccountRepository,
) : ViewModel() {
    private val _events = MutableStateFlow<List<ActivityEvent>>(emptyList())
    val events: StateFlow<List<ActivityEvent>> = _events.asStateFlow()
    private var collectionJob: Job? = null

    fun observe(householdId: String) {
        if (collectionJob?.isActive == true) return
        collectionJob = viewModelScope.launch {
            accountRepository.observeActivity(householdId).collect { _events.value = it }
        }
    }
}
