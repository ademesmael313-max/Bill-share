package com.hearth.core.design.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.rememberAnimationsEnabled

/**
 * EmptyState: friendly empty placeholder with an animated Canvas
 * illustration (a small house with a floating bill). The illustration
 * gently floats; it is static when animations are disabled.
 */
@Composable
fun EmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyStateIllustration()
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            PrimaryButton(onClick = onAction) {
                Text(text = actionLabel)
            }
        }
    }
}

@Composable
private fun EmptyStateIllustration() {
    val animationsEnabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "emptyFloat")
    val floatOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (animationsEnabled) 8f else 0f,
        animationSpec = infiniteRepeatable<Float>(
            animation = if (animationsEnabled) {
                tween(
                    durationMillis = HearthMotion.ExpressiveDurationMillis,
                    easing = HearthMotion.ExpressiveEasing,
                )
            } else {
                snap<Float>()
            },
            repeatMode = RepeatMode.Reverse,
        ),
        label = "emptyFloatValue",
    )
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onTertiary = MaterialTheme.colorScheme.onTertiary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    Canvas(modifier = Modifier.size(160.dp)) {
        val w = size.width
        val h = size.height
        // House body.
        drawRoundRect(
            color = surfaceVariant,
            topLeft = Offset(w * 0.25f, h * 0.45f + floatOffset),
            size = Size(w * 0.5f, h * 0.4f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f),
        )
        // Roof.
        val roofPath = Path().apply {
            moveTo(w * 0.2f, h * 0.48f + floatOffset)
            lineTo(w * 0.5f, h * 0.22f + floatOffset)
            lineTo(w * 0.8f, h * 0.48f + floatOffset)
            close()
        }
        drawPath(roofPath, color = primary)
        // Door.
        drawRoundRect(
            color = primary,
            topLeft = Offset(w * 0.45f, h * 0.62f + floatOffset),
            size = Size(w * 0.1f, h * 0.23f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
        )
        // Floating bill (small rounded rect with lines).
        val billTop = h * 0.12f - floatOffset
        drawRoundRect(
            color = tertiary,
            topLeft = Offset(w * 0.62f, billTop),
            size = Size(w * 0.22f, h * 0.16f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
        )
        drawLine(
            color = onTertiary,
            start = Offset(w * 0.66f, billTop + h * 0.05f),
            end = Offset(w * 0.8f, billTop + h * 0.05f),
            strokeWidth = 3f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawLine(
            color = onTertiary,
            start = Offset(w * 0.66f, billTop + h * 0.1f),
            end = Offset(w * 0.76f, billTop + h * 0.1f),
            strokeWidth = 3f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        // Ground line.
        drawLine(
            color = primary.copy(alpha = 0.3f),
            start = Offset(w * 0.15f, h * 0.88f),
            end = Offset(w * 0.85f, h * 0.88f),
            strokeWidth = 4f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        // Outline circle for depth.
        drawCircle(
            color = primary.copy(alpha = 0.15f),
            radius = w * 0.42f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = 2f),
        )
    }
}
