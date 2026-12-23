package com.cuberamble.app.view

import com.cuberamble.app.Pace
import com.cuberamble.engine.DemoView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoRulesTest {
    /** The pill over the cube: ready, playing with a count, step done, and solved on the last step. */
    @Test
    fun statusPillFollowsThePlayer() {
        assertEquals(DemoStatus("3×3 · Step 1: White cross", DemoTone.READY), DemoRules.status(3, 1, "White cross", 0, 6, false, false))
        assertEquals(DemoStatus("3×3 · Step 1 (3/6)", DemoTone.PLAYING), DemoRules.status(3, 1, "White cross", 2, 6, true, false))
        assertEquals(DemoStatus("Step 1 done · White cross", DemoTone.DONE), DemoRules.status(3, 1, "White cross", 6, 6, false, false))
        assertEquals(DemoTone.SOLVED, DemoRules.status(4, 7, "Finish", 8, 8, false, true).tone)
        assertEquals("4×4 cube solved!", DemoRules.status(4, 7, "Finish", 8, 8, false, true).text)
    }

    /** Play, Pause and Replay; the line under the chips; the move counter; back and forward limits. */
    @Test
    fun buttonsAndLinesMatchThePosition() {
        assertEquals("Play demo", DemoRules.playLabel(false, 0, 6))
        assertEquals("Pause", DemoRules.playLabel(true, 3, 6))
        assertEquals("Replay", DemoRules.playLabel(false, 6, 6))
        assertEquals("Next move (R): Turn the right side up", DemoRules.nextLine(3, 2, "R", "Turn the right side up", false))
        assertEquals("Step 2 complete. Tap Next for the next layer.", DemoRules.nextLine(3, 2, null, null, false))
        assertEquals("The 2×2 cube is completely solved!", DemoRules.nextLine(2, 3, null, null, true))
        assertEquals("0 / 6 moves", DemoRules.counter(0, 6))
        assertFalse(DemoRules.canStepBack(0))
        assertTrue(DemoRules.canStepBack(1))
        assertTrue(DemoRules.canStepForward(5, 6))
        assertFalse(DemoRules.canStepForward(6, 6))
        assertEquals("2 cases", DemoRules.casesLabel(2))
        assertEquals("demo", DemoRules.casesLabel(1))
        assertTrue(DemoRules.notationKey(4).any { it.first.contains("Rw") })
        assertEquals(7, DemoRules.notationKey(3).size)
    }

    /** Speed runs 0.5× to 2.5× in quarter steps; turns follow it with a floor; it starts from the pace. */
    @Test
    fun speedSliderScalesTurns() {
        assertEquals(7, DemoSpeed.steps)
        assertEquals(1.25f, DemoSpeed.snap(1.3f), 0f)
        assertEquals(0.5f, DemoSpeed.snap(0.1f), 0f)
        assertEquals(2.5f, DemoSpeed.snap(9f), 0f)
        assertEquals("1.0×", DemoSpeed.label(1f))
        assertEquals(380, DemoSpeed.turnMs(1f, half = false))
        assertEquals(520, DemoSpeed.turnMs(1f, half = true))
        assertEquals(760, DemoSpeed.turnMs(0.5f, half = false))
        assertEquals(152, DemoSpeed.turnMs(2.5f, half = false))
        assertEquals(240L, DemoSpeed.restMs(1f))
        assertEquals(0.5f, DemoSpeed.forPace(Pace.SLOW), 0f)
        assertEquals(1f, DemoSpeed.forPace(Pace.NORMAL), 0f)
    }

    /** The view buttons: 3D is the home view, white looks from below, yellow from above. */
    @Test
    fun cameraButtonsPointWhereTheySay() {
        assertEquals(ViewRules.HOME_PITCH, DemoCamera.pitch(DemoView.ISO), 0f)
        assertEquals(ViewRules.HOME_YAW, DemoCamera.yaw(DemoView.ISO), 0f)
        assertTrue(DemoCamera.pitch(DemoView.WHITE) < 0f)
        assertTrue(DemoCamera.pitch(DemoView.YELLOW) > ViewRules.HOME_PITCH)
        assertEquals(0f, DemoCamera.yaw(DemoView.FRONT), 0f)
        assertTrue(DemoView.entries.all { DemoCamera.pitch(it) in -85f..85f })
    }

    /** The sounds are made in code: a short click under 50 ms and a chime, both loud enough and never clipped. */
    @Test
    fun soundsAreShortAndUnclipped() {
        val click = TurnSynth.click()
        val chime = TurnSynth.chime()
        assertTrue(click.size in (TurnSynth.RATE * 0.04).toInt()..(TurnSynth.RATE * 0.05).toInt())
        assertTrue(chime.size > TurnSynth.RATE * 0.6 && chime.size < TurnSynth.RATE)
        for (pcm in listOf(click, chime)) {
            val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue(peak in 10_000..32_767)
            assertEquals(0, pcm.last().toInt())
        }
        // The click dies away: its last quarter is far quieter than its first.
        val q = click.size / 4
        val head = click.take(q).maxOf { kotlin.math.abs(it.toInt()) }
        val tail = click.takeLast(q).maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue(tail * 4 < head)
    }
}
