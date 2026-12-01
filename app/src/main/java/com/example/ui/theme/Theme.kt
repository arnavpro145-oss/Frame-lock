package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FrameLockColorScheme = darkColorScheme(
    primary = WarmAmberGold,
    onPrimary = ObsidianBackground,
    primaryContainer = AmberContainer,
    onPrimaryContainer = WarmAmberGold,
    secondary = EmeraldLock,
    onSecondary = ObsidianBackground,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldLock,
    tertiary = CoralCaution,
    onTertiary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = IvoryText,
    surface = CharcoalSurface,
    onSurface = IvoryText,
    surfaceVariant = ElevatedCharcoal,
    onSurfaceVariant = SlateSecondary,
    outline = SubtleBorder,
    error = CoralError,
    onError = ObsidianBackground
)

private val FrameLockShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun FrameLockTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FrameLockColorScheme,
        typography = FrameLockTypography,
        shapes = FrameLockShapes,
        content = content
    )
}
