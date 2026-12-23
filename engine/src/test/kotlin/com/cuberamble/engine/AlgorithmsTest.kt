package com.cuberamble.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlgorithmsTest {

    // ---------------------------------------------------------------- notation

    @Test fun sexyMoveSixTimesIsNothing() {
        assertTrue(Cube.solved(3).apply(parseAlgorithm(List(6) { "R U R' U'" }.joinToString(" "))).isSolved())
    }

    @Test fun wideTurnIsOuterPlusSlice() {
        // r turns the right side and the middle slice together, so r R' undoes to M'.
        assertTrue(Cube.solved(3).apply(parseAlgorithm("r R' M")).isSolved())
        assertFalse(Cube.solved(3).apply(parseAlgorithm("r R' M'")).isSolved())
        assertEquals(parseAlgorithm("r"), parseAlgorithm("Rw"))
    }

    @Test fun slicesUndoThemselves() {
        assertTrue(Cube.solved(3).apply(parseAlgorithm("M2 E2 S2 M2 E2 S2")).isSolved())
        assertTrue(Cube.solved(3).apply(parseAlgorithm("M M M M E E E E S S S S")).isSolved())
    }

    @Test fun rotationsKeepTheCubeSolvedLooking() {
        val c = Cube.solved(3).apply(parseAlgorithm("x y z y'"))
        assertFalse(c == Cube.solved(3))
        assertEquals(Cube.solved(3), Algorithms.normalised(c))
        assertTrue(parseAlgorithm("x y z").all { it.isRotation })
    }

    @Test fun inverseUndoes() {
        val alg = "R U2 R' F' x U r' M2 y'"
        val c = Cube.solved(3).apply(parseAlgorithm(alg)).apply(parseAlgorithm(invertAlgorithm(alg)))
        assertTrue(Algorithms.normalised(c).isSolved())
    }

    @Test(expected = IllegalStateException::class)
    fun badTokenIsRejected() {
        parseAlgorithm("R Q")
    }

    // ---------------------------------------------------------------- OLL

    @Test fun thereAre57Oll() = assertEquals(57, Algorithms.oll.size)

    @Test fun everyOllKeepsTheFirstTwoLayersAndOrientsTheTop() {
        for (c in Algorithms.oll) {
            assertTrue("${c.name}: first two layers", Algorithms.firstTwoLayersSolved(c.state))
            assertFalse("${c.name}: already oriented", Algorithms.topIsOneColour(c.state))
            val after = Algorithms.normalised(c.state.copy().apply(c.moves))
            assertTrue("${c.name}: doesn't orient", Algorithms.topIsOneColour(after))
            assertTrue("${c.name}: breaks the first two layers", Algorithms.firstTwoLayersSolved(after))
        }
    }

    @Test fun all57OllCasesAreDifferent() {
        val cases = Algorithms.oll
        for (i in cases.indices) for (j in i + 1 until cases.size) {
            assertFalse("${cases[i].name} and ${cases[j].name} are the same case", Algorithms.sameOllCase(cases[i].state, cases[j].state))
        }
    }

    @Test fun ollOddsAddUpWithTheSkip() {
        val total = Algorithms.oll.sumOf { 1.0 / it.chanceIn } + 1.0 / 216
        assertEquals(1.0, total, 1e-9)
        assertEquals(216, Algorithms.byId("OLL20")!!.chanceIn)
        assertEquals(108, Algorithms.byId("OLL21")!!.chanceIn)
        assertEquals(54, Algorithms.byId("OLL27")!!.chanceIn)
    }

    @Test fun ollGroups() {
        assertEquals("Dot", Algorithms.byId("OLL1")!!.group)
        assertEquals("Cross", Algorithms.byId("OLL27")!!.group)
        assertEquals("Line", Algorithms.byId("OLL45")!!.group)
        assertEquals(setOf("Dot", "Line", "L shape", "Cross"), Algorithms.oll.map { it.group }.toSet())
        assertEquals(7, Algorithms.oll.count { it.group == "Cross" })
        assertEquals(8, Algorithms.oll.count { it.group == "Dot" })
    }

    @Test fun twoLookOllEdgeStepMakesACross() {
        assertEquals(3, Algorithms.ollEdges.size)
        for (c in Algorithms.ollEdges) {
            assertTrue(c.name, Algorithms.firstTwoLayersSolved(c.state))
            val after = Algorithms.normalised(c.state.copy().apply(c.moves))
            assertEquals("${c.name}: edges up after", 4, listOf(1, 3, 5, 7).count { after.colourAt(it) == Colour.YELLOW })
        }
        assertEquals(0, listOf(1, 3, 5, 7).count { Algorithms.byId("EO-dot")!!.state.colourAt(it) == Colour.YELLOW })
    }

    @Test fun twoLookOllCornerStepIsTheSevenCrossCases() {
        val corners = Algorithms.oll.filter { it.twoLook }
        assertEquals(7, corners.size)
        assertTrue(corners.all { it.group == "Cross" })
        assertEquals("Sune", Algorithms.byId("OLL27")!!.nickname)
    }

    // ---------------------------------------------------------------- PLL

    @Test fun thereAre21Pll() = assertEquals(21, Algorithms.pll.size)

    @Test fun everyPllKeepsTheTopYellowAndSolvesTheCube() {
        for (c in Algorithms.pll) {
            assertTrue("${c.name}: first two layers", Algorithms.firstTwoLayersSolved(c.state))
            assertTrue("${c.name}: top not oriented", Algorithms.topIsOneColour(c.state))
            assertFalse("${c.name}: already solved", Algorithms.solvedUpToTopTurn(c.state))
            val after = Algorithms.normalised(c.state.copy().apply(c.moves))
            assertTrue("${c.name}: doesn't solve", Algorithms.solvedUpToTopTurn(after))
        }
    }

    @Test fun playingAPllFromItsDiagramEndsSolved() {
        for (c in Algorithms.pll) {
            val end = Algorithms.normalised(c.state.copy().apply(c.playMoves))
            assertTrue("${c.name} doesn't end solved", end.isSolved())
        }
    }

    @Test fun pllDiagramsMoveAsFewPiecesAsPossible() {
        // Edge-only and corner-only cases are drawn with the other kind of piece already home.
        assertEquals(4, Algorithms.byId("PLLZ")!!.travels.size)
        assertEquals(3, Algorithms.byId("PLLAa")!!.travels.size)
    }

    @Test fun all21PllCasesAreDifferent() {
        val cases = Algorithms.pll
        for (i in cases.indices) for (j in i + 1 until cases.size) {
            assertFalse("${cases[i].name} and ${cases[j].name} are the same case", Algorithms.samePllCase(cases[i], cases[j]))
        }
    }

    @Test fun pllOddsMatchTheKnownValues() {
        val expected = mapOf("H" to 72, "Na" to 72, "Nb" to 72, "E" to 36, "Z" to 36)
        for (c in Algorithms.pll) {
            val short = c.name.removeSuffix(" perm")
            assertEquals(c.name, expected[short] ?: 18, c.chanceIn)
        }
        assertEquals(1.0, Algorithms.pll.sumOf { 1.0 / it.chanceIn } + 1.0 / 72, 1e-9)
    }

    @Test fun pllNamesMatchWhatMoves() {
        fun group(name: String) = Algorithms.byId("PLL$name")!!.group
        listOf("Ua", "Ub", "H", "Z").forEach { assertEquals(it, "Edges only", group(it)) }
        listOf("Aa", "Ab", "E").forEach { assertEquals(it, "Corners only", group(it)) }
        listOf("T", "Jb", "Y", "V", "F", "Ga", "Ra", "Na").forEach { assertEquals(it, "Corners and edges", group(it)) }
    }

    @Test fun tPermSwapsTheSideEdgesAndRightCorners() {
        val t = Algorithms.byId("PLLT")!!.travels.map { it.from to it.to }.toSet()
        assertEquals(
            setOf(TopPlace.UL to TopPlace.UR, TopPlace.UR to TopPlace.UL, TopPlace.UFR to TopPlace.UBR, TopPlace.UBR to TopPlace.UFR),
            t,
        )
    }

    @Test fun hPermSwapsOppositeEdges() {
        val h = Algorithms.byId("PLLH")!!.travels.map { it.from to it.to }.toSet()
        assertEquals(setOf(TopPlace.UL to TopPlace.UR, TopPlace.UR to TopPlace.UL, TopPlace.UF to TopPlace.UB, TopPlace.UB to TopPlace.UF), h)
    }

    @Test fun uPermsAreMirrorImages() {
        val ua = Algorithms.byId("PLLUa")!!
        val ub = Algorithms.byId("PLLUb")!!
        assertNotEquals(ua.travels.toSet(), ub.travels.toSet())
        assertEquals(3, ua.travels.size)
        assertEquals(3, ub.travels.size)
    }

    @Test fun fourLookCfopIsSixteenAlgorithms() {
        assertEquals(16, Algorithms.fourLook.size)
        assertEquals(6, Algorithms.pll.count { it.twoLook })
    }

    @Test fun topViewShowsTheCase() {
        val sune = Algorithms.byId("OLL27")!!.topView
        assertEquals(9, sune.top.size)
        assertEquals(1, listOf(0, 2, 6, 8).count { sune.top[it] == Colour.YELLOW })
        val t = Algorithms.byId("PLLT")!!.topView
        assertTrue(t.top.all { it == Colour.YELLOW })
    }
}
