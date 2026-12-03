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
    primary = Blue,
    onPrimary = White,
    primaryContainer = LightBlue,
    onPrimaryContainer = DeepBlue,
    inversePrimary = LightBlue,
    secondary = MutedBlue,
    onSecondary = White,
    secondaryContainer = LightBlue,
    onSecondaryContainer = DeepBlue,
    tertiary = Blue,
    onTertiary = White,
    tertiaryContainer = LightBlue,
    onTertiaryContainer = DeepBlue,
    background = Color(0xFFF5FAFF),
    onBackground = DeepBlue,
    surface = White,
    onSurface = DeepBlue,
    surfaceVariant = LightBlue,
    onSurfaceVariant = MutedBlue,
    surfaceTint = Blue,
    inverseSurface = DeepBlue,
    inverseOnSurface = White,
    error = Color(0xFFBA1A1A),
    onError = White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = BlueOutline,
    outlineVariant = LightBlue,
    scrim = DeepBlue,
    surfaceBright = White,
    surfaceDim = LightBlue,
    surfaceContainerLowest = White,
    surfaceContainerLow = PaleBlue,
    surfaceContainer = PaleBlue,
    surfaceContainerHigh = LightBlue,
    surfaceContainerHighest = LightBlue
)

private val DarkBackground = Color(0xFF000000)
private val DarkSurface = Color(0xFF060A10)
private val DarkContainer = Color(0xFF0D141E)
private val DarkContainerHigh = Color(0xFF162232)
private val DarkAccent = Color(0xFF7FC2FF)
private val DarkMuted = Color(0xFFADC1D4)

private val DocShiftDarkColors = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DeepBlue,
    primaryContainer = DarkContainerHigh,
    onPrimaryContainer = LightBlue,
    inversePrimary = Blue,
    secondary = DarkMuted,
    onSecondary = DeepBlue,
    secondaryContainer = DarkContainerHigh,
    onSecondaryContainer = LightBlue,
    tertiary = DarkAccent,
    onTertiary = DeepBlue,
    tertiaryContainer = DarkContainerHigh,
    onTertiaryContainer = LightBlue,
    background = DarkBackground,
    onBackground = White,
    surface = DarkSurface,
    onSurface = White,
    surfaceVariant = DarkContainerHigh,
    onSurfaceVariant = DarkMuted,
    surfaceTint = DarkAccent,
    inverseSurface = LightBlue,
    inverseOnSurface = DeepBlue,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF551F1B),
    errorContainer = Color(0xFF431C27),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF7D96AD),
    outlineVariant = Color(0xFF354959),
    scrim = DarkBackground,
    surfaceBright = DarkContainerHigh,
    surfaceDim = DarkBackground,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkContainer,
    surfaceContainerHigh = DarkContainerHigh,
    surfaceContainerHighest = DarkContainerHigh
)

internal val DocShiftCornerRadius = 20.dp
private val DocShiftShape = RoundedCornerShape(DocShiftCornerRadius)

private val DocShiftShapes = Shapes(
    extraSmall = DocShiftShape,
    small = DocShiftShape,
    medium = DocShiftShape,
    large = DocShiftShape,
    extraLarge = DocShiftShape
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
