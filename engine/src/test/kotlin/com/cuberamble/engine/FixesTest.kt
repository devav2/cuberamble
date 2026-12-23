package com.cuberamble.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Engine fixes from the v2.5 review. */
class FixesTest {
    private fun solve(ms: Long) = Solve(ms, Penalty.NONE, "", 0)

    /** Averages drop 5% from each end, rounded up (Ao50 drops 3), and nothing below 5 solves. */
    @Test
    fun averagesTrimTheWcaWay() {
        assertEquals(1, TimeStats.trimFor(5))
        assertEquals(1, TimeStats.trimFor(12))
        assertEquals(3, TimeStats.trimFor(50))
        assertEquals(5, TimeStats.trimFor(100))
        assertEquals(0, TimeStats.trimFor(3))
        // Mean of 3: nothing dropped.
        assertEquals(2000L, TimeStats.average(listOf(solve(1000), solve(2000), solve(3000)), 3))
        // Ao50 of 1..50 s drops 1–3 and 48–50, leaving 4..47: mean 25.5 s.
        assertEquals(25_500L, TimeStats.average((1..50).map { solve(it * 1000L) }, 50))
        assertEquals(null, TimeStats.average(emptyList(), 0))
    }

    /** A 3×3's middle slices are written M, E and S, and read back the same; 4×4 slices stay lower case. */
    @Test
    fun middleSlicesAreWrittenMES() {
        val text = "M E S M' E2 S' R U"
        assertEquals(text, parseAlgorithm(text).notation(3))
        assertEquals("r", parseMoves("r").notation(4))
        assertEquals("l", parseMoves("l").notation(4))
        assertEquals("Rw", parseMoves("Rw").notation(4))
    }

    /** x, y and z are described as turning the whole cube, not two layers. */
    @Test
    fun rotationsAreDescribedAsWholeCube() {
        for (m in parseAlgorithm("x y' z2")) assertTrue(m.description, m.description.startsWith("Turn the whole cube"))
        assertTrue(parseMoves("Rw").first().description.contains("two layers"))
    }

    /** A PLL finishes with one turn of the top (U, U2 or U′), never U U U, and ends solved. */
    @Test
    fun pllFinishesWithOneTopTurn() {
        for (case in Algorithms.pll) {
            val play = case.playMoves
            val alg = case.moves
            val extra = play.drop(alg.size)
            assertTrue(case.id, extra.size <= 1)
            assertTrue(case.id, Algorithms.normalised(case.state.copy().apply(play)).isSolved())
        }
    }

    @Test
    fun invertingNothingGivesNothing() {
        assertEquals("", invertAlgorithm(""))
        assertEquals("", invertAlgorithm("   "))
        assertEquals("U' R'", invertAlgorithm("R U"))
    }

    /** Two pieces sent to the same spot are refused at once, not after the whole time budget. */
    @Test
    fun twoPiecesCantShareADestination() {
        val cube = Cube.solved(3, Cube.SCAN_FRAME)
        val n = 3
        val movable = (0 until 54).filter { PieceMover.movable(n, it) && PieceMover.pieceOf(n, it).size == 2 }
        val a = movable.first()
        val b = movable.first { PieceMover.pieceOf(n, it).none { s -> s in PieceMover.pieceOf(n, a) } }
        val to = (0 until 54).first { PieceMover.canReach(n, a, it) && PieceMover.pieceOf(n, it).none { s -> s in PieceMover.pieceOf(n, a) } }
        val toB = PieceMover.pieceOf(n, to).first { PieceMover.canReach(n, b, it) }
        val t0 = System.currentTimeMillis()
        val plan = PieceMover.plan(cube, listOf(PieceGoal(a, to), PieceGoal(b, toB)), keep = false)
        assertTrue(plan is MovePlan.NotFound)
        assertTrue((plan as MovePlan.NotFound).message.contains("same spot"))
        assertTrue(System.currentTimeMillis() - t0 < 500)
    }

    /** On a 4×4, keeping finished pieces keeps each centre spot's colour, whichever centre piece fills it. */
    @Test
    fun fourByFourKeepsCentreColours() {
        val rnd = Random(91)
        var found = 0
        repeat(6) {
            val cube = Cube.solved(4, Cube.SCAN_FRAME)
            repeat(2) { cube.apply(Move(Face.entries[rnd.nextInt(6)], rnd.nextInt(3) + 1)) }
            val home = Cube.solved(4, Cube.SCAN_FRAME)
            val wrong = (0 until 96).filter { PieceMover.movable(4, it) && cube.colourAt(it) != home.colourAt(it) }
            if (wrong.isEmpty()) return@repeat
            val a = wrong[rnd.nextInt(wrong.size)]
            val target = (0 until 96).firstOrNull { PieceMover.canReach(4, a, it) && home.colourAt(it) == cube.colourAt(a) } ?: return@repeat
            val skip = (PieceMover.pieceOf(4, a) + PieceMover.pieceOf(4, target)).toSet()
            val centres = PieceMover.centresInPlace(cube, skip)
            val plan = PieceMover.plan(cube, listOf(PieceGoal(a, target)), keep = true)
            if (plan is MovePlan.Found) {
                found++
                val after = cube.copy().apply(plan.trip.moves)
                centres.forEach { assertEquals(cube.colourAt(it), after.colourAt(it)) }
            }
        }
        assertTrue(found > 0)
        // Centres are no longer tracked by exact sticker.
        assertTrue(PieceMover.inPlace(Cube.solved(4, Cube.SCAN_FRAME), emptySet()).none { i ->
            Cube.geometry(4)[i].position.count { kotlin.math.abs(it) == 3 } == 1
        })
    }

    /** "Fix it for me" can mend a 3×3 whose centre was painted the wrong colour. */
    @Test
    fun repairFixesAMispaintedCentre() {
        val cube = Cube.solved(3, Cube.SCAN_FRAME)
        val faces = Face.entries.associateWith { f -> cube.faceColours(f).toMutableList() }
        faces.getValue(Face.F)[4] = faces.getValue(Face.U)[4]
        val broken = Cube.of(3, faces)
        val result = PieceResolver.repair(broken)
        assertTrue(result.valid)
        assertNotEquals(faces.getValue(Face.U)[4], result.faces.getValue(Face.F)[4])
    }

    /** On a 2×2 a side that differs only red for orange is a new side, not "not turned"; the same side still is. */
    @Test
    fun evenCubesDontMistakeRedForOrangeAsUnturned() {
        val reds = List(4) { Colour.RED }
        val oranges = List(4) { Colour.ORANGE }
        fun frame(face: List<Colour>) = face.map { CellSample(ColourResolver.nominal(it), 8) }
        val turned = FaceLock(2, previous = oranges)
        assertNotEquals(ScanHint.NOT_TURNED, List(12) { turned.offer(frame(reds)) }.last().hint)
        val same = FaceLock(2, previous = reds)
        assertEquals(ScanHint.NOT_TURNED, List(12) { same.offer(frame(reds)) }.last().hint)
    }

    /** "No parity" is never claimed when the top pieces don't even match up. */
    @Test
    fun noParityNeedsMatchingTopPieces() {
        assertTrue(StepDemos.reached(Cube.solved(4), DemoGoal.NO_PARITY))
        val unpaired = Cube.solved(4).apply(parseMoves("R")) // a bottom corner and a middle edge now sit on top
        assertFalse(StepDemos.reached(unpaired, DemoGoal.NO_PARITY))
    }

    /** Steps with the same piece compare equal, even with separate arrays. */
    @Test
    fun stepsCompareTheirPieceByContent() {
        val a = Step("t", emptyList(), "w", "p", "y", intArrayOf(1, 2, 3))
        val b = Step("t", emptyList(), "w", "p", "y", intArrayOf(1, 2, 3))
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(a, b.copy(piece = intArrayOf(3, 2, 1)))
    }
    /** "Fix it for me" on a 2×2 or 4×4 never reads 3×3 centre positions (it used to crash on a 2×2). */
    @Test
    fun repairWorksOnEveryCubeSize() {
        for (n in listOf(2, 4)) {
            val cube = Cube.solved(n, Cube.SCAN_FRAME)
            assertTrue("$n×$n", PieceResolver.repair(cube).valid)
        }
    }

    /** Two 3×3 centres swapped into a way no real cube can sit are not locked in, so repair can mend them. */
    @Test
    fun repairFixesSwappedCentres() {
        assertEquals(24, PieceResolver.realCentres.size)
        val cube = Cube.solved(3, Cube.SCAN_FRAME)
        val faces = Face.entries.associateWith { f -> cube.faceColours(f).toMutableList() }
        val u = faces.getValue(Face.U)[4]
        faces.getValue(Face.U)[4] = faces.getValue(Face.F)[4]
        faces.getValue(Face.F)[4] = u
        val swapped = (0 until 6).map { f -> faces.getValue(Face.entries[f])[4] }
        assertEquals(6, swapped.toSet().size)
        assertFalse(swapped in PieceResolver.realCentres)
        val result = PieceResolver.repair(Cube.of(3, faces))
        assertTrue(result.valid)
        assertTrue(Face.entries.map { result.faces.getValue(it)[4] } in PieceResolver.realCentres)
    }

    /** On a 4×4, finished centres count towards "finished pieces stay put". */
    @Test
    fun keptCountIncludesFourByFourCentres() {
        val cube = Cube.solved(4, Cube.SCAN_FRAME).apply(parseMoves("R"))
        val home = Cube.solved(4, Cube.SCAN_FRAME)
        val a = (0 until 96).first { PieceMover.movable(4, it) && cube.colourAt(it) != home.colourAt(it) }
        val target = (0 until 96).first { PieceMover.canReach(4, a, it) && home.colourAt(it) == cube.colourAt(a) }
        val skip = (PieceMover.pieceOf(4, a) + PieceMover.pieceOf(4, target)).toSet()
        val centres = PieceMover.centresInPlace(cube, skip).size
        assertTrue(centres > 0)
        val plan = PieceMover.plan(cube, listOf(PieceGoal(a, target)), keep = true)
        if (plan is MovePlan.Found) {
            assertTrue(plan.kept >= centres)
            assertTrue(plan.keptPieces >= centres)
        }
    }
}
