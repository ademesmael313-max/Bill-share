package com.hearth.domain.model

/** Stable, colorblind-conscious avatar colors stored with each placeholder member. */
object MemberColors {
    val values: List<String> = listOf(
        "#00696D",
        "#5F7355",
        "#B33A2B",
        "#4A6B8A",
        "#7A4A6B",
        "#3E7A6B",
        "#8A6D1B",
        "#6B5D4F",
    )

    /** Assigns a deterministic color by position, wrapping for large households. */
    fun forIndex(index: Int): String = values[(index % values.size + values.size) % values.size]
}
