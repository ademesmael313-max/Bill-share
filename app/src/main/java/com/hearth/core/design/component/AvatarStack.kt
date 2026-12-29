package com.hearth.core.design.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.domain.model.Member
import kotlin.math.roundToInt

/**
 * AvatarStack: overlapping member avatars with a "+N" overflow circle.
 * Each newly inserted member gets a spring entrance; existing keyed avatars
 * retain their animation state while the list changes.
 */
@Composable
fun AvatarStack(
    members: List<Member>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 4,
    avatarSize: Dp = 36.dp,
    overlap: Dp = 10.dp,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val inspectionMode = LocalInspectionMode.current
    if (members.isEmpty()) return
    val visible = members.take(maxVisible.coerceAtLeast(1))
    val overflow = members.size - visible.size
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        visible.forEachIndexed { index, member ->
            key(member.id) {
                val entrance = remember(member.id, inspectionMode) {
                    Animatable(if (inspectionMode) 1f else 0f)
                }
                LaunchedEffect(member.id, animationsEnabled) {
                    entrance.animateTo(
                        targetValue = 1f,
                        animationSpec = HearthMotion.springOrSnap<Float>(
                            animationsEnabled,
                            HearthMotion.QuickSpring,
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (-overlap.toPx() * index).roundToInt(),
                                y = 0,
                            )
                        }
                        .graphicsLayer {
                            val progress = entrance.value
                            scaleX = progress
                            scaleY = progress
                            alpha = progress.coerceIn(0f, 1f)
                            translationY = (1f - progress) * avatarSize.toPx()
                        },
                ) {
                    MemberAvatar(
                        memberId = member.id,
                        name = member.name,
                        colorHex = member.colorHex,
                        size = avatarSize,
                    )
                }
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
