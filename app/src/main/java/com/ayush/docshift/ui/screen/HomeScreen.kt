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
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.ayush.docshift.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ayush.docshift.ui.theme.glassBorder
import com.ayush.docshift.ui.theme.glassFill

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

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 720.dp)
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
                        color = colors.onBackground,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    val moonAlpha by animateFloatAsState(
                        if (darkMode) 1f else 0f, tween(180), label = "Theme icon"
                    )
                    val action = if (darkMode) "Switch to light mode" else "Switch to dark mode"
                    Surface(
                        color = colors.surfaceContainer,
                        shape = MaterialTheme.shapes.extraLarge,
                        border = glassBorder()
                    ) {
                        IconButton(
                            onClick = { onDarkModeChange(!darkMode) },
                            modifier = Modifier.semantics { contentDescription = action }
                        ) {
                            Box {
                                Icon(
                                    Icons.Filled.LightMode, null, tint = colors.primary,
                                    modifier = Modifier.graphicsLayer {
                                        alpha = 1f - moonAlpha
                                        rotationZ = -15f * moonAlpha
                                    }
                                )
                                Icon(
                                    Icons.Filled.DarkMode, null, tint = colors.primary,
                                    modifier = Modifier.graphicsLayer {
                                        alpha = moonAlpha
                                        rotationZ = 15f * (1f - moonAlpha)
                                    }
                                )
                            }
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
                val columns = if (maxWidth < 280.dp || LocalDensity.current.fontScale >= 1.5f) 1 else 2
                val rows = tiles.chunked(columns)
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
                                    if (pressed) 0.965f else 1f, spring(dampingRatio = 0.78f, stiffness = 600f), label = "Tile press"
                                )
                                Card(
                                    onClick = { onSelect(screen) },
                                    interactionSource = interactions,
                                    modifier = Modifier.weight(1f).fillMaxHeight().graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    },
                                    shape = MaterialTheme.shapes.large,
                                    border = glassBorder(emphasized = pressed),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color.Transparent,
                                        contentColor = colors.onSurface
                                    )
                                ) {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .background(glassFill())
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = MaterialTheme.shapes.medium,
                                                color = colors.primaryContainer,
                                                contentColor = colors.onPrimaryContainer
                                            ) {
                                                Icon(painterResource(icon), null, modifier = Modifier.padding(9.dp).size(25.dp))
                                            }
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        }
                                        Text(
                                            title,
                                            color = colors.onSurface,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
