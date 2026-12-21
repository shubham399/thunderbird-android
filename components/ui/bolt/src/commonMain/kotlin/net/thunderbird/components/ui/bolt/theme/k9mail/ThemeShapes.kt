package net.thunderbird.components.ui.bolt.theme.k9mail

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import net.thunderbird.components.ui.bolt.theme.ThemeShapes

// Rounder than the default shapes, for K-9's softer look.
internal val k9ThemeShapes = ThemeShapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
