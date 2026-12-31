package com.ayush.docshift.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun glassFill(): Brush {
    val colors = MaterialTheme.colorScheme
    return remember(colors.surfaceContainer, colors.surface) {
        Brush.verticalGradient(
            0f to colors.surfaceContainer,
            0.55f to colors.surface,
            1f to colors.surface
        )
    }
}

@Composable
internal fun glassBorder(emphasized: Boolean = false): BorderStroke {
    val colors = MaterialTheme.colorScheme
    return remember(colors.primary, colors.outlineVariant, emphasized) {
        BorderStroke(
            1.dp,
            Brush.linearGradient(
                0f to colors.primary.copy(alpha = if (emphasized) 0.85f else 0.50f),
                0.45f to colors.outlineVariant.copy(alpha = 0.40f),
                0.76f to colors.outlineVariant.copy(alpha = 0.32f),
                1f to colors.primary.copy(alpha = if (emphasized) 0.70f else 0.48f)
            )
        )
    }
}

/** A clear face with a narrow specular highlight that responds to touch. */
@Composable
internal fun Modifier.glassLens(pressed: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    val reflection = colors.primary.copy(alpha = if (pressed) 0.23f else 0.12f)
    val face = glassFill()
    return drawWithCache {
        val specular = Brush.linearGradient(
            0f to reflection,
            0.33f to Color.Transparent,
            0.80f to Color.Transparent,
            1f to reflection,
            end = Offset(size.width, size.height)
        )
        onDrawBehind {
            drawRect(face)
            drawRect(specular)
        }
    }
}
