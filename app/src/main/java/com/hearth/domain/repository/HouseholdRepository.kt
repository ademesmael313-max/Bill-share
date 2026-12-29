package com.hearth.domain.repository

import com.hearth.core.common.Result
import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.Settlement
import kotlinx.coroutines.flow.Flow

/**
 * Household data. Interface so sync (Phase 6) can be added without rewriting UI.
 * Implementations observe Room (local source of truth) and expose [Flow]s.
 */
interface HouseholdRepository {

    fun observeHouseholds(): Flow<List<Household>>

    fun observeMembers(householdId: String): Flow<List<Member>>

    fun observeExpenses(householdId: String): Flow<List<Expense>>

    fun observeSettlements(householdId: String): Flow<List<Settlement>>

    fun observeChores(householdId: String): Flow<List<Chore>>

    fun observeBalances(householdId: String): Flow<List<Balance>>

    suspend fun createHousehold(name: String, currencyCode: CurrencyCode): Result<Household>

    suspend fun addMember(householdId: String, name: String): Result<Member>

    /** Soft-deletes a member (sets deletedAt). */
    suspend fun removeMember(memberId: String): Result<Unit>

    suspend fun addExpense(expense: Expense): Result<Expense>

    suspend fun addSettlement(settlement: Settlement): Result<Settlement>

    suspend fun addChore(chore: Chore): Result<Chore>
}
