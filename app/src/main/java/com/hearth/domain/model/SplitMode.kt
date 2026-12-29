package com.hearth.domain.model

/** How the expense total is divided between household members. */
enum class SplitMode {
    EQUAL,
    EXACT_AMOUNTS,
    PERCENTAGES,
    SHARES;

    companion object {
        fun fromCode(code: String?): SplitMode =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: EQUAL
    }
}
