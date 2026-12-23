package com.cuberamble.app.view

import com.cuberamble.app.Pace
import com.cuberamble.engine.DemoView
import kotlin.math.roundToInt

/** Camera angles for the layer demo's view buttons, in the 3D view's yaw and pitch (degrees). */
object DemoCamera {
    fun yaw(view: DemoView): Float = when (view) {
        DemoView.ISO -> ViewRules.HOME_YAW
        DemoView.WHITE -> ViewRules.HOME_YAW
        DemoView.YELLOW -> 0f
        DemoView.FRONT -> 0f
    }

    fun pitch(view: DemoView): Float = when (view) {
        DemoView.ISO -> ViewRules.HOME_PITCH
        DemoView.WHITE -> -58f
        DemoView.YELLOW -> 66f
        DemoView.FRONT -> 6f
    }
}

/**
 * The demo's speed slider, 0.5× to 2.5× in quarter steps. A quarter turn takes 380 ms at 1×, a half
 * turn 520 ms, with a 240 ms rest between moves; none goes below 130 ms (100 ms for the rest).
 */
object DemoSpeed {
    const val MIN = 0.5f
    const val MAX = 2.5f
    const val STEP = 0.25f
    val steps: Int get() = ((MAX - MIN) / STEP).roundToInt() - 1

    fun snap(v: Float): Float = (MIN + ((v.coerceIn(MIN, MAX) - MIN) / STEP).roundToInt() * STEP)
    fun label(v: Float): String = "%.1f×".format(java.util.Locale.US, snap(v))
    fun turnMs(speed: Float, half: Boolean): Int = maxOf(130, ((if (half) 520 else 380) / snap(speed)).roundToInt())
    fun restMs(speed: Float): Long = maxOf(100L, (240 / snap(speed)).roundToInt().toLong())

    /** Where the slider starts before the person moves it: slow for beginners, as the player does. */
    fun forPace(pace: Pace): Float = when (pace) { Pace.SLOW -> 0.5f; Pace.NORMAL -> 1f; Pace.FAST -> 1.5f }
}

/** How the status pill over the cube looks. */
enum class DemoTone { READY, PLAYING, DONE, SOLVED }

data class DemoStatus(val text: String, val tone: DemoTone)

/** The words and states around the demo's player, kept apart from the screen so they can be tested. */
object DemoRules {
    fun status(n: Int, number: Int, shortTitle: String, played: Int, total: Int, playing: Boolean, lastStep: Boolean): DemoStatus = when {
        played >= total && lastStep -> DemoStatus("$n×$n cube solved!", DemoTone.SOLVED)
        played >= total -> DemoStatus("Step $number done · $shortTitle", DemoTone.DONE)
        playing -> DemoStatus("$n×$n · Step $number (${played + 1}/$total)", DemoTone.PLAYING)
        else -> DemoStatus("$n×$n · Step $number: $shortTitle", DemoTone.READY)
    }

    fun playLabel(playing: Boolean, played: Int, total: Int): String = when {
        playing -> "Pause"
        total > 0 && played >= total -> "Replay"
        else -> "Play demo"
    }

    /** The line under the move chips: what the next move does, or what to do now. */
    fun nextLine(n: Int, number: Int, nextNotation: String?, nextWords: String?, lastStep: Boolean): String = when {
        nextNotation != null -> "Next move ($nextNotation): $nextWords"
        lastStep -> "The $n×$n cube is completely solved!"
        else -> "Step $number complete. Tap Next for the next layer."
    }

    fun counter(played: Int, total: Int): String = "$played / $total moves"

    fun casesLabel(count: Int): String = if (count > 1) "$count cases" else "demo"

    fun canStepBack(played: Int): Boolean = played > 0
    fun canStepForward(played: Int, total: Int): Boolean = played < total

    /** Notation key lines: symbol and meaning. */
    fun notationKey(n: Int): List<Pair<String, String>> = if (n == 4) listOf(
        "R L U D F B" to "Outer layer, clockwise",
        "Rw Lw Uw" to "Two layers together",
        "r l u d" to "Inner slice only",
        "'  2" to "' anticlockwise · 2 half turn",
    ) else listOf(
        "R" to "Right clockwise", "L" to "Left clockwise", "U" to "Top clockwise",
        "D" to "Bottom clockwise", "F" to "Front clockwise", "B" to "Back clockwise",
        "'  2" to "' anticlockwise · 2 half turn",
    )
}
