package com.cuberamble.engine

/** One grid cell from a camera frame. [spread] measures how uneven the cell looks (0 = flat colour). */
data class CellSample(val rgb: Rgb, val spread: Int)

/** What the scanner wants the person to do while it reads a side. */
enum class ScanHint { FIND_CUBE, TOO_DARK, HOLD_STILL, WRONG_SIDE, NOT_TURNED, LOCKED }

/**
 * Live state of one side. [colours] holds the best guess per sticker (null while unreadable),
 * [progress] runs 0 to 1 towards a lock, and [samples] are the colours to keep once locked.
 */
data class FaceReading(
    val colours: List<Colour?>,
    val progress: Float,
    val hint: ScanHint,
    val samples: List<Rgb>,
    val seenCentre: Colour? = null,
)

/** Single-sticker colour guess from hue and saturation, which hold up better than brightness. */
object StickerClassifier {
    private const val MAX_SPREAD = 70

    fun read(cell: CellSample): Colour? = if (cell.spread > MAX_SPREAD) null else read(cell.rgb)

    fun read(c: Rgb): Colour? {
        val max = maxOf(c.r, c.g, c.b)
        val min = minOf(c.r, c.g, c.b)
        if (max < 45) return null
        val sat = (max - min).toFloat() / max
        val hue = hueOf(c, max, min)
        // Warm light tints white towards yellow, so that hue range allows more saturation.
        val whiteLimit = if (hue in 20f..80f) 0.42f else 0.30f
        if (sat < whiteLimit) return if (max >= 90) Colour.WHITE else null
        return when {
            hue < 13f || hue >= 320f -> Colour.RED
            hue < 38f -> Colour.ORANGE
            hue < 72f -> Colour.YELLOW
            hue < 170f -> Colour.GREEN
            hue < 275f -> Colour.BLUE
            else -> null
        }
    }

    fun hue(c: Rgb): Float = hueOf(c, maxOf(c.r, c.g, c.b), minOf(c.r, c.g, c.b))

    private fun hueOf(c: Rgb, max: Int, min: Int): Float {
        val d = (max - min).toFloat()
        if (d == 0f) return 0f
        val h = when (max) {
            c.r -> ((c.g - c.b) / d).let { if (it < 0) it + 6f else it }
            c.g -> (c.b - c.r) / d + 2f
            else -> (c.r - c.g) / d + 4f
        }
        return h * 60f
    }

    /** Red and orange are easily confused by a camera, so live locking treats them as one family. */
    internal fun family(c: Colour): Int = if (c == Colour.RED || c == Colour.ORANGE) Colour.RED.ordinal else c.ordinal
}

/**
 * Decides when a side has been read reliably. Each sticker must give the same answer across most
 * of the recent frames, which also proves the cube is being held still. Red versus orange is
 * left for [ColourResolver], which sees the whole cube.
 */
class FaceLock(
    private val n: Int,
    private val expectedCentre: Colour? = null,
    private val previous: List<Colour?>? = null,
    private val window: Int = 12,
    private val needed: Int = 10,
) {
    private val frames = ArrayDeque<List<CellSample>>()

    fun offer(cells: List<CellSample>): FaceReading {
        require(cells.size == n * n)
        frames.addLast(cells)
        if (frames.size > window) frames.removeFirst()

        val area = n * n
        val colours = arrayOfNulls<Colour>(area)
        val samples = ArrayList<Rgb>(area)
        var steady = 0
        for (i in 0 until area) {
            val votes = frames.map { it[i] to StickerClassifier.read(it[i]) }
            val top = votes.mapNotNull { it.second }.groupingBy { StickerClassifier.family(it) }.eachCount().maxByOrNull { it.value }
            val agreeing = if (top == null) emptyList() else votes.filter { (_, c) -> c != null && StickerClassifier.family(c) == top.key }
            if (top != null && top.value >= needed) steady++
            val pool = agreeing.ifEmpty { votes }.map { it.first.rgb }
            samples += Rgb(pool.sumOf { it.r } / pool.size, pool.sumOf { it.g } / pool.size, pool.sumOf { it.b } / pool.size)
            colours[i] = if (top == null) null else agreeing.mapNotNull { it.second }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        }
        val list = colours.toList()
        val readable = StickerClassifier.run { cells.count { read(it) != null } }
        val centre = if (n % 2 == 1) list[area / 2] else null
        val brightness = cells.sumOf { maxOf(it.rgb.r, it.rgb.g, it.rgb.b) } / area
        val done = steady == area

        val wrongSide = expectedCentre != null && centre != null &&
            StickerClassifier.family(centre) != StickerClassifier.family(expectedCentre)
        // On a 3×3 the centre already tells sides apart, so red and orange may count as one family.
        // A 2×2 or 4×4 has no centre: two different sides can share a pattern once red and orange
        // are merged, so there only an exact match means the cube wasn't turned.
        val notTurned = previous != null && list.indices.all { i ->
            val a = list[i]; val b = previous[i]
            a != null && b != null && if (n % 2 == 1) StickerClassifier.family(a) == StickerClassifier.family(b) else a == b
        }
        val hint = when {
            brightness < 60 -> ScanHint.TOO_DARK
            readable < area * 2 / 3 -> ScanHint.FIND_CUBE
            wrongSide -> ScanHint.WRONG_SIDE
            done && notTurned -> ScanHint.NOT_TURNED
            done -> ScanHint.LOCKED
            else -> ScanHint.HOLD_STILL
        }
        val progress = if (hint == ScanHint.LOCKED) 1f else (steady.toFloat() / area * frames.size / window).coerceAtMost(0.95f)
        return FaceReading(list, progress, hint, samples, centre)
    }
}

/**
 * People often hold the top and bottom sides at a different angle from the one asked for. A wrong
 * angle makes an otherwise perfect scan impossible, so this finds the fewest quarter-turns of
 * individual sides that give a real cube.
 */
object ScanRepair {
    fun rotated(n: Int, face: List<Colour>, quarterTurns: Int): List<Colour> {
        var cur = face
        repeat(quarterTurns and 3) {
            val src = cur
            cur = List(n * n) { i -> src[(n - 1 - i % n) * n + i / n] }
        }
        return cur
    }

    /** Index that sticker [index] moves to after [quarterTurns] clockwise turns of its side. */
    fun rotatedIndex(n: Int, index: Int, quarterTurns: Int): Int {
        var i = index
        repeat(quarterTurns and 3) { i = (i % n) * n + (n - 1 - i / n) }
        return i
    }

    /** Quarter-turns per side that make the cube valid, or null if no angle does. */
    fun find(n: Int, faces: Map<Face, List<Colour>>): Map<Face, Int>? {
        val sides = Face.entries
        val combos = (0 until 4096).sortedBy { code -> sides.indices.count { code shr (it * 2) and 3 != 0 } }
        for (code in combos) {
            val turns = sides.withIndex().associate { (i, f) -> f to (code shr (i * 2) and 3) }
            val cube = Cube.of(n, faces.mapValues { (f, list) -> rotated(n, list, turns.getValue(f)) })
            if (Validator.prepare(cube) is Prepared.Ready) return turns
        }
        return null
    }
}
