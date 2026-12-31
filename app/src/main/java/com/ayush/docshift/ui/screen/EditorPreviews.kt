package com.ayush.docshift.ui.screen

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class EditorPreview(val name: String? = null, val bitmap: Bitmap? = null)

private val previewWorker = Dispatchers.IO.limitedParallelism(1)

internal class EditorPreviewCache<K : Any> {
    private val entries = object : LruCache<K, EditorPreview>(4 * 1024 * 1024) {
        override fun sizeOf(key: K, value: EditorPreview): Int =
            512 + (value.bitmap?.allocationByteCount ?: 0)
    }

    fun get(key: K): EditorPreview? = entries.get(key)

    suspend fun load(key: K, decode: () -> EditorPreview): EditorPreview = withContext(previewWorker) {
        entries.get(key) ?: decode().also { entries.put(key, it) }
    }
}

@Composable
internal fun <K : Any> rememberEditorPreview(cache: EditorPreviewCache<K>, key: K, decode: () -> EditorPreview): State<EditorPreview?> =
    produceState<EditorPreview?>(cache.get(key), cache, key) {
        value = cache.get(key) ?: cache.load(key, decode)
    }
