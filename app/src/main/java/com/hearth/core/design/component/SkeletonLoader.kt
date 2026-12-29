package com.hearth.core.design.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.core.design.theme.HearthRadius

/**
 * SkeletonLoader: shimmer placeholder shown while content loads.
 * Static (no shimmer) when animations are disabled.
 */
@Composable
fun SkeletonLoader(
    modifier: Modifier = Modifier,
    lines: Int = 3,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (animationsEnabled) 1000f else 0f,
        animationSpec = if (animationsEnabled) {
            infiniteRepeatable(
                animation = tween(
                    durationMillis = 1200,
                    easing = HearthMotion.Linear,
                ),
                repeatMode = RepeatMode.Restart,
            )
        } else {
            snap<Float>()
        },
        label = "skeletonShimmerValue",
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val brush = if (animationsEnabled) {
        Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = androidx.compose.ui.geometry.Offset(shimmer - 500f, 0f),
            end = androidx.compose.ui.geometry.Offset(shimmer, 0f),
        )
    } else {
        Brush.linearGradient(colors = listOf(base, base))
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(lines) { index ->
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(
                    fraction = when (index) {
                        0 -> 1f
                        1 -> 0.85f
                        else -> 0.7f
                    },
                ),
                height = 16.dp,
                brush = brush,
            )
        }
    }
}

/** Single shimmer box. */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    brush: Brush? = null,
    cornerRadius: Dp = HearthRadius.Small,
) {
    val fallback = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush ?: Brush.linearGradient(listOf(fallback, fallback))),
    )
}

/** Skeleton avatar circle. */
@Composable
fun SkeletonAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}
