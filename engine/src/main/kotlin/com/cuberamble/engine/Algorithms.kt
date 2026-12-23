package com.cuberamble.engine

/** Depth used for whole-cube rotations (x, y, z): deeper than any cube, so every layer turns. */
const val ROTATION_DEPTH = 9

/** True for x, y and z. */
val Move.isRotation: Boolean get() = !sliceOnly && depth >= ROTATION_DEPTH

/**
 * Parses speedcubing notation for a 3×3: R U F D L B with ' and 2, wide turns as r or Rw,
 * slices M E S, and rotations x y z. (The engine's own [parseMoves] reads lower case as a 4×4
 * inner slice, which is why algorithms have their own parser.)
 */
fun parseAlgorithm(text: String): List<Move> {
    if (text.isBlank()) return emptyList()
    return text.trim().split(Regex("\\s+")).map { token ->
        var base = token[0]
        var suffix = token.substring(1)
        if (suffix.startsWith("w")) { suffix = suffix.substring(1); base = base.lowercaseChar() }
        val turns = when (suffix) { "" -> 1; "2", "2'" -> 2; "'" -> 3; else -> error("Bad move: $token") }
        fun face(c: Char) = Face.entries.first { it.letter == c.uppercaseChar() }
        when (base) {
            'R', 'U', 'F', 'D', 'L', 'B' -> Move(face(base), turns)
            'r', 'u', 'f', 'd', 'l', 'b' -> Move(face(base), turns, 2)
            'M' -> Move(Face.L, turns, 2, sliceOnly = true)
            'E' -> Move(Face.D, turns, 2, sliceOnly = true)
            'S' -> Move(Face.F, turns, 2, sliceOnly = true)
            'x' -> Move(Face.R, turns, ROTATION_DEPTH)
            'y' -> Move(Face.U, turns, ROTATION_DEPTH)
            'z' -> Move(Face.F, turns, ROTATION_DEPTH)
            else -> error("Bad move: $token")
        }
    }
}

/** The inverse of an algorithm written in the same notation, so "R U'" becomes "U R'". */
fun invertAlgorithm(text: String): String = if (text.isBlank()) "" else text.trim().split(Regex("\\s+")).asReversed().joinToString(" ") {
    when {
        it.endsWith("2'") -> it.dropLast(1)
        it.endsWith("'") -> it.dropLast(1)
        it.endsWith("2") -> it
        else -> "$it'"
    }
}

enum class AlgSet(val title: String, val about: String) {
    OLL("OLL", "Orient the last layer: make the whole top one colour."),
    PLL("PLL", "Permute the last layer: move every top piece to its place."),
}

/** Where a last-layer piece sits, by its top sticker and its side stickers (storage indices, 3×3). */
enum class TopPlace(val label: String, val top: Int, val sides: IntArray, val row: Int, val col: Int) {
    UBL("back left corner", 0, intArrayOf(36, 47), 0, 0),
    UB("back edge", 1, intArrayOf(46), 0, 1),
    UBR("back right corner", 2, intArrayOf(45, 11), 0, 2),
    UL("left edge", 3, intArrayOf(37), 1, 0),
    UR("right edge", 5, intArrayOf(10), 1, 2),
    UFL("front left corner", 6, intArrayOf(18, 38), 2, 0),
    UF("front edge", 7, intArrayOf(19), 2, 1),
    UFR("front right corner", 8, intArrayOf(20, 9), 2, 2);

    val isCorner: Boolean get() = sides.size == 2
}

/** A piece that has to travel in a PLL case: from where it is now to where it belongs. */
data class Travel(val from: TopPlace, val to: TopPlace)

/** The top of the cube as a diagram: 3×3 top stickers, and the top row of each side. Back is up. */
data class TopView(val top: List<Colour>, val back: List<Colour>, val right: List<Colour>, val front: List<Colour>, val left: List<Colour>)

/**
 * One case to learn. [algorithm] solves it from [state]. [group] is a family name worked out from
 * the case itself, and [chance] the odds of meeting it in a solve, also worked out, not typed in.
 */
class AlgCase(
    val set: AlgSet,
    val id: String,
    val name: String,
    val algorithm: String,
    /** Part of the 2-look route (edges then corners for OLL; corners then edges for PLL). */
    val twoLook: Boolean = false,
    val nickname: String? = null,
) {
    val moves: List<Move> by lazy { parseAlgorithm(algorithm) }

    /**
     * The cube showing this case: yellow on top, green in front, first two layers solved. PLL cases
     * are shown with the top turned so the fewest pieces are out of place, as case sheets draw them.
     */
    val state: Cube by lazy {
        // Starting the inverse from a turned top gives the same case, which the algorithm then
        // finishes with a turn of the top. Pick the turn that draws it most simply.
        val inverse = parseAlgorithm(invertAlgorithm(algorithm))
        fun from(k: Int) = Algorithms.normalised(Algorithms.turnTop(Cube.solved(3), k).apply(inverse))
        if (set == AlgSet.PLL) (0 until 4).map { from(it) }.minBy { Algorithms.travels(it).size } else from(0)
    }

    /** The moves to play from [state]: the algorithm, plus a last turn of the top if a PLL needs one to finish. */
    val playMoves: List<Move> by lazy {
        if (set != AlgSet.PLL) moves else {
            val end = Algorithms.normalised(state.copy().apply(moves))
            val k = (0 until 4).first { Algorithms.turnTop(end, it).isSolved() }
            // One turn of the top: U, U2 or U', never U U U.
            if (k == 0) moves else moves + Move(Face.U, k)
        }
    }

    val topView: TopView by lazy { Algorithms.topView(state) }

    /** Pieces out of place, as arrows (PLL). Empty for OLL. */
    val travels: List<Travel> by lazy { if (set == AlgSet.PLL) Algorithms.travels(state) else emptyList() }

    val group: String by lazy { Algorithms.groupOf(this) }

    /** Odds of meeting this case, as 1 in [chanceIn]. */
    val chanceIn: Int by lazy { Algorithms.chanceIn(this) }
}

object Algorithms {
    private val Y = Colour.YELLOW

    val oll: List<AlgCase> = listOf(
        "R U2 R2 F R F' U2 R' F R F'", "F R U R' U' F' f R U R' U' f'", "f R U R' U' f' U' F R U R' U' F'",
        "f R U R' U' f' U F R U R' U' F'", "r' U2 R U R' U r", "r U2 R' U' R U' r'", "r U R' U R U2 r'",
        "r' U' R U' R' U2 r", "R U R' U' R' F R2 U R' U' F'", "R U R' U R' F R F' R U2 R'",
        "r U R' U R' F R F' R U2 r'", "M' R' U' R U' R' U2 R U' R r'", "F U R U' R2 F' R U R U' R'",
        "R' F R U R' F' R F U' F'", "r' U' r R' U' R U r' U r", "r U r' R U R' U' r U' r'",
        "R U R' U R' F R F' U2 R' F R F'", "r U R' U R U2 r2 U' R U' R' U2 r", "r' R U R U R' U' M' R' F R F'",
        "r U R' U' M2 U R U' R' U' M'", "R U2 R' U' R U R' U' R U' R'", "R U2 R2 U' R2 U' R2 U2 R",
        "R2 D' R U2 R' D R U2 R", "r U R' U' r' F R F'", "F' r U R' U' r' F R", "R U2 R' U' R U' R'",
        "R U R' U R U2 R'", "r U R' U' r' R U R U' R'", "R U R' U' R U' R' F' U' F R U R'",
        "F R' F R2 U' R' U' R U R' F2", "R' U' F U R U' R' F' R", "L U F' U' L' U L F L'",
        "R U R' U' R' F R F'", "R U R2 U' R' F R U R U' F'", "R U2 R2 F R F' R U2 R'",
        "L' U' L U' L' U L U L F' L' F", "F R' F' R U R U' R'", "R U R' U R U' R' U' R' F R F'",
        "L F' L' U' L U F U' L'", "R' F R U R' U' F' U R", "R U R' U R U2 R' F R U R' U' F'",
        "R' U' R U' R' U2 R F R U R' U' F'", "F' U' L' U L F", "F U R U' R' F'", "F R U R' U' F'",
        "R' U' R' F R F' U R", "R' U' R' F R F' R' F R F' U R", "F R U R' U' R U R' U' F'",
        "r U' r2 U r2 U r2 U' r", "r' U r2 U' r2 U' r2 U r'", "F U R U' R' U R U' R' F'",
        "R U R' U R U' B U' B' R'", "r' U' R U' R' U R U' R' U2 r", "r U R' U R U' R' U R U2 r'",
        "R' F R U R U' R2 F' R2 U' R' U R U R'", "r' U' r U' R' U R U' R' U R r' U r", "R U R' U' M' U R U' r'",
    ).mapIndexed { i, alg ->
        val number = i + 1
        val nick = mapOf(21 to "H", 22 to "Pi", 23 to "Headlights", 24 to "Chameleon", 25 to "Bowtie", 26 to "Antisune", 27 to "Sune")[number]
        AlgCase(AlgSet.OLL, "OLL$number", "OLL $number", alg, twoLook = number in 21..27, nickname = nick)
    }

    /** The first look of 2-look OLL: make a yellow cross on top. Corners can end up anywhere. */
    val ollEdges: List<AlgCase> = listOf(
        AlgCase(AlgSet.OLL, "EO-line", "Line", "F R U R' U' F'", twoLook = true, nickname = "Hold the line left to right"),
        AlgCase(AlgSet.OLL, "EO-L", "L shape", "f R U R' U' f'", twoLook = true, nickname = "Hold the L at the back left"),
        AlgCase(AlgSet.OLL, "EO-dot", "Dot", "F R U R' U' F' f R U R' U' f'", twoLook = true, nickname = "Line, then L shape"),
    )

    val pll: List<AlgCase> = listOf(
        "Aa" to "x R' U R' D2 R U' R' D2 R2 x'", "Ab" to "x R2 D2 R U R' D2 R U' R x'",
        "E" to "x' R U' R' D R U R' D' R U R' D R U' R' D' x", "F" to "R' U' F' R U R' U' R' F R2 U' R' U' R U R' U R",
        "Ga" to "R2 U R' U R' U' R U' R2 U' D R' U R D'", "Gb" to "R' U' R U D' R2 U R' U R U' R U' R2 D",
        "Gc" to "R2 U' R U' R U R' U R2 U D' R U' R' D", "Gd" to "R U R' U' D R2 U' R U' R' U R' U R2 D'",
        "H" to "M2 U M2 U2 M2 U M2", "Ja" to "x R2 F R F' R U2 r' U r U2 x'", "Jb" to "R U R' F' R U R' U' R' F R2 U' R'",
        "Na" to "R U R' U R U R' F' R U R' U' R' F R2 U' R' U2 R U' R'", "Nb" to "R' U R U' R' F' U' F R U R' F R' F' R U' R",
        "Ra" to "R U' R' U' R U R D R' U' R D' R' U2 R'", "Rb" to "R2 F R U R U' R' F' R U2 R' U2 R",
        "T" to "R U R' U' R' F R2 U' R' U' R U R' F'", "Ua" to "R U' R U R U R U' R' U' R2",
        "Ub" to "R2 U R U R' U' R' U' R' U R'", "V" to "R U' R U R' D R D' R U' D R2 U R2 D' R2",
        "Y" to "F R U' R' U' R U R' F' R U R' U' R' F R F'", "Z" to "M' U M2 U M2 U M' U2 M2",
    ).map { (name, alg) ->
        AlgCase(AlgSet.PLL, "PLL$name", "$name perm", alg, twoLook = name in setOf("T", "Y", "Ua", "Ub", "H", "Z"))
    }

    fun set(s: AlgSet): List<AlgCase> = if (s == AlgSet.OLL) oll else pll
    fun byId(id: String): AlgCase? = (oll + ollEdges + pll).firstOrNull { it.id == id }

    /** The 16 algorithms of 4-look CFOP, in the order people usually learn them. */
    val fourLook: List<AlgCase> get() = ollEdges + oll.filter { it.twoLook } + pll.filter { it.twoLook }

    // ---------------------------------------------------------------- cube helpers

    private val rotations: List<List<Move>> by lazy {
        val gens = listOf(Move(Face.R, 1, ROTATION_DEPTH), Move(Face.U, 1, ROTATION_DEPTH), Move(Face.F, 1, ROTATION_DEPTH))
        val probe = Cube.solved(3)
        val seen = LinkedHashMap<Cube, List<Move>>()
        seen[probe.copy()] = emptyList()
        val queue = ArrayDeque(listOf(emptyList<Move>()))
        while (queue.isNotEmpty()) {
            val seq = queue.removeFirst()
            for (g in gens) {
                val next = seq + g
                val c = probe.copy().apply(next)
                if (c !in seen) { seen[c] = next; queue.addLast(next) }
            }
        }
        seen.values.toList()
    }

    /** [normalised] for a 3×3; other sizes are returned as they are (rotations are only used on 3×3 samples). */
    fun normalisedIf3(cube: Cube): Cube = if (cube.n == 3) normalised(cube) else cube

    /** Turns the whole cube so its centres match the standard frame (yellow top, green front). */
    fun normalised(cube: Cube): Cube {
        require(cube.n == 3)
        val want = Cube.solved(3)
        for (r in rotations) {
            val c = cube.copy().apply(r)
            if (Face.entries.all { c.colourAt(it.ordinal * 9 + 4) == want.colourAt(it.ordinal * 9 + 4) }) return c
        }
        error("No frame found")
    }

    /** First two layers: the bottom face and the lower two rows of each side. */
    private val f2l: IntArray = (27 until 36).toList().plus(
        listOf(1, 2, 4, 5).flatMap { f -> (3 until 9).map { f * 9 + it } },
    ).toIntArray()

    fun firstTwoLayersSolved(c: Cube): Boolean {
        val s = Cube.solved(3)
        return f2l.all { c.colourAt(it) == s.colourAt(it) }
    }

    fun topIsOneColour(c: Cube): Boolean = (0 until 9).all { c.colourAt(it) == Y }

    /** Solved, allowing a last turn of the top. */
    fun solvedUpToTopTurn(c: Cube): Boolean = (0 until 4).any { k -> c.copy().apply(List(k) { Move(Face.U, 1) }).isSolved() }

    fun topView(c: Cube): TopView = TopView(
        top = (0 until 9).map { c.colourAt(it) },
        back = listOf(47, 46, 45).map { c.colourAt(it) },
        right = listOf(11, 10, 9).map { c.colourAt(it) },
        front = listOf(18, 19, 20).map { c.colourAt(it) },
        left = listOf(36, 37, 38).map { c.colourAt(it) },
    )

    /** Where each misplaced top piece needs to go, read from its side colours. */
    fun travels(c: Cube): List<Travel> {
        val solved = Cube.solved(3)
        fun colours(cube: Cube, p: TopPlace) = p.sides.map { cube.colourAt(it) }.toSet() + cube.colourAt(p.top)
        return TopPlace.entries.mapNotNull { here ->
            val now = colours(c, here)
            val home = TopPlace.entries.first { it.isCorner == here.isCorner && colours(solved, it) == now }
            if (home == here) null else Travel(here, home)
        }
    }

    /** Which top stickers face up, as a 21-bit pattern over the last-layer stickers. */
    private fun orientation(c: Cube): String {
        val ll = (0 until 9) + listOf(45, 46, 47, 9, 10, 11, 18, 19, 20, 36, 37, 38)
        return ll.joinToString("") { if (c.colourAt(it) == Y) "1" else "0" }
    }

    private fun turnedTop(c: Cube, k: Int) = turnTop(c, k)

    /** [c] with the top turned clockwise [k] times. */
    fun turnTop(c: Cube, k: Int): Cube = c.copy().apply(List(k) { Move(Face.U, 1) })

    /** Same case seen from another side: the top turned before you start. */
    fun sameOllCase(a: Cube, b: Cube): Boolean = (0 until 4).any { orientation(turnedTop(a, it)) == orientation(b) }

    /**
     * Every state that shows the same PLL case: the top turned before (a) and after (b) the case.
     * Two algorithms solve the same case exactly when these sets match.
     */
    fun pllOrbit(case: AlgCase): Set<Cube> {
        val inverse = parseAlgorithm(invertAlgorithm(case.algorithm))
        val out = HashSet<Cube>()
        for (a in 0 until 4) for (b in 0 until 4) {
            val c = normalised(Cube.solved(3).apply(List(a) { Move(Face.U, 1) }).apply(inverse))
            out += turnedTop(c, b)
        }
        return out
    }

    fun samePllCase(a: AlgCase, b: AlgCase): Boolean = pllOrbit(a) == pllOrbit(b)

    fun groupOf(case: AlgCase): String = when (case.set) {
        AlgSet.OLL -> {
            val edgesUp = listOf(1, 3, 5, 7).count { case.state.colourAt(it) == Y }
            when (edgesUp) {
                0 -> "Dot"
                4 -> "Cross"
                else -> if (case.state.colourAt(1) == Y && case.state.colourAt(7) == Y || case.state.colourAt(3) == Y && case.state.colourAt(5) == Y) "Line" else "L shape"
            }
        }
        AlgSet.PLL -> {
            val t = case.travels
            when {
                t.none { it.from.isCorner } -> "Edges only"
                t.all { it.from.isCorner } -> "Corners only"
                else -> "Corners and edges"
            }
        }
    }

    /**
     * Odds as 1 in N, worked out by counting how many of the equally likely last-layer states
     * show this case: OLL has 216 orientations, PLL 288 arrangements (both counting the solved one).
     */
    fun chanceIn(case: AlgCase): Int = when (case.set) {
        AlgSet.OLL -> {
            val seen = (0 until 4).map { orientation(turnedTop(case.state, it)) }.toSet()
            216 / seen.size
        }
        AlgSet.PLL -> 288 / pllOrbit(case).size
    }
}
