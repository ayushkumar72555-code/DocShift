package com.ayush.docshift

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ayush.docshift.scan.ScanDocument
import com.ayush.docshift.scan.ScanFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class ScanDocumentTest {
    @Test
    fun rotatedAndFilteredPagesProduceAReadablePdf() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "scan-test-").toFile()
        try {
            val photo = File(directory, "page.jpg")
            val bitmap = Bitmap.createBitmap(160, 240, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.DKGRAY)
                canvas.drawRect(20f, 22f, 140f, 218f, Paint().apply { color = Color.WHITE })
                canvas.drawRect(40f, 60f, 120f, 68f, Paint().apply { color = Color.BLACK })
                photo.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
            } finally {
                bitmap.recycle()
            }
            val page = ScanDocument.prepare(photo)
            assertTrue(page.crop.area in 0.55f..0.70f)
            val output = File(directory, "scan.pdf")
            val progress = mutableListOf<Int>()
            runBlocking {
                ScanDocument.write(
                    listOf(page.copy(rotation = 90, filter = ScanFilter.Monochrome), page),
                    output
                ) { progress += it }
            }
            val descriptor = ParcelFileDescriptor.open(output, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(descriptor).use { renderer ->
                assertEquals(2, renderer.pageCount)
                renderer.openPage(0).use { assertTrue(it.width > it.height) }
                renderer.openPage(1).use { assertTrue(it.height > it.width) }
            }
            assertEquals(listOf(1, 2), progress)
        } finally {
            directory.deleteRecursively()
        }
    }
}
