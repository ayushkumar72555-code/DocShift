package com.ayush.docshift.ui.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ayush.docshift.pdf.PdfPageOrientation
import com.ayush.docshift.pdf.PdfPageResizer
import com.ayush.docshift.pdf.PdfPaperSize
import com.ayush.docshift.storage.DownloadSaver
import com.ayush.docshift.util.FileInfoUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun PdfResizeScreen(initialPdf: Uri? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember(initialPdf) { mutableStateOf(initialPdf) }
    var paper by remember { mutableStateOf(PdfPaperSize.A4) }
    var orientation by remember { mutableStateOf(PdfPageOrientation.Match) }
    var task by remember { mutableStateOf<Job?>(null) }
    var pagesDone by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val busy = task != null
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selected = uri
            result = null
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        DocShiftScaffold("Resize PDF", "Change PDF page dimensions", onBack) {
            SectionCard("Document") {
                val name = remember(selected) {
                    selected?.let { runCatching { FileInfoUtils.getFileName(context.contentResolver, it) }.getOrNull() }
                }
                Text(name ?: if (selected != null) "PDF selected" else "Choose a PDF to resize.")
                SecondaryAction("Select PDF", !busy) { picker.launch("application/pdf") }
            }
            SectionCard("Page size") {
                PdfResizeOptions("Paper size", PdfPaperSize.entries, paper, { it.label }, !busy) {
                    paper = it
                    result = null
                }
                PdfResizeOptions("Orientation", PdfPageOrientation.entries, orientation, { it.label }, !busy) {
                    orientation = it
                    result = null
                }
                Text("Pages fit inside the selected paper size without cropping. The resized copy is image-based; selectable text and links do not carry over.", style = MaterialTheme.typography.bodySmall)
            }
            if (busy) {
                SectionCard("Progress") {
                    if (totalPages == 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else ProgressBlock(pagesDone, totalPages, "Resizing $pagesDone of $totalPages pages")
                    SecondaryAction("Cancel") { task?.cancel() }
                }
            }
            PrimaryAction(if (busy) "Resizing…" else "Resize PDF", selected != null && !busy) {
                val uri = selected ?: return@PrimaryAction
                val chosenPaper = paper
                val chosenOrientation = orientation
                result = null
                error = null
                pagesDone = 0
                totalPages = 0
                task = scope.launch {
                    try {
                        result = withContext(Dispatchers.IO) {
                            PdfPageResizer.resize(context.contentResolver, uri, context.cacheDir, chosenPaper, chosenOrientation) { done, total ->
                                withContext(Dispatchers.Main.immediate) {
                                    pagesDone = done
                                    totalPages = total
                                }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        error = failure.message ?: "Unable to resize PDF."
                    } finally {
                        task = null
                    }
                }
            }
            result?.let { file ->
                SectionCard("Resized PDF ready") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SaveFilesButton(listOf(file), Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                DownloadSaver.share(context, FileProvider.getUriForFile(context, context.packageName + ".provider", file))
                            },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium
                        ) { Text("Share") }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> PdfResizeOptions(
    title: String, options: List<T>, selected: T, label: (T) -> String, enabled: Boolean, onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { if (enabled) expanded = !expanded }) {
        OutlinedTextField(
            value = label(selected),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(title) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
        )
        ExposedDropdownMenu(expanded, { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(label(option)) }, onClick = {
                    expanded = false
                    onSelect(option)
                })
            }
        }
    }
}
