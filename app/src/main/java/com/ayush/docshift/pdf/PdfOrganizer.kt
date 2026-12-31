package com.ayush.docshift.pdf

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.roundToInt

internal data class OrganizedPage(val sourceIndex: Int, val rotation: Int = 0)

internal object PdfOrganizer {
    suspend fun open(resolver: ContentResolver, uri: Uri, source: File): Int {
        val job = currentCoroutineContext()
        val input = resolver.openInputStream(uri) ?: throw IOException("Could not open the PDF.")
        input.use { stream ->
            source.outputStream().buffered().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    job.ensureActive()
                    val count = stream.read(buffer)
                    if (count == -1) break
                    output.write(buffer, 0, count)
                }
            }
        }
        return withRenderer(source) { renderer ->
            renderer.pageCount.also { require(it > 0) { "This PDF has no pages." } }
        }
    }

    fun thumbnail(source: File, index: Int): Bitmap =
        withRenderer(source) { renderer ->
            renderer.openPage(index).use { page -> render(page, 0, 240, 1f) }
        }

    suspend fun export(source: File, pages: List<OrganizedPage>, output: File, onProgress: (Int) -> Unit) {
        require(pages.isNotEmpty()) { "Select at least one page." }
        val job = currentCoroutineContext()
        FileOutputStream(output).use { stream ->
            val document = RasterPdfWriter(stream, pages.size)
            withRenderer(source) { renderer ->
                pages.forEachIndexed { index, item ->
                    job.ensureActive()
                    writePage(renderer, document, index, item)
                    onProgress(index + 1)
                }
            }
            job.ensureActive()
            document.finish()
        }
    }

    suspend fun merge(
        resolver: ContentResolver,
        inputs: List<Uri>,
        cacheDir: File,
        output: File,
        onProgress: suspend (Int, Int) -> Unit
    ) {
        require(inputs.size >= 2) { "Choose at least two PDFs." }
        val job = currentCoroutineContext()
        val temporary = mutableListOf<File>()
        try {
            val sources = inputs.mapIndexed { index, uri ->
                job.ensureActive()
                val file = File.createTempFile("merge_source_", ".pdf", cacheDir)
                temporary += file
                val count = try {
                    open(resolver, uri, file)
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Exception) {
                    throw IOException("Could not open PDF ${index + 1}. Check that it is readable and unlocked.", failure)
                }
                file to count
            }
            val total = sources.sumOf { it.second.toLong() }
            require(total <= (Int.MAX_VALUE - 3) / 3) { "The combined PDF has too many pages." }
            val pageCount = total.toInt()
            onProgress(0, pageCount)
            FileOutputStream(output).use { stream ->
                val document = RasterPdfWriter(stream, pageCount)
                var outputIndex = 0
                for ((file, count) in sources) {
                    withRenderer(file) { renderer ->
                        repeat(count) { index ->
                            job.ensureActive()
                            writePage(renderer, document, outputIndex, OrganizedPage(index))
                            onProgress(++outputIndex, pageCount)
                        }
                    }
                    file.delete()
                }
                job.ensureActive()
                document.finish()
            }
        } finally {
            temporary.forEach { it.delete() }
        }
    }

    private fun writePage(renderer: PdfRenderer, document: RasterPdfWriter, index: Int, item: OrganizedPage) {
        renderer.openPage(item.sourceIndex).use { page ->
            val sideways = item.rotation % 180 != 0
            val width = if (sideways) page.height else page.width
            val height = if (sideways) page.width else page.height
            val bitmap = render(page, item.rotation, 1800, 2f)
            try {
                val jpeg = ByteArrayOutputStream()
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, jpeg)) { "Could not encode a PDF page." }
                document.writePage(index, width, height, bitmap.width, bitmap.height, jpeg)
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun render(page: PdfRenderer.Page, rotation: Int, limit: Int, maximumScale: Float): Bitmap {
        require(page.width > 0 && page.height > 0) { "This PDF contains a page with invalid dimensions." }
        val sideways = rotation % 180 != 0
        val width = if (sideways) page.height else page.width
        val height = if (sideways) page.width else page.height
        val scale = minOf(maximumScale, limit.toFloat() / maxOf(width, height))
        val bitmap = Bitmap.createBitmap(
            (width * scale).roundToInt().coerceAtLeast(1),
            (height * scale).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        try {
            bitmap.eraseColor(Color.WHITE)
            val matrix = Matrix().apply {
                setRotate(rotation.toFloat())
                when (rotation) {
                    90 -> postTranslate(page.height.toFloat(), 0f)
                    180 -> postTranslate(page.width.toFloat(), page.height.toFloat())
                    270 -> postTranslate(0f, page.width.toFloat())
                }
                postScale(scale, scale)
            }
            page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        } catch (failure: Throwable) {
            bitmap.recycle()
            throw failure
        }
    }

    private inline fun <T> withRenderer(source: File, action: (PdfRenderer) -> T): T {
        val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try {
            PdfRenderer(descriptor)
        } catch (failure: Throwable) {
            descriptor.close()
            throw failure
        }
        return renderer.use(action)
    }
}

