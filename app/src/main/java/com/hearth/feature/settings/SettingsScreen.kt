package com.hearth.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import com.hearth.R
import com.hearth.core.design.component.HearthLoadingState
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.repository.ThemeMode
import com.hearth.worker.ReminderWorker

@Composable
fun SettingsScreen(
    onBack: (() -> Unit)? = null,
    onOpenGallery: (() -> Unit)? = null,
    onOpenAuth: (() -> Unit)? = null,
    onOpenInvite: ((String) -> Unit)? = null,
    onOpenActivity: ((String) -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.onRemindersEnabledChanged(true)
            ReminderWorker.schedule(context)
        } else {
            viewModel.onRemindersEnabledChanged(false)
            ReminderWorker.cancel(context)
        }
    }
    val onRemindersEnabledChanged: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.onRemindersEnabledChanged(false)
            ReminderWorker.cancel(context)
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            // Permission is requested only as a direct result of opting in.
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.onRemindersEnabledChanged(true)
            ReminderWorker.schedule(context)
        }
    }

    SettingsContent(
        uiState = uiState,
        onBack = onBack,
        onOpenGallery = onOpenGallery,
        onOpenAuth = onOpenAuth,
        onOpenInvite = onOpenInvite,
        onOpenActivity = onOpenActivity,
        onLeaveHousehold = viewModel::leaveActiveHousehold,
        onRequestDeleteAccount = viewModel::requestDeleteAccount,
        onDeleteAccount = viewModel::confirmDeleteAccount,
        onDismissDeleteConfirmation = viewModel::dismissDeleteConfirmation,
        onThemeModeSelected = viewModel::onThemeModeSelected,
        onDynamicColorChanged = viewModel::onDynamicColorChanged,
        onRemindersEnabledChanged = onRemindersEnabledChanged,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    onBack: (() -> Unit)?,
    onOpenGallery: (() -> Unit)?,
    onOpenAuth: (() -> Unit)? = null,
    onOpenInvite: ((String) -> Unit)? = null,
    onOpenActivity: ((String) -> Unit)? = null,
    onLeaveHousehold: () -> Unit = {},
    onRequestDeleteAccount: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onDismissDeleteConfirmation: () -> Unit = {},
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onRemindersEnabledChanged: (Boolean) -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (uiState.isLoading) {
            HearthLoadingState(
                message = stringResource(R.string.common_loading),
                modifier = Modifier.padding(padding),
            )
        } else {
            val settingsDescription = stringResource(R.string.a11y_settings)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .semantics {
                        contentDescription = settingsDescription
                    },
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.settings_appearance_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_theme_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    ThemeOption(
                        label = stringResource(R.string.settings_theme_system),
                        selected = uiState.themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeModeSelected(ThemeMode.SYSTEM) },
                    )
                    ThemeOption(
                        label = stringResource(R.string.settings_theme_light),
                        selected = uiState.themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeModeSelected(ThemeMode.LIGHT) },
                    )
                    ThemeOption(
                        label = stringResource(R.string.settings_theme_dark),
                        selected = uiState.themeMode == ThemeMode.DARK,
                        onClick = { onThemeModeSelected(ThemeMode.DARK) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_dynamic_color_label),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_dynamic_color_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.dynamicColor,
                            onCheckedChange = onDynamicColorChanged,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_reminders_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_reminders_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.remindersEnabled,
                            onCheckedChange = onRemindersEnabledChanged,
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.settings_household_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_active_household_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = uiState.activeHousehold?.name
                            ?: stringResource(R.string.common_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column {
                    Text(
                        text = "Sync and account",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (uiState.authUser == null) "Sign in to sync across devices. Offline use remains available."
                        else "Signed in as ${uiState.authUser.email ?: uiState.authUser.uid}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onOpenAuth != null) {
                        TextButton(onClick = onOpenAuth) {
                            Text(if (uiState.authUser == null) "Sign in / create account" else "Account sign-in")
                        }
                    }
                    uiState.activeHousehold?.let { household ->
                        if (onOpenInvite != null) {
                            TextButton(onClick = { onOpenInvite(household.id) }) { Text("Invite members") }
                        }
                        if (onOpenActivity != null) {
                            TextButton(onClick = { onOpenActivity(household.id) }) { Text("View activity") }
                        }
                        TextButton(onClick = onLeaveHousehold, enabled = !uiState.isAccountActionInProgress) {
                            Text("Leave household")
                        }
                    }
                    Text(
                        text = uiState.syncStatus.pendingCount.toString() + " change(s) waiting to sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    uiState.syncStatus.lastError?.let { error ->
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    uiState.actionMessage?.let { message ->
                        Text(message, color = MaterialTheme.colorScheme.primary)
                    }
                    uiState.actionError?.let { error ->
                        Text(error, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = onRequestDeleteAccount,
                        enabled = !uiState.isAccountActionInProgress,
                    ) { Text("Delete account") }
                }
                if (onOpenGallery != null) {
                    Column(
                        modifier = Modifier.clickable(onClick = onOpenGallery),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_gallery_label),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_gallery_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.settings_about_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_about_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_version),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (uiState.showDeleteConfirmation) {
                AlertDialog(
                    onDismissRequest = onDismissDeleteConfirmation,
                    title = { Text("Delete your account?") },
                    text = {
                        Text(
                            "This deletes your sign-in and personal data. Your member identity will be anonymized while shared household history is retained. The household itself will not be deleted.",
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = onDeleteAccount) { Text("Delete my account") }
                    },
                    dismissButton = {
                        TextButton(onClick = onDismissDeleteConfirmation) { Text("Cancel") }
                    },
                )
            }
        }
    }
}

@Composable
private fun ThemeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    HearthTheme {
        SettingsContent(
            uiState = SettingsUiState(
                isLoading = false,
                themeMode = ThemeMode.SYSTEM,
                households = listOf(
                    Household(
                        id = "h1",
                        name = "Maple Street Flat",
                        currencyCode = CurrencyCode.ETB,
                        createdAt = 0L,
                        updatedAt = 0L,
                    ),
                ),
                activeHouseholdId = "h1",
            ),
            onBack = null,
            onOpenGallery = {},
            onThemeModeSelected = {},
            onDynamicColorChanged = {},
        )
    }
}
