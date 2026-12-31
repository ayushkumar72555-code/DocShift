package com.ayush.docshift.pdf

import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfPageResizerTest {
    @Test fun resizesBothOrientationsWithoutReplacingSource() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "resize_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val source = File(directory, "source.pdf")
            val document = PdfDocument()
            try {
                listOf(300 to 400, 450 to 300).forEachIndexed { index, (width, height) ->
                    val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, index + 1).create())
                    page.canvas.drawColor(Color.WHITE)
                    document.finishPage(page)
                }
                source.outputStream().use(document::writeTo)
            } finally { document.close() }
            val original = source.readBytes()
            val progress = mutableListOf<Pair<Int, Int>>()
            val resized = PdfPageResizer.resize(context.contentResolver, Uri.fromFile(source), directory,
                PdfPaperSize.A4, PdfPageOrientation.Match) { done, total -> progress += done to total }
            openRenderer(resized).use { renderer ->
                assertEquals(2, renderer.pageCount)
                renderer.openPage(0).use { page ->
                    assertEquals(595, page.width)
                    assertEquals(842, page.height)
                }
                renderer.openPage(1).use { page ->
                    assertEquals(842, page.width)
                    assertEquals(595, page.height)
                }
            }
            assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), progress)
            assertArrayEquals(original, source.readBytes())
            assertEquals(setOf(source.name, resized.name), directory.list()?.toSet())
        } finally {
            directory.deleteRecursively()
        }
    }
}
