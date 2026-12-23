package com.cuberamble.app.view

import com.cuberamble.app.Guide
import com.cuberamble.app.Lessons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** App fixes from the v2.5 review that can be tested without a device. */
class ScanRulesTest {
    /** Skipping a side and scanning the rest comes back round to the skipped one instead of finishing. */
    @Test
    fun skippedSideIsScannedBeforeFinishing() {
        // Side 0 skipped; 1..4 read; side 5 now being read.
        assertEquals(0, ScanRules.next(5, setOf(1, 2, 3, 4, 5)))
        assertEquals(6, ScanRules.next(0, setOf(0, 1, 2, 3, 4, 5)))
        assertEquals(2, ScanRules.next(0, setOf(0, 1)))
        assertFalse(ScanRules.complete(setOf(1, 2, 3, 4, 5)))
        assertTrue(ScanRules.complete((0..5).toSet()))
    }

    /** "Finish" shows only when no other side is left, even when re-scanning a side with five read. */
    @Test
    fun finishOnlyWhenNothingElseIsLeft() {
        assertTrue(ScanRules.isLast(5, setOf(0, 1, 2, 3, 4)))
        // Re-scanning side 2 while side 5 is still unread: not the last.
        assertFalse(ScanRules.isLast(2, setOf(0, 1, 2, 3, 4)))
        assertFalse(ScanRules.isLast(0, emptySet()))
    }

    /** A reset waiting for its second tap says how long is left, so the screen can turn it back. */
    @Test
    fun armedResetCountsDown() {
        val gate = ConfirmGate(4000)
        assertEquals(0L, gate.msLeft(0))
        assertFalse(gate.tap("a", 1000))
        assertEquals(3000L, gate.msLeft(2000))
        assertEquals(0L, gate.msLeft(9000))
        assertFalse(gate.isArmed("a", 9000))
    }

    /** Beginner methods are done only once every lesson for their size is, not on a fresh install. */
    @Test
    fun beginnerMethodsNeedTheirLessons() {
        val lbl = Guide.threeByThree.first()
        assertFalse(Guide.isDone(lbl, emptySet(), emptySet()))
        val all = Lessons.forSize(3).map { it.id }.toSet()
        assertFalse(Guide.isDone(lbl, emptySet(), all - all.first()))
        assertTrue(Guide.isDone(lbl, emptySet(), all))
        // Every method the Learn tab teaches names a size with lessons.
        for (m in Guide.twoByTwo + Guide.threeByThree + Guide.fourByFour) {
            m.lessonSize?.let { assertTrue(m.name, Lessons.forSize(it).isNotEmpty()) }
        }
    }
}
