package com.ayush.docshift.ui.screen

import org.junit.Assert.*
import org.junit.Test

class FeatureGuideTest {
    private val lessons = featureGuideSections.flatMap { it.lessons }

    @Test fun includesEveryHomeAndIncomingShareTool() {
        val homeTools = homeToolTiles.map { it.screen }.toSet()
        val shareTools = SharedFileKind.entries.flatMap { kind -> sharedActions(kind).map { it.screen } }.toSet()
        val covered = lessons.mapNotNull { it.screen }.toSet()
        assertEquals(homeTools + shareTools, covered)
    }

    @Test fun everyToolHasOneHomeTileWithAUniqueIcon() {
        val expected = setOf(Screen.DocSafe, Screen.Compress, Screen.Resize, Screen.PdfCompress,
            Screen.PdfResize, Screen.ImageToPdf, Screen.PdfToImage, Screen.PdfOrganize, Screen.PdfMerge,
            Screen.ScanToPdf)
        assertEquals(expected, homeToolTiles.map { it.screen }.toSet())
        assertEquals(expected.size, homeToolTiles.size)
        assertEquals(homeToolTiles.size, homeToolTiles.map { it.icon }.distinct().size)
    }

    @Test fun lessonsHaveUniqueIdsAndUsefulSteps() {
        assertEquals(lessons.size, lessons.map { it.id }.distinct().size)
        assertTrue(lessons.all { it.title.isNotBlank() && it.summary.isNotBlank() && it.steps.size >= 2 })
    }

    @Test fun retainsEveryAnimatedGestureTutorial() {
        assertEquals(GestureDemo.entries.toSet(), lessons.mapNotNull { it.demo }.toSet())
    }
}
