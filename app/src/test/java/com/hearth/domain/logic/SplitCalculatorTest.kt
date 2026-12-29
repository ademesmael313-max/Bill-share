package com.hearth.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitCalculatorTest {

    @Test
    fun `splits evenly when divisible`() {
        val result = SplitCalculator.split(100L, listOf("a", "b"))
        assertEquals(mapOf("a" to 50L, "b" to 50L), result)
    }

    @Test
    fun `distributes remainder one unit at a time to first members`() {
        val result = SplitCalculator.split(100L, listOf("a", "b", "c"))
        assertEquals(34L, result["a"])
        assertEquals(33L, result["b"])
        assertEquals(33L, result["c"])
        assertEquals(100L, result.values.sum())
    }

    @Test
    fun `shares always sum exactly to total`() {
        val members = listOf("a", "b", "c", "d")
        for (amount in listOf(0L, 1L, 7L, 99L, 100L, 101L, 10_001L)) {
            val result = SplitCalculator.split(amount, members)
            assertEquals(amount, result.values.sum())
        }
    }

    @Test
    fun `returns empty map for empty members`() {
        assertTrue(SplitCalculator.split(100L, emptyList()).isEmpty())
    }

    @Test
    fun `single member gets full amount`() {
        assertEquals(mapOf("a" to 42L), SplitCalculator.split(42L, listOf("a")))
    }

    @Test
    fun `zero amount splits to zero shares`() {
        val result = SplitCalculator.split(0L, listOf("a", "b"))
        assertEquals(mapOf("a" to 0L, "b" to 0L), result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throws for negative amount`() {
        SplitCalculator.split(-1L, listOf("a"))
    }

    @Test
    fun `duplicate member ids are deduplicated`() {
        val result = SplitCalculator.split(100L, listOf("a", "a", "b"))
        assertEquals(mapOf("a" to 50L, "b" to 50L), result)
    }
}
