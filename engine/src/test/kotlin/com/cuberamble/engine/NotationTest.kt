package com.cuberamble.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotationTest {
    @Test fun notationRoundTrips() {
        val text = "R U' F2 Rw r2 B' L D2"
        assertEquals(text, parseMoves(text).notation())
    }

    @Test fun lowerCaseIsAnInnerSliceInCubeNotation() {
        val r = parseMoves("r").single()
        assertTrue(r.sliceOnly)
        assertEquals(2, r.depth)
        val rw = parseMoves("Rw").single()
        assertFalse(rw.sliceOnly)
        assertEquals(2, rw.depth)
    }

    @Test fun movesUndoWithTheirInverse() {
        val three = parseMoves("R U2 F' L D B2")
        assertTrue(Cube.solved(3).apply(three).apply(three.inverted()).isSolved())
        val four = parseMoves("Rw U2 f' L r2 D")
        assertTrue(Cube.solved(4).apply(four).apply(four.inverted()).isSolved())
    }

    @Test fun simplifyHandlesEveryCase() {
        assertEquals("U2", simplify(parseMoves("U U")).notation())
        assertEquals("", simplify(parseMoves("R R'")).notation())
        assertEquals("U'", simplify(parseMoves("U2 U")).notation())
        assertEquals("R Rw", simplify(parseMoves("R Rw")).notation())
    }

    @Test(expected = IllegalStateException::class)
    fun badSuffixIsRejected() {
        parseMoves("R3")
    }

    @Test fun rotationsAreWrittenAsXYZ() {
        assertEquals("x y' z2", parseAlgorithm("x y' z2").notation())
    }

    @Test fun rotationsUseWholeCubeWords() {
        assertTrue(parseAlgorithm("x").single().plain.words.contains("whole cube"))
        assertTrue(parseAlgorithm("y'").single().plain.words.contains("whole cube"))
        assertFalse(parseAlgorithm("r").single().plain.words.contains("whole cube"))
    }

    @Test fun emptyTextIsNoMoves() {
        assertTrue(parseMoves("  ").isEmpty())
        assertTrue(parseAlgorithm("").isEmpty())
    }
}
