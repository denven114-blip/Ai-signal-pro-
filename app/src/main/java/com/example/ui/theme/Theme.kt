package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AISignalProTheme(
    accentColor: Color = HyperRed,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentColor,
        onPrimary = PureWhite,
        primaryContainer = accentColor.copy(alpha = 0.20f),
        onPrimaryContainer = PureWhite,
        secondary = SoftWhite,
        onSecondary = ObsidianBlack,
        secondaryContainer = SurfaceElevated,
        onSecondaryContainer = SoftWhite,
        tertiary = Ema9Cyan,
        onTertiary = ObsidianBlack,
        background = ObsidianBlack,
        onBackground = PureWhite,
        surface = SurfaceDark,
        onSurface = PureWhite,
        surfaceVariant = SurfaceElevated,
        onSurfaceVariant = MutedSlate,
        surfaceContainerLowest = ObsidianBlack,
        surfaceContainerLow = SurfaceDark,
        surfaceContainer = SurfaceElevated,
        surfaceContainerHigh = SurfaceOverlay,
        outline = SurfaceBorder,
        outlineVariant = SurfaceBorder.copy(alpha = 0.6f),
        error = BearRed,
        onError = PureWhite
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
