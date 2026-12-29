package com.hearth.core.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import com.hearth.domain.model.Member
import kotlin.math.roundToInt

/**
 * AvatarStack: overlapping member avatars with a "+N" overflow circle.
 * Shows at most [maxVisible] avatars, then the remaining count.
 */
@Composable
fun AvatarStack(
    members: List<Member>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 4,
    avatarSize: Dp = 36.dp,
    overlap: Dp = 10.dp,
) {
    if (members.isEmpty()) return
    val visible = members.take(maxVisible)
    val overflow = members.size - visible.size
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        visible.forEachIndexed { index, member ->
            Box(
                modifier = Modifier.offset {
                    IntOffset(
                        x = (-overlap.toPx() * index).roundToInt(),
                        y = 0,
                    )
                },
            ) {
                MemberAvatar(
                    memberId = member.id,
                    name = member.name,
                    size = avatarSize,
                )
            }
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (-overlap.toPx() * visible.size).roundToInt(),
                            y = 0,
                        )
                    }
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+$overflow",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
