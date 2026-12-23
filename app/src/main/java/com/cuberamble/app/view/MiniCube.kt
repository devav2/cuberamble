package com.cuberamble.app.view

import com.cuberamble.engine.Colour
import com.cuberamble.engine.Cube

/** How a sticker is shown in a mini cube: the piece (bright), where it belongs (dashed outline), or the rest (faint). */
enum class MiniRole { PIECE, HOME, OTHER }

/** One sticker of a mini cube: its storage index, outline corners in a 0..1 box, colour and role. */
data class MiniSticker(val index: Int, val corners: List<Pair<Float, Float>>, val colour: Colour, val role: MiniRole)

/**
 * A small isometric drawing of a cube showing the top, front and right, in the same visual language as
 * the 3D view of a journey: the travelling piece in full colour, its home outlined, everything else faint.
 */
object MiniCube {
    fun stickers(cube: Cube, piece: Set<Int>, home: Set<Int>): List<MiniSticker> {
        val n = cube.n
        val out = ArrayList<MiniSticker>(3 * n * n)
        // Face order in storage: U R F D L B.
        for ((faceIndex, face) in listOf(0 to 'U', 2 to 'F', 1 to 'R')) {
            for (row in 0 until n) for (col in 0 until n) {
                val index = faceIndex * n * n + row * n + col
                val role = when (index) { in piece -> MiniRole.PIECE; in home -> MiniRole.HOME; else -> MiniRole.OTHER }
                out += MiniSticker(index, corners(face, row, col, n), cube.colourAt(index), role)
            }
        }
        return out
    }

    private fun corners(face: Char, row: Int, col: Int, n: Int): List<Pair<Float, Float>> {
        val inset = 0.1f
        fun at(u: Float, v: Float): Triple<Float, Float, Float> {
            // u runs along the row (0..n), v down the face (0..n), both mapped to -1..1.
            val a = -1f + 2f * u / n
            val b = -1f + 2f * v / n
            return when (face) {
                'U' -> Triple(a, 1f, b)          // back row first
                'F' -> Triple(a, -b, 1f)
                else -> Triple(1f, -b, -a)       // R: front column first
            }
        }
        val c = listOf(
            col + inset to row + inset, col + 1 - inset to row + inset,
            col + 1 - inset to row + 1 - inset, col + inset to row + 1 - inset,
        )
        return c.map { (u, v) ->
            val (x, y, z) = at(u, v)
            val sx = (x - z) * 0.866f
            val sy = (x + z) * 0.5f - y
            ((sx + 2f) / 4f) to ((sy + 2f) / 4f)
        }
    }
}
