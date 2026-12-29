package com.hearth.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class SplitCalculatorTest {

    private val members = listOf("a", "b", "c")

    @Test
    fun `splits evenly when divisible`() {
        val result = SplitCalculator.split(100L, listOf("a", "b"))
        assertEquals(mapOf("a" to 50L, "b" to 50L), result)
    }

    @Test
    fun `distributes remainder one unit at a time to first members`() {
        val result = SplitCalculator.split(100L, members)
        assertEquals(mapOf("a" to 34L, "b" to 33L, "c" to 33L), result)
        assertEquals(100L, result.values.sum())
    }

    @Test
    fun `hundred dollars split three ways uses minor units exactly`() {
        val result = SplitCalculator.splitEqual(10_000L, members)
        assertEquals(listOf(3334L, 3333L, 3333L), result.map { it.amountMinor })
        assertEquals(10_000L, result.sumOf { it.amountMinor })
    }

    @Test
    fun `shares always sum exactly to total`() {
        val fourMembers = listOf("a", "b", "c", "d")
        for (amount in listOf(0L, 1L, 7L, 99L, 100L, 101L, 10_001L)) {
            val result = SplitCalculator.split(amount, fourMembers)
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

    @Test
    fun `exact amounts preserve every minor unit`() {
        val result = SplitCalculator.splitExact(
            amountMinor = 10_000L,
            memberIds = members,
            amountsMinor = listOf(5_000L, 2_500L, 2_500L),
        )
        assertEquals(listOf(5_000L, 2_500L, 2_500L), result.map { it.amountMinor })
    }

    @Test
    fun `exact amounts reject a mismatch`() {
        val result = SplitCalculator.evaluateExact(
            10_000L,
            members,
            listOf(5_000L, 2_500L, 2_499L),
        )
        assertFalse(result.isValid)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `exact amounts reject negative input`() {
        SplitCalculator.splitExact(100L, listOf("a", "b"), listOf(-1L, 101L))
    }

    @Test
    fun `percentages round down then assign leftovers stably`() {
        val result = SplitCalculator.splitPercentages(
            10_000L,
            members,
            listOf(
                BigDecimal("33.333"),
                BigDecimal("33.333"),
                BigDecimal("33.334"),
            ),
        )
        assertEquals(listOf(3334L, 3333L, 3333L), result.map { it.amountMinor })
    }

    @Test
    fun `percentages must total one hundred`() {
        val result = SplitCalculator.evaluatePercentages(
            10_000L,
            members,
            listOf(BigDecimal("20"), BigDecimal("30"), BigDecimal("40")),
        )
        assertFalse(result.isValid)
    }

    @Test
    fun `zero percentages are invalid for a positive total`() {
        val result = SplitCalculator.evaluatePercentages(
            100L,
            members,
            listOf(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO),
        )
        assertFalse(result.isValid)
        assertEquals(listOf(0L, 0L, 0L), result.shares.map { it.amountMinor })
    }

    @Test
    fun `share weights normalize and distribute rounding leftovers`() {
        val result = SplitCalculator.splitShares(
            10_000L,
            members,
            listOf(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE),
        )
        assertEquals(listOf(3334L, 3333L, 3333L), result.map { it.amountMinor })
    }

    @Test
    fun `share weights support different ratios`() {
        val result = SplitCalculator.splitShares(
            100L,
            listOf("a", "b"),
            listOf(BigDecimal("1"), BigDecimal("3")),
        )
        assertEquals(listOf(25L, 75L), result.map { it.amountMinor })
    }

    @Test
    fun `zero shares and invalid input are handled without throwing`() {
        val zero = SplitCalculator.evaluateShares(
            0L,
            members,
            listOf(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE),
        )
        assertTrue(zero.isValid)
        assertEquals(listOf(0L, 0L, 0L), zero.shares.map { it.amountMinor })

        val invalid = SplitCalculator.evaluateShares(
            100L,
            members,
            listOf(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO),
        )
        assertFalse(invalid.isValid)
        assertEquals(listOf(0L, 0L, 0L), invalid.shares.map { it.amountMinor })
    }

    @Test
    fun `negative and mismatched preview inputs are invalid`() {
        assertFalse(SplitCalculator.evaluateEqual(-1L, members).isValid)
        assertFalse(SplitCalculator.evaluatePercentages(
            100L,
            members,
            listOf(BigDecimal.ONE, null, BigDecimal.ONE),
        ).isValid)
        assertFalse(SplitCalculator.evaluateExact(
            100L,
            members,
            listOf(1L, 2L),
        ).isValid)
    }
}
