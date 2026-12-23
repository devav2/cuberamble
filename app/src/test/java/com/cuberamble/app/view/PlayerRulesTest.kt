package com.cuberamble.app.view

import com.cuberamble.app.Pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerRulesTest {
    @Test fun pausesAfterEachMoveWhenAsked() {
        assertEquals(AfterTurn.WAIT_FOR_YOU, PlayerRules.afterTurn(step = 3, total = 8, waitForMe = true))
        assertEquals(AfterTurn.CONTINUE, PlayerRules.afterTurn(step = 3, total = 8, waitForMe = false))
    }

    @Test fun stopsAtTheEndEvenWhenPausing() {
        assertEquals(AfterTurn.FINISHED, PlayerRules.afterTurn(step = 8, total = 8, waitForMe = true))
        assertEquals(AfterTurn.FINISHED, PlayerRules.afterTurn(step = 8, total = 8, waitForMe = false))
    }

    @Test fun jumpsStayInsideTheSolution() {
        assertEquals(0, PlayerRules.jump(-1, 8))
        assertEquals(8, PlayerRules.jump(20, 8))
        assertEquals(4, PlayerRules.jump(4, 8))
    }

    @Test fun counterShowsTheMoveOrSolved() {
        assertEquals("1 / 8", PlayerRules.counter(0, 8))
        assertEquals("8 / 8", PlayerRules.counter(7, 8))
        assertEquals("SOLVED", PlayerRules.counter(8, 8))
    }

    @Test fun hintFollowsWhatIsHappening() {
        val hold = "Hold white on top"
        assertEquals(hold, PlayerRules.hint(0, 8, waiting = false, playing = false, turning = false, holdInstruction = hold))
        assertEquals("Follow the arrows", PlayerRules.hint(2, 8, waiting = false, playing = true, turning = false, holdInstruction = hold))
        assertEquals("Watch it turn", PlayerRules.hint(2, 8, waiting = false, playing = true, turning = true, holdInstruction = hold))
        assertTrue(PlayerRules.hint(2, 8, waiting = true, playing = false, turning = false, holdInstruction = hold).startsWith("Your turn"))
        assertEquals("8 moves", PlayerRules.hint(8, 8, waiting = false, playing = false, turning = false, holdInstruction = hold))
    }

    @Test fun slowIsSlowerThanNormalIsSlowerThanFast() {
        assertTrue(Pace.SLOW.turnMs > Pace.NORMAL.turnMs && Pace.NORMAL.turnMs > Pace.FAST.turnMs)
        assertTrue(Pace.SLOW.lookMs > Pace.NORMAL.lookMs && Pace.NORMAL.lookMs > Pace.FAST.lookMs)
        assertEquals(listOf("Slow", "Normal", "Fast"), Pace.entries.map { it.label })
    }
}
