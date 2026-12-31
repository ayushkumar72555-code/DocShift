package com.ayush.docshift.pdf

/** Highest quality first; no mode changes pixel dimensions or rasterizes pages. */
internal object PdfCompressionPolicy {
    const val MAX_STREAM_BYTES = 8L * 1024 * 1024
    const val MAX_IMAGE_PIXELS = 4_000_000L
    const val MIN_JPEG_QUALITY = 76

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
