package com.cuberamble.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The layer-by-layer demo: one cube that carries on from step to step and ends solved. */
class StepDemoTest {
    private val sizes = listOf(2, 3, 4)

    /** Each step's cube starts where the step before it ends; the last step ends solved. */
    @Test
    fun stepsChainIntoEachOtherAndEndSolved() {
        for (n in sizes) {
            val steps = StepDemos.forSize(n)
            for (k in steps.indices) {
                val end = StepDemos.at(n, k, 0, steps[k].cases[0].moves.size)
                if (k < steps.lastIndex) assertEquals("$n×$n step ${k + 1}", StepDemos.start(n, k + 1), end)
                else assertTrue("$n×$n last step", end.isSolved())
            }
            assertFalse("$n×$n demo starts mixed", StepDemos.start(n, 0).isSolved())
        }
    }

    /** Every case of a step ends in the same place, so switching case never breaks the chain. */
    @Test
    fun everyCaseEndsWhereTheStepEnds() {
        for (n in sizes) StepDemos.forSize(n).forEachIndexed { k, step ->
            val end = StepDemos.at(n, k, 0, step.cases[0].moves.size)
            step.cases.forEachIndexed { c, case ->
                assertEquals("$n×$n ${step.id} ${case.label}", end, StepDemos.at(n, k, c, case.moves.size))
            }
        }
    }

    /** A step starts with every earlier goal met and its own not yet, and ends with its own met. */
    @Test
    fun eachStepReachesItsGoalAndKeepsEarlierOnes() {
        for (n in sizes) {
            val steps = StepDemos.forSize(n)
            steps.forEachIndexed { k, step ->
                step.cases.indices.forEach { c ->
                    val start = StepDemos.start(n, k, c)
                    val end = StepDemos.at(n, k, c, step.cases[c].moves.size)
                    for (earlier in steps.take(k)) assertTrue("$n×$n ${step.id}: ${earlier.goal} at start", StepDemos.reached(start, earlier.goal))
                    assertFalse("$n×$n ${step.id} case $c: goal already met", StepDemos.reached(start, step.goal))
                    assertTrue("$n×$n ${step.id} case $c: goal not met", StepDemos.reached(end, step.goal))
                }
            }
        }
    }

    /** The tips describe the real start: where pieces wait and which ones are already home. */
    @Test
    fun tipsMatchTheStartingCube() {
        fun pieceAt(n: Int, p: List<Int>) = Cube.geometry(n).indices.filter { Cube.geometry(n)[it].position.toList() == p }.toIntArray()
        fun nowAt(n: Int, step: Int, case: Int, home: List<Int>) =
            Tracker.placeName(n, Tracker.trace(n, pieceAt(n, home), StepDemos.movesToStart(n, step, case)))
        // The corner to insert waits at the top front right; the middle edges wait at the top front.
        assertEquals("top front right", nowAt(3, 1, 0, listOf(2, -2, 2)))
        assertEquals("top front right", nowAt(2, 0, 0, listOf(1, -1, 1)))
        assertEquals("top front", nowAt(3, 2, 0, listOf(2, 0, 2)))
        assertEquals("top front", nowAt(3, 2, 1, listOf(-2, 0, 2)))
        assertEquals("top front", nowAt(3, 0, 1, listOf(0, -2, 2)))

        val g3 = Cube.geometry(3)
        fun topEdgeYellow(c: Cube) = g3.indices.filter { g3[it].normal[1] == 1 && g3[it].position.count { v -> abs(v) == 2 } == 2 && c.colourAt(it) == Colour.YELLOW }
            .map { Tracker.placeName(3, intArrayOf(it)) }.toSet()
        assertEquals(setOf("top left", "top right"), topEdgeYellow(StepDemos.start(3, 3, 0)))
        assertEquals(setOf("top back", "top left"), topEdgeYellow(StepDemos.start(3, 3, 1)))

        fun homeTopPieces(c: Cube, n: Int, size: Int, byColours: Boolean): Set<String> {
            val g = Cube.geometry(n)
            val solved = Cube.solved(n)
            return g.indices.groupBy { g[it].position.toList() }.filter { (p, s) -> s.size == size && p[1] == n - 1 }.values
                .filter { s -> if (byColours) s.map(c::colourAt).toSet() == s.map(solved::colourAt).toSet() else s.all { c.colourAt(it) == solved.colourAt(it) } }
                .map { Tracker.placeName(n, it.toIntArray()) }.toSet()
        }
        assertEquals(setOf("top back", "top right"), homeTopPieces(StepDemos.start(3, 4), 3, 2, byColours = false))
        assertEquals(setOf("top front right"), homeTopPieces(StepDemos.start(3, 5), 3, 3, byColours = true))
        assertEquals(setOf("top front left"), homeTopPieces(StepDemos.start(2, 2), 2, 3, byColours = true))
    }

    /** The 4×4 parity steps: the flipped pair is at the front top, and the swap only touches the top layer. */
    @Test
    fun fourByFourParityStepsShowTheRightPairs() {
        val g = Cube.geometry(4)
        val start = StepDemos.start(4, 4)
        val notYellow = g.indices.filter { g[it].normal[1] == 1 && g[it].position.count { v -> abs(v) == 3 } == 2 && start.colourAt(it) != Colour.YELLOW }
        assertEquals(setOf("top front"), notYellow.map { Tracker.placeName(4, intArrayOf(it)) }.toSet())

        val swapped = Cube.solved(4).apply(StepDemos.fourByFour[5].cases[0].moves)
        val solved = Cube.solved(4)
        val changed = g.indices.filter { swapped.colourAt(it) != solved.colourAt(it) }
        assertTrue(changed.isNotEmpty())
        for (i in changed) {
            val p = g[i].position
            assertTrue("only the top layer changes", p[1] == 3)
            assertFalse("front and back edge pairs stay put", p.count { abs(it) == 3 } == 2 && abs(p[2]) == 3 && abs(p[0]) == 1)
        }
        // Against the turned top, the front and back pairs have swapped: a half turn of the top finishes it.
        val turned = swapped.copy().apply(parseMoves("U2"))
        val stillWrong = g.indices.filter { turned.colourAt(it) != solved.colourAt(it) }
        assertTrue(stillWrong.isNotEmpty() && stillWrong.all { abs(g[it].position[2]) == 3 && abs(g[it].position[0]) == 1 && g[it].position[1] == 3 })
    }

    /** Focus follows the pieces a step is about as they move, and is off for "full". */
    @Test
    fun focusFollowsTheStepsPieces() {
        assertNull(StepDemos.focusStickers(3, DemoFocus.FULL, 0, 0, 0))
        // At the end of the cross step the bright stickers are exactly the cross and the centres.
        val end = StepDemos.focusStickers(3, DemoFocus.CROSS, 0, 0, StepDemos.threeByThree[0].cases[0].moves.size)!!
        assertEquals(StepDemos.homeStickers(3, DemoFocus.CROSS).toSet(), end)
        assertEquals(6 + 8, end.size)
        // At the start they are the same pieces, wherever they happen to be.
        val start = StepDemos.focusStickers(3, DemoFocus.CROSS, 0, 0, 0)!!
        assertEquals(end.size, start.size)
        val cube = StepDemos.start(3, 0)
        val whites = start.count { cube.colourAt(it) == Colour.WHITE }
        assertEquals(5, whites)
        assertEquals(8, StepDemos.homeStickers(4, DemoFocus.CENTRES_WY).size)
    }

    /** Every lesson opens a demo step that exists, and every step has at least one case. */
    @Test
    fun lessonsMapToRealSteps() {
        for (n in sizes) {
            val steps = StepDemos.forSize(n)
            assertTrue(steps.all { it.cases.isNotEmpty() })
            assertEquals((1..steps.size).toList(), steps.map { it.number })
        }
        val ids = listOf("2-layer", "2-face", "2-corners", "3-cross", "3-corners", "3-middle", "3-ycross", "3-ycorners", "3-last", "4-centres", "4-edges", "4-three", "4-parity")
        for (id in ids) {
            val n = id.first().digitToInt()
            assertTrue(id, StepDemos.stepForLesson(id) in StepDemos.forSize(n).indices)
        }
        assertEquals(3, StepDemos.stepForLesson("3-ycross"))
    }
}
