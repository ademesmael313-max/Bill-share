package com.hearth.data.repository

import androidx.room.withTransaction
import com.hearth.core.common.IoDispatcher
import com.hearth.core.common.Result
import com.hearth.core.common.newId
import com.hearth.core.common.nowMillis
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.entity.ChoreCompletionEntity
import com.hearth.core.database.entity.ChoreEntity
import com.hearth.core.database.entity.MemberAwayEntity
import com.hearth.core.database.entity.ExpenseEntity
import com.hearth.core.database.entity.HouseholdEntity
import com.hearth.core.database.entity.HouseholdMembershipEntity
import com.hearth.core.database.entity.MemberEntity
import com.hearth.core.database.entity.RecurringBillEntity
import com.hearth.core.database.entity.SettlementEntity
import com.hearth.domain.logic.BalanceCalculator
import com.hearth.domain.logic.ChoreRotation
import com.hearth.domain.logic.RecurrenceCalculator
import com.hearth.domain.logic.RecurringBillGenerator
import com.hearth.domain.logic.SplitCalculator
import com.hearth.domain.model.Balance
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletionType
import com.hearth.domain.model.MemberAway
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.model.Member
import com.hearth.domain.model.MemberBalanceNotZeroException
import com.hearth.domain.model.MemberColors
import com.hearth.domain.model.MemberRecurringBillException
import com.hearth.domain.model.RecurrenceFrequency
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.SplitMode
import com.hearth.domain.model.Settlement
import com.hearth.domain.repository.HouseholdRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import java.time.ZoneId

/** Room-backed implementation. Room is the local source of truth. */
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
        database.memberDao().observeActiveByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeAllMembers(householdId: String): Flow<List<Member>> =
        database.memberDao().observeAllByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeFinancialMembers(householdId: String): Flow<List<Member>> =
        database.memberDao().observeFinancialByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeExpenses(householdId: String): Flow<List<Expense>> =
        database.expenseDao().observeByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeRecurringBills(householdId: String): Flow<List<RecurringBill>> =
        database.recurringBillDao().observeActiveByHousehold(householdId)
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

    override fun observeChoreCompletions(householdId: String): Flow<List<com.hearth.domain.model.ChoreCompletion>> =
        database.choreCompletionDao().observeByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeAwayPeriods(householdId: String): Flow<List<MemberAway>> =
        database.awayPeriodDao().observeByHousehold(householdId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeBalances(householdId: String): Flow<List<Balance>> {
        val members = observeFinancialMembers(householdId)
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

    override suspend fun createHousehold(
        name: String,
        currencyCode: CurrencyCode,
        type: HouseholdType,
    ): Result<Household> = runCatchingResult {
        val household = newHousehold(name, currencyCode, type)
        database.householdDao().insert(household.toEntity())
        household
    }

    override suspend fun createHouseholdWithMember(
        name: String,
        type: HouseholdType,
        currencyCode: CurrencyCode,
        memberName: String,
        creatorAccountId: String?,
    ): Result<Household> = runCatchingResult {
        val household = newHousehold(name, currencyCode, type)
        val accountId = creatorAccountId?.trim()?.ifEmpty { null }
        val member = newMember(
            householdId = household.id,
            name = memberName,
            colorHex = MemberColors.forIndex(0),
            accountId = accountId,
        )
        database.withTransaction {
            database.householdDao().insert(household.toEntity())
            database.memberDao().insert(member.toEntity())
            if (accountId != null) {
                database.householdMembershipDao().insert(
                    HouseholdMembershipEntity(
                        id = "${household.id}_$accountId",
                        householdId = household.id,
                        uid = accountId,
                        memberId = member.id,
                        joinedAt = member.createdAt,
                    ),
                )
            }
        }
        household
    }

    override suspend fun addMember(
        householdId: String,
        name: String,
        colorHex: String?,
        accountId: String?,
    ): Result<Member> = runCatchingResult {
        database.householdDao().getById(householdId)
            ?: error("Household not found: $householdId")
        val existingMembers = database.memberDao().getAllByHousehold(householdId)
        val member = newMember(
            householdId = householdId,
            name = name,
            colorHex = colorHex ?: MemberColors.forIndex(existingMembers.size),
            accountId = accountId,
        )
        database.memberDao().insert(member.toEntity())
        member
    }

    override suspend fun updateMember(
        memberId: String,
        name: String,
        colorHex: String?,
    ): Result<Member> = runCatchingResult {
        val entity = database.memberDao().getById(memberId)
            ?: error("Member not found: $memberId")
        val updated = entity.copy(
            name = requireName(name, "Member name"),
            colorHex = colorHex ?: entity.colorHex,
            updatedAt = nowMillis(),
        )
        database.memberDao().update(updated)
        updated.toDomain()
    }

    override suspend fun archiveMember(memberId: String): Result<Unit> = runCatchingResult {
        database.withTransaction {
            val entity = database.memberDao().getById(memberId)
                ?: error("Member not found: $memberId")
            requireNoRecurringBillConflicts(entity)
            requireSettled(entity)
            val now = nowMillis()
            database.memberDao().update(
                entity.copy(archivedAt = now, updatedAt = now),
            )
            reassignChoresForMember(entity, now)
        }
        Unit
    }

    override suspend fun restoreMember(memberId: String): Result<Unit> = runCatchingResult {
        val entity = database.memberDao().getById(memberId)
            ?: error("Member not found: $memberId")
        database.memberDao().update(
            entity.copy(archivedAt = null, updatedAt = nowMillis()),
        )
        Unit
    }

    override suspend fun linkMemberToAccount(memberId: String, accountId: String): Result<Member> =
        runCatchingResult {
            require(accountId.isNotBlank()) { "Account id cannot be blank" }
            val entity = database.memberDao().getById(memberId)
                ?: error("Member not found: $memberId")
            val updated = entity.copy(accountId = accountId.trim(), updatedAt = nowMillis())
            database.memberDao().update(updated)
            updated.toDomain()
        }

    override suspend fun removeMember(memberId: String): Result<Unit> = runCatchingResult {
        database.withTransaction {
            val entity = database.memberDao().getById(memberId)
                ?: error("Member not found: $memberId")
            requireNoRecurringBillConflicts(entity)
            requireSettled(entity)
            val now = nowMillis()
            database.memberDao().update(
                entity.copy(deletedAt = now, updatedAt = now),
            )
            reassignChoresForMember(entity, now)
        }
        Unit
    }

    override suspend fun addExpense(expense: Expense): Result<Expense> =
        runCatchingResult {
            val normalized = expense.normalizedForStorage()
            database.withTransaction {
                require(database.expenseDao().getById(normalized.id) == null) {
                    "Expense already exists: ${normalized.id}"
                }
                validateFinancialRecord(
                    householdId = normalized.householdId,
                    currencyCode = normalized.currencyCode,
                    paidByMemberId = normalized.paidByMemberId,
                    splitMemberIds = normalized.splitMemberIds,
                )
                database.expenseDao().insert(normalized.toEntity())
            }
            normalized
        }

    override suspend fun updateExpense(expense: Expense): Result<Expense> =
        runCatchingResult {
            val normalized = expense.normalizedForStorage().copy(updatedAt = nowMillis())
            database.withTransaction {
                val existing = database.expenseDao().getById(expense.id)
                    ?: error("Expense not found: ${expense.id}")
                require(existing.householdId == normalized.householdId) {
                    "An expense cannot be moved to another household"
                }
                validateFinancialRecord(
                    householdId = normalized.householdId,
                    currencyCode = normalized.currencyCode,
                    paidByMemberId = normalized.paidByMemberId,
                    splitMemberIds = normalized.splitMemberIds,
                )
                database.expenseDao().update(normalized.toEntity())
            }
            normalized
        }

    override suspend fun deleteExpense(expenseId: String): Result<Unit> =
        runCatchingResult {
            database.expenseDao().getById(expenseId)
                ?: error("Expense not found: $expenseId")
            val now = nowMillis()
            database.expenseDao().softDelete(expenseId, deletedAt = now, updatedAt = now)
            Unit
        }

    override suspend fun restoreExpense(expenseId: String): Result<Unit> =
        runCatchingResult {
            database.expenseDao().getById(expenseId)
                ?: error("Expense not found: $expenseId")
            database.expenseDao().restore(expenseId, updatedAt = nowMillis())
            Unit
        }

    override suspend fun createRecurringBill(bill: RecurringBill): Result<RecurringBill> =
        runCatchingResult {
            val normalized = bill.normalizedForStorage()
            database.withTransaction {
                require(database.recurringBillDao().getById(normalized.id) == null) {
                    "Recurring bill already exists: ${normalized.id}"
                }
                validateFinancialRecord(
                    householdId = normalized.householdId,
                    currencyCode = normalized.currencyCode,
                    paidByMemberId = normalized.paidByMemberId,
                    splitMemberIds = normalized.splitMemberIds,
                    requireActiveMembers = true,
                )
                database.recurringBillDao().insert(normalized.toEntity())
            }
            normalized
        }

    override suspend fun updateRecurringBill(bill: RecurringBill): Result<RecurringBill> =
        runCatchingResult {
            val normalized = bill.normalizedForStorage()
            val updated = database.withTransaction {
                val existing = database.recurringBillDao().getById(normalized.id)
                    ?: error("Recurring bill not found: ${normalized.id}")
                require(existing.householdId == normalized.householdId) {
                    "A recurring bill cannot be moved to another household"
                }
                require(existing.deletedAt == null) { "Recurring bill has been removed" }
                val updated = normalized.copy(
                    createdAt = existing.createdAt,
                    deletedAt = existing.deletedAt,
                    stoppedAt = existing.stoppedAt,
                    updatedAt = nowMillis(),
                )
                validateFinancialRecord(
                    householdId = updated.householdId,
                    currencyCode = updated.currencyCode,
                    paidByMemberId = updated.paidByMemberId,
                    splitMemberIds = updated.splitMemberIds,
                    requireActiveMembers = true,
                )
                database.recurringBillDao().update(updated.toEntity())
                updated
            }
            updated
        }

    override suspend fun stopRecurringBill(recurringBillId: String): Result<Unit> =
        runCatchingResult {
            database.withTransaction {
                val entity = database.recurringBillDao().getById(recurringBillId)
                    ?: error("Recurring bill not found: $recurringBillId")
                require(entity.deletedAt == null) { "Recurring bill has been removed" }
                if (entity.stoppedAt == null) {
                    val now = nowMillis()
                    database.recurringBillDao().update(
                        entity.copy(stoppedAt = now, updatedAt = now),
                    )
                }
            }
            Unit
        }

    override suspend fun deleteRecurringBill(recurringBillId: String): Result<Unit> =
        runCatchingResult {
            database.withTransaction {
                val entity = database.recurringBillDao().getById(recurringBillId)
                    ?: error("Recurring bill not found: $recurringBillId")
                require(entity.deletedAt == null) { "Recurring bill has already been removed" }
                val now = nowMillis()
                database.recurringBillDao().update(
                    entity.copy(deletedAt = now, updatedAt = now),
                )
            }
            Unit
        }

    override suspend fun syncRecurringBills(
        householdId: String,
        nowEpochMillis: Long,
        timeZone: ZoneId,
    ): Result<Unit> = runCatchingResult {
        database.withTransaction {
            val today = RecurrenceCalculator.dateInZone(nowEpochMillis, timeZone)
            val activeMemberIds = database.memberDao().getActiveByHousehold(householdId)
                .map { it.id }
                .toSet()
            val bills = database.recurringBillDao().getActiveByHousehold(householdId)
            bills.forEach { entity ->
                try {
                    val bill = entity.toDomain().normalizedForStorage()
                    val generation = RecurringBillGenerator.generate(
                        bill = bill,
                        today = today,
                        nowEpochMillis = nowEpochMillis,
                        activeMemberIds = activeMemberIds,
                    )
                    // An inactive member makes this template unsafe to charge;
                    // leave its due date in place for review or editing.
                    if (generation.skippedForInactiveMember) return@forEach
                    // Validate every occurrence before writing any of them so a
                    // malformed legacy row cannot leave a partially advanced bill.
                    val expenses = mutableListOf<Expense>()
                    generation.expenses.forEach { expense ->
                        val normalizedExpense = expense.normalizedForStorage()
                        validateFinancialRecord(
                            householdId = normalizedExpense.householdId,
                            currencyCode = normalizedExpense.currencyCode,
                            paidByMemberId = normalizedExpense.paidByMemberId,
                            splitMemberIds = normalizedExpense.splitMemberIds,
                            requireActiveMembers = true,
                        )
                        expenses += normalizedExpense
                    }
                    expenses.forEach { expense ->
                        database.expenseDao().insertIgnore(expense.toEntity())
                    }
                    if (generation.nextDueAt != bill.nextDueAt) {
                        database.recurringBillDao().update(
                            entity.copy(
                                nextDueAt = generation.nextDueAt,
                                updatedAt = nowEpochMillis,
                            ),
                        )
                    }
                } catch (error: RuntimeException) {
                    // A malformed persisted/remote template remains due for
                    // review without preventing other valid templates. Room
                    // and cancellation failures are deliberately not swallowed.
                    if (error !is IllegalArgumentException &&
                        error !is ArithmeticException &&
                        error !is java.time.DateTimeException
                    ) {
                        throw error
                    }
                }
            }
        }
        Unit
    }

    override suspend fun addSettlement(settlement: Settlement): Result<Settlement> =
        runCatchingResult {
            val normalized = settlement.normalizedForStorage()
            database.withTransaction {
                val household = database.householdDao().getById(normalized.householdId)
                    ?: error("Household not found: ${normalized.householdId}")
                require(household.currencyCode.equals(normalized.currencyCode.code, ignoreCase = true)) {
                    "Settlement currency must match the household currency"
                }
                val memberIds = database.memberDao().getFinancialByHousehold(normalized.householdId)
                    .map { it.id }
                require(normalized.fromMemberId in memberIds) { "Payment sender is not in this household" }
                require(normalized.toMemberId in memberIds) { "Payment recipient is not in this household" }
                database.settlementDao().insert(normalized.toEntity())
            }
            normalized
        }

    override suspend fun reverseSettlement(
        settlementId: String,
        reason: String?,
    ): Result<Settlement> = runCatchingResult {
        val entity = database.settlementDao().getById(settlementId)
            ?: error("Settlement not found: $settlementId")
        require(entity.deletedAt == null && entity.reversedAt == null) {
            "Settlement has already been reversed or removed"
        }
        val now = nowMillis()
        val updated = entity.copy(
            reversedAt = now,
            reversalReason = reason?.trim()?.ifEmpty { null },
            updatedAt = now,
        )
        database.settlementDao().update(updated)
        updated.toDomain()
    }

    override suspend fun addChore(chore: Chore): Result<Chore> =
        runCatchingResult {
            require(chore.title.isNotBlank()) { "Chore name cannot be blank" }
            require(chore.icon.isNotBlank()) { "Chore icon cannot be blank" }
            require(chore.frequencyDays >= 1) { "Chore frequency must be at least one day" }
            require(chore.effortPoints in 1..3) { "Effort points must be between 1 and 3" }
            val order = chore.effectiveRotationOrder
            require(order.isNotEmpty()) { "Add at least one participant" }
            val start = chore.startDateEpochMillis.takeIf { it > 0L }
                ?: chore.nextDueAt
                ?: chore.createdAt
            val normalized = chore.copy(
                title = chore.title.trim(),
                assignedMemberId = chore.assignedMemberId.ifBlank { order.first() },
                rotationOrder = order,
                participants = chore.participants.ifEmpty { order },
                startDateEpochMillis = start,
                nextDueAt = chore.nextDueAt ?: start,
            )
            require(order.distinct().size == order.size) { "Chore participants must be unique" }
            database.withTransaction {
                require(database.choreDao().getById(normalized.id) == null) {
                    "Chore already exists: ${normalized.id}"
                }
                validateChoreMembers(normalized.householdId, normalized.effectiveRotationOrder)
                validateChoreMembers(normalized.householdId, normalized.effectiveParticipants)
                validateChoreMembers(normalized.householdId, listOf(normalized.assignedMemberId))
                database.choreDao().insert(normalized.toEntity())
            }
            normalized
        }

    override suspend fun choreSnapshot(choreId: String): Chore? =
        database.choreDao().getById(choreId)?.toDomain()

    override suspend fun householdAwaySnapshot(householdId: String): List<MemberAway> =
        database.awayPeriodDao().getByHousehold(householdId).map { it.toDomain() }

    override suspend fun markChoreDone(
        choreId: String,
        performedByMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore> = runCatchingResult {
        require(performedByMemberId.isNotBlank()) { "Performer cannot be blank" }
        database.withTransaction {
            val entity = database.choreDao().getById(choreId)
                ?: error("Chore not found: $choreId")
            require(entity.deletedAt == null) { "Chore has been removed" }
            val chore = entity.toDomain()
            requireMemberInHousehold(chore.householdId, performedByMemberId, "Chore performer")
            val away = database.awayPeriodDao().getByHousehold(chore.householdId).map { it.toDomain() }
            val unavailable = unavailableChoreMemberIds(
                chore.householdId,
                chore,
            )
            val rotation = ChoreRotation.advanceTurn(
                chore,
                atEpochMillis,
                away,
                unavailable,
            )
            val updated = chore.copy(
                assignedMemberId = rotation.assignedMemberId,
                nextDueAt = rotation.nextDueAt,
                lastCompletedAt = atEpochMillis,
                updatedAt = atEpochMillis,
            )
            database.choreCompletionDao().insert(
                ChoreCompletionEntity(
                    id = newId(),
                    choreId = choreId,
                    householdId = chore.householdId,
                    memberId = performedByMemberId,
                    performedAtEpochMillis = atEpochMillis,
                    dueDateEpochMillis = chore.nextDueAt ?: chore.effectiveStartDateEpochMillis,
                    type = ChoreCompletionType.DONE.name,
                    createdAt = atEpochMillis,
                ),
            )
            database.choreDao().update(updated.toEntity())
            updated
        }
    }

    override suspend fun skipChore(
        choreId: String,
        skippedForMemberId: String,
        atEpochMillis: Long,
    ): Result<Chore> = runCatchingResult {
        require(skippedForMemberId.isNotBlank()) { "Skipped member cannot be blank" }
        database.withTransaction {
            val entity = database.choreDao().getById(choreId)
                ?: error("Chore not found: $choreId")
            require(entity.deletedAt == null) { "Chore has been removed" }
            val chore = entity.toDomain()
            requireMemberInHousehold(chore.householdId, skippedForMemberId, "Skipped member")
            require(skippedForMemberId in chore.effectiveRotationOrder) {
                "Skipped member is not a chore participant"
            }
            val away = database.awayPeriodDao().getByHousehold(chore.householdId).map { it.toDomain() }
            val unavailable = unavailableChoreMemberIds(
                chore.householdId,
                chore,
            )
            val rotation = ChoreRotation.advanceTurn(
                chore,
                atEpochMillis,
                away,
                unavailable,
            )
            val updated = chore.copy(
                assignedMemberId = rotation.assignedMemberId,
                nextDueAt = rotation.nextDueAt,
                updatedAt = atEpochMillis,
            )
            database.choreCompletionDao().insert(
                ChoreCompletionEntity(
                    id = newId(),
                    choreId = choreId,
                    householdId = chore.householdId,
                    memberId = skippedForMemberId,
                    performedAtEpochMillis = atEpochMillis,
                    dueDateEpochMillis = chore.nextDueAt ?: chore.effectiveStartDateEpochMillis,
                    type = ChoreCompletionType.SKIPPED.name,
                    createdAt = atEpochMillis,
                ),
            )
            database.choreDao().update(updated.toEntity())
            updated
        }
    }

    override suspend fun swapChoreTurns(
        choreId: String,
        firstMemberId: String,
        secondMemberId: String,
    ): Result<Chore> = runCatchingResult {
        database.withTransaction {
            val entity = database.choreDao().getById(choreId)
                ?: error("Chore not found: $choreId")
            require(entity.deletedAt == null) { "Chore has been removed" }
            val chore = entity.toDomain()
            require(firstMemberId in chore.effectiveRotationOrder &&
                secondMemberId in chore.effectiveRotationOrder
            ) { "Both members must be chore participants" }
            val order = ChoreRotation.swapTurns(
                chore.effectiveRotationOrder, firstMemberId, secondMemberId,
            )
            require(order.size == chore.effectiveRotationOrder.size && order != chore.effectiveRotationOrder) {
                "Choose two different participants"
            }
            val now = nowMillis()
            val updated = chore.copy(
                rotationOrder = order,
                participants = order,
                assignedMemberId = when (chore.assignedMemberId) {
                    firstMemberId -> secondMemberId
                    secondMemberId -> firstMemberId
                    else -> chore.assignedMemberId
                },
                updatedAt = now,
            )
            database.choreDao().update(updated.toEntity())
            updated
        }
    }

    override suspend fun addAwayPeriod(awayPeriod: MemberAway): Result<MemberAway> =
        runCatchingResult {
            database.withTransaction {
                validateAwayPeriod(awayPeriod)
                require(database.awayPeriodDao().getById(awayPeriod.id) == null) {
                    "Away period already exists: ${awayPeriod.id}"
                }
                database.awayPeriodDao().insert(awayPeriod.toEntity())
            }
            awayPeriod
        }

    override suspend fun updateAwayPeriod(awayPeriod: MemberAway): Result<MemberAway> =
        runCatchingResult {
            database.withTransaction {
                validateAwayPeriod(awayPeriod)
                val existing = database.awayPeriodDao().getById(awayPeriod.id)
                    ?: error("Away period not found")
                require(existing.householdId == awayPeriod.householdId) {
                    "An away period cannot be moved to another household"
                }
                database.awayPeriodDao().update(awayPeriod.toEntity())
            }
            awayPeriod
        }

    override suspend fun deleteAwayPeriod(
        awayPeriodId: String,
        atEpochMillis: Long,
    ): Result<Unit> = runCatchingResult {
        database.awayPeriodDao().softDelete(awayPeriodId, atEpochMillis, atEpochMillis)
    }

    private suspend fun validateAwayPeriod(awayPeriod: MemberAway) {
        require(awayPeriod.householdId.isNotBlank()) { "Household id cannot be blank" }
        require(database.householdDao().getById(awayPeriod.householdId) != null) {
            "Household not found: ${awayPeriod.householdId}"
        }
        require(awayPeriod.memberId.isNotBlank()) { "Member cannot be blank" }
        requireMemberInHousehold(awayPeriod.householdId, awayPeriod.memberId, "Away member")
        require(awayPeriod.startDateEpochMillis <= awayPeriod.endDateEpochMillis) {
            "Away start date must be on or before the end date"
        }
    }

    private suspend fun validateChoreMembers(householdId: String, memberIds: List<String>) {
        require(memberIds.isNotEmpty()) { "At least one member is required" }
        memberIds.forEach { memberId ->
            requireMemberInHousehold(householdId, memberId, "Chore member")
        }
    }

    private suspend fun requireMemberInHousehold(
        householdId: String,
        memberId: String,
        label: String,
    ) {
        require(memberId.isNotBlank()) { "$label cannot be blank" }
        val member = database.memberDao().getById(memberId)
            ?: error("$label is not an active household member: $memberId")
        require(member.householdId == householdId) {
            "$label must belong to household $householdId"
        }
    }

    /** Removed and archived ids remain in the stored order but cannot receive turns. */
    private suspend fun unavailableChoreMemberIds(
        householdId: String,
        chore: Chore,
    ): Set<String> {
        val activeMemberIds = database.memberDao().getActiveByHousehold(householdId)
            .map { it.id }
            .toSet()
        return (chore.effectiveRotationOrder + chore.assignedMemberId)
            .filter { it.isNotBlank() && it !in activeMemberIds }
            .toSet()
    }

    /**
     * Reassigns the departing member's current chores without advancing their
     * due dates. The original order is retained so restoration can rejoin it.
     */
    private suspend fun reassignChoresForMember(member: MemberEntity, atEpochMillis: Long) {
        val householdId = member.householdId
        val activeMemberIds = database.memberDao().getActiveByHousehold(householdId)
            .map { it.id }
            .toSet()
        val away = database.awayPeriodDao().getByHousehold(householdId).map { it.toDomain() }
        database.choreDao().getByHousehold(householdId)
            .filter { it.assignedMemberId == member.id }
            .forEach { entity ->
                val chore = entity.toDomain()
                val order = chore.effectiveRotationOrder
                val unavailable = (order + member.id)
                    .filter { it.isNotBlank() && it !in activeMemberIds }
                    .toSet()
                val nextAssignee = ChoreRotation.nextAvailableAssignee(
                    currentAssigneeId = chore.assignedMemberId,
                    rotationOrder = order,
                    awayPeriods = away,
                    atEpochMillis = atEpochMillis,
                    unavailableMemberIds = unavailable,
                )
                database.choreDao().update(
                    chore.copy(
                        assignedMemberId = nextAssignee.orEmpty(),
                        updatedAt = atEpochMillis,
                    ).toEntity(),
                )
            }
    }

    private fun newHousehold(
        name: String,
        currencyCode: CurrencyCode,
        type: HouseholdType,
    ): Household {
        val now = nowMillis()
        return Household(
            id = newId(),
            name = requireName(name, "Household name"),
            currencyCode = currencyCode,
            createdAt = now,
            updatedAt = now,
            type = type,
        )
    }

    private fun newMember(
        householdId: String,
        name: String,
        colorHex: String?,
        accountId: String? = null,
    ): Member {
        val now = nowMillis()
        return Member(
            id = newId(),
            householdId = householdId,
            name = requireName(name, "Member name"),
            colorHex = colorHex,
            createdAt = now,
            updatedAt = now,
            accountId = accountId,
        )
    }

    /** Active templates must be updated or stopped before a member leaves. */
    private suspend fun requireNoRecurringBillConflicts(member: MemberEntity) {
        val conflictingBillIds = database.recurringBillDao().getAllByHousehold(member.householdId)
            .filter { bill ->
                bill.deletedAt == null && bill.stoppedAt == null &&
                    (bill.paidByMemberId == member.id || member.id in bill.splitMemberIdsCsv.csvToList())
            }
            .map { it.id }
        if (conflictingBillIds.isNotEmpty()) {
            throw MemberRecurringBillException(member.id, conflictingBillIds)
        }
    }

    /**
     * Calculates a member's current balance from all active household records.
     * The check and subsequent update run in one Room transaction.
     */
    private suspend fun requireSettled(member: MemberEntity) {
        val household = database.householdDao().getById(member.householdId)
            ?: error("Household not found: ${member.householdId}")
        val expenses = database.expenseDao().getByHousehold(member.householdId)
            .map { it.toDomain() }
        val settlements = database.settlementDao().getByHousehold(member.householdId)
            .map { it.toDomain() }
        val members = database.memberDao().getFinancialByHousehold(member.householdId)
        val balance = BalanceCalculator.computeBalances(
            expenses = expenses,
            settlements = settlements,
            memberIds = members.map { it.id },
            currencyCode = CurrencyCode.fromCode(household.currencyCode),
        ).firstOrNull { it.memberId == member.id }?.balanceMinor ?: 0L
        if (balance != 0L) {
            throw MemberBalanceNotZeroException(member.id, balance)
        }
    }

    private fun Settlement.normalizedForStorage(): Settlement {
        require(householdId.isNotBlank()) { "Household id cannot be blank" }
        require(amountMinor > 0L) { "Payment amount must be greater than zero" }
        require(fromMemberId.isNotBlank() && toMemberId.isNotBlank()) {
            "Select both payment members"
        }
        require(fromMemberId != toMemberId) { "Payment sender and recipient must differ" }
        require(deletedAt == null && reversedAt == null) { "A new payment must be active" }
        val now = nowMillis()
        val created = if (createdAt > 0L) createdAt else now
        return copy(
            createdAt = created,
            updatedAt = if (updatedAt > 0L) updatedAt else created,
            dateEpochMillis = if (dateEpochMillis > 0L) dateEpochMillis else created,
            note = note?.trim()?.ifEmpty { null },
            reversalReason = reversalReason?.trim()?.ifEmpty { null },
        )
    }

    private fun Expense.normalizedForStorage(): Expense {
        require(amountMinor >= 0L) { "Expense amount cannot be negative" }
        require(title.isNotBlank()) { "Expense title cannot be blank" }
        require(splitMemberIds.isNotEmpty()) { "Select at least one participant" }
        require(splitMemberIds.distinct().size == splitMemberIds.size) {
            "Participant ids must be unique"
        }
        val normalizedShares = normalizeShares(
            amountMinor = amountMinor,
            splitMemberIds = splitMemberIds,
            splitAmountsMinor = splitAmountsMinor,
            splitMode = splitMode,
            label = "Expense",
        )
        return copy(splitAmountsMinor = normalizedShares)
    }

    private fun RecurringBill.normalizedForStorage(): RecurringBill {
        require(amountMinor >= 0L) { "Bill amount cannot be negative" }
        require(title.isNotBlank()) { "Bill title cannot be blank" }
        require(splitMemberIds.isNotEmpty()) { "Select at least one participant" }
        require(splitMemberIds.distinct().size == splitMemberIds.size) {
            "Participant ids must be unique"
        }
        require(frequency != RecurrenceFrequency.CUSTOM ||
            (customIntervalDays != null && customIntervalDays > 0)
        ) { "Custom recurrence requires a positive interval" }
        require(nextDueAt >= startDateEpochMillis) {
            "Next due date cannot be before the first occurrence"
        }
        val normalizedShares = normalizeShares(
            amountMinor = amountMinor,
            splitMemberIds = splitMemberIds,
            splitAmountsMinor = splitAmountsMinor,
            splitMode = splitMode,
            label = "Bill",
        )
        return copy(splitAmountsMinor = normalizedShares)
    }

    private suspend fun validateFinancialRecord(
        householdId: String,
        currencyCode: CurrencyCode,
        paidByMemberId: String,
        splitMemberIds: List<String>,
        requireActiveMembers: Boolean = false,
    ) {
        val household = database.householdDao().getById(householdId)
            ?: error("Household not found: $householdId")
        require(household.currencyCode.equals(currencyCode.code, ignoreCase = true)) {
            "Expense currency must match the household currency"
        }
        require(paidByMemberId.isNotBlank()) { "Select a payer" }
        val members = if (requireActiveMembers) {
            database.memberDao().getActiveByHousehold(householdId)
        } else {
            database.memberDao().getFinancialByHousehold(householdId)
        }
        val memberIds = members.map { it.id }.toSet()
        require(paidByMemberId in memberIds) {
            if (requireActiveMembers) {
                "Payer is not an active household member"
            } else {
                "Payer is not in this household"
            }
        }
        require(splitMemberIds.all { it in memberIds }) {
            if (requireActiveMembers) {
                "Every participant must be an active household member"
            } else {
                "Every participant must belong to this household"
            }
        }
    }

    private fun normalizeShares(
        amountMinor: Long,
        splitMemberIds: List<String>,
        splitAmountsMinor: List<Long>,
        splitMode: SplitMode,
        label: String,
    ): List<Long> {
        if (splitAmountsMinor.isEmpty() && splitMode == SplitMode.EQUAL) {
            return SplitCalculator.splitEqual(amountMinor, splitMemberIds).map { it.amountMinor }
        }
        val evaluation = SplitCalculator.evaluateExact(
            amountMinor = amountMinor,
            memberIds = splitMemberIds,
            amountsMinor = splitAmountsMinor,
        )
        require(evaluation.isValid) { "$label shares must exactly equal the total" }
        return splitAmountsMinor
    }

    private fun requireName(value: String, label: String): String {
        val trimmed = value.trim()
        require(trimmed.isNotBlank()) { "$label cannot be blank" }
        return trimmed
    }

    // --- Mappers ---

    private fun HouseholdEntity.toDomain() = Household(
        id = id,
        name = name,
        currencyCode = CurrencyCode.fromCode(currencyCode),
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        type = HouseholdType.fromCode(householdType),
    )

    private fun Household.toEntity() = HouseholdEntity(
        id = id,
        name = name,
        currencyCode = currencyCode.code,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        householdType = type.name,
    )

    private fun MemberEntity.toDomain() = Member(
        id = id,
        householdId = householdId,
        name = name,
        colorHex = colorHex,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        accountId = accountId,
        archivedAt = archivedAt,
    )

    private fun Member.toEntity() = MemberEntity(
        id = id,
        householdId = householdId,
        name = name,
        colorHex = colorHex,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        accountId = accountId,
        archivedAt = archivedAt,
    )

    private fun ExpenseEntity.toDomain() = Expense(
        id = id,
        householdId = householdId,
        title = title,
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.fromCode(currencyCode),
        paidByMemberId = paidByMemberId,
        splitMemberIds = splitMemberIdsCsv.csvToList(),
        splitAmountsMinor = splitAmountsMinorCsv.csvLongToList(),
        splitMode = SplitMode.fromCode(splitMode),
        category = category,
        note = note,
        dateEpochMillis = dateEpochMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        recurrenceKey = recurrenceKey,
    )

    private fun Expense.toEntity() = ExpenseEntity(
        id = id,
        householdId = householdId,
        title = title,
        amountMinor = amountMinor,
        currencyCode = currencyCode.code,
        paidByMemberId = paidByMemberId,
        splitMemberIdsCsv = splitMemberIds.joinToString(","),
        splitAmountsMinorCsv = splitAmountsMinor.joinToString(","),
        splitMode = splitMode.name,
        category = category,
        note = note,
        dateEpochMillis = dateEpochMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        recurrenceKey = recurrenceKey,
    )

    private fun RecurringBillEntity.toDomain() = RecurringBill(
        id = id,
        householdId = householdId,
        title = title,
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.fromCode(currencyCode),
        paidByMemberId = paidByMemberId,
        splitMemberIds = splitMemberIdsCsv.csvToList(),
        splitAmountsMinor = splitAmountsMinorCsv.csvLongToList(),
        splitMode = SplitMode.fromCode(splitMode),
        category = category,
        note = note,
        startDateEpochMillis = startDateEpochMillis,
        frequency = RecurrenceFrequency.fromCode(frequency),
        customIntervalDays = customIntervalDays,
        nextDueAt = nextDueAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        stoppedAt = stoppedAt,
    )

    private fun RecurringBill.toEntity() = RecurringBillEntity(
        id = id,
        householdId = householdId,
        title = title,
        amountMinor = amountMinor,
        currencyCode = currencyCode.code,
        paidByMemberId = paidByMemberId,
        splitMemberIdsCsv = splitMemberIds.joinToString(","),
        splitAmountsMinorCsv = splitAmountsMinor.joinToString(","),
        splitMode = splitMode.name,
        category = category,
        note = note,
        startDateEpochMillis = startDateEpochMillis,
        frequency = frequency.name,
        customIntervalDays = customIntervalDays,
        nextDueAt = nextDueAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        stoppedAt = stoppedAt,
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
        method = com.hearth.domain.model.SettlementMethod.fromCode(method),
        dateEpochMillis = dateEpochMillis,
        note = note,
        reversedAt = reversedAt,
        reversalReason = reversalReason,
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
        method = method.code,
        dateEpochMillis = dateEpochMillis,
        note = note,
        reversedAt = reversedAt,
        reversalReason = reversalReason,
    )

    private fun ChoreEntity.toDomain() = Chore(
        id = id,
        householdId = householdId,
        title = title,
        frequencyDays = frequencyDays,
        assignedMemberId = assignedMemberId,
        rotationOrder = rotationOrderCsv.csvToList(),
        lastCompletedAt = lastCompletedAt,
        nextDueAt = nextDueAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        icon = icon,
        participants = participantsCsv.csvToList(),
        startDateEpochMillis = startDateEpochMillis,
        effortPoints = effortPoints,
    )

    private fun MemberAwayEntity.toDomain() = MemberAway(
        id = id,
        householdId = householdId,
        memberId = memberId,
        startDateEpochMillis = startDateEpochMillis,
        endDateEpochMillis = endDateEpochMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun MemberAway.toEntity() = MemberAwayEntity(
        id = id,
        householdId = householdId,
        memberId = memberId,
        startDateEpochMillis = startDateEpochMillis,
        endDateEpochMillis = endDateEpochMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    private fun com.hearth.core.database.entity.ChoreCompletionEntity.toDomain() =
        com.hearth.domain.model.ChoreCompletion(
            id = id,
            choreId = choreId,
            householdId = householdId,
            memberId = memberId,
            performedAtEpochMillis = performedAtEpochMillis,
            dueDateEpochMillis = dueDateEpochMillis,
            type = ChoreCompletionType.valueOf(type),
            createdAt = createdAt,
        )

    private fun Chore.toEntity() = ChoreEntity(
        id = id,
        householdId = householdId,
        title = title,
        frequencyDays = frequencyDays,
        assignedMemberId = assignedMemberId,
        rotationOrderCsv = effectiveRotationOrder.joinToString(","),
        lastCompletedAt = lastCompletedAt,
        nextDueAt = nextDueAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        icon = icon,
        participantsCsv = participants.ifEmpty { rotationOrder }.joinToString(","),
        startDateEpochMillis = startDateEpochMillis,
        effortPoints = effortPoints,
    )

    private fun String.csvToList(): List<String> =
        if (isBlank()) emptyList() else split(",").filter { it.isNotBlank() }

    private fun String.csvLongToList(): List<Long> =
        if (isBlank()) emptyList() else split(",").filter { it.isNotBlank() }.map { it.toLong() }

    private suspend fun <T> runCatchingResult(block: suspend () -> T): Result<T> =
        try {
            Result.Success(block())
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Result.Failure(t.message ?: "Unexpected error", t)
        }
}
