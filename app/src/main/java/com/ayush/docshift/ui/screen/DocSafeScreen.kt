package com.ayush.docshift.ui.screen

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ayush.docshift.storage.DocSafeStore
import com.ayush.docshift.storage.SafeDocument
import com.ayush.docshift.ui.theme.glassBorder
import com.ayush.docshift.ui.theme.glassFill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun DocSafeScreen(context: ComponentActivity, initialUris: List<Uri> = emptyList(), onBack: () -> Unit) {
    val lock = rememberVaultLock(context)
    var documents by remember { mutableStateOf<List<SafeDocument>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var confirmSharedImport by rememberSaveable(initialUris) { mutableStateOf(initialUris.isNotEmpty()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val scope = rememberCoroutineScope()
    val pendingDeletes = remember { mutableSetOf<String>() }

    fun deleteDocument(document: SafeDocument) {
        val path = document.file.absolutePath
        if (!pendingDeletes.add(path)) return
        scope.launch {
            try {
                val deleted = withContext(Dispatchers.IO) {
                    try {
                        DocSafeStore.delete(document)
                    } catch (_: SecurityException) {
                        false
                    }
                }
                if (deleted) {
                    documents = documents.filterNot { it.file.absolutePath == path }
                } else if (lock.unlocked) {
                    errorMessage = "Could not delete ${document.file.name}. Please try again."
                }
            } finally {
                pendingDeletes.remove(path)
            }
        }
    }

    LaunchedEffect(lock.unlocked) {
        if (lock.unlocked) {
            isLoading = true
            try {
                documents = withContext(Dispatchers.IO) { DocSafeStore.list(context) }
            } finally {
                isLoading = false
            }
        } else {
            documents = emptyList()
            errorMessage = null
        }
    }

    fun importDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            isLoading = true
            try {
                val (imported, failedCount) = withContext(Dispatchers.IO) {
                    val successful = mutableListOf<SafeDocument>()
                    var failed = 0
                    uris.forEach { uri ->
                        try {
                            successful += DocSafeStore.import(context, uri)
                        } catch (_: Exception) {
                            failed++
                        }
                    }
                    successful to failed
                }
                documents = (imported + documents)
                    .distinctBy { it.file.absolutePath }
                    .sortedByDescending { it.file.lastModified() }
                if (failedCount > 0) {
                    errorMessage = if (imported.isEmpty()) {
                        "Unable to import the selected files. Check that they are accessible and try again."
                    } else {
                        "Added ${imported.size} file(s). ${failedCount} file(s) could not be imported."
                    }
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to add the selected files"
            } finally {
                isLoading = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), ::importDocuments)

    // Keep the picker registered while locked so returning from Android's file picker
    // still completes the import that the user started in an authenticated session.
    if (!lock.unlocked) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                Box(Modifier.statusBarsPadding()) { DocShiftHeader("Vault", onBack = onBack) }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Text("Vault is locked", style = MaterialTheme.typography.titleLarge)
                    Text(lock.message ?: "Use your biometrics or phone screen lock to view your files.")
                    Button(onClick = lock::authenticate, enabled = !lock.authenticating, shape = MaterialTheme.shapes.medium) { Text("Unlock Vault") }
                }
            }
        }
        return
    }

    if (confirmSharedImport && initialUris.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { confirmSharedImport = false },
            title = { Text("Add files to Vault?") },
            text = { Text("Keep a private copy of ${initialUris.size} file(s) in Vault. The originals stay where they are.") },
            confirmButton = {
                TextButton(enabled = !isLoading, onClick = {
                    if (lock.unlocked) {
                        confirmSharedImport = false
                        importDocuments(initialUris)
                    }
                }) { Text(if (initialUris.size == 1) "Add file" else "Add files") }
            },
            dismissButton = { TextButton(onClick = { confirmSharedImport = false }) { Text("Cancel") } }
        )
    }

    fun launchPicker() {
        picker.launch(arrayOf("*/*"))
    }

    val filteredDocuments = documents.filter { document ->
        val matchesSearch = document.file.name.contains(searchQuery, ignoreCase = true)
        val matchesCategory = when (selectedCategory) {
            "IDs" -> document.file.name.contains("id", true) || document.file.name.contains("passport", true)
            "Medical" -> document.file.name.contains("medical", true) || document.file.name.contains("health", true)
            "Education" -> document.file.name.contains("degree", true) || document.file.name.contains("certificate", true)
            else -> true
        }
        matchesSearch && matchesCategory
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                DocShiftHeader("Vault", onBack = onBack) {
                    IconButton(onClick = lock::lock) {
                        Icon(Icons.Default.Lock, contentDescription = "Lock Vault now")
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = ::launchPicker,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.medium,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add files") }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Lock when leaving the app", modifier = Modifier.weight(1f))
                Switch(
                    checked = lock.lockOnBackground,
                    onCheckedChange = lock::changeBackgroundLock,
                    modifier = Modifier.semantics { contentDescription = "Lock when leaving the app" }
                )
            }
            Spacer(Modifier.height(14.dp))
            DocSafePrivacyBadge()
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search private files") }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "IDs", "Medical", "Education").forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            when {
                isLoading && documents.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                documents.isEmpty() -> {
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Nothing here yet",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Add PDFs, images and other files. You can keep adding files whenever you want.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = ::launchPicker, shape = MaterialTheme.shapes.medium) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add files")
                            }
                        }
                    }
                }

                else -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            filteredDocuments.size.toString() + if (filteredDocuments.size == 1) " file" else " files",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isLoading) {
                            Spacer(Modifier.width(10.dp))
                            CircularProgressIndicator(
                                Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredDocuments, key = { it.file.absolutePath }) { document ->
                            DocSafeTile(
                                document = document,
                                onOpen = {
                                    try {
                                        openDocument(context, document)
                                    } catch (e: Exception) {
                                        errorMessage = e.message ?: "No app can open this file"
                                    }
                                },
                                onShare = {
                                    try {
                                        shareDocument(context, document)
                                    } catch (e: Exception) {
                                        errorMessage = e.message ?: "Unable to share this file"
                                    }
                                },
                                onDelete = { deleteDocument(document) }
                            )
                        }
                    }
                }
            }
        }
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("Vault") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { errorMessage = null }) { Text("OK") }
            }
        )
    }
}


@Composable
private fun DocSafePrivacyBadge() {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    "Private on this device",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Stored inside the app",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun DocSafeTile(
    document: SafeDocument,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = glassBorder()
    ) {
        Column(Modifier.background(glassFill())) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                DocSafeThumbnail(
                    document = document,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(42.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shadowElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "File options"
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Open") },
                                onClick = { menuExpanded = false; onOpen() }
                            )
                            DropdownMenuItem(
                                text = { Text("Share") },
                                onClick = { menuExpanded = false; onShare() }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete") },
                                onClick = { menuExpanded = false; onDelete() }
                            )
                        }
                    }
                }
            }

            Column(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    document.file.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    formatSize(document.file.length()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DocSafeThumbnail(
    document: SafeDocument,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, document.file.absolutePath) {
        value = withContext(Dispatchers.IO) {
            createThumbnail(document.file, document.mimeType)
        }
        awaitDispose {
            value?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = document.file.name,
            modifier = modifier.clip(MaterialTheme.shapes.medium),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(
                Icons.Default.Description,
                contentDescription = null,
                modifier = Modifier.size(54.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                document.file.extension.uppercase(Locale.getDefault()).ifBlank { "FILE" },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun createThumbnail(file: File, mimeType: String): Bitmap? {
    return try {
        when {
            mimeType == "application/pdf" || file.extension.equals("pdf", ignoreCase = true) ->
                createPdfThumbnail(file)

            mimeType.startsWith("image/") ->
                BitmapFactory.Options().run {
                    inSampleSize = calculateSampleSize(file)
                    BitmapFactory.decodeFile(file.absolutePath, this)
                }

            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

private fun createPdfThumbnail(file: File): Bitmap? {
    val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    descriptor.use {
        PdfRenderer(it).use { renderer ->
            if (renderer.pageCount == 0) return null
            renderer.openPage(0).use { page ->
                val width = 600
                val height = (width.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return bitmap
            }
        }
    }
}

private fun calculateSampleSize(file: File): Int {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, options)
    var sample = 1
    while (options.outWidth / sample > 1000 || options.outHeight / sample > 1000) {
        sample *= 2
    }
    return sample
}

private fun openDocument(context: Context, document: SafeDocument) {
    val uri = FileProvider.getUriForFile(
        context,
        context.packageName + ".provider",
        document.file
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, document.mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Open with"))
}

private fun shareDocument(context: Context, document: SafeDocument) {
    val uri = FileProvider.getUriForFile(
        context,
        context.packageName + ".provider",
        document.file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = document.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share file"))
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return bytes.toString() + " B"
    if (bytes < 1024 * 1024) return (bytes / 1024).toString() + " KB"
    return String.format(Locale.getDefault(), "%.1f MB", bytes / (1024f * 1024f))
}
