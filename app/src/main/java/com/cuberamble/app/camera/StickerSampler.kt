package com.cuberamble.app.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.cuberamble.engine.CellSample
import com.cuberamble.engine.Rgb

/**
 * Reads an n×n grid of sticker colours from the middle of each camera frame. [guide] is the share
 * of the visible square covered by the on-screen frame, so the sampled grid lines up with it.
 * Each cell uses per-channel medians, which ignore glare spots and the dark gaps between stickers.
 */
class StickerSampler(
    private val n: Int,
    private val guide: Float,
    private val onCells: (List<CellSample>) -> Unit,
) : ImageAnalysis.Analyzer {
    private val reds = ArrayList<Int>(64)
    private val greens = ArrayList<Int>(64)
    private val blues = ArrayList<Int>(64)

    override fun analyze(image: ImageProxy) {
        try {
            val rotation = image.imageInfo.rotationDegrees
            val w = image.width; val h = image.height
            val uprightW = if (rotation % 180 == 0) w else h
            val uprightH = if (rotation % 180 == 0) h else w
            val square = minOf(uprightW, uprightH) * guide
            val left = (uprightW - square) / 2f
            val top = (uprightH - square) / 2f
            val cell = square / n
            val reach = (cell * 0.22f).toInt().coerceAtLeast(2)
            val cells = ArrayList<CellSample>(n * n)
            for (row in 0 until n) for (col in 0 until n) {
                val cx = (left + (col + 0.5f) * cell).toInt()
                val cy = (top + (row + 0.5f) * cell).toInt()
                cells += sampleCell(image, cx, cy, reach, rotation, uprightW, uprightH)
            }
            onCells(cells)
        } finally {
            image.close()
        }
    }

    private fun sampleCell(
        image: ImageProxy, cx: Int, cy: Int, reach: Int, rotation: Int, uprightW: Int, uprightH: Int,
    ): CellSample {
        reds.clear(); greens.clear(); blues.clear()
        val step = (reach / 3).coerceAtLeast(1)
        var y = cy - reach
        while (y <= cy + reach) {
            var x = cx - reach
            while (x <= cx + reach) {
                val (sx, sy) = when (rotation) {
                    90 -> y to (uprightW - 1 - x)
                    180 -> (uprightW - 1 - x) to (uprightH - 1 - y)
                    270 -> (uprightH - 1 - y) to x
                    else -> x to y
                }
                if (sx in 0 until image.width && sy in 0 until image.height) {
                    val p = pixel(image, sx, sy)
                    reds += p[0].toInt(); greens += p[1].toInt(); blues += p[2].toInt()
                }
                x += step
            }
            y += step
        }
        if (reds.isEmpty()) return CellSample(Rgb(0, 0, 0), 0)
        reds.sort(); greens.sort(); blues.sort()
        val mid = reds.size / 2
        val low = reds.size / 4; val high = reds.size * 3 / 4
        val spread = maxOf(reds[high] - reds[low], greens[high] - greens[low], blues[high] - blues[low])
        return CellSample(Rgb(reds[mid], greens[mid], blues[mid]), spread)
    }

    private fun pixel(image: ImageProxy, x: Int, y: Int): FloatArray {
        val planes = image.planes
        val luma = planes[0]; val u = planes[1]; val v = planes[2]
        val cy = luma.buffer.get(y * luma.rowStride + x * luma.pixelStride).toInt() and 0xFF
        val ux = x / 2; val uy = y / 2
        val cb = (u.buffer.get(uy * u.rowStride + ux * u.pixelStride).toInt() and 0xFF) - 128
        val cr = (v.buffer.get(uy * v.rowStride + ux * v.pixelStride).toInt() and 0xFF) - 128
        return floatArrayOf(
            (cy + 1.402f * cr).coerceIn(0f, 255f),
            (cy - 0.344f * cb - 0.714f * cr).coerceIn(0f, 255f),
            (cy + 1.772f * cb).coerceIn(0f, 255f),
        )
    }
}
