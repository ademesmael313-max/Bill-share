package com.hearth.core.design.component

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hearth.R
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.rememberAnimationsEnabled

/**
 * Primary action that contracts and crossfades its label into a checkmark
 * after a household has been saved successfully.
 */
@Composable
fun SuccessMorphButton(
    onClick: () -> Unit,
    label: String,
    creating: Boolean = false,
    success: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val buttonWidth by animateDpAsState(
            targetValue = if (success) 64.dp else maxWidth,
            animationSpec = HearthMotion.standardTween<Dp>(animationsEnabled),
            label = "successButtonWidth",
        )
        Button(
            onClick = { if (!creating && !success) onClick() },
            modifier = Modifier
                .width(buttonWidth)
                .minimumTouchTarget()
                .heightIn(min = 56.dp),
            enabled = !creating,
            shape = MaterialTheme.shapes.medium,
            contentPadding = if (success) PaddingValues(0.dp) else ButtonDefaults.ContentPadding,
        ) {
            Crossfade(
                targetState = when {
                    creating -> 0
                    success -> 2
                    else -> 1
                },
                animationSpec = HearthMotion.quickTween<Float>(animationsEnabled),
                label = "successButtonContent",
            ) { state ->
                when (state) {
                    0 -> HearthButtonSpinner()
                    2 -> Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.onboarding_success),
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                    else -> Text(text = label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
