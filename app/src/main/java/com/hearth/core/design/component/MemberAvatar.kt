package com.hearth.core.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hearth.R
import com.hearth.core.design.theme.MemberTints

/**
 * Circular avatar with member initials. Tint is deterministic from [memberId]
 * so each member keeps a stable color.
 */
@Composable
fun MemberAvatar(
    memberId: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color? = null,
) {
    val color = tint ?: remember(memberId) {
        MemberTints[(memberId.hashCode() and Int.MAX_VALUE) % MemberTints.size]
    }
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .take(2)
            .joinToString("") { it.firstOrNull()?.uppercase() ?: "" }
            .ifBlank { "?" }
    }
    val avatarDescription = stringResource(R.string.a11y_member_avatar, name)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = avatarDescription },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
        )
    }
}
