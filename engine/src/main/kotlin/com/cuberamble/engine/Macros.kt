package com.cuberamble.engine

/** A named sequence of moves compiled into one sticker permutation so searching stays quick. */
internal class Macro(val moves: List<Move>, val perm: IntArray) {
    companion object {
        fun of(n: Int, moves: List<Move>): Macro {
            val size = 6 * n * n
            var perm = IntArray(size) { it }
            for (m in moves) {
                val p = Tables.of(n).permutation(m)
                perm = IntArray(size) { p[perm[it]] }
            }
            return Macro(moves, perm)
        }
    }
}

/** Relabels a sequence for a whole-cube turn about the vertical axis, [k] quarter turns. */
internal fun List<Move>.spunAroundY(k: Int): List<Move> {
    val ring = listOf(Face.F, Face.R, Face.B, Face.L)
    return map { m ->
        val i = ring.indexOf(m.face)
        if (i < 0) m else m.copy(face = ring[(i + k) % 4])
    }
}

/** Depth-limited search over macros. The goal is tested on the stickers after each path. */
internal class MacroSearch(private val n: Int) {
    private val size = 6 * n * n
    private val buffers = Array(10) { ByteArray(size) }
    private val chosen = arrayOfNulls<Macro>(10)

    fun find(start: ByteArray, macros: List<Macro>, maxDepth: Int, goal: (ByteArray) -> Boolean): List<Macro>? {
        if (goal(start)) return emptyList()
        start.copyInto(buffers[0])
        for (d in 1..maxDepth) {
            if (dfs(0, d, macros, goal)) return chosen.take(d).map { it!! }
        }
        return null
    }

    private fun dfs(level: Int, left: Int, macros: List<Macro>, goal: (ByteArray) -> Boolean): Boolean {
        val src = buffers[level]; val dst = buffers[level + 1]
        for (m in macros) {
            if (level > 0 && chosen[level - 1] === m) continue
            val p = m.perm
            for (i in 0 until size) dst[p[i]] = src[i]
            chosen[level] = m
            if (left == 1) {
                if (goal(dst)) return true
            } else if (dfs(level + 1, left - 1, macros, goal)) {
                return true
            }
        }
        return false
    }
}

/** Sticker sets for a target position, plus piece names written for the Coach. */
internal object PieceText {
    private fun place(geometry: StickerGeometry, n: Int): String {
        val m = n - 1
        val p = geometry.position
        val words = ArrayList<String>()
        if (p[1] == m) words += "top" else if (p[1] == -m) words += "bottom"
        if (p[2] == m) words += "front" else if (p[2] == -m) words += "back"
        if (p[0] == m) words += "right" else if (p[0] == -m) words += "left"
        return if (words.isEmpty()) "middle" else words.joinToString(" ")
    }

    fun nameOf(colours: List<Colour>): String =
        colours.map { it.label }.let { c ->
            when (c.size) {
                2 -> "${c[0]} and ${c[1]}"
                else -> c.dropLast(1).joinToString(", ") + " and " + c.last()
            }
        }

    /** Finds where the piece with exactly these colours currently sits. */
    fun locate(cube: Cube, wanted: Set<Colour>, pieces: List<IntArray>): String? {
        val g = Cube.geometry(cube.n)
        for (piece in pieces) {
            if (piece.map { cube.colourAt(it) }.toSet() == wanted) return place(g[piece[0]], cube.n)
        }
        return null
    }

    fun slotName(piece: IntArray, n: Int): String = place(Cube.geometry(n)[piece[0]], n)
}
