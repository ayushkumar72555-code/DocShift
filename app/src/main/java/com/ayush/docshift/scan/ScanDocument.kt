package com.ayush.docshift.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import com.ayush.docshift.pdf.RasterPdfWriter
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

internal enum class ScanFilter(val label: String) {
    Color("Color"), Grayscale("Grayscale"), Monochrome("Black & white")
}

internal data class ScannedPage(
    val file: File,
    val crop: PageQuad,
    val rotation: Int = 0,
    val filter: ScanFilter = ScanFilter.Color
)

internal object ScanDocument {
    private const val MAX_PAGE_EDGE = 3508

    fun decode(file: File, limit: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val size = info.size
            val scale = minOf(1f, limit.toFloat() / maxOf(size.width, size.height))
            decoder.setTargetSize(
                (size.width * scale).roundToInt().coerceAtLeast(1),
                (size.height * scale).roundToInt().coerceAtLeast(1)
            )
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    fun prepare(file: File): ScannedPage {
        val sample = decode(file, 180)
        try {
            val luma = IntArray(sample.width * sample.height)
            sample.getPixels(luma, 0, sample.width, 0, 0, sample.width, sample.height)
            luma.indices.forEach { luma[it] = luminance(luma[it]) }
            return ScannedPage(file, PageDetector.detect(luma, sample.width, sample.height) ?: PageQuad.full)
        } finally {
            sample.recycle()
        }
    }

    fun preview(page: ScannedPage, edge: Int = 480): Bitmap = render(page, edge)

    suspend fun write(pages: List<ScannedPage>, output: File, onProgress: suspend (Int) -> Unit) {
        require(pages.isNotEmpty()) { "Capture at least one page." }
        val job = currentCoroutineContext()
        output.outputStream().use { stream ->
            val writer = RasterPdfWriter(stream, pages.size)
            pages.forEachIndexed { index, page ->
                job.ensureActive()
                val bitmap = render(page, MAX_PAGE_EDGE)
                try {
                    val jpeg = ByteArrayOutputStream()
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 96, jpeg)) { "Could not encode a scanned page." }
                    val scale = 842f / maxOf(bitmap.width, bitmap.height)
                    writer.writePage(
                        index, ceil(bitmap.width * scale).toInt(), ceil(bitmap.height * scale).toInt(),
                        bitmap.width, bitmap.height, jpeg
                    )
                } finally {
                    bitmap.recycle()
                }
                onProgress(index + 1)
            }
            job.ensureActive()
            writer.finish()
        }
    }

    private fun render(page: ScannedPage, limit: Int): Bitmap {
        val original = decode(page.file, limit)
        try {
            val points = page.crop.corners.map { ScanPoint(it.x * original.width, it.y * original.height) }
            val width = maxOf(points[0].distanceTo(points[1]), points[3].distanceTo(points[2])).coerceAtLeast(1f)
            val height = maxOf(points[0].distanceTo(points[3]), points[1].distanceTo(points[2])).coerceAtLeast(1f)
            val scale = minOf(1f, limit / maxOf(width, height))
            val w = (width * scale).roundToInt().coerceAtLeast(1)
            val h = (height * scale).roundToInt().coerceAtLeast(1)
            val turns = page.rotation / 90
            val outputWidth = if (turns % 2 == 0) w else h
            val outputHeight = if (turns % 2 == 0) h else w
            val target = listOf(
                ScanPoint(0f, 0f), ScanPoint(outputWidth.toFloat(), 0f),
                ScanPoint(outputWidth.toFloat(), outputHeight.toFloat()), ScanPoint(0f, outputHeight.toFloat())
            )
            fun coordinates(corners: List<ScanPoint>) = corners.flatMap { listOf(it.x, it.y) }.toFloatArray()
            val transform = Matrix()
            val rotatedTarget = List(4) { target[(it + turns) % 4] }
            check(transform.setPolyToPoly(coordinates(points), 0, coordinates(rotatedTarget), 0, 4)) {
                "The page crop could not be applied."
            }

            val bitmap = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    if (page.filter != ScanFilter.Color) {
                        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                    }
                }
                canvas.drawBitmap(original, transform, paint)
                if (page.filter == ScanFilter.Monochrome) applyMonochrome(bitmap)
                return bitmap
            } catch (failure: Throwable) {
                bitmap.recycle()
                throw failure
            }
        } finally {
            original.recycle()
        }
    }

    private fun applyMonochrome(bitmap: Bitmap) {
        val row = IntArray(bitmap.width)
        val counts = IntArray(256)
        for (y in 0 until bitmap.height step 8) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in row.indices step 4) counts[row[x] and 255]++
        }
        val target = counts.sum() * 3 / 4
        var population = 0
        val paper = counts.indices.firstOrNull {
            population += counts[it]
            population >= target
        } ?: 220
        val cutoff = (paper - 35).coerceIn(80, 220)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in row.indices) row[x] = if ((row[x] and 255) >= cutoff) Color.WHITE else Color.BLACK
            bitmap.setPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
        }
    }

    private fun luminance(color: Int): Int =
        (Color.red(color) * 77 + Color.green(color) * 150 + Color.blue(color) * 29) shr 8
}
