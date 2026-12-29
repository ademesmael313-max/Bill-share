package com.hearth.domain.model

import kotlinx.serialization.Serializable

/** The kind of household sharing bills and chores. */
@Serializable
enum class HouseholdType {
    ROOMMATES,
    FAMILY;

    companion object {
        /** Unknown values from older or imported databases safely default to roommates. */
        fun fromCode(code: String): HouseholdType =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: ROOMMATES
    }
}
