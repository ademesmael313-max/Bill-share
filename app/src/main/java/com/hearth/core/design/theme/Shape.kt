package com.hearth.core.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Hearth corner-radius tokens. */
object HearthRadius {
    val Small = 8.dp
    val Medium = 16.dp
    val Large = 24.dp
    val ExtraLarge = 32.dp
}

/** Material 3 shapes mapped to the Hearth radius tokens. */
val HearthShapes = Shapes(
    extraSmall = RoundedCornerShape(HearthRadius.Small),
    small = RoundedCornerShape(HearthRadius.Small),
    medium = RoundedCornerShape(HearthRadius.Medium),
    large = RoundedCornerShape(HearthRadius.Large),
    extraLarge = RoundedCornerShape(HearthRadius.ExtraLarge),
)
