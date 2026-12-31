package com.ayush.docshift.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream

class RasterPdfWriterTest {
    @get:Rule
    val directory = TemporaryFolder()

    @Test
    fun writesPagesAndCrossReferenceOffsetsInExportOrder() {
        val file = directory.newFile("organized.pdf")
        val image = ByteArrayOutputStream().apply { write(byteArrayOf(-1, -40, -1, -39)) }
        file.outputStream().use { stream ->
            val writer = RasterPdfWriter(stream, 2)
            writer.writePage(0, 842, 595, 16, 8, image)
            writer.writePage(1, 595, 842, 8, 16, image)
            writer.finish()
        }

        val pdf = file.readText(Charsets.ISO_8859_1)
        assertTrue(pdf.contains("/Kids [3 0 R 6 0 R ]"))
        assertTrue(pdf.indexOf("/MediaBox [0 0 842 595]") in 1 until pdf.indexOf("/MediaBox [0 0 595 842]"))
        assertTrue(pdf.contains("/Filter /DCTDecode /Length 4"))
        val crossReference = pdf.substringAfter("startxref\n").substringBefore('\n').toInt()
        val entries = pdf.substring(crossReference).lineSequence().take(11).toList()
        assertEquals("xref", entries[0])
        assertEquals("0 9", entries[1])
        for (id in 1..8) {
            val offset = entries[id + 2].substringBefore(' ').toInt()
            assertTrue(pdf.startsWith("$id 0 obj\n", offset))
        }
    }
}
