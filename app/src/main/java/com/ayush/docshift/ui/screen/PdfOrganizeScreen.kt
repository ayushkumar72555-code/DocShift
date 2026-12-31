package com.ayush.docshift.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ayush.docshift.pdf.OrganizedPage
import com.ayush.docshift.pdf.PdfOrganizer
import com.ayush.docshift.storage.DownloadSaver
import com.ayush.docshift.util.FileInfoUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun PdfOrganizeScreen(initialPdf: Uri? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val drag = remember { ReorderDrag() }
    val undo = rememberRemovalUndo()
    var source by remember { mutableStateOf<File?>(null) }
    val previews = remember(source) { EditorPreviewCache<Int>() }
    var sourceName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var pages by remember { mutableStateOf<List<OrganizedPage>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var exportTotal by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(source) {
        val opened = source
        onDispose { opened?.delete() }
    }
    LaunchedEffect(result) {
        if (result != null) listState.animateScrollToItem(1)
    }

    fun reset(count: Int) {
        undo.discard()
        pages = List(count) { OrganizedPage(it) }
        selected = emptySet()
        result = null
    }

    fun move(key: Int, destination: Int) {
        if (working) return
        val from = pages.indexOfFirst { it.sourceIndex == key }
        if (from < 0 || from == destination || destination !in pages.indices) return
        pages = pages.toMutableList().apply { add(destination, removeAt(from)) }
        result = null
    }

    fun removePage(key: Int) {
        if (working || pages.size <= 1) return
        val index = pages.indexOfFirst { it.sourceIndex == key }
        if (index < 0) return
        val page = pages[index]
        val wasSelected = key in selected
        pages = pages.filterNot { it.sourceIndex == key }
        selected = selected - key
        result = null
        undo.offer("Page removed") {
            pages = pages.toMutableList().apply { add(index.coerceAtMost(size), page) }
            if (wasSelected) selected = selected + key
            result = null
        }
    }

    fun openPdf(uri: Uri) {
        if (working) return
        undo.discard()
        working = true
        exportTotal = 0
        scope.launch {
            var temporary: File? = null
            try {
                val opened = withContext(Dispatchers.IO) {
                    val file = File.createTempFile("organize_source_", ".pdf", context.cacheDir)
                    temporary = file
                    val count = PdfOrganizer.open(context.contentResolver, uri, file)
                    val name = runCatching { FileInfoUtils.getFileName(context.contentResolver, uri) }.getOrNull()
                    Triple(file, count, name ?: "Selected PDF")
                }
                source = opened.first
                pageCount = opened.second
                sourceName = opened.third
                reset(pageCount)
                listState.scrollToItem(0)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "Could not open the PDF."
            } finally {
                if (temporary != source) temporary?.delete()
                working = false
            }
        }
    }
    LaunchedEffect(initialPdf) { initialPdf?.let(::openPdf) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(::openPdf) }

    fun export(extract: Boolean) {
        val input = source ?: return
        if (working) return
        val outputPages = if (extract) pages.filter { it.sourceIndex in selected } else pages
        if (outputPages.isEmpty()) return
        undo.discard()
        working = true
        progress = 0
        exportTotal = outputPages.size
        result = null
        scope.launch {
            var output: File? = null
            try {
                result = withContext(Dispatchers.IO) {
                    val prefix = if (extract) "DocShift_extracted_" else "DocShift_organized_"
                    val file = File.createTempFile(prefix, ".pdf", context.cacheDir)
                    output = file
                    PdfOrganizer.export(input, outputPages, file) { rendered ->
                        scope.launch { progress = rendered }
                    }
                    file
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "Could not export the PDF."
            } finally {
                if (output != result) output?.delete()
                working = false
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            Box(Modifier.statusBarsPadding()) { DocShiftHeader("Organize PDF", onBack = onBack) }
        },
        bottomBar = {
            if (source != null) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrimaryAction("Export PDF", !working && pages.isNotEmpty(), Modifier.weight(1f)) { export(false) }
                        SecondaryAction("Extract (${selected.size})", !working && selected.isNotEmpty(), Modifier.weight(1f)) { export(true) }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).reorderOnHold(
                drag = drag,
                enabled = !working,
                slots = listState::reorderSlots,
                position = listState::reorderPosition,
                isItem = { it is Int },
                scrollState = listState,
                onMove = { from, to -> move(from as Int, pages.indexOfFirst { it.sourceIndex == to }) }
            ),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "document") {
                SectionCard(sourceName.ifBlank { "Open a PDF" }) {
                    Text("Exports are flattened copies. Searchable text, links, and forms won’t carry over.")
                    if (source != null) {
                        Text("Hold and drag to reorder. Swipe right to remove.", style = MaterialTheme.typography.bodySmall)
                    }
                    SecondaryAction(if (source == null) "Select PDF" else "Change PDF", !working) {
                        picker.launch("application/pdf")
                    }
                    if (working) {
                        if (exportTotal > 0) {
                            ProgressBlock(progress, exportTotal, "Exporting $progress of $exportTotal pages")
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            result?.let { file ->
                item(key = "result") {
                    SectionCard("PDF ready") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SaveFilesButton(listOf(file), Modifier.weight(1f))
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                onClick = {
                                    val uri = FileProvider.getUriForFile(context, context.packageName + ".provider", file)
                                    DownloadSaver.share(context, uri)
                                }
                            ) { Text("Share") }
                        }
                    }
                }
            }
            source?.let { file ->
                item(key = "controls") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${pages.size} pages · Select to extract", Modifier.weight(1f))
                        TextButton(onClick = { reset(pageCount) }, enabled = !working) { Text("Reset pages") }
                    }
                }
                itemsIndexed(pages, key = { _, page -> page.sourceIndex }) { position, page ->
                    val key = page.sourceIndex
                    val movement = if (drag.isLifted(key)) {
                        Modifier.draggedItem(drag, key, { listState.reorderPosition(key) })
                    } else Modifier.animateItem()
                    Box(movement) {
                        SwipeRightToRemove(!working && drag.key == null && pages.size > 1, { removePage(key) }) {
                            SectionCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PageThumbnail(file, page, previews)
                                    Column(Modifier.weight(1f)) {
                                        Text("Page ${position + 1}", style = MaterialTheme.typography.titleMedium)
                                        Text("Original ${key + 1} · ${page.rotation}°", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Icon(Icons.Default.DragHandle, "Hold and drag to reorder")
                                    Checkbox(
                                        checked = key in selected,
                                        enabled = !working,
                                        modifier = Modifier.semantics { contentDescription = "Select page ${position + 1} for extraction" },
                                        onCheckedChange = { checked ->
                                            selected = if (checked) selected + key else selected - key
                                        }
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    IconButton(onClick = { move(key, position - 1) }, enabled = !working && position > 0) {
                                        Icon(Icons.Default.ArrowUpward, "Move page up")
                                    }
                                    IconButton(onClick = { move(key, position + 1) }, enabled = !working && position < pages.lastIndex) {
                                        Icon(Icons.Default.ArrowDownward, "Move page down")
                                    }
                                    IconButton(onClick = {
                                        pages = pages.map { if (it.sourceIndex == key) it.copy(rotation = (it.rotation + 90) % 360) else it }
                                        result = null
                                    }, enabled = !working) { Icon(Icons.Default.RotateRight, "Rotate page clockwise") }
                                    IconButton(onClick = { removePage(key) }, enabled = !working && pages.size > 1) {
                                        Icon(Icons.Default.DeleteOutline, "Remove page from copy")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Organize PDF") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun PageThumbnail(source: File, page: OrganizedPage, cache: EditorPreviewCache<Int>) {
    val preview by rememberEditorPreview(cache, page.sourceIndex) {
        EditorPreview(bitmap = runCatching { PdfOrganizer.thumbnail(source, page.sourceIndex) }.getOrNull())
    }
    Box(
        Modifier.size(64.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        preview?.bitmap?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(4.dp).graphicsLayer { rotationZ = page.rotation.toFloat() })
        }
    }
}
