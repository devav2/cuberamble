package com.cuberamble.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TimerRulesTest {
    private fun s(ms: Long, p: Penalty = Penalty.NONE) = Solve(ms, p, "", 0)

    @Test fun penaltiesChangeTheResult() {
        assertEquals(12_000L, s(12_000).result)
        assertEquals(14_000L, s(12_000, Penalty.PLUS_TWO).result)
        assertNull(s(12_000, Penalty.DNF).result)
    }

    @Test fun inspectionOverFifteenSecondsCostsTwoAndOverSeventeenIsDnf() {
        assertEquals(Penalty.NONE, TimeStats.inspectionPenalty(15_000))
        assertEquals(Penalty.PLUS_TWO, TimeStats.inspectionPenalty(15_001))
        assertEquals(Penalty.PLUS_TWO, TimeStats.inspectionPenalty(17_000))
        assertEquals(Penalty.DNF, TimeStats.inspectionPenalty(17_001))
    }

    @Test fun averageOfFiveDropsBestAndWorst() {
        val five = listOf(10_000L, 12_000L, 11_000L, 30_000L, 9_000L).map { s(it) }
        assertEquals(11_000L, TimeStats.average(five, 5))
    }

    @Test fun oneDnfIsDroppedAsTheWorstButTwoMakeADnf() {
        val one = listOf(s(10_000), s(12_000), s(11_000), s(0, Penalty.DNF), s(9_000))
        assertEquals(11_000L, TimeStats.average(one, 5))
        val two = listOf(s(10_000), s(0, Penalty.DNF), s(11_000), s(0, Penalty.DNF), s(9_000))
        assertEquals(Long.MAX_VALUE, TimeStats.average(two, 5))
        assertEquals("DNF", TimeStats.format(TimeStats.average(two, 5)))
    }

    @Test fun tooFewSolvesHaveNoAverage() {
        assertNull(TimeStats.average(listOf(s(1), s(2), s(3), s(4)), 5))
    }

    @Test fun averageOfTwelveTrimsOneEachEnd() {
        val twelve = (1..12).map { s(it * 1_000L) }
        assertEquals((2..11).sum() * 1_000L / 10, TimeStats.average(twelve, 12))
    }

    @Test fun bestAverageMeanAndBest() {
        val list = listOf(20_000L, 10_000L, 11_000L, 12_000L, 13_000L, 9_000L).map { s(it) }
        assertEquals(9_000L, TimeStats.best(list))
        assertEquals(12_500L, TimeStats.mean(list))
        assertEquals(11_000L, TimeStats.bestAverage(list, 5))
    }

    @Test fun timesFormatLikeATimer() {
        assertEquals("9.05", TimeStats.format(9_050))
        assertEquals("1:05.20", TimeStats.format(65_200))
        assertEquals("–", TimeStats.format(null))
    }

    @Test fun fourByFourScramblesAreFortyTurnsWithNoWastedMoves() {
        val rnd = Random(11)
        repeat(20) {
            val m = Scrambler.scramble(4, rnd)
            assertEquals(40, m.size)
            assertTrue(m.zipWithNext().none { (a, b) -> a.face == b.face })
            assertTrue(m.all { it.quarterTurns in 1..3 })
        }
    }
}
