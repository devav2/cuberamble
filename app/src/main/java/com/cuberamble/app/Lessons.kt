package com.cuberamble.app

import com.cuberamble.engine.Cube
import com.cuberamble.engine.inverted
import com.cuberamble.engine.parseMoves

/** One lesson. The cube starts one algorithm away from the goal, so stepping through shows it working. */
data class LessonData(
    val id: String,
    val size: Int,
    val title: String,
    val about: String,
    val intro: String,
    val algorithm: String,
    val notes: List<Pair<String, String>>,
    val finish: String,
) {
    val moves get() = parseMoves(algorithm)
    fun startCube(): Cube = Cube.solved(size).apply(moves.inverted())
}

private fun notes(vararg n: Pair<String, String>) = n.toList()

object Lessons {
    val all: List<LessonData> = listOf(
        LessonData(
            "2-layer", 2, "First layer", "Finish one face and its sides",
            "Build the white face so each corner also matches its neighbour on the sides.",
            "U R U' R'",
            notes(
                "Move the corner next to its slot" to "The corner waits on the top layer.",
                "Lift the slot up" to "The empty slot rises to meet the corner.",
                "Join the corner to the layer" to "The corner slides onto the right face.",
                "Drop it down" to "The right face returns and the corner lands in place.",
            ),
            "That corner is home. Repeat for the others.",
        ),
        LessonData(
            "2-face", 2, "Yellow face", "Turn the last corners yellow side up",
            "This one sequence twists top corners. The white layer leaves and returns.",
            "R U R' U R U2 R'", emptyList(),
            "Repeat from a new angle until the top is all yellow.",
        ),
        LessonData(
            "2-corners", 2, "Final corners", "Swap corners into place",
            "Find two top corners whose side colours match. They stay together while the others cycle.",
            "R' F R' B2 R F' R' B2 R2", emptyList(),
            "Turn the top layer to line it up and the cube is solved.",
        ),
        LessonData(
            "3-cross", 3, "White cross", "Line up four white edges",
            "Bring each white edge above its matching side centre, then turn it down.",
            "U' F2",
            notes(
                "Line the edge up with its centre" to "The side colour now sits above the matching centre.",
                "Turn it down" to "White lands on the bottom next to the white centre.",
            ),
            "One edge done. The other three work the same way.",
        ),
        LessonData(
            "3-corners", 3, "White corners", "Complete the first layer",
            "Each white corner sits above its slot, then a short lift-and-return drops it in.",
            "U R U' R'",
            notes(
                "Move the corner next to its slot" to "The corner waits on the top layer.",
                "Lift the slot up" to "The empty slot rises to meet the corner.",
                "Join the corner to the layer" to "The corner slides onto the right face.",
                "Drop it down" to "The right face returns and the corner lands in place.",
            ),
            "That corner is home. Repeat for the others.",
        ),
        LessonData(
            "3-middle", 3, "Second layer", "Slot in the four middle edges",
            "Bring a top edge down to the right without breaking the white layer.",
            "U R U' R' U' F' U F",
            notes(
                "Move the edge out of the way" to "This keeps it safe while the slot opens.",
                "Lift the white corner out" to "The slot on the right is now open.",
                "Bring the edge back" to "The white corner moves aside on the top layer.",
                "Close the right face" to "The white layer is broken for a moment. That is expected.",
                "Line up the top layer" to "The corner and edge are getting ready to meet.",
                "Open the front face" to "This makes room for the pair.",
                "Bring the pair together" to "The corner and edge are now side by side.",
                "Close the front face" to "The pair drops in and the white layer is whole again.",
            ),
            "Three more edges to go. Each one uses these same moves.",
        ),
        LessonData(
            "3-ycross", 3, "Yellow cross", "Make a cross on the top",
            "These six moves flip top edges. Repeat them until the cross appears.",
            "F R U R' U' F'", emptyList(),
            "You may need up to three rounds, starting from a dot, an L or a line.",
        ),
        LessonData(
            "3-ycorners", 3, "Yellow corners", "Finish the yellow face",
            "This sequence twists top corners while the first two layers leave and return.",
            "R U R' U R U2 R'", emptyList(),
            "Repeat from a new angle until the top is all yellow.",
        ),
        LessonData(
            "3-last", 3, "Last layer", "Move the final pieces home",
            "This cycles three top edges. Keep the side that's already correct at the back.",
            "R U' R U R U R U' R' U' R2", emptyList(),
            "Repeat if the edges need another cycle, and the cube is solved.",
        ),
        LessonData(
            "4-centres", 4, "Build the centres", "Group the four-piece centres",
            "A 4×4 has no fixed centres. Inner slices carry centre pieces between faces.",
            "r U r'",
            notes(
                "Lift a column of centres" to "The inner slice takes two centre pieces to the top.",
                "Turn the top" to "This moves the wanted piece out of the slice's path.",
                "Return the slice" to "The slice comes back and the piece stays on the top.",
            ),
            "Build one face at a time. The last two faces take a little care.",
        ),
        LessonData(
            "4-edges", 4, "Pair the edges", "Join matching edge pieces",
            "Each edge is two pieces. Line up a matching pair across a slice, then close the slice.",
            "Dw R F' U R' F Dw'", emptyList(),
            "Keep going until all twelve edges are pairs.",
        ),
        LessonData(
            "4-three", 4, "Solve like a 3×3", "Use the moves you already know",
            "With centres built and edges paired, outer turns act exactly like a 3×3.",
            "R U R' U'", emptyList(),
            "Every 3×3 lesson now applies, using outer layers only.",
        ),
        LessonData(
            "4-parity", 4, "Fix parity", "Handle cases a 3×3 never has",
            "Sometimes two edges end up swapped. This sequence swaps them back, and the rest stays put.",
            "r2 U2 r2 Uw2 r2 Uw2", emptyList(),
            "Afterwards, carry on with the normal 3×3 steps.",
        ),
    )

    fun forSize(n: Int) = all.filter { it.size == n }
}
