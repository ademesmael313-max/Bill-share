package com.hearth.domain.repository

import com.hearth.core.common.Result
import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletion
import com.hearth.domain.model.MemberAway
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.model.Member
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.Settlement
import kotlinx.coroutines.flow.Flow
import java.time.ZoneId

/**
 * Household data. Room is the local source of truth; sync can be added later
 * without changing the feature APIs.
 */
interface HouseholdRepository {

    fun observeHouseholds(): Flow<List<Household>>

    /** Active members only. */
    fun observeMembers(householdId: String): Flow<List<Member>>

    /** Active and archived members, for management and historical balances. */
    fun observeAllMembers(householdId: String): Flow<List<Member>>

    /** Includes soft-deleted members for financial history and zero-sum balances. */
    fun observeFinancialMembers(householdId: String): Flow<List<Member>>

    fun observeExpenses(householdId: String): Flow<List<Expense>>

    fun observeRecurringBills(householdId: String): Flow<List<RecurringBill>>

    /** Complete payment history, including reversed and legacy removed rows. */
    fun observeSettlements(householdId: String): Flow<List<Settlement>>

    fun observeChores(householdId: String): Flow<List<Chore>>

    fun observeChoreCompletions(householdId: String): Flow<List<ChoreCompletion>>

    fun observeAwayPeriods(householdId: String): Flow<List<MemberAway>>

    /** Balances include archived and soft-deleted members so financial history is not lost. */
    fun observeBalances(householdId: String): Flow<List<Balance>>

    suspend fun createHousehold(
        name: String,
        currencyCode: CurrencyCode,
        type: HouseholdType = HouseholdType.ROOMMATES,
    ): Result<Household>

    /** Creates the household, first member, and an optional creator membership atomically. */
    suspend fun createHouseholdWithMember(
        name: String,
        type: HouseholdType,
        currencyCode: CurrencyCode,
        memberName: String,
        creatorAccountId: String? = null,
    ): Result<Household>

    /** Adds a placeholder member. A stable avatar color is assigned when omitted. */
    suspend fun addMember(
        householdId: String,
        name: String,
        colorHex: String? = null,
        accountId: String? = null,
    ): Result<Member>

    /** Edits a member's display name and, optionally, avatar color. */
    suspend fun updateMember(
        memberId: String,
        name: String,
        colorHex: String? = null,
    ): Result<Member>

    /** Archives a member without deleting their financial history. */
    suspend fun archiveMember(memberId: String): Result<Unit>

    suspend fun restoreMember(memberId: String): Result<Unit>

    /** Links a placeholder to an account when account sync becomes available. */
    suspend fun linkMemberToAccount(memberId: String, accountId: String): Result<Member>

    /** Soft-deletes a member only after their balance has been settled. */
    suspend fun removeMember(memberId: String): Result<Unit>

    suspend fun addExpense(expense: Expense): Result<Expense>

    suspend fun updateExpense(expense: Expense): Result<Expense>

    /** Soft delete keeps the row available for Undo and historical recovery. */
    suspend fun deleteExpense(expenseId: String): Result<Unit>

    suspend fun restoreExpense(expenseId: String): Result<Unit>

    suspend fun createRecurringBill(bill: RecurringBill): Result<RecurringBill>

    /** Edits a template without changing its generated expense history. */
    suspend fun updateRecurringBill(bill: RecurringBill): Result<RecurringBill>

    /** Stops future generation while retaining the template and past expenses. */
    suspend fun stopRecurringBill(recurringBillId: String): Result<Unit>

    /** Soft-deletes a template; generated expenses remain untouched. */
    suspend fun deleteRecurringBill(recurringBillId: String): Result<Unit>

    /**
     * Generates every due occurrence through the device-calendar date at
     * [nowEpochMillis], at most once. [timeZone] makes midnight behavior explicit.
     */
    suspend fun syncRecurringBills(
        householdId: String,
        nowEpochMillis: Long,
        timeZone: ZoneId = ZoneId.systemDefault(),
    ): Result<Unit>

    /** Records a payment only; this API never initiates a money transfer. */
    suspend fun addSettlement(settlement: Settlement): Result<Settlement>

    /** Marks a payment reversed while preserving its complete history row. */
    suspend fun reverseSettlement(
        settlementId: String,
        reason: String? = null,
    ): Result<Settlement>

    suspend fun addChore(chore: Chore): Result<Chore>

    /** Snapshot reads used by the atomic chore action methods. */
    suspend fun choreSnapshot(choreId: String): Chore?

    suspend fun householdAwaySnapshot(householdId: String): List<MemberAway>

    suspend fun markChoreDone(
        choreId: String,
        performedByMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore>

    suspend fun skipChore(
        choreId: String,
        skippedForMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore>

    suspend fun swapChoreTurns(
        choreId: String,
        firstMemberId: String,
        secondMemberId: String,
    ): Result<Chore>

    suspend fun addAwayPeriod(awayPeriod: MemberAway): Result<MemberAway>

    suspend fun updateAwayPeriod(awayPeriod: MemberAway): Result<MemberAway>

    suspend fun deleteAwayPeriod(awayPeriodId: String, atEpochMillis: Long): Result<Unit>
}
