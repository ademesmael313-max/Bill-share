package com.hearth.domain.logic

import com.hearth.domain.model.RecurrenceFrequency
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecurrenceCalculatorTest {

    @Test
    fun `monthly bill anchored on thirty first uses shorter month last day`() {
        val start = LocalDate.of(2024, 1, 31)
        val february = RecurrenceCalculator.nextOccurrence(
            start,
            start,
            RecurrenceFrequency.MONTHLY,
        )
        assertEquals(LocalDate.of(2024, 2, 29), february)
        val march = RecurrenceCalculator.nextOccurrence(
            start,
            february,
            RecurrenceFrequency.MONTHLY,
        )
        assertEquals(LocalDate.of(2024, 3, 31), march)
        val april = RecurrenceCalculator.nextOccurrence(
            start,
            march,
            RecurrenceFrequency.MONTHLY,
        )
        assertEquals(LocalDate.of(2024, 4, 30), april)
    }

    @Test
    fun `monthly recurrence remains anchored after non leap February`() {
        val start = LocalDate.of(2023, 1, 31)
        val february = RecurrenceCalculator.nextOccurrence(
            start,
            start,
            RecurrenceFrequency.MONTHLY,
        )
        assertEquals(LocalDate.of(2023, 2, 28), february)
        assertEquals(
            LocalDate.of(2023, 3, 31),
            RecurrenceCalculator.nextOccurrence(
                start,
                february,
                RecurrenceFrequency.MONTHLY,
            ),
        )
    }

    @Test
    fun `weekly and custom intervals advance from previous occurrence`() {
        val start = LocalDate.of(2026, 1, 1)
        assertEquals(
            LocalDate.of(2026, 1, 8),
            RecurrenceCalculator.nextOccurrence(start, start, RecurrenceFrequency.WEEKLY),
        )
        assertEquals(
            LocalDate.of(2026, 1, 11),
            RecurrenceCalculator.nextOccurrence(
                start,
                start,
                RecurrenceFrequency.CUSTOM,
                customIntervalDays = 10,
            ),
        )
    }

    @Test
    fun `occurrences are inclusive and finite`() {
        val start = LocalDate.of(2026, 1, 31)
        val result = RecurrenceCalculator.occurrencesThrough(
            start,
            LocalDate.of(2026, 4, 30),
            RecurrenceFrequency.MONTHLY,
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31),
                LocalDate.of(2026, 4, 30),
            ),
            result,
        )
    }

    @Test
    fun `recurrence keys are stable for the same template and date`() {
        val date = LocalDate.of(2026, 2, 28)
        val millis = RecurrenceCalculator.toEpochMillis(date)
        assertEquals(
            RecurrenceCalculator.recurrenceKey("rent", millis),
            RecurrenceCalculator.recurrenceKey("rent", RecurrenceCalculator.toEpochMillis(date)),
        )
    }
}
