package com.ayush.docshift.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.ayush.docshift.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class ToolTile(
    val title: String,
    val description: String,
    val screen: Screen,
    @DrawableRes val icon: Int
)

@Composable
fun HomeScreen(
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onSelect: (Screen) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tiles = listOf(
        ToolTile("Vault", "Keep private copies of files on this device.", Screen.DocSafe, R.drawable.ic_tile_vault),
        ToolTile("Reduce Image Size", "Compress images to a target file size.", Screen.Compress, R.drawable.ic_tile_compress_image),
        ToolTile("Resize Image", "Set dimensions in pixels, cm or inches.", Screen.Resize, R.drawable.ic_tile_resize),
        ToolTile("Reduce PDF Size", "Shrink PDFs to a precise target size.", Screen.PdfCompress, R.drawable.ic_tile_compress_pdf),
        ToolTile("Image → PDF", "Combine images into one PDF.", Screen.ImageToPdf, R.drawable.ic_tile_image_to_pdf),
        ToolTile("PDF → Image", "Export PDF pages as images.", Screen.PdfToImage, R.drawable.ic_tile_pdf_to_image)
    )

    Box(Modifier.fillMaxSize().background(colors.background)) {
        val glow = colors.primary.copy(alpha = if (darkMode) 0.36f else 0.22f)
        Canvas(Modifier.matchParentSize().blur(24.dp)) {
            val radius = maxOf(size.width, size.height) * 0.55f
            val upper = Offset(size.width * 0.88f, size.height * 0.24f)
            val lower = Offset(size.width * 0.12f, size.height * 0.78f)
            drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), upper, radius), radius, upper)
            drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), lower, radius), radius, lower)
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "DocShift",
                        modifier = Modifier.weight(1f),
                        color = colors.primary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val moonAlpha by animateFloatAsState(
                        if (darkMode) 1f else 0f, tween(180), label = "Theme icon"
                    )
                    val action = if (darkMode) "Switch to light mode" else "Switch to dark mode"
                    IconButton(
                        onClick = { onDarkModeChange(!darkMode) },
                        modifier = Modifier.semantics { contentDescription = action }
                    ) {
                        Box {
                            Icon(Icons.Filled.LightMode, null, tint = colors.primary,
                                modifier = Modifier.graphicsLayer {
                                    alpha = 1f - moonAlpha
                                    rotationZ = -15f * moonAlpha
                                })
                            Icon(Icons.Filled.DarkMode, null, tint = colors.primary,
                                modifier = Modifier.graphicsLayer {
                                    alpha = moonAlpha
                                    rotationZ = 15f * (1f - moonAlpha)
                                })
                        }
                    }
                }
                Text(
                    "Simple, private tools for images and PDFs.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant
                )
            }

            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val rows = tiles.chunked(2)
                val rowGap = 12.dp
                val minimumRowHeight = ((maxHeight - rowGap * (rows.size - 1)) / rows.size)
                    .coerceAtLeast(108.dp)

                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(rowGap)
                ) {
                    rows.forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = minimumRowHeight).height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { (title, description, screen, icon) ->
                                val interactions = remember(screen) { MutableInteractionSource() }
                                val pressed by interactions.collectIsPressedAsState()
                                val scale by animateFloatAsState(
                                    if (pressed) 0.98f else 1f, spring(stiffness = 900f), label = "Tile press"
                                )
                                Card(
                                    onClick = { onSelect(screen) },
                                    interactionSource = interactions,
                                    modifier = Modifier.weight(1f).fillMaxHeight().graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    },
                                    shape = MaterialTheme.shapes.large,
                                    border = BorderStroke(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                colors.primary.copy(alpha = if (pressed) 0.85f else 0.48f),
                                                colors.outlineVariant.copy(alpha = 0.62f)
                                            )
                                        )
                                    ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color.Transparent,
                                        contentColor = colors.onSurface
                                    )
                                ) {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        colors.surfaceBright.copy(alpha = 0.67f),
                                                        colors.surface.copy(alpha = 0.42f)
                                                    )
                                                )
                                            )
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                                    ) {
                                        Icon(
                                            painter = painterResource(icon),
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Text(
                                            title,
                                            color = colors.primary,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
