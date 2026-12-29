package com.hearth.data.repository

import com.hearth.core.common.Result
import com.hearth.core.database.HearthDatabase
import com.hearth.data.sync.SyncOutbox
import com.hearth.domain.model.Chore
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.model.Member
import com.hearth.domain.model.MemberAway
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.Settlement
import com.hearth.domain.repository.HouseholdRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Adds sync queuing without changing the Room-backed feature APIs. */
@Singleton
class SyncingHouseholdRepository @Inject constructor(
    private val delegate: HouseholdRepositoryImpl,
    private val outbox: SyncOutbox,
    private val database: HearthDatabase,
) : HouseholdRepository by delegate {

    override suspend fun createHousehold(
        name: String,
        currencyCode: CurrencyCode,
        type: HouseholdType,
    ): Result<Household> = track(delegate.createHousehold(name, currencyCode, type))

    override suspend fun createHouseholdWithMember(
        name: String,
        type: HouseholdType,
        currencyCode: CurrencyCode,
        memberName: String,
    ): Result<Household> = track(delegate.createHouseholdWithMember(name, type, currencyCode, memberName))

    override suspend fun addMember(
        householdId: String,
        name: String,
        colorHex: String?,
        accountId: String?,
    ): Result<Member> = track(delegate.addMember(householdId, name, colorHex, accountId))

    override suspend fun updateMember(memberId: String, name: String, colorHex: String?): Result<Member> =
        track(delegate.updateMember(memberId, name, colorHex))

    override suspend fun archiveMember(memberId: String): Result<Unit> {
        val householdId = database.memberDao().getById(memberId)?.householdId
        return track(delegate.archiveMember(memberId), householdId)
    }

    override suspend fun restoreMember(memberId: String): Result<Unit> {
        val householdId = database.memberDao().getById(memberId)?.householdId
        return track(delegate.restoreMember(memberId), householdId)
    }

    override suspend fun linkMemberToAccount(memberId: String, accountId: String): Result<Member> =
        track(delegate.linkMemberToAccount(memberId, accountId))

    override suspend fun removeMember(memberId: String): Result<Unit> {
        val householdId = database.memberDao().getById(memberId)?.householdId
        return track(delegate.removeMember(memberId), householdId)
    }

    override suspend fun addExpense(expense: Expense): Result<Expense> =
        track(delegate.addExpense(expense))

    override suspend fun updateExpense(expense: Expense): Result<Expense> =
        track(delegate.updateExpense(expense))

    override suspend fun deleteExpense(expenseId: String): Result<Unit> {
        val householdId = database.expenseDao().getById(expenseId)?.householdId
        return track(delegate.deleteExpense(expenseId), householdId)
    }

    override suspend fun restoreExpense(expenseId: String): Result<Unit> {
        val householdId = database.expenseDao().getById(expenseId)?.householdId
        return track(delegate.restoreExpense(expenseId), householdId)
    }

    override suspend fun createRecurringBill(bill: RecurringBill): Result<RecurringBill> =
        track(delegate.createRecurringBill(bill))

    override suspend fun syncRecurringBills(householdId: String, nowEpochMillis: Long): Result<Unit> =
        track(delegate.syncRecurringBills(householdId, nowEpochMillis), householdId)

    override suspend fun addSettlement(settlement: Settlement): Result<Settlement> =
        track(delegate.addSettlement(settlement))

    override suspend fun reverseSettlement(settlementId: String, reason: String?): Result<Settlement> {
        val householdId = database.settlementDao().getById(settlementId)?.householdId
        return track(delegate.reverseSettlement(settlementId, reason), householdId)
    }

    override suspend fun addChore(chore: Chore): Result<Chore> = track(delegate.addChore(chore))

    override suspend fun markChoreDone(
        choreId: String,
        performedByMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore> = track(delegate.markChoreDone(choreId, performedByMemberId, atEpochMillis))

    override suspend fun skipChore(
        choreId: String,
        skippedForMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore> = track(delegate.skipChore(choreId, skippedForMemberId, atEpochMillis))

    override suspend fun swapChoreTurns(
        choreId: String,
        firstMemberId: String,
        secondMemberId: String,
    ): Result<Chore> = track(delegate.swapChoreTurns(choreId, firstMemberId, secondMemberId))

    override suspend fun addAwayPeriod(awayPeriod: MemberAway): Result<MemberAway> =
        track(delegate.addAwayPeriod(awayPeriod))

    override suspend fun updateAwayPeriod(awayPeriod: MemberAway): Result<MemberAway> =
        track(delegate.updateAwayPeriod(awayPeriod))

    override suspend fun deleteAwayPeriod(awayPeriodId: String, atEpochMillis: Long): Result<Unit> {
        val householdId = database.awayPeriodDao().getById(awayPeriodId)?.householdId
        return track(delegate.deleteAwayPeriod(awayPeriodId, atEpochMillis), householdId)
    }

    private suspend fun <T> track(result: Result<T>, householdId: String? = null): Result<T> {
        if (result is Result.Success) {
            val targetHouseholdId = householdId ?: when (val value = result.value) {
                is Household -> value.id
                is Member -> value.householdId
                is Expense -> value.householdId
                is RecurringBill -> value.householdId
                is Settlement -> value.householdId
                is Chore -> value.householdId
                is MemberAway -> value.householdId
                else -> null
            }
            outbox.recordLocalChange(targetHouseholdId)
        }
        return result
    }
}
