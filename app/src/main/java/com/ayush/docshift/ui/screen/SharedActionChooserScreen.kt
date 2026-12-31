package com.ayush.docshift.ui.screen

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ayush.docshift.util.FileInfoUtils

enum class SharedFileKind { Image, Pdf }

internal data class SharedAction(val label: String, val screen: Screen, val acceptsMultiple: Boolean)

internal fun sharedActions(kind: SharedFileKind): List<SharedAction> = when (kind) {
    SharedFileKind.Image -> listOf(
        SharedAction("Vault", Screen.DocSafe, true),
        SharedAction("Reduce image size", Screen.Compress, true),
        SharedAction("Resize image", Screen.Resize, true),
        SharedAction("Image to PDF", Screen.ImageToPdf, true)
    )
    SharedFileKind.Pdf -> listOf(
        SharedAction("Vault", Screen.DocSafe, true),
        SharedAction("Reduce PDF size", Screen.PdfCompress, false),
        SharedAction("Resize PDF", Screen.PdfResize, false),
        SharedAction("PDF to image", Screen.PdfToImage, false),
        SharedAction("Organize PDF", Screen.PdfOrganize, false),
        SharedAction("Merge PDFs", Screen.PdfMerge, true)
    )
}

@Composable
fun SharedActionChooserScreen(
    uris: List<Uri>,
    kind: SharedFileKind,
    onSelect: (Screen, Uri?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pendingAction by remember(uris, kind) { mutableStateOf<SharedAction?>(null) }
    val noun = if (kind == SharedFileKind.Image) "image" else "PDF"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        DocShiftScaffold(
            title = "Choose an action",
            subtitle = "${uris.size} $noun${if (uris.size == 1) "" else "s"} received",
            onBack = onBack
        ) {
            SectionCard {
                sharedActions(kind).forEach { action ->
                    SecondaryAction(action.label, enabled = uris.isNotEmpty()) {
                        if (!action.acceptsMultiple && uris.size > 1) {
                            pendingAction = action
                        } else {
                            onSelect(action.screen, null)
                        }
                    }
                }
            }
        }
    }
    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("Choose a PDF") },
            text = {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    uris.forEachIndexed { index, uri ->
                        val name = remember(uri) {
                            runCatching { FileInfoUtils.getFileName(context.contentResolver, uri) }.getOrNull()
                        }
                        TextButton(onClick = {
                            pendingAction = null
                            onSelect(action.screen, uri)
                        }) { Text(name ?: "PDF ${index + 1}") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Cancel") } }
        )
    }
}
