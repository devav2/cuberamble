package com.cuberamble.engine

/**
 * Kociemba's two-phase algorithm. Phase 1 reaches the subgroup where corners and edges are
 * oriented and the middle-slice edges sit in the middle slice; phase 2 finishes using only moves
 * that stay in that subgroup. Tables are built once, on first use, off the main thread.
 */
internal object TwoPhase {
    /** Deepest phase 1 tried, and longest phase 2 allowed after it. */
    private const val MAX_PHASE1 = 24
    private const val MAX_PHASE2 = 18

    private const val N_TWIST = 2187
    private const val N_FLIP = 2048
    private const val N_SLICE = 495
    private const val N_PERM8 = 40320
    private const val N_SLICE_PERM = 24
    private val PHASE2_MOVES = intArrayOf(0, 1, 2, 9, 10, 11, 4, 7, 13, 16) // U* D* R2 F2 L2 B2

    private val binom = Array(13) { IntArray(13) }.also { c ->
        for (i in 0..12) {
            c[i][0] = 1
            for (j in 1..i) c[i][j] = c[i - 1][j - 1] + c[i - 1][j]
        }
    }

    private fun twist(s: Cubie): Int { var r = 0; for (i in 0 until 7) r = r * 3 + s.co[i]; return r }
    private fun setTwist(s: Cubie, v: Int) {
        var x = v; var sum = 0
        for (i in 6 downTo 0) { s.co[i] = x % 3; sum += s.co[i]; x /= 3 }
        s.co[7] = (3 - sum % 3) % 3
    }

    private fun flip(s: Cubie): Int { var r = 0; for (i in 0 until 11) r = r * 2 + s.eo[i]; return r }
    private fun setFlip(s: Cubie, v: Int) {
        var x = v; var sum = 0
        for (i in 10 downTo 0) { s.eo[i] = x % 2; sum += s.eo[i]; x /= 2 }
        s.eo[11] = sum % 2
    }

    /** Which four of the twelve slots hold slice edges (FR FL BL BR, ids 8..11). */
    private fun slice(s: Cubie): Int {
        var r = 0; var seen = 0
        for (i in 11 downTo 0) {
            if (s.ep[i] >= 8) { r += binom[11 - i][seen + 1]; seen++ }
        }
        return r
    }

    private fun setSlice(s: Cubie, v: Int) {
        var x = v; var seen = 3
        val mark = BooleanArray(12)
        for (i in 0..11) {
            if (seen < 0) break
            val c = binom[11 - i][seen + 1]
            if (x >= c) { x -= c; mark[i] = true; seen-- }
        }
        var a = 0; var b = 8
        for (i in 0 until 12) s.ep[i] = if (mark[i]) b++ else a++
    }

    private fun rank(a: IntArray, from: Int, size: Int, offset: Int): Int {
        var r = 0
        for (i in 0 until size) {
            var c = a[from + i] - offset
            for (j in 0 until i) if (a[from + j] < a[from + i]) c--
            r = r * (size - i) + c
        }
        return r
    }

    private fun unrank(v: Int, a: IntArray, from: Int, size: Int, offset: Int) {
        val digits = IntArray(size)
        var x = v
        for (i in size - 1 downTo 0) { digits[i] = x % (size - i); x /= (size - i) }
        val free = (0 until size).toMutableList()
        for (i in 0 until size) a[from + i] = free.removeAt(digits[i]) + offset
    }

    private val twistMove: CharArray by lazy { fill(CharArray(N_TWIST * 18), N_TWIST, 18, { s, v -> setTwist(s, v) }) { twist(it) } }
    private val flipMove: CharArray by lazy { fill(CharArray(N_FLIP * 18), N_FLIP, 18, { s, v -> setFlip(s, v) }) { flip(it) } }
    private val sliceMove: CharArray by lazy { fill(CharArray(N_SLICE * 18), N_SLICE, 18, { s, v -> setSlice(s, v) }) { slice(it) } }

    private inline fun fill(t: CharArray, size: Int, moves: Int, set: (Cubie, Int) -> Unit, get: (Cubie) -> Int): CharArray {
        for (v in 0 until size) for (m in 0 until moves) {
            val s = Cubie()
            set(s, v)
            s.multiply(Cubie.MOVES[m])
            t[v * moves + m] = Char(get(s))
        }
        return t
    }

    private val cpMove: CharArray by lazy {
        permTable { p, m -> val r = IntArray(8); for (i in 0 until 8) r[i] = p[Cubie.MOVES[m].cp[i]]; r }
    }

    /** In phase 2 slot 8..11 only holds slice edges, so slots 0..7 form a closed permutation. */
    private val udMove: CharArray by lazy {
        permTable { p, m -> val r = IntArray(8); for (i in 0 until 8) r[i] = p[Cubie.MOVES[m].ep[i]]; r }
    }

    private inline fun permTable(step: (IntArray, Int) -> IntArray): CharArray {
        val t = CharArray(N_PERM8 * PHASE2_MOVES.size)
        val p = IntArray(8)
        for (v in 0 until N_PERM8) {
            unrank(v, p, 0, 8, 0)
            PHASE2_MOVES.forEachIndexed { k, m -> t[v * PHASE2_MOVES.size + k] = Char(rank(step(p, m), 0, 8, 0)) }
        }
        return t
    }

    private val sliceP: CharArray by lazy {
        val t = CharArray(N_SLICE_PERM * PHASE2_MOVES.size)
        val a = IntArray(12)
        for (v in 0 until N_SLICE_PERM) {
            for (i in 0 until 8) a[i] = i
            unrank(v, a, 8, 4, 8)
            PHASE2_MOVES.forEachIndexed { k, m ->
                val r = IntArray(12)
                for (i in 0 until 12) r[i] = a[Cubie.MOVES[m].ep[i]]
                t[v * PHASE2_MOVES.size + k] = Char(rank(r, 8, 4, 8))
            }
        }
        t
    }

    private fun prune(sizeA: Int, sizeB: Int, moves: Int, stepA: (Int, Int) -> Int, stepB: (Int, Int) -> Int, start: IntArray): ByteArray {
        val d = ByteArray(sizeA * sizeB) { -1 }
        var frontier = IntArray(1024); var count = 0
        for (s in start) { d[s] = 0; if (count == frontier.size) frontier = frontier.copyOf(count * 2); frontier[count++] = s }
        var depth = 0
        while (count > 0) {
            var next = IntArray(frontier.size); var nc = 0
            for (i in 0 until count) {
                val a = frontier[i] / sizeB; val b = frontier[i] % sizeB
                for (m in 0 until moves) {
                    val idx = stepA(a, m) * sizeB + stepB(b, m)
                    if (d[idx] < 0) {
                        d[idx] = (depth + 1).toByte()
                        if (nc == next.size) next = next.copyOf(nc * 2)
                        next[nc++] = idx
                    }
                }
            }
            frontier = next; count = nc; depth++
        }
        return d
    }

    private val solvedSlice: Int by lazy { slice(Cubie()) }

    private val pruneSliceTwist: ByteArray by lazy {
        prune(N_SLICE, N_TWIST, 18, { a, m -> sliceMove[a * 18 + m].code }, { b, m -> twistMove[b * 18 + m].code }, intArrayOf(solvedSlice * N_TWIST))
    }
    private val pruneSliceFlip: ByteArray by lazy {
        prune(N_SLICE, N_FLIP, 18, { a, m -> sliceMove[a * 18 + m].code }, { b, m -> flipMove[b * 18 + m].code }, intArrayOf(solvedSlice * N_FLIP))
    }
    private val pruneCorner: ByteArray by lazy {
        prune(N_PERM8, N_SLICE_PERM, 10, { a, m -> cpMove[a * 10 + m].code }, { b, m -> sliceP[b * 10 + m].code }, intArrayOf(0))
    }
    private val pruneEdge: ByteArray by lazy {
        prune(N_PERM8, N_SLICE_PERM, 10, { a, m -> udMove[a * 10 + m].code }, { b, m -> sliceP[b * 10 + m].code }, intArrayOf(0))
    }

    /** Forces every table so the first solve doesn't pause later. */
    fun warmUp() {
        pruneSliceTwist; pruneSliceFlip; pruneCorner; pruneEdge; udMove; cpMove; sliceP
    }

    private class Search(val start: Cubie, val deadline: Long) {
        /** Room for the longest path searched: phase 1 up to MAX_PHASE1, then phase 2 up to MAX_PHASE2. */
        val path = IntArray(MAX_PHASE1 + MAX_PHASE2 + 1)
        var bestLength = Int.MAX_VALUE
        var best: IntArray? = null

        fun expired(): Boolean = best != null && System.nanoTime() > deadline

        fun phase1(tw: Int, fl: Int, sl: Int, depth: Int, togo: Int, last: Int): Boolean {
            val h = maxOf(pruneSliceTwist[sl * N_TWIST + tw].toInt(), pruneSliceFlip[sl * N_FLIP + fl].toInt())
            if (h > togo) return false
            if (togo == 0) return if (h == 0) startPhase2(depth) else false
            for (m in 0 until 18) {
                val axis = m / 3
                if (last >= 0) {
                    val la = last / 3
                    if (axis == la || (axis % 3 == la % 3 && axis > la)) continue
                }
                path[depth] = m
                if (phase1(twistMove[tw * 18 + m].code, flipMove[fl * 18 + m].code, sliceMove[sl * 18 + m].code, depth + 1, togo - 1, m)) return true
                if (expired()) return false
            }
            return false
        }

        private fun startPhase2(depth: Int): Boolean {
            // A phase-1 ending already in the subgroup was seen at a shorter depth.
            if (depth > 0) {
                val l = path[depth - 1]
                if (l / 3 == 0 || l / 3 == 3 || l % 3 == 1) return false
            }
            val s = start.copy()
            for (i in 0 until depth) s.multiply(Cubie.MOVES[path[i]])
            val cp = rank(s.cp, 0, 8, 0)
            val ud = rank(s.ep, 0, 8, 0)
            val sp = rank(s.ep, 8, 4, 8)
            val room = minOf(bestLength - 1 - depth, MAX_PHASE2)
            for (d in 0..room) {
                if (phase2(cp, ud, sp, depth, d, if (depth > 0) path[depth - 1] else -1)) {
                    bestLength = depth + d
                    best = path.copyOf(bestLength)
                    return true
                }
            }
            return false
        }

        private fun phase2(cp: Int, ud: Int, sp: Int, depth: Int, togo: Int, last: Int): Boolean {
            if (togo == 0) return cp == 0 && ud == 0 && sp == 0
            val h = maxOf(pruneCorner[cp * N_SLICE_PERM + sp].toInt(), pruneEdge[ud * N_SLICE_PERM + sp].toInt())
            if (h > togo) return false
            for (k in PHASE2_MOVES.indices) {
                val m = PHASE2_MOVES[k]
                val axis = m / 3
                if (last >= 0) {
                    val la = last / 3
                    if (axis == la || (axis % 3 == la % 3 && axis > la)) continue
                }
                path[depth] = m
                if (phase2(cpMove[cp * 10 + k].code, udMove[ud * 10 + k].code, sliceP[sp * 10 + k].code, depth + 1, togo - 1, m)) return true
            }
            return false
        }
    }

    /**
     * Solves a validated cube already in the standard frame. Keeps searching until [budgetMillis]
     * expires or the solution reaches [good] moves, and returns the shortest one found.
     */
    fun solve(cube: Cube, budgetMillis: Long = 300, good: Int = 20): List<Move> {
        val start = requireNotNull(Cubie.from(cube)) { "Cube has an impossible piece" }
        if (cube.isSolved()) return emptyList()
        warmUp()
        val search = Search(start, System.nanoTime() + budgetMillis * 1_000_000)
        val tw = twist(start); val fl = flip(start); val sl = slice(start)
        var depth = 0
        while (depth < search.bestLength && depth <= MAX_PHASE1) {
            search.phase1(tw, fl, sl, 0, depth, -1)
            if (search.bestLength <= good || search.expired()) break
            depth++
        }
        val found = requireNotNull(search.best) { "No solution found" }
        return found.map { Move(Face.entries[it / 3], it % 3 + 1) }
    }
}
