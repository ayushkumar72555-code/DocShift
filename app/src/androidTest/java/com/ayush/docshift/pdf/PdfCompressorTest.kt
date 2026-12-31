package com.ayush.docshift.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfCompressorTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var directory: File

    @Before fun setup() {
        PDFBoxResourceLoader.init(context)
        directory = File(context.cacheDir, "compression_test_${System.nanoTime()}").apply { mkdirs() }
    }

    @After fun cleanup() { directory.deleteRecursively() }

    private fun fixture(withImage: Boolean = false): File {
        val file = File(directory, "input.pdf")
        PDDocument().use { document ->
            repeat(2) { index ->
                val page = PDPage(PDRectangle.LETTER)
                document.addPage(page)
                PDPageContentStream(document, page, PDPageContentStream.AppendMode.OVERWRITE, false).use { content ->
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA, 12f)
                    content.newLineAtOffset(32f, 740f)
                    content.showText("Readable text page ${index + 1}")
                    content.endText()
                    // Uncompressed vector operators make lossless reduction measurable.
                    repeat(1500) { content.addRect(32f, 100f, 100f, 20f); content.stroke() }
                    if (withImage && index == 0) {
                        val bitmap = Bitmap.createBitmap(800, 800, Bitmap.Config.ARGB_8888)
                        bitmap.setHasAlpha(false)
                        try {
                            val row = IntArray(800)
                            for (y in 0 until 800) {
                                for (x in row.indices) {
                                    row[x] = Color.rgb((x * 255 / 799), (y * 255 / 799), ((x + y) * 255 / 1598))
                                }
                                bitmap.setPixels(row, 0, 800, 0, y, 800, 1)
                            }
                            content.drawImage(JPEGFactory.createFromImage(document, bitmap, 1f), 32f, 200f, 400f, 400f)
                        } finally { bitmap.recycle() }
                    }
                }
                val link = PDAnnotationLink().apply {
                    rectangle = PDRectangle(30f, 720f, 170f, 24f)
                    action = PDActionURI().apply { uri = "https://example.com/page/${index + 1}" }
                }
                page.annotations.add(link)
            }
            document.save(file)
        }
        return file
    }

    private suspend fun compress(file: File, kb: Int, mode: PdfCompressor.CompressionMode): PdfCompressor.Result =
        PdfCompressor.compressToTarget(context, Uri.fromFile(file), kb, File(directory, "out"), mode) { _, _ -> }

    private fun assertStructure(original: File, compressed: File) {
        PDDocument.load(original).use { before ->
            PDDocument.load(compressed).use { after ->
                assertEquals(before.numberOfPages, after.numberOfPages)
                assertEquals(PDFTextStripper().getText(before), PDFTextStripper().getText(after))
                assertTrue(PDFTextStripper().getText(after).contains("Readable text page 2"))
                for (index in 0 until before.numberOfPages) {
                    val a = before.getPage(index)
                    val b = after.getPage(index)
                    assertEquals(a.mediaBox.width, b.mediaBox.width, 0f)
                    assertEquals(a.mediaBox.height, b.mediaBox.height, 0f)
                    // Decoded page operators (including text and vectors) remain byte-identical.
                    assertArrayEquals(a.contents.use { it.readBytes() }, b.contents.use { it.readBytes() })
                    val link = b.annotations.single() as PDAnnotationLink
                    assertEquals("https://example.com/page/${index + 1}", (link.action as PDActionURI).uri)
                }
            }
        }
    }

    @Test fun losslessCompressionPreservesTextVectorsLinksAndInput() = runBlocking {
        val source = fixture()
        val originalBytes = source.readBytes()
        val result = compress(source, 20, PdfCompressor.CompressionMode.Lossless)
        assertTrue(result.file.length() < source.length())
        assertTrue(result.targetMet)
        assertFalse(result.optimizedImages)
        assertStructure(source, result.file)
        assertArrayEquals(originalBytes, source.readBytes())
        val preview = renderCompressionPreview(result.file, 1)
        try { assertTrue(preview.width > 0 && preview.height > 0) } finally { preview.recycle() }
    }

    @Test fun impossibleTargetReturnsBestReadableResultAndNeverUpsizes() = runBlocking {
        val source = fixture(true)
        val bytes = source.readBytes()
        val result = compress(source, 1, PdfCompressor.CompressionMode.Maximum)
        assertFalse(result.targetMet)
        assertTrue(result.file.length() in 1..source.length())
        assertStructure(source, result.file)
        PDDocument.load(result.file).use { document ->
            val resources = document.getPage(0).resources
            val image = resources.getXObject(resources.xObjectNames.first()) as PDImageXObject
            assertEquals(800, image.width)
            assertEquals(800, image.height)
        }
        assertArrayEquals(bytes, source.readBytes())
    }

    @Test fun alreadyUnderTargetReturnsExactBytes() = runBlocking {
        val source = fixture()
        val result = compress(source, 2000, PdfCompressor.CompressionMode.Maximum)
        assertTrue(result.targetMet)
        assertTrue(result.unchanged)
        assertArrayEquals(source.readBytes(), result.file.readBytes())
    }
}
