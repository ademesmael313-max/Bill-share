package com.hearth.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hearth.core.common.Result
import com.hearth.core.database.HearthDatabase
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.model.MemberBalanceNotZeroException
import com.hearth.domain.model.Settlement
import com.hearth.domain.repository.HouseholdRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HouseholdRepositoryPersistenceTest {

    @Test
    fun `household and several managed members survive database reopen`() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "hearth-phase2-${System.nanoTime()}.db"
        context.deleteDatabase(databaseName)

        val ids = runBlocking {
            val database = newDatabase(context, databaseName)
            try {
                val repository: HouseholdRepository =
                    HouseholdRepositoryImpl(database, Dispatchers.Unconfined)
                val household = when (
                    val result = repository.createHouseholdWithMember(
                        name = "Maple Street Flat",
                        type = HouseholdType.FAMILY,
                        currencyCode = CurrencyCode.ETB,
                        memberName = "Alex",
                    )
                ) {
                    is Result.Success -> result.value
                    is Result.Failure -> error(result.message)
                }
                val second = when (
                    val result = repository.addMember(household.id, "Sam")
                ) {
                    is Result.Success -> result.value
                    is Result.Failure -> error(result.message)
                }
                val third = when (
                    val result = repository.addMember(household.id, "Ruth")
                ) {
                    is Result.Success -> result.value
                    is Result.Failure -> error(result.message)
                }
                when (val result = repository.updateMember(second.id, "Samuel")) {
                    is Result.Success -> Unit
                    is Result.Failure -> error(result.message)
                }
                when (val result = repository.linkMemberToAccount(second.id, "account-sam")) {
                    is Result.Success -> Unit
                    is Result.Failure -> error(result.message)
                }
                when (val result = repository.archiveMember(third.id)) {
                    is Result.Success -> Unit
                    is Result.Failure -> error(result.message)
                }
                household.id to listOf(second.id, third.id)
            } finally {
                database.close()
            }
        }

        try {
            runBlocking {
                val reopened = newDatabase(context, databaseName)
                try {
                    val repository: HouseholdRepository =
                        HouseholdRepositoryImpl(reopened, Dispatchers.Unconfined)
                    val household = repository.observeHouseholds().first()
                        .single { it.id == ids.first }
                    val allMembers = repository.observeAllMembers(ids.first).first()
                    val activeMembers = repository.observeMembers(ids.first).first()

                    assertEquals("Maple Street Flat", household.name)
                    assertEquals(HouseholdType.FAMILY, household.type)
                    assertEquals(CurrencyCode.ETB, household.currencyCode)
                    assertEquals(3, allMembers.size)
                    assertEquals(2, activeMembers.size)
                    assertEquals(
                        setOf("Alex", "Samuel", "Ruth"),
                        allMembers.map { it.name }.toSet(),
                    )
                    assertTrue(allMembers.all { it.colorHex != null })
                    val membersById = allMembers.associateBy { it.id }
                    assertEquals("account-sam", membersById.getValue(ids.second[0]).accountId)
                    assertTrue(membersById.getValue(ids.second[1]).isArchived)
                    assertFalse(activeMembers.any { it.id == ids.second[1] })
                } finally {
                    reopened.close()
                }
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun `nonzero balance protects member until settlement`() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "hearth-balance-${System.nanoTime()}.db"
        context.deleteDatabase(databaseName)
        try {
            runBlocking {
                val database = newDatabase(context, databaseName)
                try {
                    val repository: HouseholdRepository =
                        HouseholdRepositoryImpl(database, Dispatchers.Unconfined)
                    val household = when (
                        val result = repository.createHouseholdWithMember(
                            name = "Balance Test Home",
                            type = HouseholdType.ROOMMATES,
                            currencyCode = CurrencyCode.USD,
                            memberName = "Alex",
                        )
                    ) {
                        is Result.Success -> result.value
                        is Result.Failure -> error(result.message)
                    }
                    val first = repository.observeMembers(household.id).first().single()
                    val second = when (
                        val result = repository.addMember(household.id, "Sam")
                    ) {
                        is Result.Success -> result.value
                        is Result.Failure -> error(result.message)
                    }
                    val expense = Expense(
                        id = "expense-1",
                        householdId = household.id,
                        title = "Groceries",
                        amountMinor = 100L,
                        currencyCode = CurrencyCode.USD,
                        paidByMemberId = first.id,
                        splitMemberIds = listOf(first.id, second.id),
                        dateEpochMillis = 0L,
                        createdAt = 0L,
                        updatedAt = 0L,
                    )
                    assertTrue(repository.addExpense(expense) is Result.Success<*>)

                    // Room emission must recalculate balances without a manual refresh.
                    val editedExpense = expense.copy(
                        amountMinor = 120L,
                        splitAmountsMinor = listOf(60L, 60L),
                        updatedAt = 1L,
                    )
                    assertTrue(repository.updateExpense(editedExpense) is Result.Success<*>)
                    val editedBalances = repository.observeBalances(household.id).first()
                        .associateBy { it.memberId }
                    assertEquals(60L, editedBalances.getValue(first.id).balanceMinor)
                    assertEquals(-60L, editedBalances.getValue(second.id).balanceMinor)
                    assertTrue(repository.updateExpense(expense.copy(updatedAt = 2L)) is Result.Success<*>)
                    val restoredBalances = repository.observeBalances(household.id).first()
                        .associateBy { it.memberId }
                    assertEquals(50L, restoredBalances.getValue(first.id).balanceMinor)
                    assertEquals(-50L, restoredBalances.getValue(second.id).balanceMinor)

                    val blocked = repository.removeMember(second.id)
                    assertTrue(blocked is Result.Failure)
                    assertTrue((blocked as Result.Failure).cause is MemberBalanceNotZeroException)
                    assertEquals(2, repository.observeAllMembers(household.id).first().size)

                    val settlement = Settlement(
                        id = "settlement-1",
                        householdId = household.id,
                        fromMemberId = second.id,
                        toMemberId = first.id,
                        amountMinor = 50L,
                        currencyCode = CurrencyCode.USD,
                        createdAt = 0L,
                        updatedAt = 0L,
                    )
                    assertTrue(repository.addSettlement(settlement) is Result.Success<*>)
                    assertTrue(repository.removeMember(second.id) is Result.Success<*>)
                    assertEquals(1, repository.observeAllMembers(household.id).first().size)

                    val reversed = repository.reverseSettlement(
                        "settlement-1",
                        "Entered in error",
                    )
                    assertTrue(reversed is Result.Success<*>)
                    val history = repository.observeSettlements(household.id).first()
                    assertEquals(1, history.size)
                    assertTrue(history.single().isReversed)
                    assertEquals("Entered in error", history.single().reversalReason)
                    val balancesAfterReversal = repository.observeBalances(household.id).first()
                    assertEquals(50L, balancesAfterReversal.first { it.memberId == first.id }.balanceMinor)
                    assertEquals(-50L, balancesAfterReversal.first { it.memberId == second.id }.balanceMinor)
                    assertEquals(0L, balancesAfterReversal.sumOf { it.balanceMinor })
                } finally {
                    database.close()
                }
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    private fun newDatabase(context: Context, name: String): HearthDatabase =
        Room.databaseBuilder(context, HearthDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
}
