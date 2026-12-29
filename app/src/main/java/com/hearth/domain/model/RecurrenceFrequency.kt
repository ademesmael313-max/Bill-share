package com.hearth.domain.model

/** Supported recurrence schedules for a recurring bill. */
enum class RecurrenceFrequency {
    WEEKLY,
    MONTHLY,
    CUSTOM;

    companion object {
        fun fromCode(code: String?): RecurrenceFrequency =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: WEEKLY
    }
}
