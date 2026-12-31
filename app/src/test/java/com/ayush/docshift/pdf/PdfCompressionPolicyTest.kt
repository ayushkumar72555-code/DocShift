package com.ayush.docshift.pdf

import org.junit.Assert.*
import org.junit.Test

class PdfCompressionPolicyTest {
    @Test fun convertsTargetsWithoutIntegerOverflow() {
        assertEquals(512_000L, PdfCompressionPolicy.targetBytes(500))
        assertEquals(Int.MAX_VALUE.toLong() * 1024, PdfCompressionPolicy.targetBytes(Int.MAX_VALUE))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroTarget() { PdfCompressionPolicy.targetBytes(0) }

    @Test fun rejectsEmptyEqualOrLargerCandidates() {
        assertTrue(PdfCompressionPolicy.isSmaller(500, 501))
        assertFalse(PdfCompressionPolicy.isSmaller(0, 500))
        assertFalse(PdfCompressionPolicy.isSmaller(500, 500))
        assertFalse(PdfCompressionPolicy.isSmaller(501, 500))
    }

    @Test fun onlyTargetModeStopsAtTheRequestedSize() {
        assertTrue(PdfCompressionPolicy.needsMorePasses(1, null))
        assertTrue(PdfCompressionPolicy.needsMorePasses(513, 512))
        assertFalse(PdfCompressionPolicy.needsMorePasses(512, 512))
        assertFalse(PdfCompressionPolicy.needsMorePasses(511, 512))
    }

    @Test fun boundsImageMemoryWithoutOverflow() {
        assertTrue(PdfCompressionPolicy.safeImageSize(2000, 2000))
        assertFalse(PdfCompressionPolicy.safeImageSize(2001, 2000))
        assertFalse(PdfCompressionPolicy.safeImageSize(Int.MAX_VALUE, Int.MAX_VALUE))
        assertFalse(PdfCompressionPolicy.safeImageSize(0, 100))
    }
}
