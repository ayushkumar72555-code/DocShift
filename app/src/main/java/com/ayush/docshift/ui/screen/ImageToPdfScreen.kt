package com.ayush.docshift.ui.screen

import android.content.ContentResolver
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.FileProvider
import com.ayush.docshift.pdf.ImageToPdfConverter
import com.ayush.docshift.storage.DownloadSaver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ImageToPdfScreen(contentResolver: ContentResolver, cacheDir: File, initialUris: List<Uri> = emptyList(), onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imageUris by remember { mutableStateOf(initialUris) }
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

    fun selectImages(uris: List<Uri>) {
        imageUris = uris
        clearResult()
    }

    fun convert() {
        if (imageUris.isEmpty() || isProcessing) return
        val uris = imageUris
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
                if (imageUris == uris) resultFile = pdf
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

    LaunchedEffect(initialUris) { if (initialUris.isNotEmpty()) selectImages(initialUris) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) {
        if (it.isNotEmpty()) selectImages(it)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        DocShiftScaffold("Combine to PDF", "Multi-scan arranger", onBack) {
            ToolIntro("MULTI-SCAN MERGE", "Combine images to PDF", "Keep images in selection order, then fit each scan to a consistent document page.")
            PrivacyBadge()
            SectionCard("Images") {
                if (imageUris.isEmpty()) Text("Select one or more images to create a PDF.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Text(imageUris.size.toString() + " image" + if (imageUris.size == 1) " selected" else "s selected", fontWeight = FontWeight.Medium)
                SecondaryAction("Select images", !isProcessing) { picker.launch("image/*") }
            }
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
            if (isProcessing) SectionCard("Progress") { ProgressBlock(progress, imageUris.size, "Processing " + progress + " of " + imageUris.size) }
            if (resultFile == null && !isProcessing) PrimaryAction("Create PDF", imageUris.isNotEmpty(), onClick = ::convert)
            resultFile?.let { file ->
                SectionCard("Result") {
                    Text("PDF created successfully", fontWeight = FontWeight.SemiBold)
                    Text(file.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { pendingFile = file; fileNameInput = file.nameWithoutExtension }, Modifier.weight(1f), enabled = !saveConfirmed) { SaveLabel(saveConfirmed) }
                        OutlinedButton(onClick = { DownloadSaver.share(context, FileProvider.getUriForFile(context, context.packageName + ".provider", file)) }, Modifier.weight(1f)) { Text("Share") }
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
