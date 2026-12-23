package com.cuberamble.app.view

import com.cuberamble.engine.Face
import com.cuberamble.engine.Move
import kotlin.math.roundToInt

/**
 * Rules for how the 3D cube is viewed and drawn, free of Android so they can be unit tested.
 * Cube coordinates step by 2: piece centres on a 3×3 sit at -2, 0 and 2.
 */
object ViewRules {
    /** The resting view: looking at the front-right with the top in view. */
    const val HOME_YAW = 38f
    const val HOME_PITCH = 28f

    fun outward(face: Face): FloatArray = when (face) {
        Face.R -> floatArrayOf(1f, 0f, 0f); Face.L -> floatArrayOf(-1f, 0f, 0f)
        Face.U -> floatArrayOf(0f, 1f, 0f); Face.D -> floatArrayOf(0f, -1f, 0f)
        Face.F -> floatArrayOf(0f, 0f, 1f); Face.B -> floatArrayOf(0f, 0f, -1f)
    }

    /** Whether a piece centred at [p] turns with [move] on an [n]×[n] cube. */
    fun inLayer(move: Move, p: IntArray, n: Int): Boolean {
        val a = outward(move.face)
        val coord = (p[0] * a[0] + p[1] * a[1] + p[2] * a[2]).toInt()
        val layer = (n - 1 - coord) / 2 + 1
        return if (move.sliceOnly) layer == move.depth else layer <= move.depth
    }

    /** Where along the turn axis to draw the turn arrows: the middle of the layers that move. */
    fun arrowLayer(move: Move, n: Int): Float {
        val outer = (n - 1).toFloat()
        val inner = (outer - 2f * (move.depth - 1)).coerceAtLeast(-outer)
        return if (move.sliceOnly) inner else (inner + outer) / 2f
    }

    /** The band of piece centres along the turn axis that rotate, for the shader. */
    fun layerRange(move: Move, n: Int): Pair<Float, Float> {
        val outer = (n - 1).toFloat()
        val inner = outer - 2f * (move.depth - 1)
        return if (move.sliceOnly) (inner - 0.5f) to (inner + 0.5f) else (inner - 0.5f) to (outer + 0.5f)
    }

    /**
     * The view swings round only for sides you can't see from the resting view: left, back and
     * bottom. Every other turn keeps the view steady.
     */
    fun yawFor(move: Move?): Float = when (move?.face) { Face.L -> -38f; Face.B -> 130f; else -> HOME_YAW }
    fun pitchFor(move: Move?): Float = if (move?.face == Face.D) -28f else HOME_PITCH

    /** Brightness of a sticker: the turning layer stays full, the rest dims a little so colours still show. */
    fun brightness(inTurningLayer: Boolean, anyHighlight: Boolean): Float = when {
        !anyHighlight || inTurningLayer -> 1f
        else -> 0.85f
    }
}

/** The turn-arrow size setting: 0.85× to 1.55× in steps of 0.05, starting at 1.15×. */
object ArrowScale {
    const val MIN = 0.85f
    const val MAX = 1.55f
    const val DEFAULT = 1.15f
    const val STEP = 0.05f
    /** Number of stops between the ends, for the slider. */
    val steps: Int get() = ((MAX - MIN) / STEP).roundToInt() - 1

    /** Clamps to the range and rounds to the nearest step. Anything that isn't a number becomes the default. */
    fun snap(v: Float): Float {
        if (v.isNaN()) return DEFAULT
        val clamped = v.coerceIn(MIN, MAX)
        return (clamped * 20f).roundToInt() / 20f
    }

    fun label(v: Float): String = "%d.%02d×".format((snap(v) * 100).roundToInt() / 100, (snap(v) * 100).roundToInt() % 100)
}

/** What happens after a turn finishes in the solution player. */
enum class AfterTurn { CONTINUE, WAIT_FOR_YOU, FINISHED }

/** The solution player's rules, kept out of the screen so they can be tested. */
object PlayerRules {
    fun afterTurn(step: Int, total: Int, waitForMe: Boolean): AfterTurn = when {
        step >= total -> AfterTurn.FINISHED
        waitForMe -> AfterTurn.WAIT_FOR_YOU
        else -> AfterTurn.CONTINUE
    }

    /** Jumping to a move keeps within the solution: 0 is the start, [total] is solved. */
    fun jump(to: Int, total: Int): Int = to.coerceIn(0, total)

    /** "3 / 8", or "SOLVED" at the end. */
    fun counter(step: Int, total: Int): String = if (step >= total) "SOLVED" else "${step + 1} / $total"

    /** The line under the instruction. */
    fun hint(step: Int, total: Int, waiting: Boolean, playing: Boolean, turning: Boolean, holdInstruction: String): String = when {
        step >= total -> "$total moves"
        waiting -> "Your turn. Tap › when your cube matches."
        step == 0 && !playing && !turning -> holdInstruction
        turning -> "Watch it turn"
        else -> "Follow the arrows"
    }
}
