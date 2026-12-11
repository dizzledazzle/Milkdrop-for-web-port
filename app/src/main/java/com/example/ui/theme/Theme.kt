package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MilkDropDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBg,
    primaryContainer = Color(0xFF123645),
    onPrimaryContainer = NeonCyan,
    secondary = ElectricMagenta,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF331847),
    onSecondaryContainer = ElectricMagenta,
    tertiary = MintPulse,
    onTertiary = ObsidianBg,
    error = SolarCoral,
    onError = Color.White,
    background = ObsidianBg,
    onBackground = StarlightText,
    surface = DeepSpaceSurface,
    onSurface = StarlightText,
    surfaceVariant = StudioElevated,
    onSurfaceVariant = MutedSlate,
    outline = StudioBorder
)

@Composable
fun MilkDropTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MilkDropDarkColorScheme,
        typography = StudioTypography,
        content = content
    )
}
