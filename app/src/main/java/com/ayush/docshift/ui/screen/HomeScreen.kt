package com.ayush.docshift.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.PhotoSizeSelectSmall
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class HomeTool(
    val title: String,
    val description: String,
    val screen: Screen,
    val icon: ImageVector
)

private val tiles = listOf(
    HomeTool("Vault", "Keep private copies of files on this device.", Screen.DocSafe, Icons.Filled.Folder),
    HomeTool("Reduce Image Size", "Compress images to a target file size.", Screen.Compress, Icons.Filled.PhotoSizeSelectSmall),
    HomeTool("Resize Image", "Set dimensions in pixels, cm or inches.", Screen.Resize, Icons.Filled.Straighten),
    HomeTool("Reduce PDF Size", "Shrink PDFs to a precise target size.", Screen.PdfCompress, Icons.Filled.Compress),
    HomeTool("Image → PDF", "Combine images into one PDF.", Screen.ImageToPdf, Icons.Filled.PictureAsPdf),
    HomeTool("PDF → Image", "Export PDF pages as images.", Screen.PdfToImage, Icons.Filled.PhotoLibrary)
)

@Composable
fun HomeScreen(
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onSelect: (Screen) -> Unit
) {
    val colors = MaterialTheme.colorScheme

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
                IconButton(onClick = { onDarkModeChange(!darkMode) }) {
                    Icon(
                        imageVector = if (darkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                        contentDescription = if (darkMode) "Switch to light mode" else "Switch to dark mode",
                        tint = colors.primary
                    )
                }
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
                                val featured = screen == Screen.DocSafe
                                Card(
                                    onClick = { onSelect(screen) },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    shape = MaterialTheme.shapes.large,
                                    border = BorderStroke(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                colors.primary.copy(alpha = 0.48f),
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
                                                        if (featured) colors.primaryContainer.copy(alpha = 0.92f)
                                                        else colors.surfaceBright.copy(alpha = 0.67f),
                                                        colors.surface.copy(alpha = 0.42f)
                                                    )
                                                )
                                            )
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Box(
                                            Modifier.size(40.dp).background(colors.primaryContainer, MaterialTheme.shapes.small),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(icon, contentDescription = null, tint = colors.onPrimaryContainer)
                                        }
                                        Column(
                                            Modifier.padding(top = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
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
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
