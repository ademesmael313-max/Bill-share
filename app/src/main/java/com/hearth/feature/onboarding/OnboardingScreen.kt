package com.hearth.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.menuAnchor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.R
import com.hearth.core.design.component.HearthButton
import com.hearth.core.design.component.HearthButtonSpinner
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.model.CurrencyCode

@Composable
fun OnboardingScreen(
    onHouseholdCreated: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isCreated) {
        if (uiState.isCreated) {
            viewModel.consumeCreated()
            onHouseholdCreated()
        }
    }

    OnboardingContent(
        uiState = uiState,
        onHouseholdNameChange = viewModel::onHouseholdNameChange,
        onMemberNameChange = viewModel::onMemberNameChange,
        onCurrencySelected = viewModel::onCurrencySelected,
        onCreateClick = viewModel::createHousehold,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingContent(
    uiState: OnboardingUiState,
    onHouseholdNameChange: (String) -> Unit,
    onMemberNameChange: (String) -> Unit,
    onCurrencySelected: (CurrencyCode) -> Unit,
    onCreateClick: () -> Unit,
) {
    var currencyExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .semantics { contentDescription = stringResource(R.string.a11y_onboarding) },
        verticalArrangement = Arrangement.Top,
    ) {
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.onboarding_household_name_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = uiState.householdName,
            onValueChange = onHouseholdNameChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.onboarding_household_name_hint)) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.onboarding_currency_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        ExposedDropdownMenuBox(
            expanded = currencyExpanded,
            onExpandedChange = { currencyExpanded = !currencyExpanded },
        ) {
            TextField(
                value = "${uiState.selectedCurrency.code} (${uiState.selectedCurrency.symbol})",
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(),
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded)
                },
                shape = MaterialTheme.shapes.medium,
            )
            ExposedDropdownMenu(
                expanded = currencyExpanded,
                onDismissRequest = { currencyExpanded = false },
            ) {
                CurrencyCode.pickerOptions.forEach { currency ->
                    DropdownMenuItem(
                        text = { Text("${currency.code} (${currency.symbol})") },
                        onClick = {
                            onCurrencySelected(currency)
                            currencyExpanded = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.onboarding_currency_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.onboarding_member_name_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = uiState.memberName,
            onValueChange = onMemberNameChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.onboarding_member_name_hint)) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(Modifier.height(24.dp))

        if (uiState.error != null) {
            val errorText = when (uiState.error) {
                OnboardingError.EMPTY_HOUSEHOLD_NAME ->
                    stringResource(R.string.onboarding_error_empty_name)
                OnboardingError.EMPTY_MEMBER_NAME ->
                    stringResource(R.string.onboarding_error_empty_member)
                OnboardingError.GENERIC, null ->
                    uiState.genericErrorMessage
                        ?: stringResource(R.string.onboarding_error_generic)
            }
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(16.dp))
        }

        HearthButton(
            onClick = onCreateClick,
            modifier = Modifier.fillMaxWidth(),
            enabled = !uiState.isCreating,
        ) {
            if (uiState.isCreating) {
                HearthButtonSpinner()
            } else {
                Text(stringResource(R.string.onboarding_create_button))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPreview() {
    HearthTheme {
        OnboardingContent(
            uiState = OnboardingUiState(
                householdName = "Maple Street Flat",
                memberName = "Alex",
                selectedCurrency = CurrencyCode.ETB,
            ),
            onHouseholdNameChange = {},
            onMemberNameChange = {},
            onCurrencySelected = {},
            onCreateClick = {},
        )
    }
}
