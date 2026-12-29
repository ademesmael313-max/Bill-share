package com.hearth.domain.model

import kotlinx.serialization.Serializable

/** Methods available when recording a settle-up payment. */
@Serializable
enum class SettlementMethod(val code: String) {
    CASH("cash"),
    BANK_TRANSFER("bank_transfer"),
    MOBILE_MONEY("mobile_money"),
    OTHER("other");

    companion object {
        fun fromCode(code: String?): SettlementMethod =
            entries.firstOrNull {
                it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true)
            } ?: OTHER
    }
}
