package com.ayush.docshift.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.ayush.docshift.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ayush.docshift.ui.theme.glassBorder
import com.ayush.docshift.ui.theme.glassLens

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
    onSelect: (Screen) -> Unit,
    onGuide: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val defaultTiles = listOf(
        ToolTile("Vault", "Keep private copies of files on this device.", Screen.DocSafe, R.drawable.ic_tile_vault),
        ToolTile("Reduce Image Size", "Compress images to a target file size.", Screen.Compress, R.drawable.ic_tile_compress_image),
        ToolTile("Resize Image", "Set dimensions in pixels, cm or inches.", Screen.Resize, R.drawable.ic_tile_resize),
        ToolTile("Reduce PDF Size", "Shrink PDFs to a precise target size.", Screen.PdfCompress, R.drawable.ic_tile_compress_pdf),
        ToolTile("Image → PDF", "Combine images into one PDF.", Screen.ImageToPdf, R.drawable.ic_tile_image_to_pdf),
        ToolTile("PDF → Image", "Export PDF pages as images.", Screen.PdfToImage, R.drawable.ic_tile_pdf_to_image),
        ToolTile("Organize PDF", "Reorder, rotate, or extract pages.", Screen.PdfOrganize, R.drawable.ic_tile_organize_pdf),
        ToolTile("Merge PDFs", "Combine multiple PDFs in order.", Screen.PdfMerge, R.drawable.ic_tile_merge_pdf),
        ToolTile("Scan to PDF", "Capture and straighten pages.", Screen.ScanToPdf, R.drawable.ic_tile_scan_pdf)
    )
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("home_tile_order", android.content.Context.MODE_PRIVATE) }
    fun stableKey(tile: ToolTile): String = context.resources.getResourceEntryName(tile.icon)
    var tiles by remember(preferences) {
        val byKey = defaultTiles.associateBy(::stableKey)
        val saved = preferences.getString("order", "").orEmpty().split(',').distinct().mapNotNull(byKey::get)
        mutableStateOf(saved + defaultTiles.filterNot { it in saved })
    }
    val gridState = rememberLazyGridState()
    val drag = remember { ReorderDrag() }

    fun persistOrder() {
        preferences.edit().putString("order", tiles.joinToString(",", transform = ::stableKey)).apply()
    }

    fun move(from: Int, to: Int): Boolean {
        if (from !in tiles.indices || to !in tiles.indices || from == to) return false
        tiles = tiles.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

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
                    IconButton(onClick = onGuide) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "DocShift feature guide")
                    }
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
                val extraFontScale = (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
                val tileHeight = 184.dp + 94.dp * extraFontScale
                val vaultHeight = 112.dp + 68.dp * extraFontScale
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize().reorderOnHold(
                        drag = drag,
                        enabled = true,
                        slots = { gridState.reorderSlots() },
                        position = gridState::reorderPosition,
                        isItem = { it is Int },
                        scrollState = gridState,
                        onMove = { from, to -> move(tiles.indexOfFirst { it.icon == from }, tiles.indexOfFirst { it.icon == to }) },
                        onEnd = ::persistOrder
                    ),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        tiles,
                        key = { it.icon },
                        span = { tile -> GridItemSpan(if (tile.screen == Screen.DocSafe) maxLineSpan else 1) }
                    ) { (title, description, screen, icon) ->
                        val isVault = screen == Screen.DocSafe
                        val interactions = remember(screen) { MutableInteractionSource() }
                        val pressed by interactions.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            if (pressed) 0.965f else 1f, spring(dampingRatio = 0.78f, stiffness = 600f), label = "Tile press"
                        )
                        val movement = if (drag.isLifted(icon)) {
                            Modifier.draggedItem(drag, icon, { gridState.reorderPosition(icon) }, horizontal = true)
                        } else Modifier.animateItem()
                        fun shift(offset: Int): Boolean {
                            val index = tiles.indexOfFirst { it.icon == icon }
                            val moved = move(index, index + offset)
                            if (moved) persistOrder()
                            return moved
                        }
                        Card(
                            onClick = { onSelect(screen) },
                            interactionSource = interactions,
                            modifier = movement.fillMaxWidth().height(if (isVault) vaultHeight else tileHeight).semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction("Move tile earlier") { shift(-1) },
                                    CustomAccessibilityAction("Move tile later") { shift(1) }
                                )
                            }.graphicsLayer {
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
                            val content = Modifier.fillMaxSize().glassLens(pressed).padding(16.dp)
                            if (isVault) {
                                Row(content, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TileIcon(icon)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TileText(title, description)
                                    }
                                    TileChevron()
                                }
                            } else {
                                Column(content, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        TileIcon(icon)
                                        TileChevron()
                                    }
                                    TileText(title, description)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TileIcon(@DrawableRes icon: Int) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Icon(painterResource(icon), null, modifier = Modifier.padding(9.dp).size(25.dp))
    }
}

@Composable
private fun TileChevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
    )
}

@Composable
private fun TileText(title: String, description: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(
        description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 3, overflow = TextOverflow.Ellipsis
    )
}
