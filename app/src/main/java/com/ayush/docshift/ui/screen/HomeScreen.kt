package com.ayush.docshift.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onSelect: (Screen) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tiles = listOf(
        Triple("Vault", "Keep private copies of files on this device.", Screen.DocSafe),
        Triple("Reduce Image Size", "Compress images to a target file size.", Screen.Compress),
        Triple("Resize Image", "Set dimensions in pixels, cm or inches.", Screen.Resize),
        Triple("Reduce PDF Size", "Shrink PDFs to a precise target size.", Screen.PdfCompress),
        Triple("Image → PDF", "Combine images into one PDF.", Screen.ImageToPdf),
        Triple("PDF → Image", "Export PDF pages as images.", Screen.PdfToImage)
    )

    Box(Modifier.fillMaxSize().background(colors.background)) {
        val glow = colors.primary.copy(alpha = if (darkMode) 0.24f else 0.17f)
        Canvas(Modifier.matchParentSize().blur(24.dp)) {
            val radius = size.maxDimension * 0.55f
            val upper = Offset(size.width * 0.88f, size.height * 0.24f)
            val lower = Offset(size.width * 0.12f, size.height * 0.78f)
            drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), upper, radius), radius, upper)
            drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), lower, radius), radius, lower)
        }

        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    // Bound the weighted rows while allowing the page to scroll on short screens.
                    .height(IntrinsicSize.Min)
                    .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp),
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
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .toggleable(darkMode, role = Role.Switch, onValueChange = onDarkModeChange),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Dark mode", style = MaterialTheme.typography.labelMedium)
                            Switch(checked = darkMode, onCheckedChange = null)
                        }
                    }
                    Text(
                        "Simple, private tools for images and PDFs.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant
                    )
                }

                Column(
                    Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    tiles.chunked(2).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { (title, description, screen) ->
                                Card(
                                    onClick = { onSelect(screen) },
                                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 96.dp),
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
                                                        colors.surfaceBright.copy(alpha = 0.78f),
                                                        colors.surface.copy(alpha = 0.58f)
                                                    )
                                                )
                                            )
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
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
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
