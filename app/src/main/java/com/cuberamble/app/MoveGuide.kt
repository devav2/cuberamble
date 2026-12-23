package com.cuberamble.app

import com.cuberamble.engine.Cube
import com.cuberamble.engine.Move
import com.cuberamble.engine.parseAlgorithm
import com.cuberamble.engine.parseMoves

/** One page of the "How to read moves" guided lesson: a symbol, shown turning on its own 3D cube. */
data class MoveSample(val symbol: String, val title: String, val explain: String, val size: Int = 3) {
    /** 3×3 pages use speedcubing notation (r is wide, M is the middle); 4×4 pages use 4×4 notation (r is the inner slice). */
    val moves: List<Move> get() = if (size == 4) parseMoves(symbol) else parseAlgorithm(symbol)
    fun start(): Cube = Cube.solved(size)
}

/** The moves explained one at a time, from single faces to slices, rotations and big-cube turns. */
object MoveGuide {
    val pages: List<MoveSample> = listOf(
        MoveSample("R", "Right face, clockwise", "A letter alone means a quarter turn clockwise, as if you were looking straight at that face. R lifts the right side up and away from you."),
        MoveSample("R'", "Right face, anticlockwise", "A dash (said \"prime\") means the other way. R′ brings the right side down towards you."),
        MoveSample("R2", "Right face, twice", "A 2 means a half turn. Either direction gives the same result."),
        MoveSample("L", "Left face", "Clockwise as seen from the left, so L brings the left side down towards you: the opposite way to R."),
        MoveSample("U", "Up, the top layer", "U turns the top layer clockwise from above, so the front stickers move to the left."),
        MoveSample("U'", "Top layer, anticlockwise", "U′ turns the top the other way: front stickers move to the right."),
        MoveSample("D", "Down, the bottom layer", "Clockwise as seen from below, so the front stickers move to the right."),
        MoveSample("F", "Front face", "F turns the face looking at you clockwise, like a steering wheel to the right."),
        MoveSample("B", "Back face", "Clockwise as seen from behind, so from the front it looks anticlockwise."),
        MoveSample("M", "Middle slice", "M turns the layer between L and R, the same way as L. Slices are used a lot in fast algorithms."),
        MoveSample("r", "Wide right", "A small letter on a 3×3 means the outer face and the slice next to it together. Rw means the same."),
        MoveSample("x", "Turn the whole cube", "x turns the whole cube like R. y turns it like U and z like F. Nothing is scrambled, you just hold it differently."),
        MoveSample("y", "Whole cube, like U", "y spins the cube on the table, so a new side faces you."),
        MoveSample("Rw", "4×4: two layers", "On a 4×4, Rw turns the outer two layers on the right together.", size = 4),
        MoveSample("r", "4×4: inner slice only", "On a 4×4, a small letter turns only the inner layer next to that face. It's how centres are built.", size = 4),
    )
}
