package com.hearth.core.design.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hearth.R
import com.hearth.core.design.theme.OweRed
import com.hearth.core.design.theme.OweRedContainer
import com.hearth.core.design.theme.OweRedContainerDark
import com.hearth.core.design.theme.OweRedDark
import com.hearth.core.design.theme.OwedGreen
import com.hearth.core.design.theme.OwedGreenContainer
import com.hearth.core.design.theme.OwedGreenContainerDark
import com.hearth.core.design.theme.OwedGreenDark
import com.hearth.domain.model.Balance
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Money
import com.hearth.domain.model.format

/**
 * BalanceChip: compact balance pill.
 * - Sage (green) = you are owed (positive balance).
 * - Amber-red = you owe (negative balance).
 * - Neutral = settled (zero).
 */
@Composable
fun BalanceChip(
    balance: Balance,
    modifier: Modifier = Modifier,
) {
    BalanceChip(
        amountMinor = balance.balanceMinor,
        currencyCode = balance.currencyCode,
        modifier = modifier,
    )
}

/**
 * BalanceChip from a raw minor-unit amount.
 * Positive = owed, negative = owes, zero = settled.
 */
@Composable
fun BalanceChip(
    amountMinor: Long,
    currencyCode: CurrencyCode,
    modifier: Modifier = Modifier,
) {
    val background = MaterialTheme.colorScheme.background
    val luminance = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
    val dark = luminance < 0.5f
    val (containerColor, contentColor) = when {
        amountMinor > 0L -> {
            if (dark) OwedGreenContainerDark to OwedGreenDark
            else OwedGreenContainer to OwedGreen
        }
        amountMinor < 0L -> {
            if (dark) OweRedContainerDark to OweRedDark
            else OweRedContainer to OweRed
        }
        else -> {
            MaterialTheme.colorScheme.surfaceVariant to
                MaterialTheme.colorScheme.onSurfaceVariant
        }
    }
    val label = when {
        amountMinor > 0L -> stringResource(R.string.home_owed)
        amountMinor < 0L -> stringResource(R.string.home_owes)
        else -> stringResource(R.string.home_settled)
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = "${Money(amountMinor, currencyCode).absoluteOrNull()?.format()
                ?: "Amount out of range"} $label",
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
