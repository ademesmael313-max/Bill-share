package com.hearth.data.repository

import androidx.room.withTransaction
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
import kotlinx.coroutines.CancellationException
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Adds sync queuing in the same Room transaction as each successful write. */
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
    ): Result<Household> = trackTransaction { delegate.createHousehold(name, currencyCode, type) }

    override suspend fun createHouseholdWithMember(
        name: String,
        type: HouseholdType,
        currencyCode: CurrencyCode,
        memberName: String,
        creatorAccountId: String?,
    ): Result<Household> = trackTransaction {
        delegate.createHouseholdWithMember(name, type, currencyCode, memberName, creatorAccountId)
    }

    override suspend fun addMember(
        householdId: String,
        name: String,
        colorHex: String?,
        accountId: String?,
    ): Result<Member> = trackTransaction(householdId) {
        delegate.addMember(householdId, name, colorHex, accountId)
    }

    override suspend fun updateMember(memberId: String, name: String, colorHex: String?): Result<Member> =
        trackTransaction { delegate.updateMember(memberId, name, colorHex) }

    override suspend fun archiveMember(memberId: String): Result<Unit> {
        val householdId = database.memberDao().getById(memberId)?.householdId
        return trackTransaction(householdId) { delegate.archiveMember(memberId) }
    }

    override suspend fun restoreMember(memberId: String): Result<Unit> {
        val householdId = database.memberDao().getById(memberId)?.householdId
        return trackTransaction(householdId) { delegate.restoreMember(memberId) }
    }

    override suspend fun linkMemberToAccount(memberId: String, accountId: String): Result<Member> =
        trackTransaction { delegate.linkMemberToAccount(memberId, accountId) }

    override suspend fun removeMember(memberId: String): Result<Unit> {
        val householdId = database.memberDao().getById(memberId)?.householdId
        return trackTransaction(householdId) { delegate.removeMember(memberId) }
    }

    override suspend fun addExpense(expense: Expense): Result<Expense> =
        trackTransaction(expense.householdId) { delegate.addExpense(expense) }

    override suspend fun updateExpense(expense: Expense): Result<Expense> =
        trackTransaction(expense.householdId) { delegate.updateExpense(expense) }

    override suspend fun deleteExpense(expenseId: String): Result<Unit> {
        val householdId = database.expenseDao().getById(expenseId)?.householdId
        return trackTransaction(householdId) { delegate.deleteExpense(expenseId) }
    }

    override suspend fun restoreExpense(expenseId: String): Result<Unit> {
        val householdId = database.expenseDao().getById(expenseId)?.householdId
        return trackTransaction(householdId) { delegate.restoreExpense(expenseId) }
    }

    override suspend fun createRecurringBill(bill: RecurringBill): Result<RecurringBill> =
        trackTransaction(bill.householdId) { delegate.createRecurringBill(bill) }

    override suspend fun updateRecurringBill(bill: RecurringBill): Result<RecurringBill> =
        trackTransaction(bill.householdId) { delegate.updateRecurringBill(bill) }

    override suspend fun stopRecurringBill(recurringBillId: String): Result<Unit> {
        val householdId = database.recurringBillDao().getById(recurringBillId)?.householdId
        return trackTransaction(householdId) { delegate.stopRecurringBill(recurringBillId) }
    }

    override suspend fun deleteRecurringBill(recurringBillId: String): Result<Unit> {
        val householdId = database.recurringBillDao().getById(recurringBillId)?.householdId
        return trackTransaction(householdId) { delegate.deleteRecurringBill(recurringBillId) }
    }

    override suspend fun syncRecurringBills(
        householdId: String,
        nowEpochMillis: Long,
        timeZone: ZoneId,
    ): Result<Unit> = trackTransaction(householdId) {
        delegate.syncRecurringBills(householdId, nowEpochMillis, timeZone)
    }

    override suspend fun addSettlement(settlement: Settlement): Result<Settlement> =
        trackTransaction(settlement.householdId) { delegate.addSettlement(settlement) }

    override suspend fun reverseSettlement(settlementId: String, reason: String?): Result<Settlement> {
        val householdId = database.settlementDao().getById(settlementId)?.householdId
        return trackTransaction(householdId) { delegate.reverseSettlement(settlementId, reason) }
    }

    override suspend fun addChore(chore: Chore): Result<Chore> =
        trackTransaction(chore.householdId) { delegate.addChore(chore) }

    override suspend fun markChoreDone(
        choreId: String,
        performedByMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore> = trackTransaction {
        delegate.markChoreDone(choreId, performedByMemberId, atEpochMillis)
    }

    override suspend fun skipChore(
        choreId: String,
        skippedForMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore> = trackTransaction {
        delegate.skipChore(choreId, skippedForMemberId, atEpochMillis)
    }

    override suspend fun swapChoreTurns(
        choreId: String,
        firstMemberId: String,
        secondMemberId: String,
    ): Result<Chore> = trackTransaction {
        delegate.swapChoreTurns(choreId, firstMemberId, secondMemberId)
    }

    override suspend fun addAwayPeriod(awayPeriod: MemberAway): Result<MemberAway> =
        trackTransaction(awayPeriod.householdId) { delegate.addAwayPeriod(awayPeriod) }

    override suspend fun updateAwayPeriod(awayPeriod: MemberAway): Result<MemberAway> =
        trackTransaction(awayPeriod.householdId) { delegate.updateAwayPeriod(awayPeriod) }

    override suspend fun deleteAwayPeriod(awayPeriodId: String, atEpochMillis: Long): Result<Unit> {
        val householdId = database.awayPeriodDao().getById(awayPeriodId)?.householdId
        return trackTransaction(householdId) { delegate.deleteAwayPeriod(awayPeriodId, atEpochMillis) }
    }

    private suspend fun <T> trackTransaction(
        householdId: String? = null,
        block: suspend () -> Result<T>,
    ): Result<T> = try {
        database.withTransaction {
            val result = block()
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
            result
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.Failure(error.message ?: "Could not save the change", error)
    }
}
