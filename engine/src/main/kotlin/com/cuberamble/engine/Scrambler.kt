package com.cuberamble.engine

import kotlin.random.Random

/**
 * Competition-style scrambles, written for a cube held white on top and green in front.
 * The 2×2 and 3×3 pick a uniformly random position and give the turns that reach it, as
 * competitions do. The 4×4 uses 40 random turns, which mixes it well but isn't random-state.
 */
object Scrambler {
    /** Turning the cube upside down maps the solver's yellow-top frame onto white on top. */
    private fun upsideDown(m: Move): Move = m.copy(
        face = when (m.face) {
            Face.U -> Face.D; Face.D -> Face.U; Face.R -> Face.L; Face.L -> Face.R; else -> m.face
        },
    )

    fun scramble(n: Int, rnd: Random = Random.Default): List<Move> = when (n) {
        // A 2×2 has no centres, so its scramble can stay in R, U and F as usual.
        2 -> TwoByTwo.randomScramble(rnd)
        3 -> threeByThree(rnd)
        4 -> randomTurns(rnd, 40)
        else -> error("Unsupported size")
    }

    private fun threeByThree(rnd: Random): List<Move> {
        while (true) {
            val cube = Cubie.toCube(Cubie.random(rnd))
            if (cube.isSolved()) continue
            val solution = TwoPhase.solve(cube, budgetMillis = 150, good = 21)
            if (solution.size >= 2) return solution.inverted().map { upsideDown(it) }
        }
    }

    private fun randomTurns(rnd: Random, length: Int): List<Move> {
        val out = ArrayList<Move>()
        val axis = { f: Face -> when (f) { Face.R, Face.L -> 0; Face.U, Face.D -> 1; else -> 2 } }
        while (out.size < length) {
            val face = Face.entries[rnd.nextInt(6)]
            val last = out.lastOrNull()
            val before = out.getOrNull(out.size - 2)
            if (last != null && last.face == face) continue
            if (last != null && before != null && axis(face) == axis(last.face) && axis(face) == axis(before.face)) continue
            val wide = (face == Face.R || face == Face.U || face == Face.F) && rnd.nextInt(3) == 0
            out += Move(face, rnd.nextInt(3) + 1, if (wide) 2 else 1)
        }
        return out
    }
}

enum class Penalty { NONE, PLUS_TWO, DNF }

/** One timed solve. [ms] is the raw time; penalties are applied by [result]. */
data class Solve(val ms: Long, val penalty: Penalty, val scramble: String, val at: Long) {
    /** Time that counts, or null for a DNF. */
    val result: Long? get() = when (penalty) {
        Penalty.NONE -> ms
        Penalty.PLUS_TWO -> ms + 2000
        Penalty.DNF -> null
    }
}

/** Averages the way competitions count them. */
object TimeStats {
    /**
     * Average of the last [n] the way the WCA counts it: drop the best and worst 5% (rounded up,
     * so 1 each for Ao5 and Ao12, 3 for Ao50), then take the mean. Below 5 solves nothing is
     * dropped, as in a mean of 3. A DNF counts as the slowest; one too many makes it a DNF.
     */
    fun average(solves: List<Solve>, n: Int, end: Int = solves.size): Long? {
        if (n < 1 || end < n) return null
        val window = solves.subList(end - n, end).map { it.result ?: Long.MAX_VALUE }.sorted()
        val trim = trimFor(n)
        val kept = window.subList(trim, n - trim)
        if (kept.any { it == Long.MAX_VALUE }) return Long.MAX_VALUE
        return kept.sum() / kept.size
    }

    /** Solves dropped from each end of an average of [n]: 5% rounded up, none below 5 solves. */
    fun trimFor(n: Int): Int = if (n < 5) 0 else (n + 19) / 20

    fun best(solves: List<Solve>): Long? = solves.mapNotNull { it.result }.minOrNull()

    fun bestAverage(solves: List<Solve>, n: Int): Long? =
        (n..solves.size).mapNotNull { average(solves, n, it) }.filter { it != Long.MAX_VALUE }.minOrNull()

    fun mean(solves: List<Solve>): Long? = solves.mapNotNull { it.result }.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size }

    /** "12.34", "1:05.20" or "DNF". Long.MAX_VALUE means DNF. */
    fun format(ms: Long?): String {
        if (ms == null) return "–"
        if (ms == Long.MAX_VALUE) return "DNF"
        val cs = (ms / 10) % 100
        val totalSec = ms / 1000
        val sec = totalSec % 60
        val min = totalSec / 60
        val two = { v: Long -> v.toString().padStart(2, '0') }
        return (if (min > 0) "$min:${two(sec)}" else "$sec") + "." + two(cs)
    }

    /** Inspection over 15 seconds costs 2 seconds; over 17 is a DNF. */
    fun inspectionPenalty(inspectionMs: Long): Penalty = when {
        inspectionMs > 17_000 -> Penalty.DNF
        inspectionMs > 15_000 -> Penalty.PLUS_TWO
        else -> Penalty.NONE
    }
}
