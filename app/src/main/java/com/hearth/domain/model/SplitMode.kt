package com.hearth.domain.model

import kotlinx.serialization.Serializable

/** How the expense total is divided between household members. */
@Serializable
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
