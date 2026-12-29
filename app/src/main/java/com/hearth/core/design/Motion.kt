package com.hearth.core.design

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Hearth motion system: shared spring and easing specs.
 *
 * - Quick: small, snappy feedback (icon selection, chips, presses).
 * - Standard: default screen and list motion.
 * - Expressive: slightly bouncy, for money counting and hero moments.
 *
 * Pass [animationsEnabled] to a tween when the caller knows the system
 * setting. A disabled setting produces a zero-duration spec, so callers snap
 * to the target value instead of animating.
 */
object HearthMotion {

    /** Quick feedback: 150ms, fast-out. */
    val QuickEasing = FastOutSlowInEasing
    const val QuickDurationMillis = 150

    /** Standard: 300ms, fast-out-slow-in. */
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    const val StandardDurationMillis = 300

    /** Expressive: 500ms, emphasized easing. */
    val ExpressiveEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    const val ExpressiveDurationMillis = 500

    /** Linear easing for shimmer/skeleton loops. */
    val Linear = LinearEasing

    /** Quick spring for icon/press feedback. */
    val QuickSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    /** Standard spring for list/screen motion. */
    val StandardSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow,
    )

    /** Expressive spring for money counting and hero moments. */
    val ExpressiveSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow,
    )

    fun <T> quickTween(animationsEnabled: Boolean = true): FiniteAnimationSpec<T> =
        if (animationsEnabled) {
            tween(durationMillis = QuickDurationMillis, easing = QuickEasing)
        } else {
            snap<T>()
        }

    fun <T> standardTween(animationsEnabled: Boolean = true): FiniteAnimationSpec<T> =
        if (animationsEnabled) {
            tween(durationMillis = StandardDurationMillis, easing = StandardEasing)
        } else {
            snap<T>()
        }

    fun <T> expressiveTween(animationsEnabled: Boolean = true): FiniteAnimationSpec<T> =
        if (animationsEnabled) {
            tween(durationMillis = ExpressiveDurationMillis, easing = ExpressiveEasing)
        } else {
            snap<T>()
        }

    /** Use a spring when allowed, otherwise snap immediately. */
    fun <T> springOrSnap(
        animationsEnabled: Boolean,
        spec: AnimationSpec<T>,
    ): AnimationSpec<T> = if (animationsEnabled) spec else snap<T>()
}

private fun readAnimationsEnabled(resolver: ContentResolver?): Boolean {
    if (resolver == null) return true
    return try {
        val scale = Settings.Global.getFloat(
            resolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale > 0f
    } catch (_: Exception) {
        // Previews and restricted contexts should remain usable.
        true
    }
}

/**
 * Returns false when the system "remove animations" setting is on
 * (animator duration scale == 0). Observes the setting so an active screen
 * switches to snap animations immediately when it changes.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    val inspectionMode = LocalInspectionMode.current
    val resolver: ContentResolver? = if (inspectionMode) null else context.contentResolver
    var animationsEnabled by remember(context, inspectionMode) {
        mutableStateOf(readAnimationsEnabled(resolver))
    }

    DisposableEffect(context, inspectionMode) {
        var observer: ContentObserver? = null
        if (resolver != null) {
            val currentResolver = resolver
            runCatching {
                val newObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        animationsEnabled = readAnimationsEnabled(currentResolver)
                    }
                }
                observer = newObserver
                currentResolver.registerContentObserver(
                    Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                    false,
                    newObserver,
                )
            }
        }
        onDispose {
            observer?.let { current ->
                runCatching { resolver?.unregisterContentObserver(current) }
            }
        }
    }

    return animationsEnabled
}
