package com.ayush.docshift.pdf

import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.util.Locale

/** Writes finished pages to disk so long documents never retain a bitmap for every page. */
internal class RasterPdfWriter(private val stream: FileOutputStream, pageCount: Int) {
    private val offsets = LongArray(3 + pageCount * 3)

    init {
        write("%PDF-1.4\n")
        stream.write(byteArrayOf(37, -30, -29, -49, -45, 10))
        objectStart(1)
        write("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        objectStart(2)
        write("<< /Type /Pages /Count $pageCount /Kids [")
        repeat(pageCount) { write("${pageId(it)} 0 R ") }
        write("] >>\nendobj\n")
    }

    fun writePage(index: Int, width: Int, height: Int, imageWidth: Int, imageHeight: Int, jpeg: ByteArrayOutputStream,
        losslessRgb: Boolean = false
    ) {
        val page = pageId(index)
        val content = page + 1
        val image = page + 2
        objectStart(page)
        write("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $width $height] " +
            "/Resources << /XObject << /Im0 $image 0 R >> >> /Contents $content 0 R >>\nendobj\n")
        val paint = "q $width 0 0 $height 0 0 cm /Im0 Do Q\n"
        objectStart(content)
        write("<< /Length ${paint.length} >>\nstream\n${paint}endstream\nendobj\n")
        objectStart(image)
        write("<< /Type /XObject /Subtype /Image /Width $imageWidth /Height $imageHeight " +
            "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /${if (losslessRgb) "FlateDecode" else "DCTDecode"} /Length ${jpeg.size()} >>\nstream\n")
        jpeg.writeTo(stream)
        write("\nendstream\nendobj\n")
    }

    fun finish() {
        val start = stream.channel.position()
        require(start <= 9_999_999_999L) { "The resulting PDF is too large." }
        write("xref\n0 ${offsets.size}\n0000000000 65535 f \n")
        for (offset in offsets.drop(1)) write(String.format(Locale.ROOT, "%010d 00000 n \n", offset))
        write("trailer\n<< /Size ${offsets.size} /Root 1 0 R >>\nstartxref\n$start\n%%EOF\n")
    }

    private fun objectStart(id: Int) {
        offsets[id] = stream.channel.position()
        write("$id 0 obj\n")
    }

    private fun pageId(index: Int) = 3 + index * 3

    private fun write(value: String) = stream.write(value.toByteArray(Charsets.US_ASCII))
}
