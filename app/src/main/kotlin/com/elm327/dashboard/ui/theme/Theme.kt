package com.elm327.dashboard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CockpitColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = CockpitBackground,
    primaryContainer = CockpitSurfaceElevated,
    onPrimaryContainer = TextPrimary,
    secondary = NeonBlue,
    onSecondary = TextPrimary,
    secondaryContainer = CockpitSurface,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonAmber,
    onTertiary = CockpitBackground,
    background = CockpitBackground,
    onBackground = TextPrimary,
    surface = CockpitSurface,
    onSurface = TextPrimary,
    surfaceVariant = CockpitSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CockpitBorder,
    error = NeonCrimson,
    onError = TextPrimary,
)

@Composable
fun ELM327DashTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CockpitColorScheme,
        typography = Typography,
        content = content,
    )
}
