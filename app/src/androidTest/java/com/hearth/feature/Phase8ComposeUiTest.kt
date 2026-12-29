package com.hearth.feature

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.hearth.core.design.theme.HearthTheme
import com.hearth.feature.balances.BalancesUiState
import com.hearth.feature.balances.PaymentDraft
import com.hearth.feature.balances.PaymentEditorDialog
import com.hearth.feature.bills.BillsUiState
import com.hearth.feature.bills.ExpenseDraft
import com.hearth.feature.bills.ExpenseEditorContent
import com.hearth.feature.chores.ChoreTab
import com.hearth.feature.chores.ChoresContent
import com.hearth.feature.chores.ChoresUiState
import com.hearth.domain.model.Chore
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** UI regression coverage for the three primary Phase 8 user journeys. */
class Phase8ComposeUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun addExpenseFormCanSaveAValidExpense() {
        var saved = false
        val state = BillsUiState(
            isLoading = false,
            household = household,
            members = members,
            editorOpen = true,
            draft = ExpenseDraft(
                amountDigits = "1000",
                title = "Groceries",
                payerId = members[0].id,
                participantIds = members.map { it.id },
                dateText = "2026-12-29",
                dateValid = true,
            ),
        )
        composeRule.setContent {
            HearthTheme {
                ExpenseEditorContent(
                    uiState = state,
                    onAmountDigit = {},
                    onAmountBackspace = {},
                    onAmountClear = {},
                    onTitleChange = {},
                    onCategoryChange = {},
                    onPayerChange = {},
                    onDateChange = {},
                    onNoteChange = {},
                    onParticipantToggle = {},
                    onSplitModeChange = {},
                    onExactAmountChange = { _, _ -> },
                    onPercentageChange = { _, _ -> },
                    onShareChange = { _, _ -> },
                    onRecurrenceEnabledChange = {},
                    onRecurrenceFrequencyChange = {},
                    onCustomIntervalChange = {},
                    onSave = { saved = true },
                )
            }
        }

        composeRule.onNodeWithText("Save").assertIsEnabled().performClick()
        assertTrue(saved)
    }

    @Test
    fun settleUpDialogOffersFullAmountAndRecordAction() {
        var fullAmountRequested = false
        var paymentRecorded = false
        val state = BalancesUiState(
            isLoading = false,
            household = household,
            members = members,
            paymentEditorOpen = true,
            paymentDraft = PaymentDraft(
                fromMemberId = members[1].id,
                toMemberId = members[0].id,
                amountText = "5.00",
                dateText = "2026-12-29",
                dateValid = true,
            ),
        )
        composeRule.setContent {
            HearthTheme {
                PaymentEditorDialog(
                    state = state,
                    onDismiss = {},
                    onFromChange = {},
                    onToChange = {},
                    onAmountChange = {},
                    onDateChange = {},
                    onNoteChange = {},
                    onMethodChange = {},
                    onUseFullAmount = { fullAmountRequested = true },
                    onSave = { paymentRecorded = true },
                )
            }
        }

        composeRule.onNodeWithText("Use full amount").performClick()
        composeRule.onNodeWithText("Record payment").performClick()
        assertTrue(fullAmountRequested)
        assertTrue(paymentRecorded)
    }

    @Test
    fun completeChoreActionInvokesDoneCallback() {
        var completedChore: String? = null
        val chore = Chore(
            id = "chore-1",
            householdId = household.id,
            title = "Clean kitchen",
            frequencyDays = 7,
            assignedMemberId = members[0].id,
            rotationOrder = members.map { it.id },
            nextDueAt = 1_767_225_600_000L,
            createdAt = 1L,
            updatedAt = 1L,
        )
        composeRule.setContent {
            HearthTheme {
                ChoresContent(
                    uiState = ChoresUiState(
                        isLoading = false,
                        household = household,
                        members = members,
                        chores = listOf(chore),
                    ),
                    selectedDate = 1_767_225_600_000L,
                    selectedTab = ChoreTab.TODAY,
                    createOpen = false,
                    awayOpen = false,
                    onSelectedDateChange = {},
                    onTabSelected = {},
                    onCreateDismiss = {},
                    onCreate = { _, _, _, _, _, _ -> },
                    onAwayDismiss = {},
                    onAwaySave = { _, _, _ -> },
                    onDone = { choreId, _ -> completedChore = choreId },
                    onSkip = { _, _ -> },
                    onSwap = { _, _, _ -> },
                    onDeleteAway = {},
                    onAddChore = {},
                    onAddAway = {},
                )
            }
        }

        composeRule.onNodeWithText("Done").performClick()
        // The card and the confirmation dialog both contain a Done label.
        composeRule.onAllNodesWithText("Done")[1].performClick()
        assertTrue(completedChore == chore.id)
    }

    private val household = Household(
        id = "household-1",
        name = "Maple Street",
        currencyCode = CurrencyCode.USD,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private val members = listOf(
        Member(
            id = "member-1",
            householdId = household.id,
            name = "Alex",
            createdAt = 1L,
            updatedAt = 1L,
        ),
        Member(
            id = "member-2",
            householdId = household.id,
            name = "Sam",
            createdAt = 2L,
            updatedAt = 2L,
        ),
    )
}
