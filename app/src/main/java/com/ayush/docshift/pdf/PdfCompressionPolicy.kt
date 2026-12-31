package com.ayush.docshift.pdf

/** Highest quality first; only the strongest pass may resize oversized embedded images. */
internal object PdfCompressionPolicy {
    const val MAX_STREAM_BYTES = 8L * 1024 * 1024
    const val MAX_IMAGE_PIXELS = 12_000_000L
    const val MIN_JPEG_QUALITY = 76
    const val MAX_DECODED_STREAM_BYTES = 24L * 1024 * 1024
    const val SCAN_LONG_EDGE = 2400
    const val MIN_RESIZE_SCALE = 0.70f

    fun imageDimensions(width: Int, height: Int, quality: Int): Pair<Int, Int> {
        val longEdge = maxOf(width, height)
        if (quality > MIN_JPEG_QUALITY || longEdge <= SCAN_LONG_EDGE ||
            minOf(width, height) < 1400) return width to height
        val scale = maxOf(MIN_RESIZE_SCALE, SCAN_LONG_EDGE.toFloat() / longEdge)
        return kotlin.math.ceil(width * scale.toDouble()).toInt() to
            kotlin.math.ceil(height * scale.toDouble()).toInt()
    }

    data class RasterPass(val dpi: Int, val jpegQuality: Int)

    // Highest quality first; very small targets may require substantial loss of detail.
    val targetRasterPasses = listOf(
        RasterPass(240, 88), RasterPass(200, 82), RasterPass(170, 78),
        RasterPass(140, 74), RasterPass(120, 68), RasterPass(96, 60),
        RasterPass(72, 50), RasterPass(54, 40), RasterPass(36, 30),
        RasterPass(24, 20), RasterPass(12, 12), RasterPass(6, 8),
        RasterPass(1, 5)
    )

    val targetQualities = listOf(95, 90, 84, MIN_JPEG_QUALITY)

    fun needsMorePasses(bestBytes: Long, targetBytes: Long?): Boolean =
        targetBytes == null || bestBytes > targetBytes

    fun targetBytes(kb: Int): Long {
        require(kb > 0) { "Target size must be greater than 0" }
        return kb.toLong() * 1024
    }

    fun isSmaller(candidate: Long, best: Long): Boolean = candidate in 1 until best

    fun safeImageSize(width: Int, height: Int): Boolean =
        width > 0 && height > 0 && width.toLong() * height <= MAX_IMAGE_PIXELS
}
