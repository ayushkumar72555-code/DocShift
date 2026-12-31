package com.ayush.docshift.ui.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ayush.docshift.pdf.PdfOrganizer
import com.ayush.docshift.storage.DownloadSaver
import com.ayush.docshift.util.FileInfoUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun PdfMergeScreen(initialPdfs: List<Uri> = emptyList(), onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val drag = remember { ReorderDrag() }
    val undo = rememberRemovalUndo()
    val previews = remember { EditorPreviewCache<Uri>() }
    var documents by remember { mutableStateOf(initialPdfs.distinct()) }
    var mergeJob by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val working = mergeJob != null

    LaunchedEffect(result) {
        if (result != null) listState.animateScrollToItem(1)
    }

    fun updateSelection(newSelection: List<Uri>) {
        if (mergeJob != null || newSelection == documents) return
        documents = newSelection
        result = null
    }

    fun move(index: Int, offset: Int) {
        val destination = index + offset
        if (index !in documents.indices || destination !in documents.indices) return
        updateSelection(documents.toMutableList().apply { add(destination, removeAt(index)) })
    }

    fun remove(uri: Uri) {
        val index = documents.indexOf(uri)
        if (mergeJob != null || index < 0) return
        updateSelection(documents - uri)
        undo.offer("PDF removed") {
            if (uri !in documents) {
                updateSelection(documents.toMutableList().apply { add(index.coerceAtMost(size), uri) })
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { selected ->
        updateSelection((documents + selected).distinct())
    }

    fun merge() {
        if (documents.size < 2 || mergeJob != null) return
        undo.discard()
        val sources = documents
        progress = 0
        total = 0
        result = null
        mergeJob = scope.launch {
            var temporary: File? = null
            try {
                result = withContext(Dispatchers.IO) {
                    val output = File.createTempFile("DocShift_merged_", ".pdf", context.cacheDir)
                    temporary = output
                    PdfOrganizer.merge(context.contentResolver, sources, context.cacheDir, output) { done, count ->
                        withContext(Dispatchers.Main.immediate) {
                            progress = done
                            total = count
                        }
                    }
                    output
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "Could not merge the PDFs."
            } finally {
                if (temporary != result) temporary?.delete()
                mergeJob = null
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            Box(Modifier.statusBarsPadding()) { DocShiftHeader("Merge PDFs", onBack = onBack) }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (working) {
                        if (total == 0) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text("Opening PDFs…", style = MaterialTheme.typography.bodySmall)
                        } else {
                            ProgressBlock(progress, total, "Merging $progress of $total pages")
                        }
                        SecondaryAction("Cancel merge") { mergeJob?.cancel() }
                    } else {
                        PrimaryAction("Merge ${documents.size} PDFs", documents.size >= 2, onClick = ::merge)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).reorderOnHold(
                drag = drag,
                enabled = !working,
                slots = listState::reorderSlots,
                position = listState::reorderPosition,
                isItem = { key -> documents.any { it.toString() == key } },
                scrollState = listState,
                onMove = { from, to ->
                    val index = documents.indexOfFirst { it.toString() == from }
                    val target = documents.indexOfFirst { it.toString() == to }
                    move(index, target - index)
                }
            ),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "selection") {
                SectionCard("PDF order") {
                    Text("Add at least two PDFs. The files are merged in the order shown.")
                    if (documents.isNotEmpty()) {
                        Text("Hold and drag to reorder. Swipe right to remove.", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "The merged copy is flattened. Searchable text, links, and forms won’t carry over.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SecondaryAction("Add PDFs", !working) { picker.launch("application/pdf") }
                }
            }
            result?.let { file ->
                item(key = "result") {
                    SectionCard("Merged PDF ready") {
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
            itemsIndexed(documents, key = { _, uri -> uri.toString() }) { index, uri ->
                val preview by rememberEditorPreview(previews, uri) {
                    EditorPreview(name = runCatching { FileInfoUtils.getFileName(context.contentResolver, uri) }.getOrNull())
                }
                val key = uri.toString()
                val movement = if (drag.isLifted(key)) {
                    Modifier.draggedItem(drag, key, { listState.reorderPosition(key) })
                } else Modifier.animateItem()
                Box(movement) {
                    SwipeRightToRemove(!working && drag.key == null, { remove(uri) }) {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${index + 1}. ${preview?.name ?: "PDF"}",
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Default.DragHandle, "Hold and drag to reorder")
                                IconButton(onClick = { move(index, -1) }, enabled = !working && index > 0) {
                                    Icon(Icons.Default.ArrowUpward, "Move PDF up")
                                }
                                IconButton(onClick = { move(index, 1) }, enabled = !working && index < documents.lastIndex) {
                                    Icon(Icons.Default.ArrowDownward, "Move PDF down")
                                }
                                IconButton(onClick = { remove(uri) }, enabled = !working) {
                                    Icon(Icons.Default.Close, "Remove PDF from merge")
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
            title = { Text("Couldn’t merge PDFs") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } }
        )
    }
}
