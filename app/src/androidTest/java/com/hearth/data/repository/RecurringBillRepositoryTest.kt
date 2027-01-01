package com.hearth.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hearth.core.common.Result
import com.hearth.core.database.HearthDatabase
import com.hearth.domain.logic.RecurrenceCalculator
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.model.Member
import com.hearth.domain.model.MemberRecurringBillException
import com.hearth.domain.model.RecurrenceFrequency
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.SplitMode
import com.hearth.domain.repository.HouseholdRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RecurringBillRepositoryTest {

    @Test
    fun editStopAndSoftDeleteRetainGeneratedExpenses() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "hearth-recurring-lifecycle-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val database = newDatabase(context, name)
        try {
            val repository: HouseholdRepository =
                HouseholdRepositoryImpl(database, Dispatchers.Unconfined)
            val household = createHousehold(repository, "Lifecycle")
            val members = repository.observeMembers(household.id).first()
            val second = expectSuccess(repository.addMember(household.id, "Sam"))
            val allMembers = listOf(members.single(), second)
            val start = dateMillis(LocalDate.of(2026, 1, 1))
            val created = expectSuccess(
                repository.createRecurringBill(bill(household, allMembers, start)),
            )

            expectSuccess(
                repository.syncRecurringBills(
                    household.id,
                    start,
                    ZoneOffset.UTC,
                ),
            )
            val generated = repository.observeExpenses(household.id).first().single()
            assertEquals(generated.recurrenceKey, generated.id)
            assertEquals(100L, generated.exactShares().sumOf { it.amountMinor })

            val dueTemplate = repository.observeRecurringBills(household.id).first().single()
            expectSuccess(
                repository.updateRecurringBill(
                    dueTemplate.copy(
                        title = "Edited internet",
                        amountMinor = 120L,
                        splitAmountsMinor = listOf(60L, 60L),
                    ),
                ),
            )
            expectSuccess(repository.stopRecurringBill(created.id))
            val stopped = repository.observeRecurringBills(household.id).first().single()
            assertTrue(stopped.isStopped)

            // A later due date must not generate while the template is stopped.
            expectSuccess(
                repository.syncRecurringBills(
                    household.id,
                    dateMillis(LocalDate.of(2026, 2, 1)),
                    ZoneOffset.UTC,
                ),
            )
            assertEquals(1, repository.observeExpenses(household.id).first().size)
            assertEquals(100L, repository.observeExpenses(household.id).first().single().amountMinor)

            expectSuccess(repository.deleteRecurringBill(created.id))
            assertTrue(repository.observeRecurringBills(household.id).first().isEmpty())
            // Soft-deleting the template never soft-deletes or rewrites history.
            assertEquals(1, repository.observeExpenses(household.id).first().size)
            assertEquals("Internet", repository.observeExpenses(household.id).first().single().title)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun activeRecurringBillBlocksMemberRemovalAndArchiveUntilStopped() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "hearth-recurring-members-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val database = newDatabase(context, name)
        try {
            val repository: HouseholdRepository =
                HouseholdRepositoryImpl(database, Dispatchers.Unconfined)
            val household = createHousehold(repository, "Members")
            val first = repository.observeMembers(household.id).first().single()
            val second = expectSuccess(repository.addMember(household.id, "Sam"))
            val start = dateMillis(LocalDate.of(2026, 1, 1))
            val created = expectSuccess(
                repository.createRecurringBill(bill(household, listOf(first, second), start)),
            )

            val removed = repository.removeMember(second.id)
            assertTrue(removed is Result.Failure)
            assertTrue((removed as Result.Failure).cause is MemberRecurringBillException)
            val archived = repository.archiveMember(second.id)
            assertTrue(archived is Result.Failure)
            assertTrue((archived as Result.Failure).cause is MemberRecurringBillException)
            assertFalse(repository.observeAllMembers(household.id).first().single { it.id == second.id }.isDeleted)
            assertFalse(repository.observeAllMembers(household.id).first().single { it.id == second.id }.isArchived)

            expectSuccess(repository.stopRecurringBill(created.id))
            expectSuccess(repository.archiveMember(second.id))
            assertTrue(repository.observeAllMembers(household.id).first().single { it.id == second.id }.isArchived)
            expectSuccess(repository.restoreMember(second.id))
            expectSuccess(repository.removeMember(second.id))
            assertFalse(repository.observeAllMembers(household.id).first().any { it.id == second.id })
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun repositoryUsesDeviceDateOnBothSidesOfUtcMidnight() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "hearth-recurring-midnight-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val database = newDatabase(context, name)
        try {
            val repository: HouseholdRepository =
                HouseholdRepositoryImpl(database, Dispatchers.Unconfined)
            val household = createHousehold(repository, "Midnight")
            val member = repository.observeMembers(household.id).first().single()
            val due = dateMillis(LocalDate.of(2026, 1, 2))
            expectSuccess(
                repository.createRecurringBill(
                    bill(household, listOf(member), due).copy(
                        splitMemberIds = listOf(member.id),
                        splitAmountsMinor = listOf(100L),
                        paidByMemberId = member.id,
                    ),
                ),
            )
            val zone = ZoneId.of("Africa/Addis_Ababa")
            val before = Instant.parse("2026-01-01T20:59:59Z").toEpochMilli()
            val after = Instant.parse("2026-01-01T21:00:00Z").toEpochMilli()

            expectSuccess(repository.syncRecurringBills(household.id, before, zone))
            assertTrue(repository.observeExpenses(household.id).first().isEmpty())
            expectSuccess(repository.syncRecurringBills(household.id, after, zone))
            assertEquals(1, repository.observeExpenses(household.id).first().size)
            assertEquals(due, repository.observeExpenses(household.id).first().single().dateEpochMillis)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun invalidLegacyTemplateDoesNotBlockValidGeneration() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "hearth-recurring-legacy-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val database = newDatabase(context, name)
        try {
            val repository: HouseholdRepository =
                HouseholdRepositoryImpl(database, Dispatchers.Unconfined)
            val household = createHousehold(repository, "Legacy")
            val members = repository.observeMembers(household.id).first()
            val second = expectSuccess(repository.addMember(household.id, "Sam"))
            val allMembers = listOf(members.single(), second)
            val start = dateMillis(LocalDate.of(2026, 1, 1))
            val valid = expectSuccess(
                repository.createRecurringBill(
                    bill(household, allMembers, start).copy(id = "valid-bill"),
                ),
            )
            val validEntity = database.recurringBillDao().getById(valid.id)!!
            // Simulate an older/remote row whose stored shares no longer add up.
            database.recurringBillDao().insert(
                validEntity.copy(
                    id = "invalid-legacy-bill",
                    splitAmountsMinorCsv = "1,2",
                ),
            )

            val result = repository.syncRecurringBills(household.id, start, ZoneOffset.UTC)

            assertTrue(result is Result.Success)
            val expenses = repository.observeExpenses(household.id).first()
            assertEquals(1, expenses.size)
            assertEquals(
                RecurrenceCalculator.recurrenceKey(valid.id, start),
                expenses.single().id,
            )
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    private suspend fun createHousehold(
        repository: HouseholdRepository,
        name: String,
    ): Household = expectSuccess(
        repository.createHouseholdWithMember(
            name = name,
            type = HouseholdType.ROOMMATES,
            currencyCode = CurrencyCode.USD,
            memberName = "Alex",
        ),
    )

    private fun bill(
        household: Household,
        members: List<Member>,
        start: Long,
    ) = RecurringBill(
        id = "recurring-${household.id}",
        householdId = household.id,
        title = "Internet",
        amountMinor = 100L,
        currencyCode = CurrencyCode.USD,
        paidByMemberId = members.first().id,
        splitMemberIds = members.map { it.id },
        splitAmountsMinor = List(members.size) { 100L / members.size },
        splitMode = SplitMode.EXACT_AMOUNTS,
        category = null,
        note = null,
        startDateEpochMillis = start,
        frequency = RecurrenceFrequency.MONTHLY,
        customIntervalDays = null,
        nextDueAt = start,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun dateMillis(date: LocalDate): Long = RecurrenceCalculator.toEpochMillis(date)

    private fun newDatabase(context: Context, name: String): HearthDatabase =
        Room.databaseBuilder(context, HearthDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()

    private fun <T> expectSuccess(result: Result<T>): T = when (result) {
        is Result.Success -> result.value
        is Result.Failure -> error(result.message)
    }
}
