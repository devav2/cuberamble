package com.cuberamble.engine

/** Why a set of entered colours cannot be a real cube. [message] is written for the end user. */
data class CubeProblem(val message: String)

/** Outcome of [Validator.prepare]: the cube in solving frame, or the reason it can't be solved. */
sealed interface Prepared {
    data class Ready(val cube: Cube, val holdInstruction: String) : Prepared
    data class Invalid(val problem: CubeProblem) : Prepared
}

/** Corner stickers for any size, listed clockwise starting from the U or D sticker. */
internal class CornerMap(private val n: Int) {
    private val m = n - 1
    private val area = n * n
    private fun id(f: Face, row: Int, col: Int) = f.ordinal * area + row * n + col

    /** URF UFL ULB UBR DFR DLF DBL DRB, the standard order. */
    val corners: Array<IntArray> = arrayOf(
        intArrayOf(id(Face.U, m, m), id(Face.R, 0, 0), id(Face.F, 0, m)),
        intArrayOf(id(Face.U, m, 0), id(Face.F, 0, 0), id(Face.L, 0, m)),
        intArrayOf(id(Face.U, 0, 0), id(Face.L, 0, 0), id(Face.B, 0, m)),
        intArrayOf(id(Face.U, 0, m), id(Face.B, 0, 0), id(Face.R, 0, m)),
        intArrayOf(id(Face.D, 0, m), id(Face.F, m, m), id(Face.R, m, 0)),
        intArrayOf(id(Face.D, 0, 0), id(Face.L, m, m), id(Face.F, m, 0)),
        intArrayOf(id(Face.D, m, 0), id(Face.B, m, m), id(Face.L, m, 0)),
        intArrayOf(id(Face.D, m, m), id(Face.R, m, m), id(Face.B, m, 0)),
    )
}

object Validator {
    private val ROTATIONS: List<List<Move>> = buildRotations()

    /** All 24 whole-cube orientations, written as turns for any cube size. */
    private fun buildRotations(): List<List<Move>> {
        val first = listOf(
            emptyList(),
            listOf(Move(Face.R, 1, 99)), listOf(Move(Face.R, 2, 99)), listOf(Move(Face.R, 3, 99)),
            listOf(Move(Face.F, 1, 99)), listOf(Move(Face.F, 3, 99)),
        )
        val out = ArrayList<List<Move>>()
        for (a in first) for (t in 0..3) {
            out += if (t == 0) a else a + Move(Face.U, t, 99)
        }
        return out
    }

    private fun rotate(cube: Cube, rotation: List<Move>): Cube {
        val c = cube.copy()
        rotation.forEach { c.apply(it.copy(depth = cube.n)) }
        return c
    }

    /** Colour counts that differ from the required total, for the live banner on Check colours. */
    fun colourCounts(cube: Cube): Map<Colour, Int> {
        val counts = Colour.entries.associateWith { 0 }.toMutableMap()
        cube.stickers.forEach { b -> val c = Colour.entries[b.toInt()]; counts[c] = counts.getValue(c) + 1 }
        return counts
    }

    /**
     * Finds the orientation in which the cube should be held and checks that it can be solved.
     * The returned cube is already rotated into the yellow-top, green-front frame.
     */
    fun prepare(input: Cube): Prepared {
        val n = input.n
        val target = n * n
        colourCounts(input).forEach { (c, count) ->
            if (count != target) return Prepared.Invalid(CubeProblem("${c.label.replaceFirstChar(Char::uppercase)} has $count stickers but should have $target."))
        }
        val framed = findFrame(input)
            ?: return Prepared.Invalid(CubeProblem("The corners or centres don't match a standard cube. Check that each sticker is right."))
        val problem = when (n) {
            2 -> checkCorners(framed)
            3 -> Cubie.problemIn(framed)
            4 -> checkCorners(framed) ?: checkWings(framed)
            else -> CubeProblem("Only 2×2, 3×3 and 4×4 cubes are supported.")
        }
        if (problem != null) return Prepared.Invalid(problem)
        val hold = if (n == 3) {
            "Hold the cube with the yellow centre on top and the green centre facing you."
        } else {
            "Hold the cube with the white, blue and red corner at the bottom back left, white facing down."
        }
        return Prepared.Ready(framed, hold)
    }

    private fun findFrame(input: Cube): Cube? {
        val n = input.n
        val corners = CornerMap(n).corners
        for (rot in ROTATIONS) {
            val c = rotate(input, rot)
            val ok = if (n % 2 == 1) {
                val mid = n * n / 2
                Face.entries.all { c.colourAt(it.ordinal * n * n + mid) == Cube.STANDARD.getValue(it) }
            } else {
                val dbl = corners[6]
                c.colourAt(dbl[0]) == Colour.WHITE && c.colourAt(dbl[1]) == Colour.BLUE && c.colourAt(dbl[2]) == Colour.RED
            }
            if (ok) return c
        }
        return null
    }

    /** Every corner must exist exactly once and the total twist must be a multiple of three. */
    fun checkCorners(cube: Cube): CubeProblem? {
        val map = CornerMap(cube.n).corners
        val solved = Cube.solved(cube.n)
        val wanted = map.map { c -> c.map { solved.colourAt(it) } }
        val seen = BooleanArray(8)
        var twist = 0
        for (corner in map) {
            val colours = corner.map { cube.colourAt(it) }
            var matched = false
            for (id in 0 until 8) for (o in 0 until 3) {
                val rotated = List(3) { colours[(it + o) % 3] }
                if (rotated == wanted[id]) {
                    if (seen[id]) return CubeProblem("A corner appears twice. Check the corner colours.")
                    seen[id] = true
                    twist += o
                    matched = true
                }
            }
            if (!matched) return CubeProblem("A corner has a colour mix that doesn't exist on a real cube.")
        }
        return if (twist % 3 != 0) CubeProblem("One corner looks twisted. A real cube can't reach this position.") else null
    }

    /** Each of the 24 edge pieces on a 4x4 is a unique ordered colour pair. */
    fun checkWings(cube: Cube): CubeProblem? {
        val solved = Cube.solved(4)
        val wanted = Reduction.wingPairs().map { (a, b) -> solved.colourAt(a) to solved.colourAt(b) }.toSet()
        val seen = HashSet<Pair<Colour, Colour>>()
        for ((a, b) in Reduction.wingPairs()) {
            val pair = cube.colourAt(a) to cube.colourAt(b)
            if (pair !in wanted) return CubeProblem("An edge has a colour mix that doesn't exist on a real cube.")
            if (!seen.add(pair)) return CubeProblem("An edge piece appears twice. Check the edge colours.")
        }
        return null
    }
}
