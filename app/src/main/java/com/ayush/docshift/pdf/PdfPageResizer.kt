package com.ayush.docshift.pdf

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

internal enum class PdfPaperSize(val label: String, val width: Int, val height: Int) {
    A4("A4 · 210 × 297 mm", 595, 842),
    A3("A3 · 297 × 420 mm", 842, 1191),
    A5("A5 · 148 × 210 mm", 420, 595),
    Letter("Letter · 8.5 × 11 in", 612, 792),
    Legal("Legal · 8.5 × 14 in", 612, 1008)
}

internal enum class PdfPageOrientation(val label: String) {
    Match("Match original"), Portrait("Portrait"), Landscape("Landscape")
}

internal object PdfPageResizer {
    suspend fun resize(
        resolver: ContentResolver,
        uri: Uri,
        cacheDir: File,
        paper: PdfPaperSize,
        orientation: PdfPageOrientation,
        onProgress: suspend (Int, Int) -> Unit
    ): File {
        val job = currentCoroutineContext()
        val source = File.createTempFile("resize_source_", ".pdf", cacheDir)
        var output: File? = null
        var completed = false
        try {
            val count = PdfOrganizer.open(resolver, uri, source)
            val result = File.createTempFile("DocShift_resized_", ".pdf", cacheDir)
            output = result
            onProgress(0, count)
            openRenderer(source).use { renderer ->
                result.outputStream().use { stream ->
                    val writer = RasterPdfWriter(stream, count)
                    for (index in 0 until count) {
                        job.ensureActive()
                        renderer.openPage(index).use { page ->
                            require(page.width > 0 && page.height > 0) { "Invalid PDF page dimensions." }
                            val landscape = orientation == PdfPageOrientation.Landscape ||
                                (orientation == PdfPageOrientation.Match && page.width > page.height)
                            val width = if (landscape) paper.height else paper.width
                            val height = if (landscape) paper.width else paper.height
                            // Fit the entire original page inside the new page without stretching or cropping.
                            val density = minOf(3f, 2400f / maxOf(width, height))
                            val imageWidth = (width * density).roundToInt().coerceAtLeast(1)
                            val imageHeight = (height * density).roundToInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(imageWidth, imageHeight, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(Color.WHITE)
                                val scale = minOf(imageWidth.toFloat() / page.width, imageHeight.toFloat() / page.height)
                                val matrix = Matrix().apply {
                                    setScale(scale, scale)
                                    postTranslate((imageWidth - page.width * scale) / 2f, (imageHeight - page.height * scale) / 2f)
                                }
                                page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                job.ensureActive()
                                val jpeg = ByteArrayOutputStream()
                                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 94, jpeg)) { "Could not encode a PDF page." }
                                writer.writePage(index, width, height, imageWidth, imageHeight, jpeg)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        onProgress(index + 1, count)
                    }
                    job.ensureActive()
                    writer.finish()
                }
            }
            validateReadable(result, count, { job.ensureActive() })
            completed = true
            return result
        } finally {
            source.delete()
            if (!completed) output?.delete()
        }
    }
}
