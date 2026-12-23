package com.cuberamble.app.view

import com.cuberamble.engine.Cube
import com.cuberamble.engine.Journeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniCubeTest {
    @Test fun showsTopFrontAndRight() {
        for (n in 2..4) {
            val s = MiniCube.stickers(Cube.solved(n), emptySet(), emptySet())
            assertEquals(3 * n * n, s.size)
            assertTrue(s.all { st -> st.corners.size == 4 && st.corners.all { (x, y) -> x in 0f..1f && y in 0f..1f } })
        }
    }

    @Test fun pieceIsBrightAndHomeIsOutlined() {
        val s = MiniCube.stickers(Cube.solved(3), piece = setOf(8), home = setOf(20, 8))
        assertEquals(MiniRole.PIECE, s.first { it.index == 8 }.role)
        assertEquals(MiniRole.HOME, s.first { it.index == 20 }.role)
        assertEquals(MiniRole.OTHER, s.first { it.index == 0 }.role)
    }

    @Test fun topIsAboveFrontAndRightIsRightOfFront() {
        val s = MiniCube.stickers(Cube.solved(3), emptySet(), emptySet())
        fun centre(i: Int) = s.first { it.index == i }.corners.let { c -> c.sumOf { it.first.toDouble() } / 4 to c.sumOf { it.second.toDouble() } / 4 }
        assertTrue(centre(4).second < centre(22).second)   // U centre above F centre
        assertTrue(centre(13).first > centre(22).first)    // R centre right of F centre
    }

    @Test fun everyJourneyShowsItsPieceOrItsHome() {
        for (j in Journeys.all) {
            val t = j.trip()
            val s = MiniCube.stickers(t.cubeAt(0), t.at(0).flatMap { it.toList() }.toSet(), t.home.flatMap { it.toList() }.toSet())
            assertTrue(j.title, s.any { it.role != MiniRole.OTHER })
        }
    }
}
