package com.ayush.docshift

import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ayush.docshift.pdf.PdfOrganizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class PdfMergeTest {
    @Test
    fun mergesPagesInSelectedDocumentOrder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "pdf-merge-test-").toFile()
        try {
            val first = File(directory, "first.pdf").also { createPdf(it, listOf(150, 200)) }
            val second = File(directory, "second.pdf").also { createPdf(it, listOf(300)) }
            val output = File(directory, "merged.pdf")
            val progress = mutableListOf<Pair<Int, Int>>()

            runBlocking {
                PdfOrganizer.merge(
                    context.contentResolver,
                    listOf(Uri.fromFile(second), Uri.fromFile(first)),
                    directory,
                    output
                ) { done, total -> progress += done to total }
            }

            val descriptor = ParcelFileDescriptor.open(output, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(descriptor).use { renderer ->
                assertEquals(3, renderer.pageCount)
                val widths = List(renderer.pageCount) { index ->
                    renderer.openPage(index).use { it.width }
                }
                assertEquals(listOf(300, 150, 200), widths)
            }
            assertEquals(listOf(0 to 3, 1 to 3, 2 to 3, 3 to 3), progress)
            assertEquals(setOf("first.pdf", "second.pdf", "merged.pdf"), directory.list()?.toSet())
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun createPdf(file: File, widths: List<Int>) {
        val document = PdfDocument()
        try {
            widths.forEachIndexed { index, width ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(width, 400, index + 1).create())
                page.canvas.drawColor(android.graphics.Color.WHITE)
                document.finishPage(page)
            }
            file.outputStream().use(document::writeTo)
        } finally {
            document.close()
        }
    }
}
