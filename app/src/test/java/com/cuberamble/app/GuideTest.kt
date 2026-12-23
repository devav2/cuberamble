package com.cuberamble.app

import com.cuberamble.engine.AlgSet
import com.cuberamble.engine.Algorithms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GuideTest {
    @Test fun everySizeRunsBeginnerToPro() {
        for (n in listOf(2, 3, 4)) {
            val levels = Guide.forSize(n).map { it.level }.toSet()
            assertEquals("size $n", Level.entries.toSet(), levels)
            assertTrue(Guide.intro(n).isNotBlank())
        }
    }

    @Test fun cfopProgressCountsLearnedCases() {
        val four = Guide.threeByThree.first { it.name == "4-look CFOP" }
        val full = Guide.threeByThree.first { it.name == "Full CFOP" }
        assertEquals(0 to 16, Guide.progress(four, emptySet()))
        assertEquals(0 to 78, Guide.progress(full, emptySet()))
        assertEquals(2 to 16, Guide.progress(four, setOf("PLLT", "OLL27", "nonsense")))
        assertNull(Guide.progress(Guide.threeByThree.first { it.name == "Roux" }, emptySet()))
    }

    @Test fun everyTrackedIdExists() {
        for (m in Guide.threeByThree) for (id in m.ids) assertTrue(id, Algorithms.byId(id) != null)
    }

    @Test fun drillRunsTwelveRoundsAndNeverRepeatsBackToBack() {
        val pool = Algorithms.pll.take(4)
        val d = DrillSession(pool, rounds = 12, random = Random(7))
        var last: String? = null
        while (!d.finished) {
            assertNotEquals(last, d.current.id)
            last = d.current.id
            d.record(1000, 2000)
        }
        assertEquals(12, d.results.size)
        assertEquals(1000, d.averageRecogniseMs())
        assertEquals(2000, d.averageExecuteMs())
    }

    @Test fun drillFindsTheSlowestCase() {
        val pool = Algorithms.pll.filter { it.twoLook }
        val d = DrillSession(pool, rounds = 6, random = Random(1))
        val slow = d.current
        d.record(5000, 5000)
        while (!d.finished) d.record(100, 100)
        assertEquals(slow.id, d.slowest()!!.id)
    }

    @Test fun drillShowsTheCaseWithTheTopTurned() {
        val d = DrillSession(listOf(Algorithms.byId("PLLT")!!), random = Random(3))
        val shown = d.shown()
        assertTrue(Algorithms.firstTwoLayersSolved(shown))
        assertTrue(Algorithms.topIsOneColour(shown))
    }

    @Test fun drillPoolUsesLearnedCasesOrTheTwoLookOnes() {
        val pll = Algorithms.set(AlgSet.PLL)
        assertEquals(listOf("PLLT"), DrillSession.poolFor(pll, setOf("PLLT")).map { it.id })
        assertEquals(6, DrillSession.poolFor(pll, emptySet()).size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyDrillIsRejected() {
        DrillSession(emptyList())
    }

    @Test fun secondsReadLikeATimer() {
        assertEquals("1.40 s", formatSeconds(1400))
        assertEquals("12.05 s", formatSeconds(12050))
    }
}
