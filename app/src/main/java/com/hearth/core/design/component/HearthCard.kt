package com.hearth.core.design.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.hearth.core.design.theme.HearthElevation
import com.hearth.core.design.theme.HearthSpacing

/**
 * HearthCard: the standard surface for balances, chores and summaries.
 * Medium corner radius, low elevation, generous padding.
 */
@Composable
fun HearthCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = HearthSpacing.Medium,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (onClick != null) {
        Card(
            modifier = modifier,
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = HearthElevation.Low,
            ),
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = HearthElevation.Low,
            ),
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}
