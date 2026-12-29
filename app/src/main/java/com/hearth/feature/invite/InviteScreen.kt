package com.hearth.feature.invite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
fun InviteScreen(
    householdId: String? = null,
    initialCode: String? = null,
    onBack: (() -> Unit)? = null,
    onOpenAuth: (() -> Unit)? = null,
    onRedeemed: ((String) -> Unit)? = null,
    viewModel: InviteViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(initialCode) {
        if (initialCode != null && state.code.isBlank()) {
            // Keep the copied code editable so the recipient can correct it.
            viewModel.onCodeChange(initialCode)
        }
    }
    LaunchedEffect(state.authUser, state.code, initialCode) {
        if (state.authUser != null && initialCode != null &&
            state.code.trim() == initialCode.trim()
        ) {
            viewModel.redeemInviteAutomatically()
        }
    }
    LaunchedEffect(state.redeemedHouseholdId) {
        val householdId = state.redeemedHouseholdId ?: return@LaunchedEffect
        onRedeemed?.invoke(householdId)
        viewModel.consumeRedemption()
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Household invites", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Create an expiring link for this household, or redeem a code to claim a placeholder member and retain its history.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = state.code,
            onValueChange = viewModel::onCodeChange,
            label = { Text("Invite code") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = viewModel::redeemInvite, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.isBusy) "Please wait…" else "Redeem invite")
        }
        if (onOpenAuth != null) {
            TextButton(onClick = onOpenAuth) {
                Text(if (state.authUser == null) "Sign in to redeem" else "Switch account")
            }
        }
        if (householdId != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { viewModel.createInvite(householdId) }, enabled = !state.isBusy) {
                Text("Create an invite for this household")
            }
        }
        state.inviteLink?.let { link ->
            Spacer(Modifier.height(12.dp))
            Text("Link: $link", style = MaterialTheme.typography.bodySmall)
        }
        state.message?.let { message ->
            Spacer(Modifier.height(12.dp))
            Text(message, color = MaterialTheme.colorScheme.primary)
        }
        state.error?.let { error ->
            Spacer(Modifier.height(12.dp))
            Text(error, color = MaterialTheme.colorScheme.error)
        }
        if (onBack != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onBack) { Text("Back") }
        }
    }
}
