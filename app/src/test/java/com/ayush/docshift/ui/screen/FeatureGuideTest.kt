package com.ayush.docshift.ui.screen

import org.junit.Assert.*
import org.junit.Test

class FeatureGuideTest {
    private val lessons = featureGuideSections.flatMap { it.lessons }

    @Test fun includesEveryHomeAndIncomingShareTool() {
        val homeTools = setOf(Screen.DocSafe, Screen.Compress, Screen.Resize, Screen.PdfCompress,
            Screen.ImageToPdf, Screen.PdfToImage, Screen.PdfOrganize, Screen.PdfMerge, Screen.ScanToPdf)
        val shareTools = SharedFileKind.entries.flatMap { kind -> sharedActions(kind).map { it.screen } }.toSet()
        val covered = lessons.mapNotNull { it.screen }.toSet()
        assertEquals(homeTools + shareTools, covered)
    }

    @Test fun lessonsHaveUniqueIdsAndUsefulSteps() {
        assertEquals(lessons.size, lessons.map { it.id }.distinct().size)
        assertTrue(lessons.all { it.title.isNotBlank() && it.summary.isNotBlank() && it.steps.size >= 2 })
    }

    @Test fun retainsEveryAnimatedGestureTutorial() {
        assertEquals(GestureDemo.entries.toSet(), lessons.mapNotNull { it.demo }.toSet())
    }
}
