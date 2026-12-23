package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ReelboxDarkColorScheme = darkColorScheme(
    primary = AmberCoral,
    onPrimary = OnAmberCoral,
    primaryContainer = AmberCoralDeep,
    onPrimaryContainer = AmberCoralSoft,
    secondary = SlateMist,
    onSecondary = ObsidianCanvas,
    secondaryContainer = SlateMistContainer,
    onSecondaryContainer = OnSlateMistContainer,
    tertiary = HorizonTeal,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = HorizonTealContainer,
    onTertiaryContainer = HorizonTeal,
    background = ObsidianCanvas,
    onBackground = CinemaIvory,
    surface = ObsidianSurface,
    onSurface = CinemaIvory,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = CinemaMuted,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = ObsidianOutline,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = CrimsonError,
    onError = ObsidianCanvas,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonError,
)

private val ReelboxLightColorScheme = lightColorScheme(
    primary = AmberCoralLight,
    onPrimary = LightSurface,
    primaryContainer = AmberCoralSoft,
    onPrimaryContainer = OnAmberCoral,
    secondary = SlateMistContainer,
    onSecondary = LightSurface,
    background = LightCanvas,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMuted,
    outline = LightOutline,
    outlineVariant = LightSurfaceVariant,
)

val ReelboxShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ReelboxTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ReelboxDarkColorScheme else ReelboxLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ReelboxTypography,
        shapes = ReelboxShapes,
        content = content,
    )
}
