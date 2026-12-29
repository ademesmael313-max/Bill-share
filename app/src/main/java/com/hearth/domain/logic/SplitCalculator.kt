package com.hearth.domain.logic

import com.hearth.domain.model.SplitEvaluation
import com.hearth.domain.model.SplitShare
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Exact minor-unit splitting. All proportional modes floor each raw share and
 * then hand leftover units to members in their original, stable order.
 */
object SplitCalculator {

    private val OneHundred = BigDecimal.valueOf(100L)

    /** Backward-compatible equal split returning a map. */
    fun split(amountMinor: Long, memberIds: List<String>): Map<String, Long> {
        require(amountMinor >= 0L) { "Amount must be >= 0, was $amountMinor" }
        if (memberIds.isEmpty()) return emptyMap()
        return splitEqual(amountMinor, memberIds).associate { it.memberId to it.amountMinor }
    }

    fun splitEqual(amountMinor: Long, memberIds: List<String>): List<SplitShare> {
        require(amountMinor >= 0L) { "Amount must be >= 0, was $amountMinor" }
        if (memberIds.isEmpty()) return emptyList()
        val result = evaluateEqual(amountMinor, memberIds)
        require(result.isValid) { "Equal split requires a non-negative amount and at least one member" }
        return result.shares
    }

    fun evaluateEqual(amountMinor: Long, memberIds: List<String>): SplitEvaluation {
        if (amountMinor < 0L || memberIds.isEmpty()) return SplitEvaluation(emptyList(), false)
        val members = memberIds.distinct()
        val base = amountMinor / members.size
        val remainder = (amountMinor % members.size).toInt()
        return SplitEvaluation(
            shares = members.mapIndexed { index, memberId ->
                SplitShare(memberId, base + if (index < remainder) 1L else 0L)
            },
            isValid = true,
        )
    }

    fun splitExact(
        amountMinor: Long,
        memberIds: List<String>,
        amountsMinor: List<Long>,
    ): List<SplitShare> {
        val result = evaluateExact(amountMinor, memberIds, amountsMinor)
        require(result.isValid) { "Exact amounts must be non-negative and add up to the total" }
        return result.shares
    }

    /** Exact amounts are not rounded; invalid previews remain visible to the form. */
    fun evaluateExact(
        amountMinor: Long,
        memberIds: List<String>,
        amountsMinor: List<Long?>,
    ): SplitEvaluation {
        val members = memberIds.distinct()
        if (amountMinor < 0L || members.isEmpty() || amountsMinor.size != members.size) {
            return SplitEvaluation(emptyList(), false)
        }
        val shares = members.mapIndexed { index, memberId ->
            SplitShare(memberId, amountsMinor[index] ?: 0L)
        }
        val total = shares.fold(BigDecimal.ZERO) { sum, share ->
            sum.add(BigDecimal.valueOf(share.amountMinor))
        }
        val valid = amountsMinor.all { it != null && it >= 0L } &&
            total.compareTo(BigDecimal.valueOf(amountMinor)) == 0
        return SplitEvaluation(shares, valid)
    }

    fun splitPercentages(
        amountMinor: Long,
        memberIds: List<String>,
        percentages: List<BigDecimal>,
    ): List<SplitShare> {
        val result = evaluatePercentages(amountMinor, memberIds, percentages)
        require(result.isValid) { "Percentages must be non-negative and total 100" }
        return result.shares
    }

    /** Percentages are normalized for a live preview, but only 100% is saveable. */
    fun evaluatePercentages(
        amountMinor: Long,
        memberIds: List<String>,
        percentages: List<BigDecimal?>,
    ): SplitEvaluation {
        val members = memberIds.distinct()
        if (amountMinor < 0L || members.isEmpty() || percentages.size != members.size ||
            percentages.any { it == null || it.signum() < 0 }
        ) {
            return SplitEvaluation(emptyList(), false)
        }
        val weights = percentages.map { requireNotNull(it) }
        val totalWeight = weights.fold(BigDecimal.ZERO) { sum, value -> sum.add(value) }
        val shares = if (totalWeight.signum() > 0) {
            allocateProportional(amountMinor, members, weights, totalWeight)
        } else {
            members.map { SplitShare(it, 0L) }
        }
        return SplitEvaluation(
            shares = shares,
            isValid = totalWeight.compareTo(OneHundred) == 0 && sharesSum(shares) == amountMinor,
        )
    }

    fun splitShares(
        amountMinor: Long,
        memberIds: List<String>,
        shares: List<BigDecimal>,
    ): List<SplitShare> {
        val result = evaluateShares(amountMinor, memberIds, shares)
        require(result.isValid) { "Shares must be non-negative with at least one positive value" }
        return result.shares
    }

    /** Share weights are normalized for both preview and final allocation. */
    fun evaluateShares(
        amountMinor: Long,
        memberIds: List<String>,
        shares: List<BigDecimal?>,
    ): SplitEvaluation {
        val members = memberIds.distinct()
        if (amountMinor < 0L || members.isEmpty() || shares.size != members.size ||
            shares.any { it == null || it.signum() < 0 }
        ) {
            return SplitEvaluation(emptyList(), false)
        }
        val weights = shares.map { requireNotNull(it) }
        val totalWeight = weights.fold(BigDecimal.ZERO) { sum, value -> sum.add(value) }
        if (totalWeight.signum() <= 0) {
            return SplitEvaluation(members.map { SplitShare(it, 0L) }, false)
        }
        val allocated = allocateProportional(amountMinor, members, weights, totalWeight)
        return SplitEvaluation(allocated, sharesSum(allocated) == amountMinor)
    }

    private fun allocateProportional(
        amountMinor: Long,
        memberIds: List<String>,
        weights: List<BigDecimal>,
        totalWeight: BigDecimal,
    ): List<SplitShare> {
        require(memberIds.isNotEmpty() && weights.size == memberIds.size)
        require(totalWeight.signum() > 0)
        val amount = BigDecimal.valueOf(amountMinor)
        val baseAmounts = weights.map { weight ->
            amount.multiply(weight)
                .divide(totalWeight, 0, RoundingMode.FLOOR)
                .longValueExact()
        }
        val allocated = baseAmounts.fold(BigDecimal.ZERO) { sum, value ->
            sum.add(BigDecimal.valueOf(value))
        }
        var remainder = amount.subtract(allocated).toBigInteger().longValueExact()
        val result = baseAmounts.toMutableList()
        var index = 0
        while (remainder > 0L) {
            val target = index % result.size
            result[target] = result[target] + 1L
            remainder -= 1L
            index += 1
        }
        return memberIds.mapIndexed { index, memberId ->
            SplitShare(memberId, result[index])
        }
    }

    private fun sharesSum(shares: List<SplitShare>): Long =
        shares.fold(BigDecimal.ZERO) { sum, share ->
            sum.add(BigDecimal.valueOf(share.amountMinor))
        }.longValueExact()
}
