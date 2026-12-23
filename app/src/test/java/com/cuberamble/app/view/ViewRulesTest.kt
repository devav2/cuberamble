package com.cuberamble.app.view

import com.cuberamble.engine.Face
import com.cuberamble.engine.Move
import com.cuberamble.engine.parseAlgorithm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewRulesTest {
    @Test fun viewStaysSteadyExceptForHiddenSides() {
        for (f in listOf(Face.U, Face.R, Face.F)) {
            assertEquals(f.name, ViewRules.HOME_YAW, ViewRules.yawFor(Move(f, 1)), 0f)
            assertEquals(f.name, ViewRules.HOME_PITCH, ViewRules.pitchFor(Move(f, 1)), 0f)
        }
        assertTrue(ViewRules.yawFor(Move(Face.L, 1)) < 0f)
        assertTrue(ViewRules.yawFor(Move(Face.B, 1)) > 90f)
        assertTrue(ViewRules.pitchFor(Move(Face.D, 1)) < 0f)
        assertEquals(ViewRules.HOME_YAW, ViewRules.yawFor(null), 0f)
    }

    @Test fun outerTurnMovesOnlyItsLayer() {
        val r = Move(Face.R, 1)
        assertTrue(ViewRules.inLayer(r, intArrayOf(2, 0, 0), 3))
        assertFalse(ViewRules.inLayer(r, intArrayOf(0, 0, 0), 3))
        assertFalse(ViewRules.inLayer(r, intArrayOf(-2, 2, 2), 3))
    }

    @Test fun sliceMovesOnlyTheMiddle() {
        val m = parseAlgorithm("M").single()
        assertTrue(ViewRules.inLayer(m, intArrayOf(0, 2, 2), 3))
        assertFalse(ViewRules.inLayer(m, intArrayOf(-2, 2, 2), 3))
        assertFalse(ViewRules.inLayer(m, intArrayOf(2, 2, 2), 3))
    }

    @Test fun rotationMovesEverything() {
        val x = parseAlgorithm("x").single()
        for (a in listOf(-2, 0, 2)) assertTrue(ViewRules.inLayer(x, intArrayOf(a, 2, -2), 3))
    }

    @Test fun arrowsSitOnTheLayersThatMove() {
        assertEquals(2f, ViewRules.arrowLayer(Move(Face.R, 1), 3), 0f)
        assertEquals(0f, ViewRules.arrowLayer(parseAlgorithm("M").single(), 3), 0f)
        assertEquals(1f, ViewRules.arrowLayer(parseAlgorithm("r").single(), 3), 0f)
        assertEquals(0f, ViewRules.arrowLayer(parseAlgorithm("y").single(), 3), 0f)
        assertEquals(3f, ViewRules.arrowLayer(Move(Face.U, 1), 4), 0f)
    }

    @Test fun shaderBandCoversTheTurningLayers() {
        val (lo, hi) = ViewRules.layerRange(Move(Face.R, 1), 3)
        assertTrue(2f in lo..hi)
        assertFalse(0f in lo..hi)
        val (slo, shi) = ViewRules.layerRange(parseAlgorithm("M").single(), 3)
        assertTrue(0f in slo..shi)
        assertFalse(2f in slo..shi)
    }

    @Test fun otherLayersDimOnlyALittle() {
        assertEquals(1f, ViewRules.brightness(inTurningLayer = true, anyHighlight = true), 0f)
        assertEquals(1f, ViewRules.brightness(inTurningLayer = false, anyHighlight = false), 0f)
        assertTrue(ViewRules.brightness(inTurningLayer = false, anyHighlight = true) >= 0.8f)
    }

    @Test fun arrowScaleSnapsToSteps() {
        assertEquals(1.15f, ArrowScale.DEFAULT, 0f)
        assertEquals(0.85f, ArrowScale.snap(0.1f), 1e-6f)
        assertEquals(1.55f, ArrowScale.snap(9f), 1e-6f)
        assertEquals(1.25f, ArrowScale.snap(1.26f), 1e-6f)
        assertEquals(ArrowScale.DEFAULT, ArrowScale.snap(Float.NaN), 0f)
        assertEquals(13, ArrowScale.steps)
        assertEquals("1.15×", ArrowScale.label(1.15f))
    }
}
