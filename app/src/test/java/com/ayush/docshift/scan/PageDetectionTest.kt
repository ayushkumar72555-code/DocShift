package com.ayush.docshift.scan

import org.junit.Assert.*
import org.junit.Test

class PageDetectionTest {
    @Test
    fun detectsPerspectiveSheetWithDarkPrint() {
        val width = 120
        val height = 100
        val scene = IntArray(width * height) { 47 }
        for (y in 12..86) {
            val left = 24 - (y - 12) / 9
            val right = 91 + (y - 12) / 13
            for (x in left..right) {
                val ink = y % 9 == 0 && x in left + 8..right - 8
                scene[y * width + x] = if (ink) 60 else 230
            }
        }

        val page = PageDetector.detect(scene, width, height)
        assertNotNull(page)
        assertTrue(page!!.area in 0.41f..0.52f)
        assertTrue(page.corners[3].x < page.corners[0].x)
        assertTrue(page.corners[2].x > page.corners[1].x)
    }

    @Test
    fun ignoresBlankAndClippedScenes() {
        assertNull(PageDetector.detect(IntArray(1200) { 205 }, 40, 30))
        val clipped = IntArray(1200) { i -> if (i % 40 < 25) 220 else 30 }
        assertNull(PageDetector.detect(clipped, 40, 30))
    }

    @Test
    fun requiresASteadyPageBeforeAutoCapture() {
        val gate = StablePageGate()
        val page = PageQuad.full
        assertFalse(gate.update(page, 100))
        assertFalse(gate.update(page, 899))
        assertTrue(gate.update(page, 900))
        assertFalse(gate.update(null, 1000))
        assertFalse(gate.update(page, 1100))
    }

    @Test
    fun manualCropRejectsCrossedCorners() {
        val page = PageQuad.full
        assertEquals(page, page.withCorner(0, ScanPoint(0.9f, 0.9f)))
        assertTrue(page.withCorner(0, ScanPoint(0.1f, 0.1f)).isUsable())
    }
}
