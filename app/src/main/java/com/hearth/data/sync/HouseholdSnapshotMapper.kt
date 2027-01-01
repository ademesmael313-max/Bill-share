package com.hearth.data.sync

import androidx.room.withTransaction
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.entity.ChoreCompletionEntity
import com.hearth.core.database.entity.ChoreEntity
import com.hearth.core.database.entity.ExpenseEntity
import com.hearth.core.database.entity.HouseholdEntity
import com.hearth.core.database.entity.MemberAwayEntity
import com.hearth.core.database.entity.MemberEntity
import com.hearth.core.database.entity.RecurringBillEntity
import com.hearth.core.database.entity.SettlementEntity
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletion
import com.hearth.domain.model.ChoreCompletionType
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdSnapshot
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.model.Member
import com.hearth.domain.model.MemberAway
import com.hearth.domain.model.RecurrenceFrequency
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.SplitMode
import com.hearth.domain.model.Settlement
import com.hearth.domain.model.SettlementMethod
import javax.inject.Inject
import javax.inject.Singleton

/** Converts the complete Room household state to and from the sync envelope. */
@Singleton
class HouseholdSnapshotMapper @Inject constructor(
    private val database: HearthDatabase,
) {

    suspend fun capture(householdId: String): HouseholdSnapshot? {
        val household = database.householdDao().getByIdIncludingDeleted(householdId) ?: return null
        val timestamps = database.syncMetadataDao().getByHousehold(householdId)
            .associate { it.entityKey to it.serverUpdatedAt }
        return HouseholdSnapshot(
            household = household.toDomain(),
            members = database.memberDao().getFinancialByHousehold(householdId).map { it.toDomain() },
            expenses = database.expenseDao().getAllByHousehold(householdId).map { it.toDomain() },
            recurringBills = database.recurringBillDao().getAllByHousehold(householdId).map { it.toDomain() },
            settlements = database.settlementDao().getByHousehold(householdId).map { it.toDomain() },
            chores = database.choreDao().getAllByHousehold(householdId).map { it.toDomain() },
            awayPeriods = database.awayPeriodDao().getAllByHousehold(householdId).map { it.toDomain() },
            choreCompletions = database.choreCompletionDao().getByHousehold(householdId).map { it.toDomain() },
            activityEvents = database.activityEventDao().getByHousehold(householdId).map { it.toDomain() },
            serverTimestamps = timestamps,
        )
    }

    /** Replaces only business/history tables; memberships and the outbox are separate. */
    suspend fun apply(snapshot: HouseholdSnapshot) {
        database.withTransaction { applyWithinTransaction(snapshot) }
    }

    /** Applies a snapshot inside an existing outbox transaction. */
    suspend fun applyWithinTransaction(snapshot: HouseholdSnapshot) {
        val householdId = snapshot.household.id
        database.householdDao().insert(snapshot.household.toEntity())
        database.memberDao().deleteByHousehold(householdId)
        snapshot.members.forEach { database.memberDao().insert(it.toEntity()) }
        database.expenseDao().deleteByHousehold(householdId)
        snapshot.expenses.forEach { database.expenseDao().insert(it.toEntity()) }
        database.recurringBillDao().deleteByHousehold(householdId)
        snapshot.recurringBills.forEach { database.recurringBillDao().insert(it.toEntity()) }
        database.settlementDao().deleteByHousehold(householdId)
        snapshot.settlements.forEach { database.settlementDao().insert(it.toEntity()) }
        database.choreDao().deleteByHousehold(householdId)
        snapshot.chores.forEach { database.choreDao().insert(it.toEntity()) }
        database.awayPeriodDao().deleteByHousehold(householdId)
        snapshot.awayPeriods.forEach { database.awayPeriodDao().insert(it.toEntity()) }
        database.choreCompletionDao().deleteByHousehold(householdId)
        snapshot.choreCompletions.forEach { database.choreCompletionDao().insert(it.toEntity()) }
        database.activityEventDao().deleteByHousehold(householdId)
        snapshot.activityEvents.forEach { database.activityEventDao().insert(it.toEntity()) }
        database.syncMetadataDao().deleteByHousehold(householdId)
        database.syncMetadataDao().insertAll(
            snapshot.serverTimestamps.map { (key, timestamp) ->
                com.hearth.core.database.entity.SyncMetadataEntity(key, householdId, timestamp)
            },
        )
    }

    companion object {
        fun key(collection: String, id: String): String = "$collection:$id"
    }
}

private fun csv(value: String): List<String> = if (value.isBlank()) emptyList() else value.split(",")
private fun csv(value: List<String>): String = value.joinToString(",")
private fun longCsv(value: String): List<Long> = if (value.isBlank()) emptyList() else value.split(",").map { it.toLong() }
private fun longCsv(value: List<Long>): String = value.joinToString(",") { it.toString() }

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
    splitMemberIds = csv(splitMemberIdsCsv),
    splitAmountsMinor = longCsv(splitAmountsMinorCsv),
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
    splitMemberIdsCsv = csv(splitMemberIds),
    splitAmountsMinorCsv = longCsv(splitAmountsMinor),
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
    splitMemberIds = csv(splitMemberIdsCsv),
    splitAmountsMinor = longCsv(splitAmountsMinorCsv),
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
    splitMemberIdsCsv = csv(splitMemberIds),
    splitAmountsMinorCsv = longCsv(splitAmountsMinor),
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
    method = SettlementMethod.fromCode(method),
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
    rotationOrder = csv(rotationOrderCsv),
    lastCompletedAt = lastCompletedAt,
    nextDueAt = nextDueAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    icon = icon,
    participants = csv(participantsCsv),
    startDateEpochMillis = startDateEpochMillis,
    effortPoints = effortPoints,
)

private fun Chore.toEntity() = ChoreEntity(
    id = id,
    householdId = householdId,
    title = title,
    frequencyDays = frequencyDays,
    assignedMemberId = assignedMemberId,
    rotationOrderCsv = csv(rotationOrder),
    lastCompletedAt = lastCompletedAt,
    nextDueAt = nextDueAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    icon = icon,
    participantsCsv = csv(participants),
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

private fun ChoreCompletionEntity.toDomain() = ChoreCompletion(
    id = id,
    choreId = choreId,
    householdId = householdId,
    memberId = memberId,
    performedAtEpochMillis = performedAtEpochMillis,
    dueDateEpochMillis = dueDateEpochMillis,
    type = runCatching { ChoreCompletionType.valueOf(type) }.getOrDefault(ChoreCompletionType.DONE),
    createdAt = createdAt,
)

private fun ChoreCompletion.toEntity() = ChoreCompletionEntity(
    id = id,
    choreId = choreId,
    householdId = householdId,
    memberId = memberId,
    performedAtEpochMillis = performedAtEpochMillis,
    dueDateEpochMillis = dueDateEpochMillis,
    type = type.name,
    createdAt = createdAt,
)

private fun com.hearth.core.database.entity.ActivityEventEntity.toDomain() = com.hearth.domain.model.ActivityEvent(
    id = id,
    householdId = householdId,
    actorUid = actorUid,
    actorMemberId = actorMemberId,
    action = action,
    entityType = entityType,
    entityId = entityId,
    summary = summary,
    createdAt = createdAt,
    serverTimestamp = serverTimestamp,
)

private fun com.hearth.domain.model.ActivityEvent.toEntity() = com.hearth.core.database.entity.ActivityEventEntity(
    id = id,
    householdId = householdId,
    actorUid = actorUid,
    actorMemberId = actorMemberId,
    action = action,
    entityType = entityType,
    entityId = entityId,
    summary = summary,
    createdAt = createdAt,
    serverTimestamp = serverTimestamp,
)
