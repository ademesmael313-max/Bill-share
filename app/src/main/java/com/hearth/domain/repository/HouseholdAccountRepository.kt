package com.hearth.domain.repository

import com.hearth.core.common.Result
import com.hearth.domain.model.ActivityEvent
import kotlinx.coroutines.flow.Flow

interface HouseholdAccountRepository {
    fun observeActivity(householdId: String): Flow<List<ActivityEvent>>
    suspend fun leaveHousehold(householdId: String): Result<Unit>
    suspend fun deleteAccount(): Result<Unit>
}
