package com.ayush.docshift.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.DeflaterOutputStream
import kotlin.math.roundToInt

/** Explicit target-size fallback: render once per page, with the visible page size intact. */
internal fun rasterizeForTarget(
    source: File, output: File, pass: PdfCompressionPolicy.RasterPass, check: () -> Unit
) {
    openRenderer(source).use { renderer ->
        output.outputStream().use { stream ->
            val writer = RasterPdfWriter(stream, renderer.pageCount)
            for (index in 0 until renderer.pageCount) {
                check()
                renderer.openPage(index).use { page ->
                    require(page.width > 0 && page.height > 0)
                    // Bound bitmap memory even for unusually large PDF pages.
                    val scale = minOf(pass.dpi / 72f, 3200f / maxOf(page.width, page.height))
                    val width = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val height = (page.height * scale).roundToInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    try {
                        bitmap.eraseColor(Color.WHITE)
                        bitmap.setHasAlpha(false)
                        page.render(bitmap, null, Matrix().apply {
                            setScale(width / page.width.toFloat(), height / page.height.toFloat())
                        }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        check()
                        val jpeg = ByteArrayOutputStream()
                        kotlin.check(bitmap.compress(Bitmap.CompressFormat.JPEG, pass.jpegQuality, jpeg)) {
                            "Unable to encode PDF page"
                        }
                        // Flat labels, diagrams, and blank pages often compress more
                        // efficiently with lossless RGB than with JPEG.
                        val rgb = ByteArrayOutputStream()
                        DeflaterOutputStream(rgb).use { compressed ->
                            val pixels = IntArray(width)
                            val row = ByteArray(width * 3)
                            for (y in 0 until height) {
                                check()
                                bitmap.getPixels(pixels, 0, width, 0, y, width, 1)
                                for (x in pixels.indices) {
                                    val pixel = pixels[x]
                                    row[x * 3] = (pixel ushr 16).toByte()
                                    row[x * 3 + 1] = (pixel ushr 8).toByte()
                                    row[x * 3 + 2] = pixel.toByte()
                                }
                                compressed.write(row)
                                if (rgb.size() >= jpeg.size()) break
                            }
                        }
                        val lossless = rgb.size() < jpeg.size()
                        writer.writePage(index, page.width, page.height, width, height,
                            if (lossless) rgb else jpeg, losslessRgb = lossless)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
            writer.finish()
        }
    }
}
