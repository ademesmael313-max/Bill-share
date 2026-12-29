package com.hearth.data.repository

import com.hearth.core.common.IoDispatcher
import com.hearth.core.common.Result
import com.hearth.core.common.newId
import com.hearth.core.common.nowMillis
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.entity.ChoreEntity
import com.hearth.core.database.entity.ExpenseEntity
import com.hearth.core.database.entity.HouseholdEntity
import com.hearth.core.database.entity.MemberEntity
import com.hearth.core.database.entity.SettlementEntity
import com.hearth.domain.logic.BalanceCalculator
import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.Settlement
import com.hearth.domain.repository.HouseholdRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room-backed implementation. Room is the local source of truth.
 */
@Singleton
class HouseholdRepositoryImpl @Inject constructor(
    private val database: HearthDatabase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : HouseholdRepository {

    override fun observeHouseholds(): Flow<List<Household>> =
        database.householdDao().observeAll()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeMembers(householdId: String): Flow<List<Member>> =
        database.memberDao().observeByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeExpenses(householdId: String): Flow<List<Expense>> =
        database.expenseDao().observeByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeSettlements(householdId: String): Flow<List<Settlement>> =
        database.settlementDao().observeByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeChores(householdId: String): Flow<List<Chore>> =
        database.choreDao().observeByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeBalances(householdId: String): Flow<List<Balance>> {
        val members = observeMembers(householdId)
        val expenses = observeExpenses(householdId)
        val settlements = observeSettlements(householdId)
        val households = observeHouseholds()
        return combine(members, expenses, settlements, households) { memberList, expenseList, settlementList, householdList ->
            val household = householdList.firstOrNull { it.id == householdId }
            val currency = household?.currencyCode ?: CurrencyCode.USD
            BalanceCalculator.computeBalances(
                expenses = expenseList,
                settlements = settlementList,
                memberIds = memberList.map { it.id },
                currencyCode = currency,
            )
        }.flowOn(ioDispatcher)
    }

    override suspend fun createHousehold(name: String, currencyCode: CurrencyCode): Result<Household> =
        runCatchingResult {
            val now = nowMillis()
            val household = Household(
                id = newId(),
                name = name.trim(),
                currencyCode = currencyCode,
                createdAt = now,
                updatedAt = now,
            )
            database.householdDao().insert(household.toEntity())
            household
        }

    override suspend fun addMember(householdId: String, name: String): Result<Member> =
        runCatchingResult {
            val now = nowMillis()
            val member = Member(
                id = newId(),
                householdId = householdId,
                name = name.trim(),
                createdAt = now,
                updatedAt = now,
            )
            database.memberDao().insert(member.toEntity())
            member
        }

    override suspend fun removeMember(memberId: String): Result<Unit> =
        runCatchingResult {
            val entity = database.memberDao().getById(memberId)
                ?: error("Member not found: $memberId")
            database.memberDao().update(
                entity.copy(deletedAt = nowMillis(), updatedAt = nowMillis())
            )
            Unit
        }

    override suspend fun addExpense(expense: Expense): Result<Expense> =
        runCatchingResult {
            database.expenseDao().insert(expense.toEntity())
            expense
        }

    override suspend fun addSettlement(settlement: Settlement): Result<Settlement> =
        runCatchingResult {
            database.settlementDao().insert(settlement.toEntity())
            settlement
        }

    override suspend fun addChore(chore: Chore): Result<Chore> =
        runCatchingResult {
            database.choreDao().insert(chore.toEntity())
            chore
        }

    // --- Mappers ---

    private fun HouseholdEntity.toDomain() = Household(
        id = id,
        name = name,
        currencyCode = CurrencyCode.fromCode(currencyCode),
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun Household.toEntity() = HouseholdEntity(
        id = id,
        name = name,
        currencyCode = currencyCode.code,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun MemberEntity.toDomain() = Member(
        id = id,
        householdId = householdId,
        name = name,
        colorHex = colorHex,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun Member.toEntity() = MemberEntity(
        id = id,
        householdId = householdId,
        name = name,
        colorHex = colorHex,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun ExpenseEntity.toDomain() = Expense(
        id = id,
        householdId = householdId,
        title = title,
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.fromCode(currencyCode),
        paidByMemberId = paidByMemberId,
        splitMemberIds = splitMemberIdsCsv.toList(),
        category = category,
        dateEpochMillis = dateEpochMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun Expense.toEntity() = ExpenseEntity(
        id = id,
        householdId = householdId,
        title = title,
        amountMinor = amountMinor,
        currencyCode = currencyCode.code,
        paidByMemberId = paidByMemberId,
        splitMemberIdsCsv = splitMemberIds.joinToString(","),
        category = category,
        dateEpochMillis = dateEpochMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun SettlementEntity.toDomain() = Settlement(
        id = id,
        householdId = householdId,
        fromMemberId = fromMemberId,
        toMemberId = toMemberId,
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.fromCode(currencyCode),
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun Settlement.toEntity() = SettlementEntity(
        id = id,
        householdId = householdId,
        fromMemberId = fromMemberId,
        toMemberId = toMemberId,
        amountMinor = amountMinor,
        currencyCode = currencyCode.code,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun ChoreEntity.toDomain() = Chore(
        id = id,
        householdId = householdId,
        title = title,
        frequencyDays = frequencyDays,
        assignedMemberId = assignedMemberId,
        rotationOrder = rotationOrderCsv.toList(),
        lastCompletedAt = lastCompletedAt,
        nextDueAt = nextDueAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun Chore.toEntity() = ChoreEntity(
        id = id,
        householdId = householdId,
        title = title,
        frequencyDays = frequencyDays,
        assignedMemberId = assignedMemberId,
        rotationOrderCsv = rotationOrder.joinToString(","),
        lastCompletedAt = lastCompletedAt,
        nextDueAt = nextDueAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun String.toList(): List<String> =
        if (isBlank()) emptyList() else split(",").filter { it.isNotBlank() }

    private suspend fun <T> runCatchingResult(block: suspend () -> T): Result<T> =
        try {
            Result.Success(block())
        } catch (t: Throwable) {
            Result.Failure(t.message ?: "Unexpected error", t)
        }
}
