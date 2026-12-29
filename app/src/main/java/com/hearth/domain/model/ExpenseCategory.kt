package com.hearth.domain.model

/** Categories offered by the expense editor. */
enum class ExpenseCategory(val code: String) {
    RENT("rent"),
    UTILITIES("utilities"),
    GROCERIES("groceries"),
    INTERNET("internet"),
    OTHER("other");

    companion object {
        fun fromCode(code: String?): ExpenseCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true) }
                ?: OTHER
    }
}
