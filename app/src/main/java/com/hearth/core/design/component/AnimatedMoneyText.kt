package com.hearth.core.design.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.core.design.theme.HearthMoneyTextStyle
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Money
import com.hearth.domain.model.format
import java.math.BigDecimal
import java.math.RoundingMode

private const val MoneyAnimationSteps = 1_000_000
private val MoneyAnimationStepCount = BigDecimal.valueOf(MoneyAnimationSteps.toLong())

/**
 * AnimatedMoneyText: counts between money values with the expressive
 * motion spec. Uses tabular figures so digits don't jitter.
 * Snaps instantly when the system "remove animations" setting is on.
 *
 * Compose has no Long animation spec, so an integer progress value drives
 * BigDecimal interpolation. The displayed and stored money values remain
 * Long minor units; no floating-point money calculation is involved.
 */
@Composable
fun AnimatedMoneyText(
    amountMinor: Long,
    currencyCode: CurrencyCode,
    modifier: Modifier = Modifier,
    style: TextStyle = HearthMoneyTextStyle,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val progress = remember { Animatable(MoneyAnimationSteps, Int.VectorConverter) }
    var startAmount by remember { mutableStateOf(amountMinor) }
    var endAmount by remember { mutableStateOf(amountMinor) }
    val animatedAmount by derivedStateOf {
        interpolateMoney(startAmount, endAmount, progress.value)
    }

    LaunchedEffect(amountMinor, animationsEnabled) {
        if (endAmount == amountMinor && progress.value == MoneyAnimationSteps) {
            return@LaunchedEffect
        }
        val currentAmount = animatedAmount
        startAmount = currentAmount
        endAmount = amountMinor
        progress.snapTo(0)
        progress.animateTo(
            targetValue = MoneyAnimationSteps,
            animationSpec = HearthMotion.expressiveTween<Int>(animationsEnabled),
        )
    }

    Text(
        text = Money(animatedAmount, currencyCode).format(),
        modifier = modifier,
        style = style.copy(
            fontSize = style.fontSize.takeIf { it != TextUnit.Unspecified }
                ?: MaterialTheme.typography.titleLarge.fontSize,
        ),
    )
}

/** Interpolate without overflowing Long or using Float/Double. */
private fun interpolateMoney(start: Long, end: Long, step: Int): Long {
    if (step <= 0) return start
    if (step >= MoneyAnimationSteps) return end
    val startValue = BigDecimal.valueOf(start)
    val delta = BigDecimal.valueOf(end).subtract(startValue)
    val offset = delta.multiply(BigDecimal.valueOf(step.toLong())).divide(
        MoneyAnimationStepCount,
        0,
        RoundingMode.HALF_UP,
    )
    return startValue.add(offset).toBigInteger().longValue()
}
