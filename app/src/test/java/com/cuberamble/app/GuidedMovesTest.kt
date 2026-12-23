package com.cuberamble.app

import com.cuberamble.engine.Cube
import com.cuberamble.engine.Face
import com.cuberamble.engine.isRotation
import com.cuberamble.engine.plain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidedMovesTest {
    @Test fun everyMovePageTurnsTheCube() {
        for (p in MoveGuide.pages) {
            val moves = p.moves
            assertEquals(p.symbol, 1, moves.size)
            assertFalse("${p.symbol} on ${p.size}", p.start().copy().apply(moves) == Cube.solved(p.size))
            assertTrue(p.explain.isNotBlank() && moves.single().plain.words.isNotBlank())
        }
    }

    @Test fun guideCoversFacesPrimesDoublesSlicesRotationsAndBigCubes() {
        val three = MoveGuide.pages.filter { it.size == 3 }.map { it.moves.single() }
        assertTrue(Face.entries.all { f -> three.any { it.face == f && it.depth == 1 } })
        assertTrue(three.any { it.quarterTurns == 3 })
        assertTrue(three.any { it.quarterTurns == 2 })
        assertTrue(three.any { it.sliceOnly })
        assertTrue(three.any { it.isRotation })
        assertTrue(three.any { it.depth == 2 && !it.sliceOnly })
        val four = MoveGuide.pages.filter { it.size == 4 }.map { it.moves.single() }
        assertTrue(four.any { it.depth == 2 && !it.sliceOnly })
        assertTrue(four.any { it.sliceOnly })
    }

    @Test fun smallRMeansWideOnThreeButInnerSliceOnFour() {
        val r3 = MoveGuide.pages.first { it.symbol == "r" && it.size == 3 }.moves.single()
        val r4 = MoveGuide.pages.first { it.symbol == "r" && it.size == 4 }.moves.single()
        assertFalse(r3.sliceOnly)
        assertTrue(r4.sliceOnly)
    }

    @Test fun everyMethodSampleEndsSolved() {
        for (m in Guide.twoByTwo + Guide.threeByThree + Guide.fourByFour) {
            val s = m.sample ?: continue
            val start = s.start()
            assertFalse("${m.name}: sample starts solved", start.isSolved())
            assertTrue("${m.name}: sample doesn't solve", start.copy().apply(s.moves).isSolved())
        }
    }

    @Test fun mostMethodsHaveASample() {
        val all = Guide.twoByTwo + Guide.threeByThree + Guide.fourByFour
        assertTrue(all.count { it.sample != null } >= 10)
        assertTrue(Guide.threeByThree.first { it.name == "Full CFOP" }.sample!!.label.contains("T-perm"))
    }

    @Test fun everyCfopStageHasASampleThatSolves() {
        for (full in listOf(false, true)) for (stage in "CFOP") {
            val s = Guide.cfopStageSample(stage, full)
            assertTrue("$stage $full", s.start().copy().apply(s.moves).isSolved())
        }
    }
}
