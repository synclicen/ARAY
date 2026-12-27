package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArayColorScheme = darkColorScheme(
    primary = PurpleHaze500,
    onPrimary = PurpleHaze50,
    primaryContainer = PurpleHaze800,
    onPrimaryContainer = PurpleHaze100,
    secondary = Gold400,
    onSecondary = Gold900,
    secondaryContainer = Gold600,
    onSecondaryContainer = Gold50,
    tertiary = Silver300,
    onTertiary = SurfaceBase,
    background = SurfaceBase,
    onBackground = Silver100,
    surface = SurfaceRaised,
    onSurface = Silver100,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = Silver400,
    outline = Silver300.copy(alpha = 0.16f),
    outlineVariant = Silver300.copy(alpha = 0.10f),
    error = StatusDanger,
    onError = SurfaceBase
)

val ArayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ArayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArayColorScheme,
        typography = ArayTypography,
        shapes = ArayShapes,
        content = content
    )
}
