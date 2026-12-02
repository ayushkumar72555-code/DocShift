package com.ayush.docshift.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DocShiftColors = lightColorScheme(
    primary = Purple,
    onPrimary = White,
    primaryContainer = LightPurple,
    onPrimaryContainer = DeepPurple,
    inversePrimary = LightPurple,
    secondary = MutedPurple,
    onSecondary = White,
    secondaryContainer = LightPurple,
    onSecondaryContainer = DeepPurple,
    tertiary = Purple,
    onTertiary = White,
    tertiaryContainer = LightPurple,
    onTertiaryContainer = DeepPurple,
    background = White,
    onBackground = DeepPurple,
    surface = White,
    onSurface = DeepPurple,
    surfaceVariant = LightPurple,
    onSurfaceVariant = MutedPurple,
    surfaceTint = Purple,
    inverseSurface = DeepPurple,
    inverseOnSurface = White,
    error = Purple,
    onError = White,
    errorContainer = LightPurple,
    onErrorContainer = DeepPurple,
    outline = PurpleOutline,
    outlineVariant = LightPurple,
    scrim = DeepPurple,
    surfaceBright = White,
    surfaceDim = LightPurple,
    surfaceContainerLowest = White,
    surfaceContainerLow = PalePurple,
    surfaceContainer = PalePurple,
    surfaceContainerHigh = LightPurple,
    surfaceContainerHighest = LightPurple
)

private val DocShiftShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DocShiftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DocShiftColors,
        typography = DocShiftTypography,
        shapes = DocShiftShapes,
        content = content
    )
}
