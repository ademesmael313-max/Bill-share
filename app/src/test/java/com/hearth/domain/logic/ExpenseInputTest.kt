package com.hearth.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ExpenseInputTest {

    @Test
    fun `parses decimal major units into exact minor units`() {
        assertEquals(10_000L, ExpenseInput.parseMinorUnits("100.00", 2))
        assertEquals(1L, ExpenseInput.parseMinorUnits("0.01", 2))
        assertEquals(100L, ExpenseInput.parseMinorUnits("100", 0))
    }

    @Test
    fun `rejects excess precision negative and malformed values`() {
        assertNull(ExpenseInput.parseMinorUnits("0.001", 2))
        assertNull(ExpenseInput.parseMinorUnits("-1.00", 2))
        assertNull(ExpenseInput.parseMinorUnits("not money", 2))
        assertNull(ExpenseInput.parseDecimal("1.2.3"))
    }

    @Test
    fun `parses percentage and share decimals without floating point`() {
        assertEquals(BigDecimal("33.333"), ExpenseInput.parseDecimal("33.333%"))
        assertEquals(BigDecimal("1.5"), ExpenseInput.parseDecimal("1,5"))
    }

    @Test
    fun `formats minor units for exact amount fields`() {
        assertEquals("33.34", ExpenseInput.formatMinorUnits(3334L, 2))
        assertEquals("3334", ExpenseInput.formatMinorUnits(3334L, 0))
    }
}
