package com.hearth.domain.model

/** One member's allocated share in minor currency units. */
data class SplitShare(
    val memberId: String,
    val amountMinor: Long,
)

/** A live split preview. Invalid previews can still contain provisional shares. */
data class SplitEvaluation(
    val shares: List<SplitShare>,
    val isValid: Boolean,
)
