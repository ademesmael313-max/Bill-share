package com.hearth.domain.model

import kotlinx.serialization.Serializable

/**
 * ISO 4217 currency supported by a household.
 *
 * One currency per household, chosen at creation. Money is always stored
 * as [Money.amountMinor] in minor units (cents, etc.).
 */
@Serializable
enum class CurrencyCode(
    val code: String,
    val symbol: String,
    val minorUnits: Int,
) {
    USD("USD", "$", 2),
    EUR("EUR", "€", 2),
    GBP("GBP", "£", 2),
    ETB("ETB", "Br", 2),
    KES("KES", "KSh", 2),
    NGN("NGN", "₦", 2),
    ZAR("ZAR", "R", 2),
    AED("AED", "د.إ", 2),
    SAR("SAR", "﷼", 2),
    INR("INR", "₹", 2),
    JPY("JPY", "¥", 0);

    companion object {
        fun fromCode(code: String): CurrencyCode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
                ?: throw IllegalArgumentException("Unsupported currency code: $code")

        /** Currencies offered in the creation picker, in display order. */
        val pickerOptions: List<CurrencyCode> = entries.toList()
    }
}
