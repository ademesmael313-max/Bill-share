package com.hearth.domain.logic

/**
 * Equal-split logic. Pure Kotlin, no Android imports.
 *
 * Splits [amountMinor] equally across [memberIds]. Any remainder from
 * integer division is distributed one minor unit at a time to the first
 * members in list order, so shares always sum exactly to the total.
 */
object SplitCalculator {

    /**
     * @return map of memberId -> share in minor units. Empty if [memberIds] is empty.
     * @throws IllegalArgumentException if [amountMinor] is negative.
     */
    fun split(amountMinor: Long, memberIds: List<String>): Map<String, Long> {
        require(amountMinor >= 0L) { "Amount must be >= 0, was $amountMinor" }
        if (memberIds.isEmpty()) return emptyMap()
        val distinct = memberIds.distinct()
        val base = amountMinor / distinct.size
        val remainder = (amountMinor % distinct.size).toInt()
        return distinct.mapIndexed { index, id ->
            id to (base + if (index < remainder) 1L else 0L)
        }.toMap()
    }
}
