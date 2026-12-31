package com.ayush.docshift.ui.screen

import android.net.Uri
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.FileProvider
import com.ayush.docshift.pdf.PdfCompressor
import com.ayush.docshift.pdf.renderCompressionPreview
import com.ayush.docshift.storage.DownloadSaver
import com.ayush.docshift.util.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class PdfCompressionMethod(val label: String) {
    Type("Compression type"),
    Target("Target size")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfCompressScreen(cacheDir: File, initialPdf: Uri? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val presets = listOf("100", "200", "500", "1000", "2000")
    val modes = PdfCompressor.CompressionMode.entries
    var selectedPdf by remember { mutableStateOf(initialPdf) }
    var method by remember { mutableStateOf(PdfCompressionMethod.Type) }
    var targetSize by remember { mutableStateOf("500") }
    var expanded by remember { mutableStateOf(false) }
    var modeExpanded by remember { mutableStateOf(false) }
    var compressionMode by remember { mutableStateOf(PdfCompressor.CompressionMode.Balanced) }
    var originalSize by remember { mutableStateOf(0L) }
    var progress by remember { mutableStateOf(0) }
    var totalPages by remember { mutableStateOf(0) }
    var isProcessing by remember { mutableStateOf(false) }
    var compressionJob by remember { mutableStateOf<Job?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfCompressor.Result?>(null) }
    val resultFile = result?.file
    var acceptBest by remember(result) { mutableStateOf(false) }
    // Output stays in the cache for sharing; the temporary input snapshot is no
    // longer needed when the result changes or this screen leaves composition.
    DisposableEffect(result) {
        val original = result?.original
        onDispose { original?.delete() }
    }
    var saveConfirmed by rememberSaveConfirmation(resultFile)

    fun selectPdf(uri: Uri) {
        selectedPdf = uri
        result = null
        progress = 0
        totalPages = 0
        originalSize = try { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L } catch (_: Exception) { 0L }
    }
    LaunchedEffect(initialPdf) { initialPdf?.let(::selectPdf) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(::selectPdf) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        DocShiftScaffold("Reduce PDF size", "Readability-first PDF compression", onBack) {
            SectionCard("Document") {
                if (selectedPdf == null) Text("Choose a PDF to reduce its file size.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else {
                    Text("PDF selected", fontWeight = FontWeight.Medium)
                    if (originalSize > 0) Text("Original · " + FormatUtils.formatSize(originalSize), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SecondaryAction("Select PDF", !isProcessing && !isSaving) { picker.launch("application/pdf") }
            }
            SectionCard("Compression settings") {
                Text(
                    "Compression type preserves text, vectors and links. Target size may flatten pages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfCompressionMethod.entries.forEach { option ->
                        FilterChip(
                            selected = method == option,
                            onClick = {
                                if (method != option) {
                                    method = option
                                    modeExpanded = false
                                    expanded = false
                                    result = null
                                }
                            },
                            enabled = !isProcessing && !isSaving,
                            label = { Text(option.label) }
                        )
                    }
                }
                if (method == PdfCompressionMethod.Type) {
                    ExposedDropdownMenuBox(modeExpanded, { if (!isProcessing && !isSaving) modeExpanded = !modeExpanded }) {
                        OutlinedTextField(
                            value = compressionMode.label,
                            onValueChange = {},
                            readOnly = true,
                            enabled = !isProcessing && !isSaving,
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            label = { Text("Compression type") },
                            supportingText = { Text(compressionMode.description) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(modeExpanded) }
                        )
                        ExposedDropdownMenu(modeExpanded, { modeExpanded = false }) {
                            modes.forEach { mode ->
                                DropdownMenuItem(text = { Column {
                                    Text(mode.label, fontWeight = FontWeight.Medium)
                                    Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } }, onClick = { compressionMode = mode; modeExpanded = false; result = null })
                            }
                        }
                    }
                } else {
                    ExposedDropdownMenuBox(expanded, { if (!isProcessing && !isSaving) expanded = !expanded }) {
                        OutlinedTextField(
                            value = targetSize,
                            onValueChange = { targetSize = it.filter(Char::isDigit); result = null },
                            enabled = !isProcessing && !isSaving,
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            label = { Text("Target size (KB)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
                        )
                        ExposedDropdownMenu(expanded, { expanded = false }) {
                            presets.forEach { preset -> DropdownMenuItem(text = { Text(preset + " KB") }, onClick = { targetSize = preset; expanded = false; result = null }) }
                        }
                    }
                    Text(
                        "Target size prioritizes the file limit. If normal compression cannot reach it, pages may be converted to images and reduced in resolution. Text selection, links and forms may be lost.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            SavedPresets(
                PresetTool.PdfCompress,
                mapOf("method" to method.name, "targetKb" to targetSize, "mode" to compressionMode.name),
                enabled = !isProcessing && !isSaving, canSave = method == PdfCompressionMethod.Type || (targetSize.toIntOrNull() ?: 0) > 0
            ) { preset ->
                targetSize = preset.optString("targetKb", targetSize)
                // Older presets always had a target; keep both saved values available.
                method = PdfCompressionMethod.entries.firstOrNull { it.name == preset.optString("method") }
                    ?: if ((targetSize.toIntOrNull() ?: 0) > 0) PdfCompressionMethod.Target else PdfCompressionMethod.Type
                expanded = false
                modeExpanded = false
                compressionMode = modes.firstOrNull { it.name == preset.optString("mode") } ?: compressionMode
                result = null
            }
            if (isProcessing) SectionCard("Progress") {
                if (totalPages > 0) {
                    ProgressBlock(progress, totalPages, "Optimization pass $progress of $totalPages")
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("Checking document and optimizing streams…")
                }
                TextButton(onClick = { compressionJob?.cancel() }) {
                    Text("Cancel compression")
                }
            }
            PrimaryAction(if (isProcessing) "Compressing…" else "Reduce PDF size", selectedPdf != null && !isProcessing && !isSaving) {
                keyboard?.hide()
                val useTarget = method == PdfCompressionMethod.Target
                val kb = if (useTarget) targetSize.toIntOrNull() else null
                val uri = selectedPdf ?: return@PrimaryAction
                if (useTarget && (kb == null || kb <= 0)) {
                    Toast.makeText(context, "Enter a valid target size", Toast.LENGTH_SHORT).show()
                    return@PrimaryAction
                }
                isProcessing = true
                result = null
                progress = 0
                totalPages = 0
                val mode = compressionMode
                compressionJob = scope.launch {
                    try {
                        result = withContext(Dispatchers.IO) {
                            val outputDir = File(cacheDir, "compressed_pdfs")
                            val onProgress: (Int, Int) -> Unit = { current, total ->
                                scope.launch(Dispatchers.Main.immediate) {
                                    progress = current
                                    totalPages = total
                                }
                            }
                            if (kb == null) {
                                PdfCompressor.compressByType(context, uri, mode, outputDir, onProgress)
                            } else {
                                PdfCompressor.compressToTarget(context, uri, kb, outputDir, onProgress)
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "PDF compression failed", Toast.LENGTH_LONG).show()
                    } finally {
                        isProcessing = false
                        compressionJob = null
                    }
                }
            }
            result?.let { outcome ->
                val file = outcome.file
                val sourceSize = outcome.original.length()
                val finalSize = file.length()
                val saved = sourceSize - finalSize
                val percent = if (sourceSize > 0) saved * 100 / sourceSize else 0
                val canExport = (!outcome.requiresBestAcceptance && !outcome.rasterized) || acceptBest
                SectionCard("Before and after") {
                    PdfComparison(outcome)
                }
                SectionCard("Result") {
                    Text("Original · " + FormatUtils.formatSize(sourceSize))
                    Text("Final size · " + FormatUtils.formatSize(finalSize) + " (" + "%,d".format(finalSize) + " bytes)")
                    outcome.targetBytes?.let { Text("Target · " + FormatUtils.formatSize(it)) }
                    if (sourceSize > 0 && saved >= 0) {
                        Text("Saved · " + FormatUtils.formatSize(saved) + " (" + percent + "%)", fontWeight = FontWeight.Bold)
                    }
                    if (outcome.signed) {
                        Text("Digitally signed PDF kept unchanged to avoid invalidating signatures.")
                    } else if (outcome.rasterized) {
                        Text("Pages converted to images to reduce size. Text selection, links, forms and other interactive content were lost. Fine details may be blurry. Review every page before saving.")
                    } else if (outcome.unchanged) {
                        Text("No smaller candidate passed the safety checks. This PDF may already be optimized or contain unsupported image types. Original bytes were kept.")
                    } else if (outcome.resizedImages) {
                        Text("Large embedded images were resized and compressed. Review fine text in the previews before saving.")
                    } else if (outcome.optimizedImages) {
                        Text("Embedded images compressed at their original resolution. Review the previews before saving.")
                    } else {
                        Text("Lossless optimization; no image quality reduction.")
                    }
                    if (outcome.targetBytes != null) {
                        Text(if (outcome.targetMet) "Target achieved." else "Target not reached. This is the smallest valid result found; very small targets may be below PDF overhead.")
                    }
                    if ((outcome.requiresBestAcceptance || outcome.rasterized) && !acceptBest) {
                        Text(if (outcome.rasterized) "Accept the image-based PDF after reviewing the previews to enable saving and sharing." else "Accept the best available PDF to enable saving and sharing.")
                        SecondaryAction(if (outcome.rasterized) "Accept image-based PDF" else "Use best available PDF", !isSaving) { acceptBest = true }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            shape = MaterialTheme.shapes.medium,
                            onClick = {
                                isSaving = true
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) { DownloadSaver.save(context, file) }
                                        saveConfirmed = true
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (error: Exception) {
                                        Toast.makeText(context, error.message ?: "Unable to save PDF", Toast.LENGTH_LONG).show()
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = canExport && !isSaving && !saveConfirmed
                        ) { SaveLabel(saveConfirmed, if (isSaving) "Saving…" else "Save") }
                        OutlinedButton(onClick = { DownloadSaver.share(context, FileProvider.getUriForFile(context, context.packageName + ".provider", file)) }, Modifier.weight(1f), shape = MaterialTheme.shapes.medium, enabled = canExport && !isSaving) { Text("Share") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfComparison(result: PdfCompressor.Result) {
    var page by remember(result) { mutableIntStateOf(0) }
    var view by remember(result) { mutableStateOf("Compare") }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { page-- }, enabled = page > 0) { Text("Previous") }
        Text("Page ${page + 1} of ${result.pageCount}", modifier = Modifier.padding(top = 14.dp))
        TextButton(onClick = { page++ }, enabled = page + 1 < result.pageCount) { Text("Next") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("Compare", "Original", "Compressed").forEach { option ->
            FilterChip(selected = view == option, onClick = { view = option }, label = { Text(option) })
        }
    }
    if (view == "Compare") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Original", style = MaterialTheme.typography.labelMedium)
                PdfPreviewImage(result.original, page)
            }
            Column(Modifier.weight(1f)) {
                Text("Compressed", style = MaterialTheme.typography.labelMedium)
                PdfPreviewImage(result.file, page)
            }
        }
    } else {
        PdfPreviewImage(if (view == "Original") result.original else result.file, page)
    }
}

@Composable
private fun PdfPreviewImage(file: File, page: Int) {
    // Key the entire state by file and page so an old preview is never shown for
    // a different page. Keep only the currently visible bitmap(s) in composition.
    key(file, page) {
        var bitmap by remember { mutableStateOf<Bitmap?>(null) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(file, page) {
            try {
                bitmap = withContext(Dispatchers.IO) { renderCompressionPreview(file, page) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            }
        }
        when {
            failed -> Text("Preview unavailable. Open the PDF to inspect it.", style = MaterialTheme.typography.bodySmall)
            bitmap == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            else -> bitmap?.let { image ->
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "PDF page ${page + 1}",
                    modifier = Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}
