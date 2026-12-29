package com.hearth.domain.model

import java.math.BigInteger

/**
 * Checked arithmetic for values stored in [Money.amountMinor].
 *
 * The public model uses [Long], so an operation that cannot be represented
 * must fail explicitly instead of wrapping and producing plausible but wrong
 * balances. BigInteger is used only for intermediate validation, never for
 * floating-point money.
 */
object MoneyMath {
    fun add(first: Long, second: Long): Long = Math.addExact(first, second)

    fun subtract(first: Long, second: Long): Long = Math.subtractExact(first, second)

    fun negate(value: Long): Long = Math.negateExact(value)

    fun abs(value: Long): Long {
        if (value == Long.MIN_VALUE) throw ArithmeticException("Absolute value exceeds Long")
        return if (value < 0L) -value else value
    }

    fun sum(values: Iterable<Long>): Long =
        values.fold(BigInteger.ZERO) { total, value -> total.add(BigInteger.valueOf(value)) }
            .longValueExact()

    fun balance(
        paid: Long,
        owedShare: Long,
        paymentsMade: Long,
        paymentsReceived: Long,
    ): Long = BigInteger.valueOf(paid)
        .subtract(BigInteger.valueOf(owedShare))
        .add(BigInteger.valueOf(paymentsMade))
        .subtract(BigInteger.valueOf(paymentsReceived))
        .longValueExact()

    fun exact(value: BigInteger): Long = value.longValueExact()

    /** Returns null when a payment cannot be represented by the Long model. */
    fun minAbsoluteOrNull(first: Long, second: Long): Long? {
        val value = minOf(BigInteger.valueOf(first).abs(), BigInteger.valueOf(second).abs())
        return runCatching { value.longValueExact() }.getOrNull()
    }
}
