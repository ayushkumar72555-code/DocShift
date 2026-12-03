package com.ayush.docshift.ui.screen

import android.content.ContentResolver
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.FileProvider
import com.ayush.docshift.pdf.ImageToPdfConverter
import com.ayush.docshift.storage.DownloadSaver
import com.ayush.docshift.util.BitmapUtils
import com.ayush.docshift.util.FileInfoUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class ImagePage(val id: Long, val uri: Uri)

@Composable
fun ImageToPdfScreen(contentResolver: ContentResolver, cacheDir: File, initialUris: List<Uri> = emptyList(), onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val drag = remember { ReorderDrag() }
    val undo = rememberRemovalUndo()
    val previews = remember(contentResolver) { EditorPreviewCache<Uri>() }
    var images by remember { mutableStateOf<List<ImagePage>>(emptyList()) }
    var nextId by remember { mutableLongStateOf(0L) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var saveConfirmed by rememberSaveConfirmation(resultFile)
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var fileNameInput by remember { mutableStateOf("") }
    var pageFormat by remember { mutableStateOf(ImageToPdfConverter.PageFormat.A4Portrait) }
    var marginPx by remember { mutableStateOf(19) }

    fun clearResult() {
        resultFile = null
        pendingFile = null
    }

    fun setImages(selection: List<ImagePage>) {
        images = selection
        clearResult()
    }

    fun move(from: Long, to: Long) {
        if (isProcessing || from == to) return
        val start = images.indexOfFirst { it.id == from }
        val end = images.indexOfFirst { it.id == to }
        if (start >= 0 && end >= 0) setImages(images.toMutableList().apply { add(end, removeAt(start)) })
    }

    fun remove(page: ImagePage) {
        val index = images.indexOf(page)
        if (isProcessing || index < 0) return
        setImages(images - page)
        undo.offer("Image removed") {
            setImages(images.toMutableList().apply { add(index.coerceAtMost(size), page) })
        }
    }

    fun convert() {
        if (images.isEmpty() || isProcessing) return
        undo.discard()
        val selection = images
        val uris = selection.map { it.uri }
        val format = pageFormat
        val margin = marginPx
        isProcessing = true
        progress = 0
        clearResult()
        scope.launch {
            try {
                val pdf = withContext(Dispatchers.IO) {
                    ImageToPdfConverter.convert(
                        resolver = contentResolver,
                        imageUris = uris,
                        outputDir = cacheDir,
                        fileName = "DocShift_" + System.currentTimeMillis(),
                        pageFormat = format,
                        marginPx = margin
                    ) { current, _ ->
                        scope.launch(Dispatchers.Main.immediate) { progress = current }
                    }
                }
                // Another share intent can change the selection during export.
                if (images == selection) resultFile = pdf
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Image to PDF failed: " + (e.message ?: "Unknown error"),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                isProcessing = false
            }
        }
    }

    LaunchedEffect(initialUris) {
        if (initialUris.isNotEmpty()) {
            undo.discard()
            setImages(initialUris.map { ImagePage(nextId++, it) })
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) {
        if (it.isNotEmpty() && !isProcessing) setImages(images + it.map { uri -> ImagePage(nextId++, uri) })
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = { Box(Modifier.statusBarsPadding()) { DocShiftHeader("Combine to PDF", onBack = onBack) } }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).reorderOnHold(
                drag = drag,
                enabled = !isProcessing,
                slots = listState::reorderSlots,
                position = listState::reorderPosition,
                isItem = { it is Long },
                scrollState = listState,
                onMove = { from, to -> move(from as Long, to as Long) }
            ),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "images") {
                SectionCard("Images") {
                    if (images.isEmpty()) {
                        Text("Select one or more images to create a PDF.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Hold and drag to set page order. Swipe right to remove.", style = MaterialTheme.typography.bodySmall)
                    }
                    SecondaryAction(if (images.isEmpty()) "Select images" else "Add images", !isProcessing) { picker.launch("image/*") }
                }
            }
            itemsIndexed(images, key = { _, page -> page.id }) { index, page ->
                val preview by rememberEditorPreview(previews, page.uri) {
                    val name = runCatching { FileInfoUtils.getFileName(contentResolver, page.uri) }.getOrNull()
                    val bitmap = runCatching { BitmapUtils.decodeSafe(contentResolver, page.uri, 160) }.getOrNull()
                    EditorPreview(name, bitmap)
                }
                val movement = if (drag.isLifted(page.id)) {
                    Modifier.draggedItem(drag, page.id, { listState.reorderPosition(page.id) })
                } else Modifier.animateItem()
                Box(movement) {
                    SwipeRightToRemove(!isProcessing && drag.key == null, { remove(page) }) {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val bitmap = preview?.bitmap
                                if (bitmap == null) {
                                    Icon(Icons.Default.Image, null, Modifier.size(44.dp))
                                } else {
                                    Image(bitmap.asImageBitmap(), null,
                                        Modifier.size(44.dp).clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Page ${index + 1}", style = MaterialTheme.typography.labelLarge)
                                    preview?.name?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                }
                                Icon(Icons.Default.DragHandle, "Hold and drag to reorder")
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                IconButton(onClick = { images.getOrNull(index - 1)?.let { move(page.id, it.id) } },
                                    enabled = !isProcessing && index > 0) { Icon(Icons.Default.ArrowUpward, "Move image up") }
                                IconButton(onClick = { images.getOrNull(index + 1)?.let { move(page.id, it.id) } },
                                    enabled = !isProcessing && index < images.lastIndex) { Icon(Icons.Default.ArrowDownward, "Move image down") }
                                IconButton(onClick = { remove(page) }, enabled = !isProcessing) {
                                    Icon(Icons.Default.Close, "Remove image from PDF")
                                }
                            }
                        }
                    }
                }
            }
            item(key = "layout") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionCard("Page layout") {
                        Text("PAGE FORMAT", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(ImageToPdfConverter.PageFormat.A4Portrait, ImageToPdfConverter.PageFormat.Letter, ImageToPdfConverter.PageFormat.Original).forEach { format ->
                                val label = when (format) { ImageToPdfConverter.PageFormat.A4Portrait -> "A4"; ImageToPdfConverter.PageFormat.Letter -> "Letter"; ImageToPdfConverter.PageFormat.Original -> "Original" }
                                FilterChip(
                                    selected = pageFormat == format,
                                    onClick = {
                                        if (pageFormat != format) {
                                            pageFormat = format
                                            clearResult()
                                        }
                                    },
                                    label = { Text(label) },
                                    enabled = !isProcessing,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text("MARGINS", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "None", 19 to "Narrow", 38 to "Standard").forEach { (pixels, label) ->
                                FilterChip(
                                    selected = marginPx == pixels,
                                    onClick = {
                                        if (marginPx != pixels) {
                                            marginPx = pixels
                                            clearResult()
                                        }
                                    },
                                    label = { Text(label) },
                                    enabled = !isProcessing,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    SavedPresets(
                        PresetTool.ImageToPdf, mapOf("format" to pageFormat.name, "margin" to marginPx.toString()),
                        enabled = !isProcessing
                    ) { preset ->
                        pageFormat = ImageToPdfConverter.PageFormat.entries.firstOrNull { it.name == preset.optString("format") } ?: pageFormat
                        marginPx = preset.optString("margin").toIntOrNull() ?: marginPx
                        clearResult()
                    }
                    if (isProcessing) SectionCard("Progress") { ProgressBlock(progress, images.size, "Processing " + progress + " of " + images.size) }
                    if (resultFile == null && !isProcessing) PrimaryAction("Create PDF", images.isNotEmpty(), onClick = ::convert)
                    resultFile?.let { file ->
                        SectionCard("Result") {
                            Text("PDF created successfully", fontWeight = FontWeight.SemiBold)
                            Text(file.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { pendingFile = file; fileNameInput = file.nameWithoutExtension }, Modifier.weight(1f), enabled = !saveConfirmed, shape = MaterialTheme.shapes.medium) { SaveLabel(saveConfirmed) }
                                OutlinedButton(onClick = { DownloadSaver.share(context, FileProvider.getUriForFile(context, context.packageName + ".provider", file)) }, Modifier.weight(1f), shape = MaterialTheme.shapes.medium) { Text("Share") }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingFile?.let { original ->
        val extension = original.extension
        AlertDialog(
            onDismissRequest = { pendingFile = null },
            title = { Text("Save PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a file name before saving.")
                    OutlinedTextField(
                        value = fileNameInput,
                        onValueChange = { fileNameInput = it.replace(Regex("""[\\/:*?"<>|]"""), "") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("File name") }
                    )
                    Text("." + extension, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val safeName = fileNameInput.trim()
                    if (safeName.isNotEmpty()) {
                        val renamed = File(original.parent, safeName + "." + extension)
                        val savedFile = if (renamed.absolutePath == original.absolutePath) {
                            original
                        } else {
                            runCatching {
                                original.copyTo(renamed, overwrite = true)
                                renamed
                            }.getOrElse { original }
                        }
                        runCatching {
                            DownloadSaver.save(context, savedFile)
                        }.onSuccess {
                            saveConfirmed = true
                            Toast.makeText(context, "Saved as " + safeName + "." + extension, Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(
                                context,
                                "Save failed: " + (it.message ?: "Unknown error"),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        if (savedFile != original) savedFile.delete()
                    }
                    pendingFile = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { pendingFile = null }) { Text("Cancel") } }
        )
    }
}
