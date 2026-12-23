package com.cuberamble.app

import com.cuberamble.engine.AlgCase
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Face
import com.cuberamble.engine.Move
import kotlin.random.Random

/** One answered case in a drill. Times are in milliseconds. */
data class DrillResult(val case: AlgCase, val recogniseMs: Long, val executeMs: Long)

/**
 * A drill: [rounds] random cases from [pool], each shown with the top turned a random amount so
 * it has to be recognised from any side. No case comes twice in a row when there's a choice.
 * Pure Kotlin so it can be unit tested; the screen does the timing.
 */
class DrillSession(private val pool: List<AlgCase>, val rounds: Int = 12, private val random: Random = Random.Default) {
    init { require(pool.isNotEmpty()) { "A drill needs at least one case" } }

    private val done = ArrayList<DrillResult>()
    val results: List<DrillResult> get() = done

    var current: AlgCase = pool[random.nextInt(pool.size)]
        private set
    /** Quarter turns of the top applied before showing [current]. */
    var turn: Int = random.nextInt(4)
        private set

    val finished: Boolean get() = done.size >= rounds
    val round: Int get() = (done.size + 1).coerceAtMost(rounds)

    /** The cube as shown for the current case. */
    fun shown(): Cube = current.state.copy().apply(List(turn) { Move(Face.U, 1) })

    fun record(recogniseMs: Long, executeMs: Long) {
        check(!finished) { "Drill already finished" }
        done += DrillResult(current, recogniseMs.coerceAtLeast(0), executeMs.coerceAtLeast(0))
        if (!finished) {
            val choices = if (pool.size > 1) pool.filter { it.id != current.id } else pool
            current = choices[random.nextInt(choices.size)]
            turn = random.nextInt(4)
        }
    }

    fun averageRecogniseMs(): Long = if (done.isEmpty()) 0 else done.sumOf { it.recogniseMs } / done.size
    fun averageExecuteMs(): Long = if (done.isEmpty()) 0 else done.sumOf { it.executeMs } / done.size

    /** The case that took longest in total, on average over its appearances. */
    fun slowest(): AlgCase? = done.groupBy { it.case.id }
        .maxByOrNull { (_, rs) -> rs.sumOf { it.recogniseMs + it.executeMs } / rs.size }
        ?.value?.first()?.case

    companion object {
        /** The cases to drill: the ones learned in [set], or the 2-look ones when none are learned yet. */
        fun poolFor(cases: List<AlgCase>, learned: Set<String>): List<AlgCase> {
            val known = cases.filter { it.id in learned }
            return known.ifEmpty { cases.filter { it.twoLook }.ifEmpty { cases } }
        }
    }
}

fun formatSeconds(ms: Long): String = "%d.%02d s".format(ms / 1000, (ms % 1000) / 10)
