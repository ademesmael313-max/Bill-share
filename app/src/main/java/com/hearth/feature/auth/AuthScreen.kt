package com.hearth.feature.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.hearth.BuildConfig

@Composable
fun AuthScreen(
    onBack: (() -> Unit)? = null,
    onSignedIn: (() -> Unit)? = null,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val googleClient = remember {
        if (BuildConfig.FIREBASE_WEB_CLIENT_ID.isBlank()) return@remember null
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(BuildConfig.FIREBASE_WEB_CLIENT_ID)
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, options)
    }
    val googleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(com.google.android.gms.common.api.ApiException::class.java)
            viewModel.signInWithGoogle(account.idToken)
        } catch (error: Throwable) {
            viewModel.onGoogleError(error.message)
        }
    }

    LaunchedEffect(state.signedInJustNow) {
        if (state.signedInJustNow) {
            onSignedIn?.invoke()
            viewModel.consumeSignedIn()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Sign in to sync", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            if (state.isConfigured) "Household data remains available offline. Sign-in enables sync across devices."
            else "Firebase is not configured. You can continue using Hearth offline; add google-services.json to enable sync.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = viewModel::signInWithEmail,
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (state.isBusy) "Please wait…" else "Sign in with email") }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = viewModel::createWithEmail, enabled = !state.isBusy) {
            Text("Create an email account")
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val client = googleClient
                if (client == null) viewModel.onGoogleError("Google sign-in is not configured")
                else googleLauncher.launch(client.signInIntent)
            },
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Continue with Google") }
        state.error?.let { error ->
            Spacer(Modifier.height(12.dp))
            Text(error, color = MaterialTheme.colorScheme.error)
        }
        state.user?.let { user ->
            Spacer(Modifier.height(16.dp))
            Text("Signed in as ${user.email ?: user.displayName ?: user.uid}")
            TextButton(onClick = viewModel::signOut) { Text("Sign out") }
        }
        if (onBack != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onBack) { Text("Back to Hearth") }
        }
    }
}
