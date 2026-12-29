package com.hearth.feature.onboarding

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.R
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.component.HearthButton
import com.hearth.core.design.component.HearthTextButton
import com.hearth.core.design.component.SuccessMorphButton
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.HouseholdType
import kotlinx.coroutines.delay

@Composable
fun OnboardingScreen(
    onHouseholdCreated: () -> Unit,
    startAtSetup: Boolean = false,
    onOpenAuth: (() -> Unit)? = null,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSetup by rememberSaveable { mutableStateOf(startAtSetup) }

    LaunchedEffect(uiState.isCreated) {
        if (uiState.isCreated) {
            // Leave the checkmark visible long enough to communicate success.
            delay(650L)
            viewModel.consumeCreated()
            onHouseholdCreated()
        }
    }

    if (showSetup) {
        OnboardingContent(
            uiState = uiState,
            onHouseholdNameChange = viewModel::onHouseholdNameChange,
            onMemberNameChange = viewModel::onMemberNameChange,
            onCurrencySelected = viewModel::onCurrencySelected,
            onHouseholdTypeSelected = viewModel::onHouseholdTypeSelected,
            onCreateClick = viewModel::createHousehold,
            onBack = { showSetup = false },
        )
    } else {
        OnboardingIntroContent(onContinue = { showSetup = true }, onOpenAuth = onOpenAuth)
    }
}

/** Three skippable feature pages with a small parallax hero. */
@Composable
fun OnboardingIntroContent(onContinue: () -> Unit, onOpenAuth: (() -> Unit)? = null) {
    val animationsEnabled = rememberAnimationsEnabled()
    var page by rememberSaveable { mutableStateOf(0) }
    val onboardingDescription = stringResource(R.string.a11y_onboarding)
    val parallax by animateFloatAsState(
        targetValue = page.toFloat(),
        animationSpec = HearthMotion.springOrSnap<Float>(
            animationsEnabled,
            HearthMotion.StandardSpring,
        ),
        label = "onboardingParallax",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .semantics { contentDescription = onboardingDescription },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (onOpenAuth != null) {
                HearthTextButton(onClick = onOpenAuth) { Text("Sign in / sync") }
            }
            HearthTextButton(onClick = onContinue) {
                Text(stringResource(R.string.onboarding_skip))
            }
        }
        Spacer(Modifier.height(12.dp))
        Crossfade(
            targetState = page,
            animationSpec = HearthMotion.standardTween<Float>(animationsEnabled),
            label = "onboardingPage",
        ) { currentPage ->
            Column(modifier = Modifier.fillMaxWidth()) {
                OnboardingHero(page = currentPage, parallax = parallax)
                Spacer(Modifier.height(20.dp))
                Text(
                    text = onboardingTitle(currentPage),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = onboardingSubtitle(currentPage),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .width(if (index == page) 24.dp else 8.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (index == page) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                )
                if (index < 2) Spacer(Modifier.width(8.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (page > 0) {
                HearthTextButton(onClick = { page -= 1 }) {
                    Text(stringResource(R.string.common_back))
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }
            HearthButton(
                onClick = {
                    if (page == 2) onContinue() else page += 1
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(
                        if (page == 2) {
                            R.string.onboarding_get_started
                        } else {
                            R.string.onboarding_next
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun OnboardingHero(page: Int, parallax: Float) {
    val density = LocalDensity.current
    val shift = with(density) { (parallax - 1f) * 32.dp.toPx() }
    val icon = when (page) {
        0 -> Icons.Filled.ReceiptLong
        1 -> Icons.Filled.TaskAlt
        else -> Icons.Filled.SyncAlt
    }
    val containerColor = when (page) {
        0 -> MaterialTheme.colorScheme.primaryContainer
        1 -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val iconColor = when (page) {
        0 -> MaterialTheme.colorScheme.onPrimaryContainer
        1 -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(CircleShape)
                .background(containerColor)
                .graphicsLayer { translationX = shift * 0.45f },
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 24.dp, end = 24.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary)
                .graphicsLayer { translationX = -shift * 0.8f },
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .size(76.dp)
                .graphicsLayer { translationX = -shift * 0.2f },
            tint = iconColor,
        )
    }
}

@Composable
private fun onboardingTitle(page: Int): String = when (page) {
    0 -> stringResource(R.string.onboarding_bills_title)
    1 -> stringResource(R.string.onboarding_chores_title)
    else -> stringResource(R.string.onboarding_settle_title)
}

@Composable
private fun onboardingSubtitle(page: Int): String = when (page) {
    0 -> stringResource(R.string.onboarding_bills_subtitle)
    1 -> stringResource(R.string.onboarding_chores_subtitle)
    else -> stringResource(R.string.onboarding_settle_subtitle)
}

/** Household details and the first placeholder member. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingContent(
    uiState: OnboardingUiState,
    onHouseholdNameChange: (String) -> Unit,
    onMemberNameChange: (String) -> Unit,
    onCurrencySelected: (CurrencyCode) -> Unit,
    onCreateClick: () -> Unit,
    onHouseholdTypeSelected: (HouseholdType) -> Unit = {},
    onBack: () -> Unit = {},
) {
    var currencyExpanded by remember { mutableStateOf(false) }
    var typeExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.onboarding_setup_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))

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
            text = stringResource(R.string.onboarding_type_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        ExposedDropdownMenuBox(
            expanded = typeExpanded,
            onExpandedChange = { typeExpanded = !typeExpanded },
        ) {
            OutlinedTextField(
                value = stringResource(
                    if (uiState.selectedType == HouseholdType.FAMILY) {
                        R.string.onboarding_type_family
                    } else {
                        R.string.onboarding_type_roommates
                    },
                ),
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded)
                },
                shape = MaterialTheme.shapes.medium,
            )
            ExposedDropdownMenu(
                expanded = typeExpanded,
                onDismissRequest = { typeExpanded = false },
            ) {
                HouseholdType.entries.forEach { type ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (type == HouseholdType.FAMILY) {
                                        R.string.onboarding_type_family
                                    } else {
                                        R.string.onboarding_type_roommates
                                    },
                                ),
                            )
                        },
                        onClick = {
                            onHouseholdTypeSelected(type)
                            typeExpanded = false
                        },
                    )
                }
            }
        }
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
            OutlinedTextField(
                value = "${uiState.selectedCurrency.code} (${uiState.selectedCurrency.symbol})",
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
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

        SuccessMorphButton(
            onClick = onCreateClick,
            label = stringResource(R.string.onboarding_create_button),
            creating = uiState.isCreating,
            success = uiState.isCreated,
        )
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
                selectedType = HouseholdType.FAMILY,
            ),
            onHouseholdNameChange = {},
            onMemberNameChange = {},
            onCurrencySelected = {},
            onCreateClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingIntroPreview() {
    HearthTheme {
        OnboardingIntroContent(onContinue = {})
    }
}
