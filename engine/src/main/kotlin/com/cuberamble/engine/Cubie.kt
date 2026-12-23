package com.cuberamble.engine

/**
 * 3x3 piece-level model used by the two-phase solver. Input cubes must already be in the
 * standard frame, so the fixed centres always match [Cube.STANDARD].
 */
internal class Cubie(
    val cp: IntArray = IntArray(8) { it },
    val co: IntArray = IntArray(8),
    val ep: IntArray = IntArray(12) { it },
    val eo: IntArray = IntArray(12),
) {
    fun copy() = Cubie(cp.copyOf(), co.copyOf(), ep.copyOf(), eo.copyOf())

    /** this = this * other: performs [other] after the current state. */
    fun multiply(other: Cubie) {
        val ncp = IntArray(8); val nco = IntArray(8)
        for (i in 0 until 8) {
            ncp[i] = cp[other.cp[i]]
            nco[i] = (co[other.cp[i]] + other.co[i]) % 3
        }
        val nep = IntArray(12); val neo = IntArray(12)
        for (i in 0 until 12) {
            nep[i] = ep[other.ep[i]]
            neo[i] = (eo[other.ep[i]] + other.eo[i]) % 2
        }
        ncp.copyInto(cp); nco.copyInto(co); nep.copyInto(ep); neo.copyInto(eo)
    }

    companion object {
        val CORNERS = CornerMap(3).corners

        /** UR UF UL UB DR DF DL DB FR FL BL BR, first sticker on U/D or F/B. */
        val EDGES: Array<IntArray> = run {
            fun id(f: Face, row: Int, col: Int) = f.ordinal * 9 + row * 3 + col
            arrayOf(
                intArrayOf(id(Face.U, 1, 2), id(Face.R, 0, 1)),
                intArrayOf(id(Face.U, 2, 1), id(Face.F, 0, 1)),
                intArrayOf(id(Face.U, 1, 0), id(Face.L, 0, 1)),
                intArrayOf(id(Face.U, 0, 1), id(Face.B, 0, 1)),
                intArrayOf(id(Face.D, 1, 2), id(Face.R, 2, 1)),
                intArrayOf(id(Face.D, 0, 1), id(Face.F, 2, 1)),
                intArrayOf(id(Face.D, 1, 0), id(Face.L, 2, 1)),
                intArrayOf(id(Face.D, 2, 1), id(Face.B, 2, 1)),
                intArrayOf(id(Face.F, 1, 2), id(Face.R, 1, 0)),
                intArrayOf(id(Face.F, 1, 0), id(Face.L, 1, 2)),
                intArrayOf(id(Face.B, 1, 2), id(Face.L, 1, 0)),
                intArrayOf(id(Face.B, 1, 0), id(Face.R, 1, 2)),
            )
        }

        private val SOLVED = Cube.solved(3)
        internal val CORNER_COLOURS = CORNERS.map { c -> c.map { SOLVED.colourAt(it) } }
        internal val EDGE_COLOURS = EDGES.map { e -> e.map { SOLVED.colourAt(it) } }

        /** Stickers for a piece state, on a cube held yellow on top and green in front. */
        fun toCube(s: Cubie): Cube {
            val c = Cube.solved(3)
            val st = c.stickers
            for (slot in 0 until 8) for (k in 0..2) {
                st[CORNERS[slot][k]] = CORNER_COLOURS[s.cp[slot]][(k - s.co[slot] + 3) % 3].ordinal.toByte()
            }
            for (slot in 0 until 12) for (k in 0..1) {
                st[EDGES[slot][k]] = EDGE_COLOURS[s.ep[slot]][if (s.eo[slot] == 0) k else 1 - k].ordinal.toByte()
            }
            return c
        }

        /** A uniformly random reachable state: any arrangement with matching parity and orientation sums. */
        fun random(rnd: kotlin.random.Random): Cubie {
            val s = Cubie()
            s.cp.shuffle(rnd); s.ep.shuffle(rnd)
            if (oddPermutation(s.cp) != oddPermutation(s.ep)) { val t = s.ep[0]; s.ep[0] = s.ep[1]; s.ep[1] = t }
            var twist = 0
            for (i in 0 until 7) { s.co[i] = rnd.nextInt(3); twist += s.co[i] }
            s.co[7] = (3 - twist % 3) % 3
            var flips = 0
            for (i in 0 until 11) { s.eo[i] = rnd.nextInt(2); flips += s.eo[i] }
            s.eo[11] = flips % 2
            return s
        }

        /** Reads pieces from stickers, or returns null when a piece doesn't exist. */
        fun from(cube: Cube): Cubie? {
            val state = Cubie()
            for (slot in 0 until 8) {
                val colours = CORNERS[slot].map { cube.colourAt(it) }
                val ori = colours.indexOfFirst { it == Colour.YELLOW || it == Colour.WHITE }
                if (ori < 0) return null
                val a = colours[(ori + 1) % 3]; val b = colours[(ori + 2) % 3]
                val id = CORNER_COLOURS.indexOfFirst { it[1] == a && it[2] == b && it[0] == colours[ori] }
                if (id < 0) return null
                state.cp[slot] = id
                state.co[slot] = ori
            }
            for (slot in 0 until 12) {
                val c = EDGES[slot].map { cube.colourAt(it) }
                var found = false
                for (id in 0 until 12) {
                    if (EDGE_COLOURS[id] == c) { state.ep[slot] = id; state.eo[slot] = 0; found = true }
                    if (EDGE_COLOURS[id] == c.reversed()) { state.ep[slot] = id; state.eo[slot] = 1; found = true }
                }
                if (!found) return null
            }
            return state
        }

        private fun oddPermutation(p: IntArray): Boolean {
            var odd = false
            for (i in p.indices) for (j in i + 1 until p.size) if (p[i] > p[j]) odd = !odd
            return odd
        }

        fun problemIn(cube: Cube): CubeProblem? {
            val s = from(cube) ?: return CubeProblem("A piece has a colour mix that doesn't exist on a real cube.")
            return problemIn(s)
        }

        fun problemIn(s: Cubie): CubeProblem? {
            if (s.cp.toSet().size != 8) return CubeProblem("A corner appears twice. Check the corner colours.")
            if (s.ep.toSet().size != 12) return CubeProblem("An edge piece appears twice. Check the edge colours.")
            if (s.co.sum() % 3 != 0) return CubeProblem("One corner looks twisted. A real cube can't reach this position.")
            if (s.eo.sum() % 2 != 0) return CubeProblem("One edge looks flipped. A real cube can't reach this position.")
            if (oddPermutation(s.cp) != oddPermutation(s.ep)) {
                return CubeProblem("Two pieces look swapped. A real cube can't reach this position.")
            }
            return null
        }

        /** Piece-level effect of each single-layer turn, derived from the sticker model. */
        val MOVES: Array<Cubie> by lazy {
            Array(18) { i ->
                val move = Move(Face.entries[i / 3], i % 3 + 1)
                from(Cube.solved(3).apply(move))!!
            }
        }
    }
}
