package com.hearth.domain.logic

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** UTC calendar helpers shared by the chore screen and rotation tests. */
object ChoreCalendar {

    fun startOfDay(epochMillis: Long): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    fun addDays(epochMillis: Long, days: Long): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(startOfDay(epochMillis)), ZoneOffset.UTC)
            .plusDays(days)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    fun localDate(epochMillis: Long): LocalDate =
        LocalDate.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)

    fun isSameDay(firstEpochMillis: Long, secondEpochMillis: Long): Boolean =
        startOfDay(firstEpochMillis) == startOfDay(secondEpochMillis)

    fun isBeforeDay(firstEpochMillis: Long, secondEpochMillis: Long): Boolean =
        startOfDay(firstEpochMillis) < startOfDay(secondEpochMillis)

    fun isToday(dueEpochMillis: Long?, nowEpochMillis: Long): Boolean =
        dueEpochMillis != null && isSameDay(dueEpochMillis, nowEpochMillis)

    fun isOverdueForDate(dueEpochMillis: Long?, nowEpochMillis: Long): Boolean =
        dueEpochMillis != null && isBeforeDay(dueEpochMillis, nowEpochMillis)

    /** Includes [fromEpochMillis] and the following [days] - 1 calendar days. */
    fun isInNextDays(dueEpochMillis: Long?, fromEpochMillis: Long, days: Int): Boolean {
        require(days >= 1) { "days must be >= 1" }
        if (dueEpochMillis == null) return false
        val dueDay = startOfDay(dueEpochMillis)
        val firstDay = startOfDay(fromEpochMillis)
        return dueDay >= firstDay && dueDay <= addDays(firstDay, days - 1L)
    }

    fun nextSevenDays(nowEpochMillis: Long): List<Long> =
        (0L..6L).map { addDays(nowEpochMillis, it) }
}
