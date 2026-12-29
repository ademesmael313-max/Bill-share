package com.hearth.domain.model

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test
    fun `plus and minus keep currency`() {
        val a = Money(100L, CurrencyCode.USD)
        val b = Money(50L, CurrencyCode.USD)
        assertEquals(Money(150L, CurrencyCode.USD), a + b)
        assertEquals(Money(50L, CurrencyCode.USD), a - b)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `plus rejects currency mismatch`() {
        Money(100L, CurrencyCode.USD) + Money(50L, CurrencyCode.EUR)
    }

    @Test
    fun `abs and unary minus`() {
        assertEquals(Money(50L), Money(-50L).abs())
        assertEquals(Money(-50L), -Money(50L))
    }

    @Test
    fun `zero factory`() {
        assertTrue(Money.zero(CurrencyCode.ETB).isZero)
        assertEquals(CurrencyCode.ETB, Money.zero(CurrencyCode.ETB).currency)
    }

    @Test
    fun `formats USD with two fraction digits`() {
        val formatted = Money(1234L, CurrencyCode.USD).format(Locale.US)
        assertEquals("\$12.34", formatted)
    }

    @Test
    fun `formats JPY with zero fraction digits`() {
        val formatted = Money(1234L, CurrencyCode.JPY).format(Locale.US)
        assertEquals("¥1,234", formatted)
    }

    @Test
    fun `formats negative amounts`() {
        val formatted = Money(-500L, CurrencyCode.USD).format(Locale.US)
        assertEquals("-\$5.00", formatted)
    }
}
