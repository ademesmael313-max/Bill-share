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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hearth.R
import com.hearth.core.design.theme.MemberTints

/**
 * Circular avatar with member initials. A saved [colorHex] wins over the
 * deterministic fallback, so placeholder members keep the same identity.
 */
@Composable
fun MemberAvatar(
    memberId: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color? = null,
    colorHex: String? = null,
) {
    val color = tint
        ?: colorHex?.let(::parseMemberColor)
        ?: remember(memberId) {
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
    val fontScale = LocalDensity.current.fontScale
    val adaptedSize = if (fontScale > 1f) size * fontScale else size
    // Black and white have complementary contrast around this luminance;
    // choose the higher-ratio option for arbitrary saved avatar colors.
    val foreground = if (color.luminance() > 0.18f) Color.Black else Color.White
    Box(
        modifier = modifier
            .size(adaptedSize)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = avatarDescription },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = foreground,
        )
    }
}

private fun parseMemberColor(value: String): Color? {
    val hex = value.trim().removePrefix("#")
    if (hex.length != 6 && hex.length != 8) return null
    return runCatching {
        val raw = hex.toLong(16)
        Color(if (hex.length == 6) raw or 0xFF000000L else raw)
    }.getOrNull()
}
