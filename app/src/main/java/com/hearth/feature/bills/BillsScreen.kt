package com.hearth.feature.bills

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.hearth.R
import com.hearth.core.design.component.EmptyState
import com.hearth.core.design.theme.HearthTheme

/**
 * Bills tab (Phase 1 placeholder). Full expense list and creation arrive
 * in a later phase; this shows the shared EmptyState component.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsScreen() {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.bills_title)) },
            )
        },
    ) { padding ->
        EmptyState(
            title = stringResource(R.string.bills_empty_title),
            subtitle = stringResource(R.string.bills_empty_subtitle),
            modifier = Modifier
                .padding(padding)
                .semantics {
                    contentDescription = stringResource(R.string.a11y_bills)
                },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BillsPreview() {
    HearthTheme {
        BillsScreen()
    }
}
