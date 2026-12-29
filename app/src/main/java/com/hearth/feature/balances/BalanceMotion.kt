package com.hearth.feature.balances

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.component.MemberAvatar
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.domain.model.Member
import com.hearth.domain.model.Settlement

/** A small payment token follows a quadratic arc between the two avatars. */
@Composable
fun PaymentFlowAnimation(
    payment: Settlement,
    fromMember: Member,
    toMember: Member,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val progress = remember(payment.id) { Animatable(0f) }
    LaunchedEffect(payment.id, animationsEnabled) {
        progress.snapTo(0f)
        if (animationsEnabled) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = HearthMotion.expressiveTween(animationsEnabled = true),
            )
        } else {
            progress.snapTo(1f)
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp),
    ) {
        MemberAvatar(
            memberId = fromMember.id,
            name = fromMember.name,
            colorHex = fromMember.colorHex,
            size = 48.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp),
        )
        MemberAvatar(
            memberId = toMember.id,
            name = toMember.name,
            colorHex = toMember.colorHex,
            size = 48.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 16.dp, top = 16.dp),
        )
        val primary = MaterialTheme.colorScheme.primary
        Canvas(modifier = Modifier.matchParentSize()) {
            val start = Offset(40.dp.toPx(), 40.dp.toPx())
            val end = Offset(size.width - 40.dp.toPx(), 40.dp.toPx())
            val control = Offset(size.width / 2f, -24.dp.toPx())
            val arc = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(control.x, control.y, end.x, end.y)
            }
            drawPath(
                path = arc,
                color = primary.copy(alpha = 0.3f),
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                ),
            )
            val t = progress.value.coerceIn(0f, 1f)
            val inverse = 1f - t
            val point = Offset(
                x = inverse * inverse * start.x + 2f * inverse * t * control.x + t * t * end.x,
                y = inverse * inverse * start.y + 2f * inverse * t * control.y + t * t * end.y,
            )
            drawCircle(
                color = primary,
                radius = 8.dp.toPx(),
                center = point,
            )
        }
    }
}

/** Short, non-blocking celebration for the transition to a fully settled home. */
@Composable
fun CelebrationBanner(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = HearthMotion.quickTween(animationsEnabled)) +
            scaleIn(
                initialScale = 0.85f,
                animationSpec = HearthMotion.quickTween(animationsEnabled),
            ),
        exit = fadeOut(animationSpec = HearthMotion.quickTween(animationsEnabled)) +
            scaleOut(
                targetScale = 0.9f,
                animationSpec = HearthMotion.quickTween(animationsEnabled),
            ),
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
            Row(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(
                    text = "🎉 Everyone is settled!",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}
