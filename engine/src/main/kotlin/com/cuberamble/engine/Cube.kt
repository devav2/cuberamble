package com.cuberamble.engine

/** The six sticker colours. Ordinal doubles as the stored value in [Cube.stickers]. */
enum class Colour(val letter: Char, val label: String) {
    WHITE('W', "white"),
    YELLOW('Y', "yellow"),
    RED('R', "red"),
    ORANGE('O', "orange"),
    BLUE('B', "blue"),
    GREEN('G', "green");

    companion object {
        fun of(letter: Char): Colour = entries.first { it.letter == letter }
    }
}

/** Faces in the conventional U R F D L B order used for sticker storage. */
enum class Face(val letter: Char, val label: String) {
    U('U', "top"), R('R', "right"), F('F', "front"), D('D', "bottom"), L('L', "left"), B('B', "back");
}

/**
 * One turn. [depth] counts layers from [face]: 1 is an outer turn, 2 a wide turn on a 4x4, and
 * n a whole-cube rotation. [quarterTurns] is 1 (clockwise), 2 (half) or 3 (counter-clockwise).
 * [sliceOnly] turns just layer [depth], which is how inner-slice moves such as r are expressed.
 */
data class Move(val face: Face, val quarterTurns: Int, val depth: Int = 1, val sliceOnly: Boolean = false) {
    val inverse: Move get() = copy(quarterTurns = 4 - quarterTurns)

    /**
     * How the move is written on an [n]×[n] cube. On a 3×3 the middle slices are M, E and S
     * (M turns like L, E like D, S like F); on bigger cubes an inner slice is lower case (r, l, u…).
     */
    fun notationFor(n: Int): String {
        if (n == 3 && sliceOnly && depth == 2) {
            val (letter, turns) = when (face) {
                Face.L -> "M" to quarterTurns
                Face.R -> "M" to 4 - quarterTurns
                Face.D -> "E" to quarterTurns
                Face.U -> "E" to 4 - quarterTurns
                Face.F -> "S" to quarterTurns
                Face.B -> "S" to 4 - quarterTurns
            }
            return letter + when (turns) { 1 -> ""; 2 -> "2"; else -> "'" }
        }
        return notation
    }

    /** Inner slices in lower case (4×4 style). Use [notationFor] when the cube size is known. */
    val notation: String
        get() {
            val base = when {
                !sliceOnly && depth >= ROTATION_DEPTH && face in setOf(Face.R, Face.U, Face.F) ->
                    when (face) { Face.R -> "x"; Face.U -> "y"; else -> "z" }
                sliceOnly -> face.letter.lowercase()
                depth > 1 -> "${face.letter}w"
                else -> face.letter.toString()
            }
            return base + when (quarterTurns) { 1 -> ""; 2 -> "2"; else -> "'" }
        }

    val description: String
        get() {
            if (isRotation) {
                val way = when (quarterTurns) { 1 -> "the way ${face.letter} turns"; 2 -> "twice"; else -> "against the way ${face.letter} turns" }
                return "Turn the whole cube $way"
            }
            val what = when {
                sliceOnly -> "inner ${face.label} slice"
                depth > 1 -> "${face.label} two layers"
                else -> "${face.label} face"
            }
            val way = when (quarterTurns) { 1 -> "clockwise"; 2 -> "twice"; else -> "counter-clockwise" }
            return "Turn the $what $way"
        }
}

/** Parses "R U' F2 Rw r2" into moves. Lower case letters are inner slices. */
fun parseMoves(text: String): List<Move> {
    if (text.isBlank()) return emptyList()
    return text.trim().split(Regex("\\s+")).map { token ->
        val wide = token.length > 1 && token[1] == 'w'
        val letter = token[0]
        val suffix = token.substring(if (wide) 2 else 1)
        val turns = when (suffix) { "" -> 1; "2" -> 2; "'" -> 3; else -> error("Bad move: $token") }
        val face = Face.entries.first { it.letter == letter.uppercaseChar() }
        when {
            wide -> Move(face, turns, 2)
            letter.isLowerCase() -> Move(face, turns, 2, sliceOnly = true)
            else -> Move(face, turns)
        }
    }
}

fun List<Move>.inverted(): List<Move> = asReversed().map { it.inverse }
fun List<Move>.notation(): String = joinToString(" ") { it.notation }

/** The moves written the way they are on an [n]×[n] cube (M, E and S on a 3×3). */
fun List<Move>.notation(n: Int): String = joinToString(" ") { it.notationFor(n) }

/**
 * Merges adjacent turns of the same layer, so "U U" becomes "U2" and "R R'" disappears.
 * Macro-built solutions pass through this before they reach the screen.
 */
fun simplify(moves: List<Move>): List<Move> {
    val out = ArrayList<Move>(moves.size)
    for (m in moves) {
        val last = out.lastOrNull()
        if (last != null && last.face == m.face && last.depth == m.depth && last.sliceOnly == m.sliceOnly) {
            out.removeAt(out.size - 1)
            val total = (last.quarterTurns + m.quarterTurns) % 4
            if (total != 0) out.add(last.copy(quarterTurns = total))
        } else {
            out.add(m)
        }
    }
    return out
}

/** Position and outward direction of one sticker. Coordinates use odd/even steps of 2. */
class StickerGeometry(val position: IntArray, val normal: IntArray)

/**
 * Sticker-level NxN cube. Faces are stored U R F D L B, each read left to right, top to bottom
 * as seen when looking straight at that face with U above F, R, B and L, and with F above D.
 * That layout is what the scanner produces, so scanned faces can be copied in directly.
 */
class Cube private constructor(val n: Int, val stickers: ByteArray) {

    fun copy(): Cube = Cube(n, stickers.copyOf())

    fun colourAt(index: Int): Colour = Colour.entries[stickers[index].toInt()]

    fun faceColours(face: Face): List<Colour> {
        val start = face.ordinal * n * n
        return (start until start + n * n).map { colourAt(it) }
    }

    fun apply(move: Move): Cube {
        val perm = Tables.of(n).permutation(move)
        val src = stickers.copyOf()
        for (i in perm.indices) stickers[perm[i]] = src[i]
        return this
    }

    fun apply(moves: List<Move>): Cube {
        moves.forEach { apply(it) }
        return this
    }

    fun apply(text: String): Cube = apply(parseMoves(text))

    /** True when every face shows a single colour. */
    fun isSolved(): Boolean {
        val area = n * n
        for (f in 0 until 6) {
            val first = stickers[f * area]
            for (i in 1 until area) if (stickers[f * area + i] != first) return false
        }
        return true
    }

    fun faceString(face: Face): String = faceColours(face).joinToString("") { it.letter.toString() }

    override fun equals(other: Any?): Boolean =
        other is Cube && other.n == n && other.stickers.contentEquals(stickers)

    override fun hashCode(): Int = stickers.contentHashCode()

    override fun toString(): String = Face.entries.joinToString(" ") { "${it.letter}:${faceString(it)}" }

    companion object {
        /** Yellow top, green front: the frame every solution is presented in. */
        val STANDARD: Map<Face, Colour> = mapOf(
            Face.U to Colour.YELLOW, Face.D to Colour.WHITE, Face.F to Colour.GREEN,
            Face.B to Colour.BLUE, Face.R to Colour.ORANGE, Face.L to Colour.RED,
        )

        /** White top, green front: how the scan flow asks people to hold the cube. */
        val SCAN_FRAME: Map<Face, Colour> = mapOf(
            Face.U to Colour.WHITE, Face.D to Colour.YELLOW, Face.F to Colour.GREEN,
            Face.B to Colour.BLUE, Face.R to Colour.RED, Face.L to Colour.ORANGE,
        )

        fun solved(n: Int, scheme: Map<Face, Colour> = STANDARD): Cube {
            val area = n * n
            val s = ByteArray(6 * area)
            for (f in Face.entries) for (i in 0 until area) {
                s[f.ordinal * area + i] = scheme.getValue(f).ordinal.toByte()
            }
            return Cube(n, s)
        }

        /** Builds a cube from colours listed in storage order. */
        fun of(n: Int, faces: Map<Face, List<Colour>>): Cube {
            val area = n * n
            val s = ByteArray(6 * area)
            for (f in Face.entries) {
                val list = faces.getValue(f)
                require(list.size == area) { "Face ${f.letter} needs $area stickers" }
                list.forEachIndexed { i, c -> s[f.ordinal * area + i] = c.ordinal.toByte() }
            }
            return Cube(n, s)
        }

        fun parse(n: Int, u: String, r: String, f: String, d: String, l: String, b: String): Cube {
            val strings = mapOf(Face.U to u, Face.R to r, Face.F to f, Face.D to d, Face.L to l, Face.B to b)
            return of(n, strings.mapValues { (_, v) -> v.map { Colour.of(it) } })
        }

        fun geometry(n: Int): Array<StickerGeometry> = Tables.of(n).geometry
    }
}

/** Sticker permutations for one cube size, derived from geometry so all sizes share one code path. */
internal class Tables private constructor(private val n: Int) {
    val geometry: Array<StickerGeometry> = buildGeometry()
    private val indexOf = HashMap<Long, Int>(geometry.size * 2)
    private val cache = HashMap<Move, IntArray>()

    init {
        geometry.forEachIndexed { i, g -> indexOf[key(g.position, g.normal)] = i }
    }

    private fun key(p: IntArray, m: IntArray): Long {
        var k = 0L
        for (v in p) k = k * 32 + (v + 16)
        for (v in m) k = k * 4 + (v + 1)
        return k
    }

    private fun buildGeometry(): Array<StickerGeometry> {
        val m = n - 1
        val out = ArrayList<StickerGeometry>(6 * n * n)
        val c = { i: Int -> 2 * i - m }
        for (row in 0 until n) for (col in 0 until n) out += StickerGeometry(intArrayOf(c(col), m, c(row)), intArrayOf(0, 1, 0))
        for (row in 0 until n) for (col in 0 until n) out += StickerGeometry(intArrayOf(m, -c(row), -c(col)), intArrayOf(1, 0, 0))
        for (row in 0 until n) for (col in 0 until n) out += StickerGeometry(intArrayOf(c(col), -c(row), m), intArrayOf(0, 0, 1))
        for (row in 0 until n) for (col in 0 until n) out += StickerGeometry(intArrayOf(c(col), -m, -c(row)), intArrayOf(0, -1, 0))
        for (row in 0 until n) for (col in 0 until n) out += StickerGeometry(intArrayOf(-m, -c(row), c(col)), intArrayOf(-1, 0, 0))
        for (row in 0 until n) for (col in 0 until n) out += StickerGeometry(intArrayOf(-c(col), -c(row), -m), intArrayOf(0, 0, -1))
        return out.toTypedArray()
    }

    @Synchronized
    fun permutation(move: Move): IntArray = cache.getOrPut(move) { build(move) }

    private fun build(move: Move): IntArray {
        val m = n - 1
        val axis = when (move.face) { Face.R, Face.L -> 0; Face.U, Face.D -> 1; else -> 2 }
        val sign = if (move.face == Face.R || move.face == Face.U || move.face == Face.F) 1 else -1
        val outermost = m
        return IntArray(geometry.size) { i ->
            val g = geometry[i]
            // Layer 1 is the turned face itself; coordinates step inward by 2.
            val layer = (outermost - g.position[axis] * sign) / 2 + 1
            val inside = if (move.sliceOnly) layer == move.depth else layer <= move.depth
            if (!inside) {
                i
            } else {
                val p = g.position.copyOf()
                val v = g.normal.copyOf()
                repeat(move.quarterTurns) {
                    rotate(p, move.face)
                    rotate(v, move.face)
                }
                indexOf.getValue(key(p, v))
            }
        }
    }

    /** One clockwise quarter turn, as seen looking at [face] from outside. */
    private fun rotate(v: IntArray, face: Face) {
        val x = v[0]; val y = v[1]; val z = v[2]
        when (face) {
            Face.R -> { v[1] = z; v[2] = -y }
            Face.L -> { v[1] = -z; v[2] = y }
            Face.U -> { v[0] = -z; v[2] = x }
            Face.D -> { v[0] = z; v[2] = -x }
            Face.F -> { v[0] = y; v[1] = -x }
            Face.B -> { v[0] = -y; v[1] = x }
        }
    }

    companion object {
        private val all = HashMap<Int, Tables>()

        @Synchronized
        fun of(n: Int): Tables = all.getOrPut(n) { Tables(n) }
    }
}
