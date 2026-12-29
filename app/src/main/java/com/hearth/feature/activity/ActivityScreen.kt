package com.hearth.feature.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ActivityScreen(
    householdId: String,
    onBack: (() -> Unit)? = null,
    viewModel: ActivityViewModel = hiltViewModel(),
) {
    val events by viewModel.events.collectAsStateWithLifecycle()
    LaunchedEffect(householdId) { viewModel.observe(householdId) }
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("Activity", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        if (events.isEmpty()) {
            Text("No activity yet. Changes made by household members will appear here.")
        } else {
            androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(events, key = { it.id }) { event ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(event.summary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${event.actorMemberId} · ${event.action.lowercase()} ${event.entityType.lowercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (onBack != null) TextButton(onClick = onBack) { Text("Back") }
    }
}
