package com.cuberamble.app.view

import com.cuberamble.app.LessonData

/** A lesson to pick up again, at the move where the person stopped. */
data class Resume(val lesson: LessonData, val step: Int)

/**
 * When Home offers "Continue learning": only for a lesson the person started and left part-way.
 * A fresh install, or a lesson that was finished or never moved past its first move, offers nothing.
 */
object LearningRules {
    fun resume(inProgress: String?, step: Int, done: Set<String>, lessons: List<LessonData>): Resume? {
        val lesson = lessons.firstOrNull { it.id == inProgress } ?: return null
        if (lesson.id in done) return null
        val total = lesson.moves.size
        if (step <= 0 || step >= total) return null
        return Resume(lesson, step)
    }

    /** What to remember after the person reaches [step] of [lesson]: its id while part-way, otherwise nothing. */
    fun remember(lesson: LessonData, step: Int): String? = if (step in 1 until lesson.moves.size) lesson.id else null
}
