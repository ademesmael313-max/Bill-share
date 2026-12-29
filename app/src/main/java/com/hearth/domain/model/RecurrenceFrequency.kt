package com.hearth.domain.model

import kotlinx.serialization.Serializable

/** Supported recurrence schedules for a recurring bill. */
@Serializable
enum class RecurrenceFrequency {
    WEEKLY,
    MONTHLY,
    CUSTOM;

    companion object {
        fun fromCode(code: String?): RecurrenceFrequency =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: WEEKLY
    }
}
