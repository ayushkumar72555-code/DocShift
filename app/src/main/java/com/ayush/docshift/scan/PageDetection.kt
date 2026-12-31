package com.ayush.docshift.scan

import kotlin.math.abs
import kotlin.math.hypot

internal data class ScanPoint(val x: Float, val y: Float) {
    fun distanceTo(other: ScanPoint): Float = hypot(x - other.x, y - other.y)
}

internal data class PageQuad(val corners: List<ScanPoint>) {
    val area: Float get() = corners.indices.sumOf { i ->
        val a = corners[i]
        val b = corners[(i + 1) % corners.size]
        (a.x * b.y - b.x * a.y).toDouble()
    }.toFloat() / 2f

    fun isUsable(): Boolean = area > 0.025f && corners.indices.all { i ->
        val a = corners[i]
        val b = corners[(i + 1) % 4]
        val c = corners[(i + 2) % 4]
        (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x) > 0.008f
    }

    fun withCorner(index: Int, point: ScanPoint): PageQuad {
        val updated = PageQuad(corners.toMutableList().apply {
            this[index] = ScanPoint(point.x.coerceIn(0f, 1f), point.y.coerceIn(0f, 1f))
        })
        return if (updated.isUsable()) updated else this
    }

    companion object {
        val full = PageQuad(listOf(ScanPoint(0f, 0f), ScanPoint(1f, 0f), ScanPoint(1f, 1f), ScanPoint(0f, 1f)))
    }
}

/** Detects a bright sheet surrounded by a darker background in a small luminance sample. */
internal object PageDetector {
    fun detect(luma: IntArray, width: Int, height: Int): PageQuad? {
        if (width < 12 || height < 12 || luma.size != width * height) return null
        val histogram = IntArray(256)
        var sum = 0L
        for (value in luma) {
            histogram[value]++
            sum += value
        }
        var darkCount = 0
        var darkSum = 0L
        var bestScore = 0.0
        var threshold = -1
        for (value in 0..254) {
            darkCount += histogram[value]
            darkSum += histogram[value].toLong() * value
            val brightCount = luma.size - darkCount
            if (darkCount == 0 || brightCount == 0) continue
            val contrast = (sum - darkSum).toDouble() / brightCount - darkSum.toDouble() / darkCount
            if (contrast < 18) continue
            val score = contrast * contrast * darkCount * brightCount
            if (score > bestScore) {
                bestScore = score
                threshold = (darkSum.toDouble() / darkCount + contrast * 0.55).toInt()
            }
        }
        if (threshold < 0) return null

        val visited = BooleanArray(luma.size)
        val queue = IntArray(luma.size)
        val minimum = luma.size / 12
        var largest = minimum
        var result: PageQuad? = null

        for (start in luma.indices) {
            if (visited[start] || luma[start] <= threshold) continue
            var count = 1
            var cursor = 0
            var touchesBorder = false
            queue[0] = start
            visited[start] = true
            val corners = IntArray(4) { start }
            val extremes = IntArray(4) { Int.MIN_VALUE }
            fun visit(index: Int) {
                if (!visited[index] && luma[index] > threshold) {
                    visited[index] = true
                    queue[count++] = index
                }
            }

            while (cursor < count) {
                val current = queue[cursor++]
                val x = current % width
                val y = current / width
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) touchesBorder = true
                val sumXY = x + y
                val diffXY = x - y
                if (-sumXY > extremes[0]) { extremes[0] = -sumXY; corners[0] = current }
                if (diffXY > extremes[1]) { extremes[1] = diffXY; corners[1] = current }
                if (sumXY > extremes[2]) { extremes[2] = sumXY; corners[2] = current }
                if (-diffXY > extremes[3]) { extremes[3] = -diffXY; corners[3] = current }
                if (x > 0) visit(current - 1)
                if (x < width - 1) visit(current + 1)
                if (y > 0) visit(current - width)
                if (y < height - 1) visit(current + width)
            }
            if (touchesBorder || count <= largest) continue
            val quad = PageQuad(corners.map {
                ScanPoint((it % width + 0.5f) / width, (it / width + 0.5f) / height)
            })
            if (quad.isUsable() && quad.area in 0.13f..0.9f && count.toFloat() / luma.size >= quad.area * 0.64f) {
                result = quad
                largest = count
            }
        }
        return result
    }
}

internal class StablePageGate {
    private var anchor: PageQuad? = null
    private var since = 0L

    fun update(page: PageQuad?, timeMs: Long): Boolean {
        val previous = anchor
        if (page == null || previous == null ||
            abs(page.area - previous.area) > 0.045f ||
            page.corners.zip(previous.corners).any { (a, b) -> a.distanceTo(b) > 0.028f }
        ) {
            anchor = page
            since = timeMs
            return false
        }
        return timeMs - since >= 800
    }
}
