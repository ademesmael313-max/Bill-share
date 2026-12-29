package com.hearth.feature.gallery

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.R
import com.hearth.core.design.component.AnimatedMoneyText
import com.hearth.core.design.component.AvatarStack
import com.hearth.core.design.component.BalanceChip
import com.hearth.core.design.component.EmptyState
import com.hearth.core.design.component.HearthCard
import com.hearth.core.design.component.MemberAvatar
import com.hearth.core.design.component.PrimaryButton
import com.hearth.core.design.component.SkeletonLoader
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.model.Balance
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Member
import com.hearth.domain.repository.ThemeMode

/**
 * Debug-only component gallery: shows every design component so the
 * design system can be verified in light and dark mode.
 * Only reachable in debug builds (Settings → Component gallery).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.gallery_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        GalleryContent(modifier = Modifier.padding(padding))
    }
}

@Composable
private fun GalleryContent(modifier: Modifier = Modifier) {
    val members = remember {
        listOf(
            Member(id = "m1", householdId = "h1", name = "Alex", createdAt = 0L, updatedAt = 0L),
            Member(id = "m2", householdId = "h1", name = "Sam", createdAt = 0L, updatedAt = 0L),
            Member(id = "m3", householdId = "h1", name = "Jordan", createdAt = 0L, updatedAt = 0L),
            Member(id = "m4", householdId = "h1", name = "Ruth", createdAt = 0L, updatedAt = 0L),
            Member(id = "m5", householdId = "h1", name = "Kebede", createdAt = 0L, updatedAt = 0L),
        )
    }
    var moneyAmount by remember { mutableStateOf(1250L) }
    val galleryDescription = stringResource(R.string.a11y_gallery)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = galleryDescription
            },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = 16.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            GallerySection(title = stringResource(R.string.gallery_buttons_title)) {
                PrimaryButton(onClick = {}) {
                    Text(text = stringResource(R.string.common_save))
                }
                Spacer(Modifier.height(8.dp))
                PrimaryButton(onClick = {}, enabled = false) {
                    Text(text = stringResource(R.string.common_cancel))
                }
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_cards_title)) {
                HearthCard {
                    Text(
                        text = stringResource(R.string.gallery_cards_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.gallery_motion_text),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_avatars_title)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatar(
                        memberId = "m1",
                        name = stringResource(R.string.gallery_member_name),
                    )
                    Text(
                        text = stringResource(R.string.gallery_member_name),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                AvatarStack(members = members)
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_money_title)) {
                Text(
                    text = stringResource(R.string.gallery_money_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            moneyAmount = if (moneyAmount == 1250L) 98750L else 1250L
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedMoneyText(
                        amountMinor = moneyAmount,
                        currencyCode = CurrencyCode.USD,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_chips_title)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BalanceChip(balance = Balance("m1", 2500L, CurrencyCode.USD))
                    BalanceChip(balance = Balance("m2", -2500L, CurrencyCode.USD))
                    BalanceChip(balance = Balance("m3", 0L, CurrencyCode.USD))
                }
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_empty_title)) {
                // Fixed height so the illustration doesn't dominate the gallery.
                Column(modifier = Modifier.height(320.dp)) {
                    EmptyState(
                        title = stringResource(R.string.home_empty_title),
                        subtitle = stringResource(R.string.home_empty_subtitle),
                    )
                }
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_skeleton_title)) {
                SkeletonLoader(lines = 3)
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_typography_title)) {
                Text(
                    text = stringResource(R.string.gallery_typography_title),
                    style = MaterialTheme.typography.displayMedium,
                )
                Text(
                    text = stringResource(R.string.gallery_typography_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.gallery_typography_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.gallery_typography_title),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item {
            GallerySection(title = stringResource(R.string.gallery_motion_title)) {
                Text(
                    text = stringResource(R.string.gallery_motion_text),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun GallerySection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(12.dp))
        Column(content = content)
    }
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun GalleryLightPreview() {
    HearthTheme(themeMode = ThemeMode.LIGHT) {
        GalleryContent()
    }
}

@Preview(
    name = "Dark",
    showBackground = true,
    backgroundColor = 0xFF1C1917,
)
@Composable
private fun GalleryDarkPreview() {
    HearthTheme(themeMode = ThemeMode.DARK) {
        GalleryContent()
    }
}
