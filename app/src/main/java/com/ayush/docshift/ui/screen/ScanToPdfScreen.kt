package com.ayush.docshift.ui.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.LifecycleOwner
import com.ayush.docshift.scan.PageQuad
import com.ayush.docshift.scan.ScanDocument
import com.ayush.docshift.scan.ScanDraftViewModel
import com.ayush.docshift.scan.ScanFilter
import com.ayush.docshift.scan.ScanPoint
import com.ayush.docshift.scan.ScannedPage
import com.ayush.docshift.storage.DownloadSaver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun ScanToPdfScreen(
    owner: LifecycleOwner,
    draft: ScanDraftViewModel,
    openCameraOnEntry: Boolean,
    onBack: () -> Unit,
    onUsePdf: (Screen, Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val drag = remember { ReorderDrag() }
    val previews = remember { EditorPreviewCache<ScannedPage>() }
    fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    var openCamera by rememberSaveable { mutableStateOf(openCameraOnEntry && hasCameraPermission()) }
    var entryHandled by rememberSaveable { mutableStateOf(false) }
    var retakePath by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ScannedPage?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        openCamera = granted
        permissionDenied = !granted
        if (!granted) retakePath = null
    }

    fun startCamera(replace: ScannedPage? = null) {
        if (busy) return
        retakePath = replace?.file?.absolutePath
        if (hasCameraPermission()) {
            openCamera = true
        } else {
            permission.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(Unit) {
        if (!entryHandled) {
            entryHandled = true
            if (openCameraOnEntry && !openCamera) startCamera()
        }
    }

    fun accept(file: File) {
        openCamera = false
        val original = retakePath?.let(::File)
        retakePath = null
        busy = true
        scope.launch {
            var added = false
            try {
                val page = withContext(Dispatchers.IO) { ScanDocument.prepare(file) }
                if (original == null) draft.add(page) else draft.retake(original, page)
                added = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Couldn’t read the captured photo. Try taking it again."
            } finally {
                if (!added) file.delete()
                busy = false
            }
        }
    }

    fun export() {
        if (busy || draft.pages.isEmpty()) return
        val pages = draft.pages
        progress = 0
        busy = true
        exporting = true
        exportJob = scope.launch {
            var temporary: File? = null
            try {
                draft.result = withContext(Dispatchers.IO) {
                    val file = File.createTempFile("DocShift_scan_", ".pdf", context.cacheDir)
                    temporary = file
                    ScanDocument.write(pages, file) { done -> withContext(Dispatchers.Main.immediate) { progress = done } }
                    file
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "Couldn’t create the PDF."
            } finally {
                if (temporary != draft.result) temporary?.delete()
                busy = false
                exporting = false
                exportJob = null
            }
        }
    }

    fun move(from: Int, to: Int) {
        val pages = draft.pages
        if (!busy && from in pages.indices && to in pages.indices && from != to) {
            draft.update(pages.toMutableList().apply { add(to, removeAt(from)) })
        }
    }

    fun back() {
        when {
            openCamera -> {
                openCamera = false
                retakePath = null
                if (draft.pages.isEmpty()) onBack()
            }
            busy -> Unit
            draft.pages.isEmpty() || draft.result != null -> { draft.clear(); onBack() }
            else -> confirmExit = true
        }
    }

    BackHandler(onBack = ::back)
    if (openCamera) {
        ScanCamera(owner, onClose = ::back, onCaptured = ::accept)
        return
    }

    LaunchedEffect(draft.result) {
        if (draft.result != null) list.animateScrollToItem(1)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { Box(Modifier.statusBarsPadding()) { DocShiftHeader("Scan to PDF", onBack = ::back) } },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryAction("Scan page", !busy, Modifier.weight(1f)) { startCamera() }
                    PrimaryAction("Create PDF", !busy && draft.pages.isNotEmpty() && draft.result == null, Modifier.weight(1f), ::export)
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).reorderOnHold(
                drag = drag,
                enabled = !busy,
                slots = list::reorderSlots,
                position = list::reorderPosition,
                isItem = { key -> draft.pages.any { it.file.name == key } },
                scrollState = list,
                onMove = { from, to ->
                    move(draft.pages.indexOfFirst { it.file.name == from }, draft.pages.indexOfFirst { it.file.name == to })
                }
            ),
            state = list,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "scan_options") {
                SectionCard(if (draft.pages.isEmpty()) "Scan a document" else "${draft.pages.size} scanned pages") {
                    Text(if (draft.pages.isEmpty()) "Use the camera to capture one or more pages. Processing stays on this device."
                         else "Hold and drag to reorder. Tap Edit to adjust the crop or filter.")
                    if (busy) {
                        if (exporting) {
                            ProgressBlock(progress, draft.pages.size, "Creating PDF · $progress of ${draft.pages.size}")
                            TextButton(onClick = { exportJob?.cancel() }) { Text("Cancel export") }
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            draft.result?.let { file ->
                item(key = "scan_result") {
                    SectionCard("Scanned PDF ready") {
                        Text("This PDF contains page images.")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SaveFilesButton(listOf(file), Modifier.weight(1f))
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                onClick = {
                                    DownloadSaver.share(context, FileProvider.getUriForFile(context, context.packageName + ".provider", file))
                                }
                            ) { Text("Share") }
                        }
                        listOf(
                            Screen.PdfCompress to "Reduce PDF Size",
                            Screen.PdfOrganize to "Organize PDF",
                            Screen.PdfMerge to "Merge PDFs",
                            Screen.DocSafe to "Add to Vault"
                        ).forEach { (tool, label) ->
                            SecondaryAction(label) {
                                onUsePdf(tool, FileProvider.getUriForFile(context, context.packageName + ".provider", file))
                            }
                        }
                    }
                }
            }
            itemsIndexed(draft.pages, key = { _, page -> page.file.name }) { index, page ->
                val key = page.file.name
                val preview by rememberEditorPreview(previews, page) {
                    EditorPreview(bitmap = runCatching { ScanDocument.preview(page, 240) }.getOrNull())
                }
                val movement = if (drag.isLifted(key)) {
                    Modifier.draggedItem(drag, key, { list.reorderPosition(key) })
                } else Modifier.animateItem()
                SectionCard(modifier = movement) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(56.dp)) {
                            preview?.bitmap?.let {
                                Image(it.asImageBitmap(), null, Modifier.fillMaxSize().clip(MaterialTheme.shapes.small), contentScale = ContentScale.Fit)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Page ${index + 1}", style = MaterialTheme.typography.titleMedium)
                            Text(page.filter.label, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { editing = page }, enabled = !busy) { Text("Edit") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClick = { move(index, index - 1) }, enabled = !busy && index > 0) {
                            Icon(Icons.Default.ArrowUpward, "Move page up")
                        }
                        IconButton(onClick = { move(index, index + 1) }, enabled = !busy && index < draft.pages.lastIndex) {
                            Icon(Icons.Default.ArrowDownward, "Move page down")
                        }
                        TextButton(onClick = { startCamera(page) }, enabled = !busy) { Text("Retake") }
                        IconButton(onClick = { draft.remove(page) }, enabled = !busy) { Icon(Icons.Default.Close, "Remove scan") }
                    }
                }
            }
        }
    }

    editing?.let { page ->
        ScanCropDialog(page, onDismiss = { editing = null }) {
            draft.replace(it)
            editing = null
        }
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Discard scan?") },
            text = { Text("The captured pages haven’t been exported yet.") },
            confirmButton = { TextButton(onClick = { draft.clear(); onBack() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep editing") } }
        )
    }
    if (permissionDenied) {
        AlertDialog(
            onDismissRequest = { permissionDenied = false },
            title = { Text("Camera access needed") },
            text = { Text("Allow camera access in Android settings to scan documents.") },
            confirmButton = {
                TextButton(onClick = {
                    permissionDenied = false
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { permissionDenied = false }) { Text("Cancel") } }
        )
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Scan to PDF") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } }
        )
    }
}

@Composable
internal fun ScanCropDialog(page: ScannedPage, onDismiss: () -> Unit, onApply: (ScannedPage) -> Unit) {
    var crop by remember(page) { mutableStateOf(page.crop) }
    var rotation by remember(page) { mutableIntStateOf(page.rotation) }
    var filter by remember(page) { mutableStateOf(page.filter) }
    val cache = remember { EditorPreviewCache<File>() }
    val original by rememberEditorPreview(cache, page.file) {
        EditorPreview(bitmap = runCatching { ScanDocument.decode(page.file, 560) }.getOrNull())
    }
    var showPreview by remember(page) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit scan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (showPreview) "Preview of the exported page" else "Drag the four corners to frame the page.")
                if (showPreview) {
                    val edited = page.copy(crop = crop, rotation = rotation, filter = filter)
                    val renderedCache = remember { EditorPreviewCache<ScannedPage>() }
                    val rendered by rememberEditorPreview(renderedCache, edited) {
                        EditorPreview(bitmap = runCatching { ScanDocument.preview(edited) }.getOrNull())
                    }
                    rendered?.bitmap?.let { Image(it.asImageBitmap(), "Cropped scan preview", Modifier.fillMaxWidth().heightIn(max = 260.dp)) }
                } else {
                    original?.bitmap?.let { bitmap ->
                        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            val aspect = bitmap.width.toFloat() / bitmap.height
                            val width = minOf(maxWidth, 270.dp * aspect)
                            Box(Modifier.width(width).aspectRatio(aspect)) {
                                Image(bitmap.asImageBitmap(), "Page for corner adjustment", Modifier.fillMaxSize())
                                Canvas(
                                    Modifier.fillMaxSize().pointerInput(page.file) {
                                        var corner = -1
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val point = ScanPoint(start.x / size.width, start.y / size.height)
                                                corner = crop.corners.indices.minByOrNull { crop.corners[it].distanceTo(point) } ?: -1
                                            }
                                        ) { change, amount ->
                                            if (corner >= 0) {
                                                change.consume()
                                                val previous = crop.corners[corner]
                                                crop = crop.withCorner(corner, ScanPoint(previous.x + amount.x / size.width, previous.y + amount.y / size.height))
                                            }
                                        }
                                    }
                                ) {
                                    val points = crop.corners.map { Offset(it.x * size.width, it.y * size.height) }
                                    val path = Path().apply {
                                        moveTo(points.first().x, points.first().y)
                                        points.drop(1).forEach { lineTo(it.x, it.y) }
                                        close()
                                    }
                                    val blue = Color(0xFF36A9FF)
                                    drawPath(path, blue, style = Stroke(2.dp.toPx()))
                                    points.forEach {
                                        drawCircle(Color.White, 7.dp.toPx(), it)
                                        drawCircle(blue, 5.dp.toPx(), it)
                                    }
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showPreview = !showPreview }) { Text(if (showPreview) "Adjust corners" else "Preview") }
                    TextButton(onClick = { crop = PageQuad.full; showPreview = false }) { Text("Reset crop") }
                    IconButton(onClick = { rotation = (rotation + 90) % 360; showPreview = true }) {
                        Icon(Icons.Default.RotateRight, "Rotate clockwise")
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScanFilter.entries.forEach { option ->
                        FilterChip(filter == option, onClick = { filter = option; showPreview = true }, label = { Text(option.label) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onApply(page.copy(crop = crop, rotation = rotation, filter = filter)) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
