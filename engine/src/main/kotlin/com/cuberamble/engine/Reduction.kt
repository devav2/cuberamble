package com.cuberamble.engine

/** 4x4 by reduction: build centres, pair edges, fix parity, then finish it as a 3x3. */
internal object Reduction {
    private const val OLL_PARITY = "r2 B2 U2 l U2 r' U2 r U2 F2 r F2 l' B2 r2"
    private const val PLL_PARITY = "r2 U2 r2 Uw2 r2 Uw2"
    private const val EDGE_PAIR = "Uw' R U' R' F R' F' R Uw"
    private const val SHORT_PAIR = "Dw R F' U R' F Dw'"

    private val target = Cube.solved(4)
    private val centres: Map<Face, IntArray> = Face.entries.associateWith { f ->
        intArrayOf(5, 6, 9, 10).map { f.ordinal * 16 + it }.toIntArray()
    }
    private val allCentres = centres.values.flatMap { it.toList() }.toIntArray()

    /** Sticker pairs for the 24 edge pieces, grouped by the position they share. */
    fun wingPairs(): List<Pair<Int, Int>> {
        val g = Cube.geometry(4)
        val byPos = g.indices.groupBy { g[it].position.toList() }
        return byPos.values.filter { it.size == 2 }.map { (a, b) ->
            // Order by handedness: a piece keeps this order wherever it travels on the cube.
            val u = g[a].normal; val v = g[b].normal; val p = g[a].position
            val cross = intArrayOf(u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0])
            val hand = cross[0] * p[0] + cross[1] * p[1] + cross[2] * p[2]
            if (hand > 0) a to b else b to a
        }
    }

    /** The twelve double edges: two wings sharing a cube edge. */
    private val dedges: List<List<Pair<Int, Int>>> = run {
        val g = Cube.geometry(4)
        wingPairs().groupBy { (a, _) ->
            val p = g[a].position
            p.map { if (kotlin.math.abs(it) == 3) it else 0 }
        }.values.map { pair ->
            val (x, y) = pair
            // Align so the first sticker of each wing is on the same face.
            val same = g[x.first].normal.contentEquals(g[y.first].normal)
            if (same) listOf(x, y) else listOf(x, y.second to y.first)
        }
    }

    private fun paired(s: ByteArray, e: List<Pair<Int, Int>>): Boolean =
        s[e[0].first] == s[e[1].first] && s[e[0].second] == s[e[1].second]

    private fun pairedCount(s: ByteArray): Int = dedges.count { paired(s, it) }

    private val AXES = listOf(listOf(Face.R, Face.L), listOf(Face.U, Face.D), listOf(Face.F, Face.B))

    private fun outerSetups(): List<List<Move>> =
        listOf(emptyList<Move>()) + Face.entries.flatMap { f -> (1..3).map { listOf(Move(f, it)) } }

    /** Three-cycles of centres: two inner slices on one axis around an outer face. */
    private val centreCycles: List<Macro> by lazy {
        val out = ArrayList<Macro>()
        for (axis in 0 until 3) {
            val (a, b) = AXES[axis]
            val around = AXES.filterIndexed { i, _ -> i != axis }.flatten()
            for (t in around) for (tq in 1..3) for (p in intArrayOf(1, 3)) for (q in intArrayOf(1, 3)) {
                val s1 = Move(a, p, 2, sliceOnly = true)
                val s2 = Move(b, q, 2, sliceOnly = true)
                val tm = Move(t, tq)
                out += Macro.of(4, listOf(s1, tm, s2, tm.inverse, s1.inverse, tm, s2.inverse, tm.inverse))
                out += Macro.of(4, listOf(s2, tm, s1, tm.inverse, s2.inverse, tm, s1.inverse, tm.inverse))
            }
        }
        val setups = outerSetups()
        out.flatMap { c -> setups.map { s -> if (s.isEmpty()) c else Macro.of(4, s + c.moves + s.inverted()) } }.sortedBy { it.moves.size }
    }

    private val shortCentreMoves: List<Macro> by lazy {
        val out = ArrayList<Macro>()
        for (f in Face.entries) for (q in 1..3) {
            out += Macro.of(4, listOf(Move(f, q)))
            out += Macro.of(4, listOf(Move(f, q, 2, sliceOnly = true)))
        }
        out
    }

    /** Whole-cube relabelling of a sequence: applies the 24 orientations by face mapping. */
    internal fun orientations(moves: List<Move>): List<List<Move>> {
        val maps = ArrayList<Map<Face, Face>>()
        val ids = Face.entries.toList()
        fun probe(rot: List<Move>): Map<Face, Face> {
            val c = Cube.solved(3).apply(rot)
            val colourAt = ids.associateWith { c.colourAt(it.ordinal * 9 + 4) }
            return ids.associateWith { f -> ids.first { colourAt[it] == Cube.STANDARD[f] } }
        }
        val first = listOf(
            emptyList(), listOf(Move(Face.R, 1, 3)), listOf(Move(Face.R, 2, 3)), listOf(Move(Face.R, 3, 3)),
            listOf(Move(Face.F, 1, 3)), listOf(Move(Face.F, 3, 3)),
        )
        for (a in first) for (t in 0..3) maps += probe(if (t == 0) a else a + Move(Face.U, t, 3))
        return maps.map { map -> moves.map { it.copy(face = map.getValue(it.face)) } }
    }

    private fun deepSetups(): List<List<Move>> = outerSetups() + Face.entries.flatMap { a ->
        Face.entries.filter { it != a }.flatMap { b ->
            (1..3).flatMap { p -> (1..3).map { q -> listOf(Move(a, p), Move(b, q)) } }
        }
    }

    private val edgeMacros: List<Macro> by lazy {
        val forms = listOf(SHORT_PAIR, EDGE_PAIR).map { parseMoves(it) }.flatMap { orientations(it) + orientations(it.inverted()) }
        val setups = deepSetups()
        forms.flatMap { f -> setups.map { s -> Macro.of(4, s + f + s.inverted()) } }.sortedBy { it.moves.size }
    }

    private val flipMacros: List<Macro> by lazy {
        val base = parseMoves(OLL_PARITY)
        val setups = deepSetups()
        orientations(base).take(4).flatMap { f -> setups.map { s -> Macro.of(4, s + f + s.inverted()) } }.sortedBy { it.moves.size }
    }

    /** Forces the macro tables so the first 4×4 solve doesn't pause. */
    fun warmUp() { centreCycles.size; edgeMacros.size; flipMacros.size }

    private fun holdsCentres(s: ByteArray, set: IntArray): Boolean {
        for (i in set) if (s[i] != target.stickers[i]) return false
        return true
    }

    private fun correctCentres(s: ByteArray) = allCentres.count { s[it] == target.stickers[it] }

    private fun solveCentres(cube: Cube): List<Step> {
        val steps = ArrayList<Step>()
        val search = MacroSearch(4)
        val locked = ArrayList<Int>()
        for (face in listOf(Face.D, Face.U, Face.F, Face.R, Face.B, Face.L)) {
            val before = cube.copy()
            val colour = Cube.STANDARD.getValue(face)
            val faceMoves = ArrayList<Move>()
            for (spot in centres.getValue(face)) {
                if (cube.stickers[spot] != target.stickers[spot]) {
                    val keep = locked.toIntArray()
                    val goal: (ByteArray) -> Boolean = { s -> s[spot] == target.stickers[spot] && holdsCentres(s, keep) }
                    val path = search.find(cube.stickers, shortCentreMoves, 3, goal)
                        ?: search.find(cube.stickers, centreCycles, 1, goal)
                        ?: error("No centre path")
                    val moves = path.flatMap { it.moves }
                    cube.apply(moves)
                    faceMoves += moves
                }
                locked += spot
            }
            val simple = simplify(faceMoves)
            if (simple.isNotEmpty()) {
                steps += Step(
                    "Build the ${colour.label} centre", simple,
                    "Find ${colour.label} centre pieces on the other faces.",
                    "Each move set carries one ${colour.label} piece to the ${face.label} face. ${count(before, face, colour)} of 4 are there now.",
                    "On a 4×4 the centres can move, so they get built first.",
                )
            }
        }
        return steps
    }

    private fun count(c: Cube, f: Face, colour: Colour) = centres.getValue(f).count { c.colourAt(it) == colour }

    private fun pairEdges(cube: Cube): List<Step> {
        val steps = ArrayList<Step>()
        val search = MacroSearch(4)
        val keepCentres = allCentres
        val rnd = java.util.Random(4)
        var carried = emptyList<Move>()
        var guard = 0
        while (true) {
            val have = pairedCount(cube.stickers)
            if (have == 12) break
            check(guard++ < 300) { "Edge pairing did not finish: $cube" }
            val goal: (ByteArray) -> Boolean = { s -> holdsCentres(s, keepCentres) && pairedCount(s) > have }
            val path = search.find(cube.stickers, edgeMacros, 1, goal)
                ?: search.find(cube.stickers, flipMacros, 1, goal)
            if (path == null) {
                // Two edges can be mutually swapped, which no single move set fixes. Disturb one
                // finished edge so an ordinary three-way swap can then finish all of them.
                val kick = edgeMacros[rnd.nextInt(minOf(edgeMacros.size, 2000))]
                val trial = cube.copy().apply(kick.moves)
                if (holdsCentres(trial.stickers, keepCentres) && pairedCount(trial.stickers) >= have - 2) {
                    carried = carried + kick.moves
                    cube.apply(kick.moves)
                }
                continue
            }
            val found = path.flatMap { it.moves }
            cube.apply(found)
            val moves = simplify(carried + found)
            carried = emptyList()
            steps += Step(
                "Pair an edge (${minOf(pairedCount(cube.stickers), 12)} of 12)", moves,
                "Find two edge pieces with the same two colours.",
                "Bring them to matching places, then join them with these moves.",
                "The moves shift a slice, swap pieces on the outer layer and return the slice, so centres stay whole.",
            )
        }
        return steps
    }

    /** The 3x3 this cube has become once centres and edges are done. */
    fun toThree(cube: Cube): Cube {
        val m = { i: Int -> when (i) { 0 -> 0; 1 -> 1; else -> 3 } }
        val faces = Face.entries.associateWith { f ->
            List(9) { i ->
                val row = i / 3; val col = i % 3
                cube.colourAt(f.ordinal * 16 + m(row) * 4 + m(col))
            }
        }
        return Cube.of(3, faces)
    }

    private fun parity(cube: Cube): List<Step> {
        val steps = ArrayList<Step>()
        val state = requireNotNull(Cubie.from(toThree(cube))) { "Reduced cube has impossible pieces" }
        if (state.eo.sum() % 2 != 0) {
            val moves = parseMoves(OLL_PARITY)
            cube.apply(moves)
            steps += Step(
                "Flip one edge", moves, "Keep the top front edge facing you.",
                "This is the position a 3×3 can never reach: a single flipped edge.",
                "A 4×4 edge is really two pieces, so one pair can sit the wrong way round.",
            )
        }
        val next = requireNotNull(Cubie.from(toThree(cube)))
        if (Cubie.problemIn(next) != null) {
            val moves = parseMoves(PLL_PARITY)
            cube.apply(moves)
            steps += Step(
                "Swap two edges", moves, "Keep the top front and top back edges in view.",
                "These two edges swap, which a 3×3 can't do alone.",
                "This fixes the second kind of 4×4 parity. Solving continues as normal afterwards.",
            )
        }
        return steps
    }

    fun solve(start: Cube, mode: SolveMode): List<Stage> {
        val cube = start.copy()
        val stages = ArrayList<Stage>()
        solveCentres(cube).takeIf { it.isNotEmpty() }?.let {
            stages += Stage("Build the centres", "Group the four-piece centres.", it)
        }
        pairEdges(cube).takeIf { it.isNotEmpty() }?.let {
            stages += Stage("Pair the edges", "Join matching edge pieces.", it)
        }
        parity(cube).takeIf { it.isNotEmpty() }?.let {
            stages += Stage("Fix parity", "Handle cases a 3×3 never has.", it)
        }
        val three = toThree(cube)
        if (mode == SolveMode.FASTEST) {
            stages += Solver.fastest(TwoPhase.solve(three)).copy(title = "Solve like a 3×3", goal = "Finish with outer turns only.")
        } else {
            stages += LayerMethod.solveThree(three)
        }
        return stages.map { s -> s.copy(steps = s.steps.filter { it.moves.isNotEmpty() }) }.filter { it.steps.isNotEmpty() }
    }
}
