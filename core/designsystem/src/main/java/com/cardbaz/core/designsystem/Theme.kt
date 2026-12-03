package com.cardbaz.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val CardBazColorScheme = darkColorScheme(
    primary = CardBazColors.Gold500,
    onPrimary = CardBazColors.Obsidian,
    primaryContainer = CardBazColors.Emerald700,
    onPrimaryContainer = CardBazColors.TextPrimary,
    secondary = CardBazColors.Emerald300,
    onSecondary = CardBazColors.Obsidian,
    background = CardBazColors.Obsidian,
    onBackground = CardBazColors.TextPrimary,
    surface = CardBazColors.Surface,
    onSurface = CardBazColors.TextPrimary,
    surfaceVariant = CardBazColors.SurfaceRaised,
    onSurfaceVariant = CardBazColors.TextSecondary,
    outline = CardBazColors.Gold900,
    error = CardBazColors.Error,
    onError = CardBazColors.Obsidian
)

private val CardBazShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun CardBazTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = CardBazColorScheme,
            typography = CardBazTypography,
            shapes = CardBazShapes,
            content = content
        )
    }
}