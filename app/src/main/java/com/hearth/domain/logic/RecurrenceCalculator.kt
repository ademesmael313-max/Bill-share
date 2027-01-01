package com.hearth.domain.logic

import com.hearth.domain.model.RecurrenceFrequency
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Pure date arithmetic for weekly, monthly and custom recurring bills. */
object RecurrenceCalculator {

    private const val MillisPerDay = 86_400_000L

    fun nextOccurrence(
        startDate: LocalDate,
        previousOccurrence: LocalDate,
        frequency: RecurrenceFrequency,
        customIntervalDays: Int? = null,
    ): LocalDate = when (frequency) {
        RecurrenceFrequency.WEEKLY -> previousOccurrence.plusWeeks(1L)
        RecurrenceFrequency.MONTHLY -> {
            val nextMonth = previousOccurrence.plusMonths(1L)
            nextMonth.withDayOfMonth(
                minOf(startDate.dayOfMonth, nextMonth.lengthOfMonth()),
            )
        }
        RecurrenceFrequency.CUSTOM -> {
            require(customIntervalDays != null && customIntervalDays > 0) {
                "Custom recurrence requires a positive interval"
            }
            previousOccurrence.plusDays(customIntervalDays.toLong())
        }
    }

    fun nextOccurrence(
        startDateEpochMillis: Long,
        previousOccurrenceEpochMillis: Long,
        frequency: RecurrenceFrequency,
        customIntervalDays: Int? = null,
    ): Long {
        val next = nextOccurrence(
            startDate = fromEpochMillis(startDateEpochMillis),
            previousOccurrence = fromEpochMillis(previousOccurrenceEpochMillis),
            frequency = frequency,
            customIntervalDays = customIntervalDays,
        )
        return toEpochMillis(next)
    }

    /** All occurrences from [startDate] through [untilDate], inclusive. */
    fun occurrencesThrough(
        startDate: LocalDate,
        untilDate: LocalDate,
        frequency: RecurrenceFrequency,
        customIntervalDays: Int? = null,
    ): List<LocalDate> {
        if (startDate.isAfter(untilDate)) return emptyList()
        val result = mutableListOf<LocalDate>()
        var current = startDate
        var guard = 0
        while (!current.isAfter(untilDate)) {
            result += current
            val next = nextOccurrence(startDate, current, frequency, customIntervalDays)
            require(next.isAfter(current)) { "Recurrence must advance" }
            current = next
            guard += 1
            require(guard <= 10_000) { "Recurrence generated too many occurrences" }
        }
        return result
    }

    /** Stable key used to prevent duplicate generated expenses after restart. */
    fun recurrenceKey(recurringBillId: String, occurrenceEpochMillis: Long): String =
        "$recurringBillId:${fromEpochMillis(occurrenceEpochMillis).toEpochDay()}"

    fun fromEpochMillis(epochMillis: Long): LocalDate =
        LocalDate.ofEpochDay(Math.floorDiv(epochMillis, MillisPerDay))

    /** The device's calendar date at [epochMillis], including DST and UTC offsets. */
    fun dateInZone(epochMillis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun toEpochMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
