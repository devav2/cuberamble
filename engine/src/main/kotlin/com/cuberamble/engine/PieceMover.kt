package com.cuberamble.engine

/** Send the sticker at [from] to where [to] is now. That fixes where the whole piece goes and how it faces. */
data class PieceGoal(val from: Int, val to: Int)

sealed interface MovePlan {
    data class Found(val trip: Trip, val kept: Int, val keptPieces: Int) : MovePlan
    data class NotFound(val message: String) : MovePlan
}

/**
 * Finds turns that bring one or two chosen pieces to chosen spots, optionally leaving every piece
 * that's already in place where it is. Works on the cube as the person holds it.
 */
object PieceMover {
    private val OPPOSITE = mapOf(
        Colour.WHITE to Colour.YELLOW, Colour.YELLOW to Colour.WHITE, Colour.RED to Colour.ORANGE,
        Colour.ORANGE to Colour.RED, Colour.BLUE to Colour.GREEN, Colour.GREEN to Colour.BLUE,
    )

    private class Space(val n: Int) {
        val moves: List<Move> = buildList {
            for (f in Face.entries) for (q in 1..3) {
                add(Move(f, q))
                if (n == 4) add(Move(f, q, 2, sliceOnly = true))
            }
        }
        val perms: List<IntArray> = moves.map { Tables.of(n).permutation(it) }
        val size = 6 * n * n
        /** dist[a * size + b]: fewest turns that carry sticker a to place b, or -1. */
        val dist: ByteArray = ByteArray(size * size) { -1 }.also { d ->
            for (a in 0 until size) {
                d[a * size + a] = 0
                var frontier = listOf(a)
                var depth = 0
                while (frontier.isNotEmpty()) {
                    depth++
                    val next = ArrayList<Int>()
                    for (x in frontier) for (p in perms) {
                        val y = p[x]
                        if (d[a * size + y] < 0) { d[a * size + y] = depth.toByte(); next += y }
                    }
                    frontier = next
                }
            }
        }
    }

    private val spaces = HashMap<Int, Space>()
    @Synchronized private fun space(n: Int) = spaces.getOrPut(n) { Space(n) }

    /** All stickers of the piece that [sticker] belongs to. */
    fun pieceOf(n: Int, sticker: Int): IntArray {
        val g = Cube.geometry(n)
        val p = g[sticker].position
        return g.indices.filter { g[it].position.contentEquals(p) }.toIntArray()
    }

    /** True for stickers whose piece can be moved: corners and edges, never centres. */
    fun movable(n: Int, sticker: Int): Boolean = pieceOf(n, sticker).size >= 2

    /** Whether [from] can be turned to land exactly on [to]. */
    fun canReach(n: Int, from: Int, to: Int): Boolean {
        if (!movable(n, from) || pieceOf(n, from).size != pieceOf(n, to).size) return false
        val s = space(n)
        return s.dist[from * s.size + to] >= 0
    }

    /** The colour each side should end up, judged from the centres (3×3) or the bottom back left corner. */
    fun sideColours(cube: Cube): Map<Face, Colour> {
        val n = cube.n
        if (n % 2 == 1) return Face.entries.associateWith { cube.colourAt(it.ordinal * n * n + n * n / 2) }
        val corner = CornerMap(n).corners[6] // DBL: D, B, L stickers
        val d = cube.colourAt(corner[0]); val b = cube.colourAt(corner[1]); val l = cube.colourAt(corner[2])
        return mapOf(
            Face.D to d, Face.U to OPPOSITE.getValue(d), Face.B to b, Face.F to OPPOSITE.getValue(b),
            Face.L to l, Face.R to OPPOSITE.getValue(l),
        )
    }

    /**
     * Stickers of pieces already showing the right colour on every side, apart from [skip]. These
     * must end exactly where they are. A 4×4's centre pieces are left out: any piece of the same
     * colour can stand in for another, so they are checked by colour instead ([centresInPlace]).
     */
    fun inPlace(cube: Cube, skip: Set<Int>): IntArray {
        val n = cube.n
        val colours = sideColours(cube)
        val area = n * n
        val g = Cube.geometry(n)
        val out = ArrayList<Int>()
        val byPiece = g.indices.groupBy { g[it].position.toList() }.values
        for (piece in byPiece) {
            if (piece.size == 1) continue // a fixed centre, or a 4×4 centre checked by colour
            if (piece.any { it in skip }) continue
            if (piece.all { cube.colourAt(it) == colours.getValue(Face.entries[it / area]) }) out += piece
        }
        return out.toIntArray()
    }

    /** Centre stickers of an even cube already showing their side's colour, apart from [skip]. */
    fun centresInPlace(cube: Cube, skip: Set<Int>): IntArray {
        val n = cube.n
        if (n % 2 == 1) return IntArray(0)
        val colours = sideColours(cube)
        val area = n * n
        val g = Cube.geometry(n)
        return g.indices.filter { i ->
            i !in skip && g[i].position.count { kotlin.math.abs(it) == n - 1 } == 1 &&
                cube.colourAt(i) == colours.getValue(Face.entries[i / area])
        }.toIntArray()
    }

    /** Iterative-deepening search over single turns, pruned by how far each sticker still has to go. */
    private class Search(val s: Space, val to: IntArray, val deadline: Long, val accept: ((List<Move>) -> Boolean)? = null) {
        val path = IntArray(24)
        var nodes = 0L
        var timedOut = false
        var found = -1

        fun h(pos: IntArray): Int {
            var m = 0
            for (i in pos.indices) {
                val d = s.dist[pos[i] * s.size + to[i]].toInt()
                if (d < 0) return 99
                if (d > m) m = d
            }
            return m
        }

        fun dfs(pos: IntArray, depth: Int, limit: Int, last: Int): Boolean {
            val est = h(pos)
            if (est == 0 && (accept == null || accept(path.take(depth).map { s.moves[it] }))) { found = depth; return true }
            // At the depth limit with every piece home but a 4×4 centre disturbed: nothing deeper this round.
            if (depth >= limit) return false
            if (depth + est > limit) return false
            if ((++nodes and 1023L) == 0L && System.nanoTime() > deadline) timedOut = true
            if (timedOut) return false
            for (m in s.moves.indices) {
                // Two turns of the same layer in a row are one turn. An outer turn then the inner
                // slice of the same side (R then r, together Rw) is allowed; the other order is the
                // same thing again, so it is skipped.
                if (last >= 0 && s.moves[m].face == s.moves[last].face &&
                    !(s.moves[m].sliceOnly && !s.moves[last].sliceOnly)) continue
                val p = s.perms[m]
                val next = IntArray(pos.size) { p[pos[it]] }
                path[depth] = m
                if (dfs(next, depth + 1, limit, m)) return true
                if (timedOut) return false
            }
            return false
        }
    }

    private fun searchSingles(
        n: Int, from: IntArray, to: IntArray, maxDepth: Int, budgetMs: Long,
        accept: ((List<Move>) -> Boolean)? = null,
    ): List<Move>? {
        val s = space(n)
        val search = Search(s, to, System.nanoTime() + budgetMs * 1_000_000, accept)
        for (limit in 0..maxDepth) {
            if (search.dfs(from, 0, limit, -1)) return search.path.take(search.found).map { s.moves[it] }
            if (search.timedOut) return null
        }
        return null
    }

    /** Known move sets in every orientation: they move a few pieces and put the rest back. */
    private val macroCache = HashMap<Int, List<Pair<List<Move>, IntArray>>>()

    @Synchronized
    private fun macros(n: Int): List<Pair<List<Move>, IntArray>> = macroCache.getOrPut(n) {
        val algs = listOf(
            LayerMethod.RIGHT_INSERT, LayerMethod.LEFT_INSERT, LayerMethod.SUNE, LayerMethod.ANTI_SUNE,
            LayerMethod.CORNER_CYCLE, LayerMethod.EDGE_CYCLE, LayerMethod.YELLOW_CROSS,
        ) + LayerMethod.TRIGGERS + listOf("R U R' U'", "U R U' R'", "R U2 R' U' R U R'")
        val forms = LinkedHashSet<List<Move>>()
        for (a in algs) {
            val base = parseMoves(a)
            for (f in Reduction.orientations(base) + Reduction.orientations(base.inverted())) forms += f
        }
        for (f in Face.entries) for (q in 1..3) forms += listOf(Move(f, q))
        forms.map { it to Macro.of(n, it).perm }
    }

    private fun searchMacros(n: Int, from: IntArray, to: IntArray, budgetMs: Long): List<Move>? {
        val list = macros(n)
        val deadline = System.nanoTime() + budgetMs * 1_000_000
        fun done(p: IntArray) = p.indices.all { p[it] == to[it] }
        if (done(from)) return emptyList()
        for (a in list) {
            val p1 = IntArray(from.size) { a.second[from[it]] }
            if (done(p1)) return a.first
        }
        for (a in list) {
            if (System.nanoTime() > deadline) return null
            val p1 = IntArray(from.size) { a.second[from[it]] }
            for (b in list) {
                val p2 = IntArray(from.size) { b.second[p1[it]] }
                if (done(p2)) return a.first + b.first
            }
        }
        return null
    }

    /**
     * Plans turns for [goals] (one or two). With [keep], pieces already in place must end where
     * they started. Returns the trip for the guided route, or why there is none.
     */
    fun plan(cube: Cube, goals: List<PieceGoal>, keep: Boolean, budgetMs: Long = 3000): MovePlan {
        val n = cube.n
        require(goals.size in 1..2)
        for (g in goals) if (!canReach(n, g.from, g.to)) return MovePlan.NotFound("That piece can't reach that spot facing that way.")
        val pieces = goals.map { pieceOf(n, it.from) }
        val destinations = goals.map { pieceOf(n, it.to) }
        if (goals.size == 2 && (pieces[0].any { it in pieces[1] } || destinations[0].any { it in destinations[1] })) {
            return MovePlan.NotFound("Two pieces can't go to the same spot. Pick a different spot for one of them.")
        }
        val skip = (pieces + destinations).flatMap { it.toList() }.toSet()
        val kept = if (keep) inPlace(cube, skip) else IntArray(0)
        val centres = if (keep) centresInPlace(cube, skip) else IntArray(0)
        // Finished 4×4 centres may swap between same-coloured pieces, but each spot keeps its colour.
        val keepsCentres: ((List<Move>) -> Boolean)? = if (centres.isEmpty()) null else { ms ->
            val after = cube.copy().apply(ms)
            centres.all { after.colourAt(it) == cube.colourAt(it) }
        }
        val from = goals.map { it.from }.toIntArray() + kept
        val to = goals.map { it.to }.toIntArray() + kept
        val deadline = System.currentTimeMillis() + budgetMs
        val left = { maxOf(200L, deadline - System.currentTimeMillis()) }

        var moves = searchSingles(n, from, to, if (keep) 8 else 10, if (keep) budgetMs / 2 else budgetMs, keepsCentres)
        if (moves == null && keep && n <= 3) moves = searchMacros(n, from, to, left())
        if (moves == null && !keep && goals.size == 2) {
            // Place them one at a time: the first freely, then the second while keeping the first.
            val first = searchSingles(n, intArrayOf(goals[0].from), intArrayOf(goals[0].to), 6, left())
            if (first != null) {
                val firstPiece = Tracker.trace(n, pieces[0], first)
                val f2 = intArrayOf(Tracker.trace(n, intArrayOf(goals[1].from), first)[0]) + firstPiece
                val t2 = intArrayOf(goals[1].to) + firstPiece
                val second = searchSingles(n, f2, t2, 9, left()) ?: if (n <= 3) searchMacros(n, f2, t2, left()) else null
                if (second != null) moves = first + second
            }
        }
        if (moves == null) {
            return MovePlan.NotFound(
                if (keep) "I couldn't find a short way that keeps all your finished pieces. Try again with that option off."
                else "I couldn't find a short way to do that. Try one piece at a time.",
            )
        }
        val names = pieces.map { piece ->
            val colours = piece.map { cube.colourAt(it) }
            colours.joinToString(" and ") { it.label } + if (piece.size == 3) " corner" else " edge"
        }
        val simple = simplify(moves)
        val home = pieces.map { Tracker.trace(n, it, simple) }
        val trip = Trip(
            title = if (pieces.size == 1) "Your ${names[0]}" else "Your two pieces",
            pieceName = names.joinToString(" and the "),
            start = cube.copy(), moves = simple, from = pieces, home = home, labelled = true, names = names,
        )
        // Finished 4×4 centres were kept too; each centre sticker is a piece of its own.
        val keptPieces = kept.map { Cube.geometry(n)[it].position.toList() }.toSet().size + centres.size
        return MovePlan.Found(trip, kept.size + centres.size, keptPieces)
    }
}
