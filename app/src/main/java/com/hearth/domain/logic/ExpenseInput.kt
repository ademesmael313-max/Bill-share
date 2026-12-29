package com.hearth.domain.logic

import java.math.BigDecimal

/** Strict, locale-independent parsing for editor values. Money never uses Double. */
object ExpenseInput {

    private val DecimalPattern = Regex("(?:\\d+(?:[.,]\\d*)?|[.,]\\d+)")

    fun parseMinorUnits(text: String, minorUnits: Int): Long? {
        require(minorUnits >= 0)
        val value = parseDecimal(text) ?: return null
        if (value.signum() < 0) return null
        val scaled = value.movePointRight(minorUnits)
        if (scaled.stripTrailingZeros().scale() > 0) return null
        return try {
            scaled.longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun parseDecimal(text: String): BigDecimal? {
        val cleaned = text.trim().removeSuffix("%").trim().replace(" ", "")
        if (!DecimalPattern.matches(cleaned)) return null
        return try {
            val value = BigDecimal(cleaned.replace(',', '.'))
            if (value.signum() < 0) null else value
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun formatMinorUnits(amountMinor: Long, minorUnits: Int): String =
        BigDecimal.valueOf(amountMinor).movePointLeft(minorUnits).toPlainString()
}
