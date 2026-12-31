package com.ayush.docshift.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.math.roundToInt

internal fun openRenderer(file: File): PdfRenderer {
    val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    return try { PdfRenderer(fd) } catch (error: Exception) { fd.close(); throw error }
}

private fun render(page: PdfRenderer.Page, maxDimension: Int): Bitmap {
    require(page.width > 0 && page.height > 0) { "Invalid PDF page dimensions" }
    val scale = maxDimension.toFloat() / maxOf(page.width, page.height)
    val bitmap = Bitmap.createBitmap(
        (page.width * scale).roundToInt().coerceAtLeast(1),
        (page.height * scale).roundToInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888
    )
    try {
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, Matrix().apply { setScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    } catch (error: Exception) {
        bitmap.recycle()
        throw error
    }
}

internal fun renderCompressionPreview(file: File, index: Int): Bitmap =
    openRenderer(file).use { renderer ->
        renderer.openPage(index).use { render(it, 1600) }
    }

internal fun validateReadable(
    file: File, expectedPages: Int, check: () -> Unit, original: File? = null, compareAppearance: Boolean = true
) {
    openRenderer(file).use { renderer ->
        require(renderer.pageCount == expectedPages) { "PDF page count changed" }
        if (original == null) {
            for (index in 0 until expectedPages) {
                check()
                renderer.openPage(index).use { render(it, 96).recycle() }
            }
        } else {
            openRenderer(original).use { baseline ->
                for (index in 0 until expectedPages) {
                    check()
                    baseline.openPage(index).use { before ->
                        renderer.openPage(index).use { after ->
                            require(before.width == after.width && before.height == after.height) {
                                "PDF page dimensions changed"
                            }
                            if (!compareAppearance) {
                                render(after, 96).recycle()
                            } else {
                                val a = render(before, 1024)
                                try {
                                    val b = render(after, 1024)
                                    try {
                                        require(similarCompressionPixels(a, b, check)) { "PDF page appearance changed" }
                                    } finally { b.recycle() }
                                } finally { a.recycle() }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun similarCompressionPixels(a: Bitmap, b: Bitmap, check: () -> Unit): Boolean {
        if (a.width != b.width || a.height != b.height) return false
        // Every 32x32 region is sampled, including margins. Conservative heuristic,
        // not an OCR/readability guarantee; users can inspect the page previews.
        for (top in 0 until a.height step 32) {
            check()
            for (left in 0 until a.width step 32) {
                var error = 0
                var samples = 0
                for (y in top until minOf(top + 32, a.height) step 4) {
                    for (x in left until minOf(left + 32, a.width) step 4) {
                        val p = a.getPixel(x, y)
                        val q = b.getPixel(x, y)
                        for (shift in 0..16 step 8) {
                            error += kotlin.math.abs(((p shr shift) and 255) - ((q shr shift) and 255))
                            samples++
                        }
                    }
                }
                if (error > samples * 12) return false
            }
        }
        return true
}
