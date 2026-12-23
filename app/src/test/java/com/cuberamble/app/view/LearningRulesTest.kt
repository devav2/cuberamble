package com.cuberamble.app.view

import com.cuberamble.app.Lessons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LearningRulesTest {
    private val lesson = Lessons.all.first { it.id == "3-middle" }

    @Test fun freshInstallOffersNothing() {
        assertNull(LearningRules.resume(null, 0, emptySet(), Lessons.all))
    }

    @Test fun lessonLeftPartWayIsOffered() {
        assertEquals(Resume(lesson, 3), LearningRules.resume("3-middle", 3, emptySet(), Lessons.all))
    }

    @Test fun finishedOrUnstartedLessonsAreNotOffered() {
        assertNull(LearningRules.resume("3-middle", 3, setOf("3-middle"), Lessons.all))
        assertNull(LearningRules.resume("3-middle", 0, emptySet(), Lessons.all))
        assertNull(LearningRules.resume("3-middle", lesson.moves.size, emptySet(), Lessons.all))
        assertNull(LearningRules.resume("no-such-lesson", 2, emptySet(), Lessons.all))
    }

    @Test fun onlyPartWayProgressIsRemembered() {
        assertNull(LearningRules.remember(lesson, 0))
        assertEquals("3-middle", LearningRules.remember(lesson, 1))
        assertNull(LearningRules.remember(lesson, lesson.moves.size))
    }
}
