package com.ayush.docshift.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlin.coroutines.coroutineContext

object PdfCompressor {
    // Keep existing enum names so saved presets continue to work.
    enum class CompressionMode(val label: String, val description: String, internal val qualities: List<Int>) {
        Lossless("Lossless", "No image quality loss. Optimizes PDF streams.", emptyList()),
        ImagesOnly("Image optimized", "Very gentle JPEG compression; keeps original resolution.", listOf(95)),
        HighQuality("High quality", "Keeps images sharp; gentle JPEG recompression.", listOf(95, 90)),
        Balanced("Balanced", "Preserves text and vectors; moderately compresses JPEG images.", listOf(95, 90, 84)),
        Maximum("Maximum compression", "Stronger image compression; may resize very large scans or soften fine detail.", listOf(95, 90, 84, PdfCompressionPolicy.MIN_JPEG_QUALITY))
    }

    data class Result(
        val file: File,
        val original: File,
        val targetBytes: Long?,
        val pageCount: Int,
        val signed: Boolean,
        val optimizedImages: Boolean,
        val resizedImages: Boolean,
        val rasterized: Boolean = false
    ) {
        val targetMet: Boolean get() = targetBytes?.let { file.length() <= it } == true
        val requiresBestAcceptance: Boolean get() = targetBytes != null && !targetMet
        val unchanged: Boolean get() = file.length() == original.length()
    }

    private fun copy(input: InputStream, output: OutputStream, check: () -> Unit) {
        val buffer = ByteArray(64 * 1024)
        while (true) {
            check()
            val count = input.read(buffer)
            if (count < 0) break
            output.write(buffer, 0, count)
        }
    }

    suspend fun compressByType(
        context: Context,
        pdfUri: Uri,
        mode: CompressionMode,
        outputDir: File,
        onProgress: (Int, Int) -> Unit
    ): Result = compress(context, pdfUri, outputDir, null, mode.qualities, onProgress)

    suspend fun compressToTarget(
        context: Context,
        pdfUri: Uri,
        targetKb: Int,
        outputDir: File,
        onProgress: (Int, Int) -> Unit
    ): Result = compress(
        context, pdfUri, outputDir, PdfCompressionPolicy.targetBytes(targetKb),
        PdfCompressionPolicy.targetQualities, onProgress
    )

    private suspend fun compress(
        context: Context,
        pdfUri: Uri,
        outputDir: File,
        target: Long?,
        qualities: List<Int>,
        onProgress: (Int, Int) -> Unit
    ): Result {
        val job = coroutineContext[Job]
        val check: () -> Unit = { job?.ensureActive() }
        PDFBoxResourceLoader.init(context.applicationContext)
        val session = File(outputDir, "compression_${UUID.randomUUID()}")
        kotlin.check(session.mkdirs()) { "Unable to create temporary compression directory" }
        val source = File(session, "original.pdf")
        val best = File(session, "DocShift_compressed_${UUID.randomUUID()}.pdf")
        val candidate = File(session, "candidate.pdf")
        var completed = false
        try {
            context.contentResolver.openInputStream(pdfUri)?.use { input ->
                source.outputStream().use { copy(input, it, check) }
            } ?: throw IllegalArgumentException("Cannot open PDF")
            check()
            val (pageCount, signed) = load(source, session).use { document ->
                require(!document.isEncrypted) { "Encrypted PDFs are not supported. Use an unlocked copy." }
                require(document.numberOfPages > 0) { "The selected PDF has no pages" }
                document.numberOfPages to (document.signatureDictionaries.isNotEmpty() ||
                    document.document.objects.any { obj ->
                        val dictionary = obj.getObject() as? com.tom_roush.pdfbox.cos.COSDictionary
                        dictionary != null && dictionary.containsKey("ByteRange") && dictionary.containsKey("Contents")
                    })
            }
            // Validate the original and preserve exact bytes if the target is met, no
            // safe reduction is possible, or rewriting would invalidate a signature.
            validateReadable(source, pageCount, check)
            source.inputStream().use { input -> best.outputStream().use { copy(input, it, check) } }
            var optimizedImages = false
            var resizedImages = false
            var rasterized = false
            val passes = listOf<Int?>(null) + qualities
            val rasterPasses = if (target != null) PdfCompressionPolicy.targetRasterPasses else emptyList()
            val totalPasses = passes.size + rasterPasses.size
            if (PdfCompressionPolicy.needsMorePasses(best.length(), target) && !signed) {
                for ((index, quality) in passes.withIndex()) {
                    check()
                    val images = load(source, session).use { document ->
                        var changedImages = false
                        var changedDimensions = false
                        val objects = document.document.objects
                        // Image masks must keep their original samples, even if shared as
                        // regular images elsewhere in the PDF.
                        val masks = java.util.Collections.newSetFromMap(
                            java.util.IdentityHashMap<COSStream, Boolean>()
                        )
                        for (obj in objects) {
                            val dictionary = obj.getObject() as? COSDictionary ?: continue
                            for (key in listOf(COSName.MASK, COSName.SMASK)) {
                                (dictionary.getDictionaryObject(key) as? COSStream)?.let { masks.add(it) }
                            }
                        }
                        for (obj in objects) {
                            check()
                            val stream = obj.getObject() as? COSStream ?: continue
                            val change = if (quality != null && stream !in masks) optimizeImage(stream, quality, check) else ImageChange.None
                            if (change != ImageChange.None) {
                                changedImages = true
                                if (change == ImageChange.Resized) changedDimensions = true
                            } else {
                                deflateStream(stream, check)
                            }
                        }
                        document.save(candidate)
                        changedImages to changedDimensions
                    }
                    check()
                    if (PdfCompressionPolicy.isSmaller(candidate.length(), best.length())) {
                        // Reject structure-preserving candidates that cannot be rendered
                        // or alter appearance. Never replace the input URI.
                        val readable = try {
                            validateReadable(candidate, pageCount, check, source)
                            true
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            false
                        }
                        if (readable) {
                            Files.move(candidate.toPath(), best.toPath(), StandardCopyOption.REPLACE_EXISTING)
                            optimizedImages = images.first
                            resizedImages = images.second
                        }
                    }
                    candidate.delete()
                    onProgress(index + 1, totalPasses)
                    if (!PdfCompressionPolicy.needsMorePasses(best.length(), target)) break
                }
                // Target mode alone can sacrifice PDF structure and resolution, after
                // exhausting all structure-preserving options. Keep the first pass that
                // meets the budget and otherwise retain the smallest valid candidate.
                if (target != null && best.length() > target) {
                    for ((index, pass) in rasterPasses.withIndex()) {
                        check()
                        try {
                            rasterizeForTarget(source, candidate, pass, check)
                            if (PdfCompressionPolicy.isSmaller(candidate.length(), best.length())) {
                                validateReadable(candidate, pageCount, check, source, compareAppearance = false)
                                Files.move(candidate.toPath(), best.toPath(), StandardCopyOption.REPLACE_EXISTING)
                                rasterized = true
                                optimizedImages = false
                                resizedImages = false
                            }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // A failed render is not a usable candidate. Keep the last valid result.
                        } finally {
                            candidate.delete()
                        }
                        onProgress(passes.size + index + 1, totalPasses)
                        if (best.length() <= target) break
                    }
                }
            }
            check()
            completed = true
            return Result(best, source, target, pageCount, signed, optimizedImages, resizedImages, rasterized)
        } catch (_: InvalidPasswordException) {
            throw IllegalArgumentException("Password-protected PDFs are not supported. Use an unlocked copy.")
        } finally {
            candidate.delete()
            if (!completed) session.deleteRecursively()
        }
    }

    private fun load(file: File, tempDir: File): PDDocument =
        PDDocument.load(file, MemoryUsageSetting.setupMixed(16L * 1024 * 1024).setTempDir(tempDir))

    private fun singleFilter(stream: COSStream): COSName? = when (val filter = stream.filters) {
        is COSName -> filter
        is COSArray -> if (filter.size() == 1) filter.getObject(0) as? COSName else null
        else -> null
    }

    private fun deflateStream(stream: COSStream, check: () -> Unit) {
        // Recompress plain Flate streams, as well as unfiltered streams, without
        // changing decoded bytes. Skip predictors, external streams and special types.
        val filter = singleFilter(stream)
        if ((stream.filters != null && filter != COSName.FLATE_DECODE) ||
            stream.containsKey(COSName.DECODE_PARMS) ||
            stream.containsKey(COSName.F) || stream.containsKey(COSName.F_FILTER) ||
            stream.containsKey(COSName.F_DECODE_PARMS) ||
            stream.getCOSName(COSName.TYPE) in listOf(COSName.METADATA, COSName.XREF, COSName.OBJ_STM) ||
            stream.length !in 128L..PdfCompressionPolicy.MAX_STREAM_BYTES
        ) return
        val encoded = ByteArrayOutputStream()
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        try {
            DeflaterOutputStream(encoded, deflater).use { output ->
                stream.createInputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        check()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > PdfCompressionPolicy.MAX_DECODED_STREAM_BYTES ||
                            encoded.size() > stream.length) return
                        output.write(buffer, 0, count)
                    }
                }
            }
        } catch (_: java.io.IOException) {
            return
        } finally { deflater.end() }
        if (encoded.size().toLong() + 32 < stream.length) {
            stream.createRawOutputStream().use { encoded.writeTo(it) }
            stream.setItem(COSName.FILTER, COSName.FLATE_DECODE)
        }
    }

    private enum class ImageChange { None, Reencoded, Resized }

    // Allow ordinary image metadata and decode parameters; never rewrite masked
    // images, unusual color spaces, or unknown image-specific dictionary semantics.
    private val safeImageKeys = setOf(
        COSName.TYPE, COSName.SUBTYPE, COSName.WIDTH, COSName.HEIGHT,
        COSName.COLORSPACE, COSName.BITS_PER_COMPONENT, COSName.FILTER, COSName.LENGTH,
        COSName.DECODE, COSName.DECODE_PARMS, COSName.INTENT, COSName.METADATA, COSName.IMAGE_MASK,
        COSName.getPDFName("DL"),
        COSName.getPDFName("Interpolate"), COSName.getPDFName("Name"),
        COSName.getPDFName("StructParent"), COSName.getPDFName("StructParents")
    )

    private fun decodeOpaqueImage(
        stream: COSStream, filter: COSName?, width: Int, height: Int, gray: Boolean, check: () -> Unit
    ): Bitmap? {
        if (filter == COSName.DCT_DECODE) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            stream.createRawInputStream().use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth != width || bounds.outHeight != height || bounds.outMimeType != "image/jpeg") return null
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            return stream.createRawInputStream().use { BitmapFactory.decodeStream(it, null, options) }
        }
        // PDFBox's stream decoder reverses Flate and PNG/TIFF predictors. Decode rows
        // ourselves: PDFBox-Android 2.0.27's grayscale bitmap path uses gray as alpha,
        // which can turn a gray sample white when Android unpremultiplies its channels.
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val components = if (gray) 1 else 3
        val row = ByteArray(width * components)
        val pixels = IntArray(width)
        var completed = false
        try {
            stream.createInputStream().use { input ->
                for (y in 0 until height) {
                    check()
                    var offset = 0
                    while (offset < row.size) {
                        val count = input.read(row, offset, row.size - offset)
                        if (count <= 0) return null
                        offset += count
                    }
                    for (x in 0 until width) {
                        val r = row[x * components].toInt() and 255
                        val g = if (gray) r else row[x * components + 1].toInt() and 255
                        val b = if (gray) r else row[x * components + 2].toInt() and 255
                        pixels[x] = (255 shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bitmap.setPixels(pixels, 0, width, 0, y, width, 1)
                }
                if (input.read() != -1) return null
            }
            bitmap.setHasAlpha(false)
            completed = true
            return bitmap
        } finally { if (!completed) bitmap.recycle() }
    }

    private fun optimizeImage(stream: COSStream, quality: Int, check: () -> Unit): ImageChange {
        val filter = singleFilter(stream)
        val supportedFilter = stream.filters == null || filter in listOf(COSName.DCT_DECODE, COSName.FLATE_DECODE)
        if (stream.getCOSName(COSName.SUBTYPE) != COSName.IMAGE || !supportedFilter ||
            stream.getCOSName(COSName.COLORSPACE) !in listOf(COSName.DEVICERGB, COSName.DEVICEGRAY) ||
            stream.getInt(COSName.BITS_PER_COMPONENT) != 8 ||
            stream.getBoolean(COSName.IMAGE_MASK, false) ||
            stream.keySet().any { it !in safeImageKeys } ||
            stream.length !in 1024L..PdfCompressionPolicy.MAX_STREAM_BYTES
        ) return ImageChange.None
        val width = stream.getInt(COSName.WIDTH)
        val height = stream.getInt(COSName.HEIGHT)
        if (!PdfCompressionPolicy.safeImageSize(width, height)) return ImageChange.None

        val gray = stream.getCOSName(COSName.COLORSPACE) == COSName.DEVICEGRAY
        // Do not reinterpret custom decode arrays or nonstandard JPEG color transforms.
        val decode = stream.getDictionaryObject(COSName.DECODE)
        if (decode != null && (decode !is COSArray ||
                !decode.toFloatArray().contentEquals(if (gray) floatArrayOf(0f, 1f) else floatArrayOf(0f, 1f, 0f, 1f, 0f, 1f)))) {
            return ImageChange.None
        }
        if (filter == COSName.DCT_DECODE) {
            val parameters = stream.getDictionaryObject(COSName.DECODE_PARMS)
            if (parameters != null && (parameters !is COSDictionary || parameters.getInt("ColorTransform", -1) == 0)) {
                return ImageChange.None
            }
        }
        val bitmap = try {
            decodeOpaqueImage(stream, filter, width, height, gray, check)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return ImageChange.None
        } ?: return ImageChange.None
        try {
            if (bitmap.width != width || bitmap.height != height ||
                bitmap.colorSpace?.isSrgb == false) return ImageChange.None
            check()
            val (outputWidth, outputHeight) = PdfCompressionPolicy.imageDimensions(width, height, quality)
            val resized = outputWidth != width || outputHeight != height
            val working = if (resized) Bitmap.createScaledBitmap(bitmap, outputWidth, outputHeight, true) else bitmap
            try {
                val encoded = ByteArrayOutputStream()
                if (!working.compress(Bitmap.CompressFormat.JPEG, quality.coerceAtLeast(PdfCompressionPolicy.MIN_JPEG_QUALITY), encoded) ||
                    encoded.size().toLong() + 32 >= stream.length
                ) return ImageChange.None
                val bytes = encoded.toByteArray()
                // Compare at a bounded resolution to avoid holding two full-size image
                // bitmaps. Candidate page validation also checks the rendered PDF.
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inSampleSize = if (maxOf(outputWidth, outputHeight) > 1800) 2 else 1
                }
                val roundTrip = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return ImageChange.None
                try {
                    val reference = Bitmap.createScaledBitmap(bitmap, roundTrip.width, roundTrip.height, true)
                    try {
                        if (!similarCompressionPixels(reference, roundTrip, check)) return ImageChange.None
                    } finally { if (reference !== bitmap) reference.recycle() }
                } finally { roundTrip.recycle() }
                check()
                // Android's JPEG encoder writes RGB/YCbCr. The previous filter and
                // decode parameters no longer apply. Keep the original object identity.
                stream.createRawOutputStream().use { it.write(bytes) }
                stream.setItem(COSName.FILTER, COSName.DCT_DECODE)
                stream.setItem(COSName.COLORSPACE, COSName.DEVICERGB)
                stream.removeItem(COSName.DECODE_PARMS)
                stream.removeItem(COSName.DECODE)
                stream.removeItem(COSName.getPDFName("DL"))
                stream.setInt(COSName.WIDTH, outputWidth)
                stream.setInt(COSName.HEIGHT, outputHeight)
                return if (resized) ImageChange.Resized else ImageChange.Reencoded
            } finally { if (working !== bitmap) working.recycle() }
        } finally { bitmap.recycle() }
    }
}
