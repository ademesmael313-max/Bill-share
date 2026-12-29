package com.hearth.feature.balances

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hearth.R
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.component.AnimatedMoneyText
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.domain.model.Balance
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Member
import kotlin.math.abs

/** A compact signed bar chart; positive balances are creditors, negative debtors. */
@Composable
fun BalanceChart(
    balances: List<Balance>,
    members: List<Member>,
    modifier: Modifier = Modifier,
    selectedMemberId: String? = null,
    onSelectMember: (String) -> Unit = {},
) {
    val currencyCode = balances.firstOrNull()?.currencyCode ?: CurrencyCode.USD
    val maxAbsolute = balances.maxOfOrNull { balance ->
        if (balance.balanceMinor == Long.MIN_VALUE) Long.MAX_VALUE else abs(balance.balanceMinor)
    }?.coerceAtLeast(1L) ?: 1L
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = stringResource(R.string.a11y_balance_chart) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.balances_chart_owes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.balances_chart_owed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        balances.forEach { balance ->
            val member = members.firstOrNull { it.id == balance.memberId }
            BalanceChartRow(
                balance = balance,
                memberName = member?.name ?: balance.memberId,
                maxAbsolute = maxAbsolute,
                currencyCode = currencyCode,
                selected = selectedMemberId == balance.memberId,
                onClick = { onSelectMember(balance.memberId) },
            )
        }
    }
}

@Composable
private fun BalanceChartRow(
    balance: Balance,
    memberName: String,
    maxAbsolute: Long,
    currencyCode: CurrencyCode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = HearthMotion.standardTween(animationsEnabled),
        label = "balanceBarProgress",
    )
    val background = if (selected) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = memberName,
            modifier = Modifier.width(72.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val barColor = if (balance.balanceMinor >= 0L) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.error
        }
        val axisColor = MaterialTheme.colorScheme.outline
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(28.dp),
        ) {
            val centerX = size.width / 2f
            val barHeight = size.height * 0.48f
            val top = (size.height - barHeight) / 2f
            val magnitude = if (balance.balanceMinor == Long.MIN_VALUE) {
                1f
            } else {
                abs(balance.balanceMinor).toFloat() / maxAbsolute.toFloat()
            }
            val barWidth = size.width * 0.42f * magnitude.coerceIn(0f, 1f) * progress
            drawLine(
                color = axisColor,
                start = Offset(centerX, 0f),
                end = Offset(centerX, size.height),
                strokeWidth = 1.dp.toPx(),
            )
            if (balance.balanceMinor == 0L) {
                drawCircle(
                    color = axisColor,
                    radius = 3.dp.toPx(),
                    center = Offset(centerX, size.height / 2f),
                )
            } else if (barWidth > 0f) {
                val left = if (balance.balanceMinor > 0L) centerX else centerX - barWidth
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }
        AnimatedMoneyText(
            amountMinor = balance.balanceMinor,
            currencyCode = currencyCode,
            modifier = Modifier.width(92.dp),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
