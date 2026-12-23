package com.cuberamble.engine

/** Cheapest one-to-one assignment of rows to columns (Hungarian algorithm). */
internal fun assign(cost: Array<DoubleArray>): IntArray {
    val n = cost.size
    val u = DoubleArray(n + 1); val v = DoubleArray(n + 1)
    val p = IntArray(n + 1); val way = IntArray(n + 1)
    for (i in 1..n) {
        p[0] = i
        var j0 = 0
        val minv = DoubleArray(n + 1) { Double.MAX_VALUE }
        val used = BooleanArray(n + 1)
        do {
            used[j0] = true
            val i0 = p[j0]
            var delta = Double.MAX_VALUE
            var j1 = 0
            for (j in 1..n) if (!used[j]) {
                val cur = cost[i0 - 1][j - 1] - u[i0] - v[j]
                if (cur < minv[j]) { minv[j] = cur; way[j] = j0 }
                if (minv[j] < delta) { delta = minv[j]; j1 = j }
            }
            for (j in 0..n) {
                if (used[j]) { u[p[j]] += delta; v[j] -= delta } else minv[j] -= delta
            }
            j0 = j1
        } while (p[j0] != 0)
        do {
            val j1 = way[j0]
            p[j0] = p[j1]
            j0 = j1
        } while (j0 != 0)
    }
    val out = IntArray(n)
    for (j in 1..n) out[p[j] - 1] = j - 1
    return out
}

/** The outcome of reading all six sides. [unsure] holds stickers whose colour had to be corrected. */
data class ScanResult(val faces: Map<Face, List<Colour>>, val unsure: Set<Pair<Face, Int>>, val valid: Boolean, val corrected: Int)

/**
 * Reads the cube one physical piece at a time. A sticker on its own can look like two colours, but
 * a corner must be one of eight real corners and each real corner exists once. Choosing the best
 * match for every piece together corrects a misread sticker using its neighbours and the rest of
 * the cube. It also reveals sides held at another angle, or turned the opposite way, because those
 * layouts match the real pieces far worse.
 */
object PieceResolver {
    private val SIDE_TURN_PENALTY = 3.0

    private class Layout(val n: Int) {
        val corners: Array<IntArray> = CornerMap(n).corners
        val solved: Cube = Cube.solved(n, Cube.SCAN_FRAME)
        val cornerColours: List<IntArray> = corners.map { c -> IntArray(3) { solved.stickers[c[it]].toInt() } }
        val edges: List<IntArray> = when (n) {
            3 -> Cubie.EDGES.toList()
            4 -> Reduction.wingPairs().map { intArrayOf(it.first, it.second) }
            else -> emptyList()
        }
        val edgeColours: List<IntArray> = edges.map { e -> IntArray(2) { solved.stickers[e[it]].toInt() } }
        val centres: List<Int> = when (n) {
            4 -> Face.entries.flatMap { f -> listOf(5, 6, 9, 10).map { f.ordinal * 16 + it } }
            else -> emptyList()
        }
    }

    /** dist[source sticker][colour]; map[slot sticker] = source sticker for one candidate layout. */
    private fun cornerCost(l: Layout, dist: Array<DoubleArray>, map: IntArray, out: Array<IntArray>?): Double {
        val matrix = Array(8) { s ->
            DoubleArray(8) { c -> (0..2).minOf { o -> twistCost(l, dist, map, s, c, o) } }
        }
        val pick = assign(matrix)
        var total = 0.0
        for (s in 0 until 8) {
            total += matrix[s][pick[s]]
            if (out != null) {
                val o = (0..2).minByOrNull { twistCost(l, dist, map, s, pick[s], it) }!!
                for (k in 0..2) out[0][l.corners[s][(k + o) % 3]] = l.cornerColours[pick[s]][k]
            }
        }
        return total
    }

    private fun twistCost(l: Layout, d: Array<DoubleArray>, map: IntArray, s: Int, c: Int, o: Int): Double {
        var t = 0.0
        for (k in 0..2) t += d[map[l.corners[s][(k + o) % 3]]][l.cornerColours[c][k]]
        return t
    }

    private fun edgeCost(l: Layout, d: Array<DoubleArray>, map: IntArray, out: Array<IntArray>?): Double {
        if (l.edges.isEmpty()) return 0.0
        val size = l.edges.size
        fun cost(s: Int, c: Int, flip: Boolean): Double {
            val a = map[l.edges[s][0]]; val b = map[l.edges[s][1]]
            val ca = l.edgeColours[c][if (flip) 1 else 0]; val cb = l.edgeColours[c][if (flip) 0 else 1]
            return d[a][ca] + d[b][cb]
        }
        // On a 4×4 an edge piece keeps its handedness, so only the 3×3 may flip in place.
        val canFlip = l.n == 3
        val matrix = Array(size) { s -> DoubleArray(size) { c -> if (canFlip) minOf(cost(s, c, false), cost(s, c, true)) else cost(s, c, false) } }
        val pick = assign(matrix)
        var total = 0.0
        for (s in 0 until size) {
            total += matrix[s][pick[s]]
            if (out != null) {
                val flip = canFlip && cost(s, pick[s], true) < cost(s, pick[s], false)
                out[0][l.edges[s][0]] = l.edgeColours[pick[s]][if (flip) 1 else 0]
                out[0][l.edges[s][1]] = l.edgeColours[pick[s]][if (flip) 0 else 1]
            }
        }
        return total
    }

    private fun centreCost(l: Layout, d: Array<DoubleArray>, map: IntArray, out: Array<IntArray>?): Double {
        if (l.centres.isEmpty()) return 0.0
        val slots = (0 until 6).flatMap { c -> List(4) { c } }
        val matrix = Array(24) { s -> DoubleArray(24) { c -> d[map[l.centres[s]]][slots[c]] } }
        val pick = assign(matrix)
        var total = 0.0
        for (s in 0 until 24) {
            total += matrix[s][pick[s]]
            if (out != null) out[0][l.centres[s]] = slots[pick[s]]
        }
        return total
    }

    /** Re-checks colours already on screen, for a cube that was edited or read wrongly earlier. */
    fun repair(cube: Cube): ScanResult {
        val samples = (0 until 6 * cube.n * cube.n).map { ColourResolver.nominal(cube.colourAt(it)) }
        if (cube.n != 3) return resolve(cube.n, samples)
        // A 3×3's centres anchor everything else, so they must be a way a real cube can be held.
        // When the painted ones aren't (a centre painted the wrong colour, or two swapped), try the
        // real arrangements closest to them and keep the best real cube.
        fun anchorsOf(c: List<Colour>) = (0 until 6).associate { f -> f * 9 + 4 to c[f] }
        val centres = (0 until 6).map { f -> cube.colourAt(f * 9 + 4) }
        if (centres in realCentres) return resolve(3, samples, anchorsOf(centres))
        val closest = realCentres.groupBy { r -> r.indices.count { r[it] == centres[it] } }.maxBy { it.key }.value
        // Repaint the centres to each candidate too, so the colour counts stay consistent.
        return closest.map { real ->
            val repainted = samples.toMutableList().also { list -> for (f in 0 until 6) list[f * 9 + 4] = ColourResolver.nominal(real[f]) }
            val moved = (0 until 6).count { real[it] != centres[it] }
            val changedCentres = (0 until 6).filter { real[it] != centres[it] }.map { Face.entries[it] to 4 }
            // Changed centres count as corrections and are dashed on screen for checking.
            resolve(3, repainted, anchorsOf(real)).let { r -> r.copy(corrected = r.corrected + moved, unsure = r.unsure + changedCentres) }
        }
            .minWith(compareBy<ScanResult>({ !it.valid }, { it.corrected }))
    }

    /** The 24 ways a real 3×3's centres can sit: every whole-cube turn of the standard colours. */
    internal val realCentres: Set<List<Colour>> by lazy {
        val turns = parseAlgorithm("x y z")
        val seen = LinkedHashSet<List<Colour>>()
        val queue = ArrayDeque(listOf(Cube.solved(3, Cube.SCAN_FRAME)))
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            val centres = (0 until 6).map { f -> c.colourAt(f * 9 + 4) }
            if (!seen.add(centres)) continue
            for (t in turns) queue.addLast(c.copy().apply(listOf(t)))
        }
        seen
    }

    private class Candidate(val map: IntArray, val turns: Map<Face, Int>, val quick: Double)

    /** map[stored sticker] = scanned sticker, for chosen side angles and turn direction. */
    private fun mapping(n: Int, swapSides: Boolean, turns: Map<Face, Int>): IntArray {
        val area = n * n
        val map = IntArray(6 * area)
        for (f in Face.entries) {
            val from = when {
                !swapSides -> f
                f == Face.R -> Face.L
                f == Face.L -> Face.R
                else -> f
            }
            for (i in 0 until area) {
                map[f.ordinal * area + ScanRepair.rotatedIndex(n, i, turns.getValue(f))] = from.ordinal * area + i
            }
        }
        return map
    }

    fun resolve(n: Int, samples: List<Rgb>, anchors: Map<Int, Colour> = emptyMap()): ScanResult {
        val layout = Layout(n)
        val first = ColourResolver.resolve(n, samples, anchors)
        val dist = ColourResolver.distances(samples, first.map { it.colour }, anchors)
        val area = n * n

        val candidates = ArrayList<Candidate>()
        for (swap in listOf(false, true)) for (code in 0 until 4096) {
            val turns = Face.entries.withIndex().associate { (i, f) -> f to (code shr (i * 2) and 3) }
            // A 3×3's centres are known, so its sides can't have swapped places.
            if (swap && n == 3) continue
            val map = mapping(n, swap, turns)
            val penalty = turns.values.count { it != 0 } * SIDE_TURN_PENALTY + if (swap) SIDE_TURN_PENALTY else 0.0
            candidates += Candidate(map, turns, cornerCost(layout, dist, map, null) + penalty)
        }
        val shortlist = candidates.sortedBy { it.quick }.take(12)
        var best: ScanResult? = null
        var bestCost = Double.MAX_VALUE
        for (c in shortlist) {
            val colours = IntArray(6 * area) { -1 }
            val total = c.quick + edgeCost(layout, dist, c.map, null) + centreCost(layout, dist, c.map, null)
            if (best != null && best.valid && total >= bestCost) continue
            val holder = arrayOf(colours)
            cornerCost(layout, dist, c.map, holder)
            edgeCost(layout, dist, c.map, holder)
            centreCost(layout, dist, c.map, holder)
            for (i in colours.indices) if (colours[i] < 0) {
                colours[i] = (anchors[c.map[i]] ?: first[c.map[i]].colour).ordinal
            }
            val list = colours.map { Colour.entries[it] }
            val faces = Face.entries.associateWith { f -> list.subList(f.ordinal * area, (f.ordinal + 1) * area) }
            val valid = Validator.prepare(Cube.of(n, faces)) is Prepared.Ready
            if (best == null || (valid && !best.valid) || (valid == best.valid && total < bestCost)) {
                val doubts = list.indices.filter { list[it] != first[c.map[it]].colour || first[c.map[it]].unsure }
                val changed = list.indices.count { list[it] != first[c.map[it]].colour }
                best = ScanResult(faces, doubts.map { Face.entries[it / area] to it % area }.toSet(), valid, changed)
                bestCost = total
            }
        }
        return best!!
    }
}
