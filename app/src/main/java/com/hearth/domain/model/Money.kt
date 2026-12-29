package com.hearth.domain.model

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Money in minor units. Never use Float or Double for money.
 *
 * @param amountMinor amount in minor units (e.g. cents for USD).
 * @param currency the currency this amount is denominated in.
 */
@JvmInline
value class Money(
    val amountMinor: Long,
    val currency: CurrencyCode = CurrencyCode.USD,
) {
    operator fun plus(other: Money): Money {
        require(other.currency == currency) { "Currency mismatch: ${other.currency} vs $currency" }
        return Money(amountMinor + other.amountMinor, currency)
    }

    operator fun minus(other: Money): Money {
        require(other.currency == currency) { "Currency mismatch: ${other.currency} vs $currency" }
        return Money(amountMinor - other.amountMinor, currency)
    }

    operator fun unaryMinus(): Money = Money(-amountMinor, currency)

    fun abs(): Money = Money(kotlin.math.abs(amountMinor), currency)

    val isZero: Boolean get() = amountMinor == 0L
    val isPositive: Boolean get() = amountMinor > 0L
    val isNegative: Boolean get() = amountMinor < 0L

    companion object {
        fun zero(currency: CurrencyCode = CurrencyCode.USD): Money = Money(0L, currency)
    }
}

/**
 * Formats this money for display using the device locale.
 * Pure JVM (no Android imports) so it is unit-testable.
 *
 * Uses [BigDecimal] for the minor-to-major conversion so money never
 * passes through Float/Double, even for display.
 */
fun Money.format(locale: Locale = Locale.getDefault()): String {
    val format = NumberFormat.getCurrencyInstance(locale)
    format.currency = Currency.getInstance(currency.code)
    format.maximumFractionDigits = currency.minorUnits
    format.minimumFractionDigits = currency.minorUnits
    val major = BigDecimal(amountMinor).movePointLeft(currency.minorUnits)
    return format.format(major)
}
