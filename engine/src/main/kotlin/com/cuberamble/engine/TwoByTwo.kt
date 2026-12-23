package com.cuberamble.engine

/** Optimal 2x2 solver: a table of every position's distance from solved, walked downhill. */
internal object TwoByTwo {
    private const val N_PERM = 5040
    private const val N_ORI = 729
    private const val FIXED = 6 // DBL never moves because only U, R and F are turned.
    private val SLOTS = intArrayOf(0, 1, 2, 3, 4, 5, 7)
    private val MOVES = listOf(Face.U, Face.R, Face.F).flatMap { f -> (1..3).map { Move(f, it) } }

    private class State(val cp: IntArray, val co: IntArray)

    private fun read(cube: Cube): State {
        val map = CornerMap(2).corners
        val solved = Cube.solved(2)
        val wanted = map.map { c -> c.map { solved.colourAt(it) } }
        val cp = IntArray(8); val co = IntArray(8)
        for (slot in 0 until 8) {
            val colours = map[slot].map { cube.colourAt(it) }
            val ori = colours.indexOfFirst { it == Colour.YELLOW || it == Colour.WHITE }
            val spun = List(3) { colours[(ori + it) % 3] }
            cp[slot] = wanted.indexOf(spun)
            co[slot] = ori
        }
        return State(cp, co)
    }

    private val moveStates: List<State> by lazy { MOVES.map { read(Cube.solved(2).apply(it)) } }
    private val perms: List<IntArray> = buildPerms()
    private val permIndex: Map<Int, Int> = perms.withIndex().associate { (i, p) -> code(p) to i }

    private fun code(p: IntArray): Int { var r = 0; for (s in SLOTS) r = r * 8 + p[s]; return r }

    private fun buildPerms(): List<IntArray> {
        val out = ArrayList<IntArray>(N_PERM)
        val cur = IntArray(8); cur[FIXED] = FIXED
        val used = BooleanArray(8); used[FIXED] = true
        fun go(i: Int) {
            if (i == SLOTS.size) { out += cur.copyOf(); return }
            for (v in 0 until 8) if (!used[v]) {
                used[v] = true; cur[SLOTS[i]] = v
                go(i + 1)
                used[v] = false
            }
        }
        go(0)
        return out
    }

    private fun oriCode(o: IntArray): Int { var r = 0; for (s in SLOTS.take(6)) r = r * 3 + o[s]; return r }

    private fun oriFrom(code: Int): IntArray {
        val o = IntArray(8); var x = code; var sum = 0
        for (s in SLOTS.take(6).reversed()) { o[s] = x % 3; sum += o[s]; x /= 3 }
        o[7] = (3 - sum % 3) % 3
        return o
    }

    private val permMove: IntArray by lazy {
        val t = IntArray(N_PERM * MOVES.size)
        perms.forEachIndexed { i, p ->
            moveStates.forEachIndexed { m, mv ->
                val r = IntArray(8) { p[mv.cp[it]] }
                t[i * MOVES.size + m] = permIndex.getValue(code(r))
            }
        }
        t
    }

    private val oriMove: IntArray by lazy {
        val t = IntArray(N_ORI * MOVES.size)
        for (i in 0 until N_ORI) {
            val o = oriFrom(i)
            moveStates.forEachIndexed { m, mv ->
                val r = IntArray(8) { (o[mv.cp[it]] + mv.co[it]) % 3 }
                t[i * MOVES.size + m] = oriCode(r)
            }
        }
        t
    }

    private val solvedPerm: Int by lazy { permIndex.getValue(code(IntArray(8) { it })) }

    private val distance: ByteArray by lazy {
        val d = ByteArray(N_PERM * N_ORI) { -1 }
        val start = solvedPerm * N_ORI
        d[start] = 0
        var frontier = intArrayOf(start)
        var depth = 0
        while (frontier.isNotEmpty()) {
            val next = ArrayList<Int>()
            for (s in frontier) {
                val p = s / N_ORI; val o = s % N_ORI
                for (m in MOVES.indices) {
                    val t = permMove[p * MOVES.size + m] * N_ORI + oriMove[o * MOVES.size + m]
                    if (d[t] < 0) { d[t] = (depth + 1).toByte(); next += t }
                }
            }
            frontier = next.toIntArray()
            depth++
        }
        d
    }

    fun warmUp() { distance.size }

    /** A uniformly random position, returned as the turns that reach it. At least 4 turns from solved. */
    fun randomScramble(rnd: kotlin.random.Random): List<Move> {
        while (true) {
            var p = rnd.nextInt(N_PERM)
            var o = rnd.nextInt(N_ORI)
            val out = ArrayList<Move>()
            while (distance[p * N_ORI + o] > 0) {
                val here = distance[p * N_ORI + o]
                val m = MOVES.indices.first { i ->
                    distance[permMove[p * MOVES.size + i] * N_ORI + oriMove[o * MOVES.size + i]] == (here - 1).toByte()
                }
                p = permMove[p * MOVES.size + m]
                o = oriMove[o * MOVES.size + m]
                out += MOVES[m]
            }
            if (out.size >= 4) return out.inverted()
        }
    }

    fun solve(cube: Cube): List<Move> {
        val s = read(cube)
        var p = permIndex.getValue(code(s.cp))
        var o = oriCode(s.co)
        val out = ArrayList<Move>()
        while (distance[p * N_ORI + o] > 0) {
            val here = distance[p * N_ORI + o]
            val m = MOVES.indices.first { i ->
                distance[permMove[p * MOVES.size + i] * N_ORI + oriMove[o * MOVES.size + i]] == (here - 1).toByte()
            }
            p = permMove[p * MOVES.size + m]
            o = oriMove[o * MOVES.size + m]
            out += MOVES[m]
        }
        return out
    }
}
