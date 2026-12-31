package com.ayush.docshift.ui.screen

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject

internal enum class PresetTool { ImageCompress, ImageResize, PdfCompress, ImageToPdf, PdfToImage }

@Composable
internal fun SavedPresets(
    tool: PresetTool,
    current: Map<String, String>,
    enabled: Boolean,
    canSave: Boolean = true,
    onApply: (JSONObject) -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("tool_presets", Context.MODE_PRIVATE) }
    val key = tool.name
    var saved by remember(preferences, key) {
        mutableStateOf(runCatching { JSONObject(preferences.getString(key, "{}").orEmpty()) }.getOrElse { JSONObject() })
    }
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val names = remember(saved) { saved.keys().asSequence().sortedWith(String.CASE_INSENSITIVE_ORDER).toList() }

    fun update(change: (JSONObject) -> Unit) {
        val updated = JSONObject(saved.toString())
        change(updated)
        preferences.edit().putString(key, updated.toString()).apply()
        saved = updated
    }

    SecondaryAction("Saved presets", enabled) {
        name = ""
        show = true
    }
    if (!show) return

    val trimmed = name.trim()
    val duplicate = names.any { it.equals(trimmed, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Saved presets") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (names.isEmpty()) {
                    Text("Name your current settings to use them again.")
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp)) {
                        items(names, key = { it }) { preset ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        saved.optJSONObject(preset)?.let(onApply)
                                        show = false
                                    }
                                ) { Text(preset) }
                                IconButton(onClick = { update { it.remove(preset) } }) {
                                    Icon(Icons.Default.DeleteOutline, "Delete preset $preset")
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("New preset name") },
                    singleLine = true,
                    isError = duplicate,
                    supportingText = when {
                        duplicate -> ({ Text("Choose a different name.") })
                        !canSave -> ({ Text("Enter valid tool settings before saving a preset.") })
                        else -> null
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave && trimmed.isNotEmpty() && !duplicate,
                onClick = {
                    update { it.put(trimmed, JSONObject(current)) }
                    show = false
                }
            ) { Text("Save current settings") }
        },
        dismissButton = { TextButton(onClick = { show = false }) { Text("Close") } }
    )
}
