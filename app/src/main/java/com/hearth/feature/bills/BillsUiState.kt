package com.hearth.feature.bills

import com.hearth.domain.logic.ExpenseInput
import com.hearth.domain.logic.SplitCalculator
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.ExpenseCategory
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.RecurrenceFrequency
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.SplitEvaluation
import com.hearth.domain.model.SplitMode
import com.hearth.domain.model.SplitShare

/** Mutable editor values are strings until they are parsed into exact numbers. */
data class ExpenseDraft(
    /** Digits represent minor units; the keypad never passes through Double. */
    val amountDigits: String = "",
    val title: String = "",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val payerId: String = "",
    val participantIds: List<String> = emptyList(),
    val dateEpochMillis: Long = 0L,
    val dateText: String = "",
    val dateValid: Boolean = true,
    val note: String = "",
    val splitMode: SplitMode = SplitMode.EQUAL,
    val exactAmountTexts: List<String> = emptyList(),
    val percentageTexts: List<String> = emptyList(),
    val shareTexts: List<String> = emptyList(),
    val recurrenceEnabled: Boolean = false,
    val recurrenceFrequency: RecurrenceFrequency = RecurrenceFrequency.WEEKLY,
    val customIntervalDays: String = "30",
) {
    fun amountMinor(): Long? {
        if (amountDigits.isEmpty()) return null
        return amountDigits.toLongOrNull()
    }

    fun splitPreview(currencyCode: CurrencyCode): SplitEvaluation {
        val amount = amountMinor() ?: return SplitEvaluation(emptyList(), false)
        val members = participantIds
        return when (splitMode) {
            SplitMode.EQUAL -> SplitCalculator.evaluateEqual(amount, members)
            SplitMode.EXACT_AMOUNTS -> SplitCalculator.evaluateExact(
                amount,
                members,
                exactAmountTexts.map { ExpenseInput.parseMinorUnits(it, currencyCode.minorUnits) },
            )
            SplitMode.PERCENTAGES -> SplitCalculator.evaluatePercentages(
                amount,
                members,
                percentageTexts.map { ExpenseInput.parseDecimal(it) },
            )
            SplitMode.SHARES -> SplitCalculator.evaluateShares(
                amount,
                members,
                shareTexts.map { ExpenseInput.parseDecimal(it) },
            )
        }
    }

    fun isSaveable(currencyCode: CurrencyCode): Boolean {
        val amount = amountMinor() ?: return false
        if (amount <= 0L || title.isBlank() || participantIds.isEmpty()) return false
        if (!dateValid || dateText.isBlank()) return false
        if (payerId.isBlank()) return false
        if (recurrenceEnabled && recurrenceFrequency == RecurrenceFrequency.CUSTOM) {
            val interval = customIntervalDays.toIntOrNull()
            if (interval == null || interval <= 0) return false
        }
        val preview = splitPreview(currencyCode)
        return preview.isValid && preview.shares.size == participantIds.size
    }
}

data class BillsUiState(
    val isLoading: Boolean = true,
    val household: Household? = null,
    val members: List<Member> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val recurringBills: List<RecurringBill> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val selectedExpenseId: String? = null,
    val editorOpen: Boolean = false,
    val editingExpenseId: String? = null,
    /** Non-null when the shared editor is editing a recurring template. */
    val editingRecurringBillId: String? = null,
    val draft: ExpenseDraft = ExpenseDraft(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val undoExpenseId: String? = null,
    val snackbarMessage: String? = null,
) {
    val selectedExpense: Expense?
        get() = expenses.firstOrNull { it.id == selectedExpenseId }

    val filteredExpenses: List<Expense>
        get() = expenses.filter { expense ->
            val matchesCategory = selectedCategory == null ||
                ExpenseCategory.fromCode(expense.category) == selectedCategory
            val query = searchQuery.trim()
            val matchesSearch = query.isEmpty() || expense.title.contains(query, ignoreCase = true) ||
                expense.note?.contains(query, ignoreCase = true) == true
            matchesCategory && matchesSearch
        }.sortedByDescending { it.dateEpochMillis }

    fun previewShares(currencyCode: CurrencyCode): List<SplitShare> =
        draft.splitPreview(currencyCode).shares
}
