package com.ayush.docshift.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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

private val DarkBackground = Color(0xFF190F23)
private val DarkSurface = Color(0xFF23152F)
private val DarkContainer = Color(0xFF30203E)
private val DarkContainerHigh = Color(0xFF402951)
private val DarkAccent = Color(0xFFDABDFF)
private val DarkMuted = Color(0xFFD3BDE5)

private val DocShiftDarkColors = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DeepPurple,
    primaryContainer = DarkContainerHigh,
    onPrimaryContainer = LightPurple,
    inversePrimary = Purple,
    secondary = DarkMuted,
    onSecondary = DeepPurple,
    secondaryContainer = DarkContainerHigh,
    onSecondaryContainer = LightPurple,
    tertiary = DarkAccent,
    onTertiary = DeepPurple,
    tertiaryContainer = DarkContainerHigh,
    onTertiaryContainer = LightPurple,
    background = DarkBackground,
    onBackground = White,
    surface = DarkSurface,
    onSurface = White,
    surfaceVariant = DarkContainerHigh,
    onSurfaceVariant = DarkMuted,
    surfaceTint = DarkAccent,
    inverseSurface = LightPurple,
    inverseOnSurface = DeepPurple,
    error = DarkAccent,
    onError = DeepPurple,
    errorContainer = DarkContainerHigh,
    onErrorContainer = LightPurple,
    outline = Color(0xFFAC94BE),
    outlineVariant = Color(0xFF6B527E),
    scrim = DarkBackground,
    surfaceBright = DarkContainerHigh,
    surfaceDim = DarkBackground,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkContainer,
    surfaceContainerHigh = DarkContainerHigh,
    surfaceContainerHighest = DarkContainerHigh
)

private val DocShiftShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DocShiftTheme(darkMode: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkMode) DocShiftDarkColors else DocShiftColors,
        typography = DocShiftTypography,
        shapes = DocShiftShapes,
        content = content
    )
}
