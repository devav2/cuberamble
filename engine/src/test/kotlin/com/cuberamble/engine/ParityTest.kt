package com.cuberamble.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 4×4 positions built to need parity fixes, solved in both modes. */
class ParityTest {
    private fun solves(moves: String) {
        val cube = Cube.solved(4, Cube.SCAN_FRAME).apply(parseMoves(moves))
        assertFalse("$moves should scramble the cube", cube.isSolved())
        for (mode in SolveMode.entries) {
            val result = Solver.solve(cube, mode)
            assertTrue("$moves $mode: $result", result is SolveResult.Solved)
            val plan = (result as SolveResult.Solved).solution
            assertTrue("$moves $mode not solved", plan.start.copy().apply(plan.moves).isSolved())
        }
    }

    /** One inner-slice quarter turn leaves an odd number of edge-pair swaps: OLL parity after reduction. */
    @Test fun solvesOllParity() = solves("r")

    /** The usual PLL parity algorithm swaps two edge pairs: PLL parity after reduction. */
    @Test fun solvesPllParity() = solves("r2 U2 r2 Uw2 r2 Uw2")

    /** Both kinds at once, mixed with outer turns. */
    @Test fun solvesBothParities() = solves("r U2 R F' r2 U2 r2 Uw2 r2 Uw2 D L2")
}
