package com.hearth.core.design.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hearth.core.design.theme.HearthSpacing

/**
 * PrimaryButton: the main call-to-action. Large corner radius, 52dp minimum
 * height, generous horizontal padding.
 */
@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .minimumTouchTarget()
            .heightIn(min = 52.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(
            start = HearthSpacing.Large,
            top = ButtonDefaults.ContentPadding.calculateTopPadding(),
            end = HearthSpacing.Large,
            bottom = ButtonDefaults.ContentPadding.calculateBottomPadding(),
        ),
        content = content,
    )
}
