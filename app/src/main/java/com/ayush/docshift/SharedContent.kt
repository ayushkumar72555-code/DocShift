package com.ayush.docshift

import android.content.Intent
import android.net.Uri
import com.ayush.docshift.ui.screen.SharedFileKind

internal data class SharedContent(val kind: SharedFileKind, val uris: List<Uri>)

/** Classify the Android share payload before displaying any actions. */
@Suppress("DEPRECATION")
internal fun extractSharedContent(intent: Intent?): SharedContent? {
    intent ?: return null
    val kind = when {
        intent.type?.startsWith("image/", ignoreCase = true) == true -> SharedFileKind.Image
        intent.type.equals("application/pdf", ignoreCase = true) -> SharedFileKind.Pdf
        else -> return null
    }
    val streams = when (intent.action) {
        Intent.ACTION_SEND -> listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        Intent.ACTION_SEND_MULTIPLE -> intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        else -> return null
    }
    val uris = streams.ifEmpty {
        intent.clipData?.let { clip ->
            (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
        }.orEmpty()
    }.distinct()
    return uris.takeIf { it.isNotEmpty() }?.let { SharedContent(kind, it) }
}
