package com.cuberamble.engine

/** One thing to do. The three hint fields feed the Coach's ladder of hints. */
data class Step(
    val title: String,
    val moves: List<Move>,
    val whereToLook: String,
    val whichPiece: String,
    val why: String,
    /** Where the piece this step places belongs, when the step is about a single piece. */
    val piece: IntArray? = null,
) {
    // A data class compares arrays by reference; compare the piece's stickers instead.
    override fun equals(other: Any?): Boolean = other is Step && title == other.title && moves == other.moves &&
        whereToLook == other.whereToLook && whichPiece == other.whichPiece && why == other.why &&
        (piece?.contentEquals(other.piece) ?: (other.piece == null))

    override fun hashCode(): Int =
        ((((title.hashCode() * 31 + moves.hashCode()) * 31 + whereToLook.hashCode()) * 31 + whichPiece.hashCode()) * 31 + why.hashCode()) * 31 +
            (piece?.contentHashCode() ?: 0)
}

/** A named stage of a solution, for example "Second layer". */
data class Stage(val title: String, val goal: String, val steps: List<Step>)

/** A full plan. [start] is the cube in the frame described by [holdInstruction]. */
data class Solution(val start: Cube, val holdInstruction: String, val stages: List<Stage>) {
    val moves: List<Move> get() = stages.flatMap { s -> s.steps.flatMap { it.moves } }
}

enum class SolveMode { FASTEST, TEACH }

sealed interface SolveResult {
    data class Solved(val solution: Solution) : SolveResult
    data class Failed(val problem: CubeProblem) : SolveResult
}

object Solver {
    /** Builds lookup tables ahead of time for [sizes]. Call off the main thread. */
    fun warmUp(sizes: Set<Int> = setOf(2, 3, 4)) {
        if (3 in sizes || 4 in sizes) TwoPhase.warmUp()
        if (2 in sizes) TwoByTwo.warmUp()
        if (4 in sizes) Reduction.warmUp()
    }

    fun solve(input: Cube, mode: SolveMode): SolveResult =
        when (val p = Validator.prepare(input)) {
            is Prepared.Invalid -> SolveResult.Failed(p.problem)
            is Prepared.Ready -> SolveResult.Solved(Solution(p.cube.copy(), p.holdInstruction, plan(p.cube, mode)))
        }

    private fun plan(cube: Cube, mode: SolveMode): List<Stage> = when (cube.n) {
        2 -> if (mode == SolveMode.FASTEST) listOf(fastest(TwoByTwo.solve(cube))) else LayerMethod.solve2x2(cube)
        3 -> if (mode == SolveMode.FASTEST) listOf(fastest(TwoPhase.solve(cube))) else LayerMethod.solve3x3(cube)
        4 -> Reduction.solve(cube, mode)
        else -> error("Unsupported cube size")
    }

    internal fun fastest(moves: List<Move>) = Stage(
        "Solution", "Follow each turn until the cube is solved.",
        listOf(Step("All moves", moves, "", "", "")),
    )
}
