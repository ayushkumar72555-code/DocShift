package com.ayush.docshift.ui.screen

import android.content.ContentResolver
import android.net.Uri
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
import com.ayush.docshift.image.ImageResizer
import com.ayush.docshift.storage.DownloadSaver
import com.ayush.docshift.util.FileInfoUtils
import com.ayush.docshift.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResizeScreen(contentResolver: ContentResolver, cacheDir: File, initialUris: List<Uri> = emptyList(), onBack: () -> Unit) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var imageUris by remember { mutableStateOf(initialUris) }
    var originalSizes by remember { mutableStateOf<List<Long>>(emptyList()) }
    var firstDimensions by remember { mutableStateOf<ImageResizer.ImageDimensions?>(null) }
    var width by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var dpi by remember { mutableStateOf("300") }
    var unit by remember { mutableStateOf(ImageResizer.ResizeUnit.Pixels) }
    var unitExpanded by remember { mutableStateOf(false) }
    var maintainAspectRatio by remember { mutableStateOf(true) }
    var progress by remember { mutableStateOf(0) }
    var isProcessing by remember { mutableStateOf(false) }
    var resultFiles by remember { mutableStateOf<List<File>>(emptyList()) }

    fun materializeUri(
        resolver: ContentResolver,
        uri: Uri,
        cacheDir: File,
        index: Int
    ): Uri {
        if (uri.scheme == "file") return uri
        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
            throw IllegalStateException("Unable to create temporary storage")
        }

        val output = File(cacheDir, "resize_input_${System.currentTimeMillis()}_$index.img")
        resolver.openInputStream(uri)?.use { input ->
            output.outputStream().use { outputStream -> input.copyTo(outputStream) }
        } ?: throw IllegalStateException("The selected file could not be opened")

        if (output.length() == 0L) {
            output.delete()
            throw IllegalStateException("The selected image is empty")
        }

        return Uri.fromFile(output)
    }

    fun loadSelected(uris: List<Uri>) {
        resultFiles = emptyList()
        progress = 0
        scope.launch(Dispatchers.IO) {
            try {
                val localUris = uris.mapIndexed { index, uri ->
                    materializeUri(contentResolver, uri, cacheDir, index)
                }
                val sizes = localUris.mapNotNull { uri ->
                    FileInfoUtils.getFileSize(contentResolver, uri)
                        ?: uri.path?.let { File(it).length() }
                }
                val dimensions = localUris.firstOrNull()?.let {
                    ImageResizer.readDimensions(contentResolver, it)
                }

                withContext(Dispatchers.Main) {
                    imageUris = localUris
                    originalSizes = sizes
                    firstDimensions = dimensions
                    if (dimensions != null && width.isBlank() && height.isBlank()) {
                        width = dimensions.width.toString()
                        height = dimensions.height.toString()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    imageUris = emptyList()
                    originalSizes = emptyList()
                    firstDimensions = null
                    Toast.makeText(
                        context,
                        "Unable to read image: " + (e.message ?: "The selected file could not be accessed"),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }
    LaunchedEffect(initialUris) { if (initialUris.isNotEmpty()) loadSelected(initialUris) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            loadSelected(uris)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        DocShiftScaffold("Resize dimensions", "Multi-unit precision engine", onBack) {
            ToolIntro("DIMENSIONS, ASPECT & DPI", "Resize image", "Set exact dimensions with an aspect-ratio lock and practical document presets.")
            PrivacyBadge()
            SectionCard("Images") {
                if (imageUris.isEmpty()) Text("Choose images to resize.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else {
                    Text(imageUris.size.toString() + " image" + if (imageUris.size == 1) " selected" else "s selected", fontWeight = FontWeight.Medium)
                    firstDimensions?.let { Text("Original · " + it.width + " × " + it.height + " px", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (originalSizes.isNotEmpty()) Text("Original size · " + FormatUtils.formatSize(originalSizes.sum()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SecondaryAction("Select images", !isProcessing) { picker.launch(arrayOf("image/*")) }
            }
            SectionCard("Dimensions") {
                ExposedDropdownMenuBox(unitExpanded, { unitExpanded = !unitExpanded }) {
                    OutlinedTextField(
                        value = when (unit) {
                            ImageResizer.ResizeUnit.Pixels -> "Pixels"
                            ImageResizer.ResizeUnit.Centimeters -> "Centimeters"
                            ImageResizer.ResizeUnit.Inches -> "Inches"
                        },
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        label = { Text("Unit") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(unitExpanded) }
                    )
                    ExposedDropdownMenu(unitExpanded, { unitExpanded = false }) {
                        ImageResizer.ResizeUnit.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(when (option) {
                                ImageResizer.ResizeUnit.Pixels -> "Pixels"
                                ImageResizer.ResizeUnit.Centimeters -> "Centimeters"
                                ImageResizer.ResizeUnit.Inches -> "Inches"
                            }) }, onClick = { unit = option; unitExpanded = false })
                        }
                    }
                }
                if (unit != ImageResizer.ResizeUnit.Pixels) {
                    OutlinedTextField(value = dpi, onValueChange = { dpi = it.filter(Char::isDigit) }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, label = { Text("DPI") })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = width, onValueChange = { width = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, label = { Text("Width") })
                    OutlinedTextField(value = height, onValueChange = { height = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, label = { Text("Height") })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Maintain aspect ratio")
                    Switch(checked = maintainAspectRatio, onCheckedChange = { maintainAspectRatio = it })
                }
                Text("GOVERNMENT / PORTAL PRESETS", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = { unit = ImageResizer.ResizeUnit.Centimeters; width = "3.5"; height = "4.5" }, label = { Text("Passport") }, modifier = Modifier.weight(1f))
                    AssistChip(onClick = { unit = ImageResizer.ResizeUnit.Pixels; width = "200"; height = "60" }, label = { Text("Signature") }, modifier = Modifier.weight(1f))
                }
                AssistChip(onClick = { unit = ImageResizer.ResizeUnit.Centimeters; width = "2.5"; height = "3" }, label = { Text("Stamp · 2.5 × 3 cm") })
            }
            val dimensions = listOf(width, height).filter { it.isNotBlank() }
            SavedPresets(
                PresetTool.ImageResize,
                mapOf("width" to width, "height" to height, "dpi" to dpi, "unit" to unit.name, "lock" to maintainAspectRatio.toString()),
                enabled = !isProcessing,
                canSave = dimensions.isNotEmpty() &&
                    dimensions.all { value -> value.toFloatOrNull()?.let { it.isFinite() && it > 0f } == true } &&
                    (unit == ImageResizer.ResizeUnit.Pixels || (dpi.toIntOrNull() ?: 0) > 0)
            ) { preset ->
                width = preset.optString("width", width)
                height = preset.optString("height", height)
                dpi = preset.optString("dpi", dpi)
                unit = ImageResizer.ResizeUnit.entries.firstOrNull { it.name == preset.optString("unit") } ?: unit
                maintainAspectRatio = preset.optString("lock").toBooleanStrictOrNull() ?: maintainAspectRatio
                resultFiles = emptyList()
            }
            if (isProcessing) SectionCard("Progress") { ProgressBlock(progress, imageUris.size, "Processing " + progress + " of " + imageUris.size) }
            PrimaryAction(if (isProcessing) "Resizing…" else "Resize image", imageUris.isNotEmpty() && !isProcessing) {
                keyboard?.hide()
                val dpiValue = dpi.toIntOrNull() ?: 300
                if (width.isBlank() && height.isBlank()) {
                    Toast.makeText(context, "Enter width or height", Toast.LENGTH_SHORT).show()
                    return@PrimaryAction
                }
                isProcessing = true
                progress = 0
                resultFiles = emptyList()
                scope.launch(Dispatchers.IO) {
                    try {
                        val output = mutableListOf<File>()
                        imageUris.forEachIndexed { index, uri ->
                            val bitmap = ImageResizer.resize(
                                contentResolver,
                                uri,
                                width,
                                height,
                                unit,
                                dpiValue,
                                maintainAspectRatio
                            )
                            try {
                                val outputFile = File(
                                    cacheDir,
                                    "DocShift_resize_${System.currentTimeMillis()}_${index}.jpg"
                                )
                                outputFile.outputStream().use { stream ->
                                    if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, stream)) {
                                        throw IllegalStateException("Unable to save resized image")
                                    }
                                }
                                output += outputFile
                            } finally {
                                if (!bitmap.isRecycled) bitmap.recycle()
                            }
                            withContext(Dispatchers.Main) { progress = index + 1 }
                        }
                        withContext(Dispatchers.Main) { resultFiles = output }
                    } catch (_: Exception) {
                        withContext(Dispatchers.Main) { Toast.makeText(context, "Resize failed", Toast.LENGTH_SHORT).show() }
                    } finally { withContext(Dispatchers.Main) { isProcessing = false } }
                }
            }
            if (resultFiles.isNotEmpty()) SectionCard("Result") {
                Text(resultFiles.size.toString() + " file" + if (resultFiles.size == 1) " ready" else "s ready", fontWeight = FontWeight.SemiBold)
                Text("Final total · " + FormatUtils.formatSize(resultFiles.sumOf { it.length() }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SaveFilesButton(resultFiles, Modifier.weight(1f))
                    OutlinedButton(onClick = { DownloadSaver.shareMultiple(context, resultFiles.map { FileProvider.getUriForFile(context, context.packageName + ".provider", it) }) }, Modifier.weight(1f), shape = MaterialTheme.shapes.medium) { Text("Share") }
                }
            }
        }
    }
}
