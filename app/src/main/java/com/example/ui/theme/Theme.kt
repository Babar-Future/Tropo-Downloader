package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ObsidianColorScheme = darkColorScheme(
    primary = CrimsonPulse,
    onPrimary = AlabasterText,
    primaryContainer = CrimsonPulseDark,
    onPrimaryContainer = AlabasterText,
    secondary = CyanPulse,
    onSecondary = ObsidianVoid,
    secondaryContainer = CyanPulseDark,
    onSecondaryContainer = CyanPulse,
    tertiary = AmberGold,
    onTertiary = ObsidianVoid,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberGold,
    background = ObsidianVoid,
    onBackground = AlabasterText,
    surface = ObsidianSurface,
    onSurface = AlabasterText,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = SlateText,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceBright,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = SlateDim,
    error = CoralError,
    onError = ObsidianVoid,
    errorContainer = CoralErrorContainer,
    onErrorContainer = CoralError
)

private val ClipVaultShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClipVaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ObsidianColorScheme,
        typography = ClipVaultTypography,
        shapes = ClipVaultShapes,
        content = content
    )
}
