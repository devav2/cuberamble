package com.cuberamble.engine

import kotlin.math.abs

/**
 * The layer-by-layer demo: every step of a beginner solve shown on one cube that carries on from
 * step to step. Each step's cube starts exactly where the step before it ends, and the last step
 * ends solved, so playing them in order solves the cube from a mix.
 */

/** Which pieces stay bright when focus is on: the ones this step is about. */
enum class DemoFocus { FULL, CROSS, LAYER1, F2L, CENTRES_WY, CENTRES, EDGES }

/** The camera each step is best watched from. */
enum class DemoView(val label: String) { ISO("3D"), WHITE("White ↓"), YELLOW("Yellow ↑"), FRONT("Front") }

/** What is true once a step is done. Checked against the cube itself. */
enum class DemoGoal {
    CROSS, LAYER1, F2L, YELLOW_CROSS, TOP_EDGES, TOP_CORNERS_PLACED, YELLOW_FACE,
    WY_CENTRES, CENTRES, PAIRED, TOP_EDGES_UP, NO_PARITY, SOLVED,
}

/** One way into a step: a short sequence and a line about the case it starts from. */
data class DemoCase(val label: String, val sequence: String, val note: String) {
    val moves: List<Move> get() = parseMoves(sequence)
}

data class DemoStep(
    val id: String,
    val number: Int,
    val layer: String,
    val shortTitle: String,
    val title: String,
    val description: String,
    val tip: String,
    val focus: DemoFocus,
    val view: DemoView,
    val goal: DemoGoal,
    val cases: List<DemoCase>,
)

object StepDemos {

    val twoByTwo: List<DemoStep> = listOf(
        DemoStep(
            "2-layer", 1, "Layer 1 · Bottom", "First layer", "1. First layer",
            "Put the four white corners on the bottom so each one also matches its neighbours on the sides. The right trigger, R U R' U', drops a corner from the top into the slot below it.",
            "Watch the white, green and orange corner leave the top and land in the front right bottom slot.",
            DemoFocus.LAYER1, DemoView.ISO, DemoGoal.LAYER1,
            listOf(
                DemoCase("Right trigger (1×)", "R U R' U'", "The corner sits above its slot with white facing right."),
                DemoCase("White facing up (3×)", "R U R' U' R U R' U' R U R' U'", "White faces up, so the trigger runs three times."),
            ),
        ),
        DemoStep(
            "2-face", 2, "Layer 2 · Top colour", "Yellow face", "2. Yellow face",
            "Turn every top corner yellow side up with the Sune, R U R' U R U2 R'. The white layer leaves for a moment and comes back.",
            "One corner already shows yellow on top. Keep it at the front left while the other three twist up.",
            DemoFocus.FULL, DemoView.YELLOW, DemoGoal.YELLOW_FACE,
            listOf(DemoCase("Sune", "R U R' U R U2 R'", "Twists three top corners yellow side up.")),
        ),
        DemoStep(
            "2-corners", 3, "Layer 2 · Final finish", "Final corners", "3. Final corners",
            "Move the last corners to their homes. Three corners cycle round while the fourth stays where it is.",
            "The front left corner is already home. Watch it stay put while the cube finishes.",
            DemoFocus.FULL, DemoView.ISO, DemoGoal.SOLVED,
            listOf(DemoCase("Cycle three corners", "R' F R' B2 R F' R' B2 R2", "Finishes the whole 2×2.")),
        ),
    )

    val threeByThree: List<DemoStep> = listOf(
        DemoStep(
            "3-cross", 1, "Layer 1 · Bottom edges", "White cross", "1. White cross",
            "Build a white plus sign on the bottom face. Each white edge's side colour must also match the centre above it: green, orange, blue and red.",
            "Only the white cross is finished after this step. The corners, middle and top can still look mixed.",
            DemoFocus.CROSS, DemoView.ISO, DemoGoal.CROSS,
            listOf(
                DemoCase("Four edges", "L2 U B2 U' R2 F2", "Drops all four white edges into the cross."),
                DemoCase("Last edge", "F2", "The white and green edge is above its centre, so F2 drops it straight down."),
            ),
        ),
        DemoStep(
            "3-corners", 2, "Layer 1 · Bottom corners", "White corners", "2. White corners",
            "Finish the whole white layer by putting in the four white corners with the right trigger, R U R' U'.",
            "Keep the cross solid underneath. Watch the white, green and orange corner drop into the front right bottom slot.",
            DemoFocus.LAYER1, DemoView.ISO, DemoGoal.LAYER1,
            listOf(
                DemoCase("Right trigger (1×)", "R U R' U'", "The corner sits above its slot with white facing right."),
                DemoCase("White facing up (3×)", "R U R' U' R U R' U' R U R' U'", "White faces up, so the trigger runs three times."),
            ),
        ),
        DemoStep(
            "3-middle", 3, "Layer 2 · Middle belt", "Middle edges", "3. Middle layer edges",
            "Put the four middle edges in with the right or left insert. Neither one breaks the white layer for good.",
            "The first move takes the edge away from its slot. Then the corner lifts out, pairs up and both drop back in together.",
            DemoFocus.F2L, DemoView.ISO, DemoGoal.F2L,
            listOf(
                DemoCase("Insert right", "U R U' R' U' F' U F", "The green and orange edge waits at the top front. This slots it into the front right."),
                DemoCase("Insert left", "U' L' U L U F U' F'", "The mirror: the green and red edge waits at the top front and slots into the front left."),
            ),
        ),
        DemoStep(
            "3-ycross", 4, "Layer 3 · Top cross", "Yellow cross", "4. Yellow cross",
            "Make a yellow cross on top with F R U R' U' F'. The side colours don't matter yet.",
            "Tap Yellow ↑ to watch from above. A line takes one round; an L takes two.",
            DemoFocus.FULL, DemoView.YELLOW, DemoGoal.YELLOW_CROSS,
            listOf(
                DemoCase("Line (1×)", "F R U R' U' F'", "Hold the yellow line left to right, then run it once."),
                DemoCase("L shape (2×)", "F R U R' U' F' F R U R' U' F'", "Hold the L at the back left and run it twice."),
            ),
        ),
        DemoStep(
            "3-edges", 5, "Layer 3 · Top edges", "Align the cross", "5. Align the yellow cross",
            "Swap the top edges so each one's side colour matches its centre. This uses the Sune and one last turn of the top.",
            "Two neighbouring edges already match, at the back and on the right. Watch the other two swap.",
            DemoFocus.FULL, DemoView.ISO, DemoGoal.TOP_EDGES,
            listOf(DemoCase("Sune", "R U R' U R U2 R' U", "Lines up all four top edges with their centres.")),
        ),
        DemoStep(
            "3-place", 6, "Layer 3 · Corner places", "Place the corners", "6. Place the yellow corners",
            "Move the four top corners to their homes, the spots between their three colours. They may still be twisted.",
            "The front right corner is home already. Watch the other three cycle round it.",
            DemoFocus.FULL, DemoView.ISO, DemoGoal.TOP_CORNERS_PLACED,
            listOf(DemoCase("Cycle three corners", "U R U' L' U R' U' L", "Cycles the three corners that aren't home yet.")),
        ),
        DemoStep(
            "3-twist", 7, "Layer 3 · Final finish", "Twist the corners", "7. Twist the yellow corners",
            "Twist each top corner yellow side up with R' D' R D, turning only the top layer between corners.",
            "The lower layers look broken halfway through, then snap back when the last corner turns up.",
            DemoFocus.FULL, DemoView.ISO, DemoGoal.SOLVED,
            listOf(
                DemoCase("Two corners", "R' D' R D R' D' R D U' R' D' R D R' D' R D R' D' R D R' D' R D U", "Twists two corners and solves the cube."),
                DemoCase("Three corners", "R' D' R D R' D' R D U' R' D' R D R' D' R D U' R' D' R D R' D' R D U2", "Twists three corners in a row and solves the cube."),
            ),
        ),
    )

    val fourByFour: List<DemoStep> = listOf(
        DemoStep(
            "4-wy", 1, "Reduction 1 · Opposite centres", "White and yellow centres", "1. White and yellow centres",
            "A 4×4 has no fixed centres. Build the 2×2 white centre on the bottom, then the yellow one on top, using inner slices.",
            "Lower case moves like r and l turn only an inner slice. Only the white and yellow centres are finished after this step.",
            DemoFocus.CENTRES_WY, DemoView.ISO, DemoGoal.WY_CENTRES,
            listOf(DemoCase("Build both centres", "r U2 r' F2 l' U2 l", "Pairs the centre pieces into solid white and yellow blocks.")),
        ),
        DemoStep(
            "4-sides", 2, "Reduction 2 · Side centres", "Side centres", "2. Side centres",
            "Keep white on the bottom and yellow on top, then build the four side centres. With green in front, orange goes on the right, blue at the back and red on the left.",
            "Get the order right now: a swapped pair of side centres can't be fixed later without undoing them.",
            DemoFocus.CENTRES, DemoView.ISO, DemoGoal.CENTRES,
            listOf(DemoCase("Finish the side centres", "u R2 u' F2 d L2 d'", "Slides the middle pieces into four solid side centres.")),
        ),
        DemoStep(
            "4-pair", 3, "Reduction 3 · Edge pairing", "Pair the edges", "3. Pair the edges",
            "Join the two halves of each edge with slice, flip, slice: move the slice, flip an edge out of the way with outer turns, then put the slice back.",
            "Once all twelve edges are pairs and the centres are done, the 4×4 turns like a big 3×3.",
            DemoFocus.EDGES, DemoView.ISO, DemoGoal.PAIRED,
            listOf(DemoCase("Slice, flip, slice", "u' R U R' F R' F' R u", "Pairs two matching edge halves and keeps every centre.")),
        ),
        DemoStep(
            "4-f2l", 4, "3×3 stage · First two layers", "Cross and two layers", "4. Cross and first two layers",
            "Solve the white cross, white corners and middle edges with outer turns only, so the centres and pairs stay together.",
            "Treat each edge pair as one edge and each 2×2 centre as one centre. The 3×3 moves work as they are.",
            DemoFocus.F2L, DemoView.ISO, DemoGoal.F2L,
            listOf(DemoCase("Insert a middle edge", "U R U' R' U' F' U F", "Puts a paired edge into the middle using outer turns.")),
        ),
        DemoStep(
            "4-oll", 5, "4×4 only · OLL parity", "One flipped edge", "5. Yellow cross and OLL parity",
            "Sometimes one top edge pair is upside down, which a 3×3 can never do. Wide turns flip just that pair.",
            "Hold the flipped pair at the front top. Watch Rw and Lw flip it without leaving the first two layers broken.",
            DemoFocus.FULL, DemoView.ISO, DemoGoal.TOP_EDGES_UP,
            listOf(DemoCase("Flip one edge pair", "Rw' U2 Lw F2 Lw' F2 Rw2 U2 Rw U2 Rw' U2 F2 Rw2 F2", "Turns the front top edge pair yellow side up.")),
        ),
        DemoStep(
            "4-pll", 6, "4×4 only · PLL parity", "Two swapped edges", "6. PLL parity",
            "Another 4×4-only case: two opposite top edge pairs need to trade places. Six moves fix it.",
            "Only inner right slices (r2) and two-layer top turns (Uw2) are used. The top turns halfway round while the front and back edge pairs stay put, which swaps those two pairs.",
            DemoFocus.FULL, DemoView.ISO, DemoGoal.NO_PARITY,
            listOf(DemoCase("Swap opposite pairs", "r2 U2 r2 Uw2 r2 Uw2", "Swaps two opposite top edge pairs.")),
        ),
        DemoStep(
            "4-finish", 7, "Final finish · Last layer", "Finish like a 3×3", "7. Finish the last layer",
            "With both parities gone, finish the top with ordinary 3×3 moves such as the Sune.",
            "Running this last step solves the whole 4×4.",
            DemoFocus.FULL, DemoView.ISO, DemoGoal.SOLVED,
            listOf(DemoCase("Sune finish", "R U R' U R U2 R' U", "Completes the last layer and the whole cube.")),
        ),
    )

    fun forSize(n: Int): List<DemoStep> = when (n) { 2 -> twoByTwo; 4 -> fourByFour; else -> threeByThree }

    /** The step of the demo that teaches the same thing as a lesson, for "See it in 3D" links. */
    fun stepForLesson(lessonId: String): Int = when (lessonId) {
        "2-layer" -> 0; "2-face" -> 1; "2-corners" -> 2
        "3-cross" -> 0; "3-corners" -> 1; "3-middle" -> 2; "3-ycross" -> 3; "3-ycorners" -> 6; "3-last" -> 4
        "4-centres" -> 0; "4-edges" -> 2; "4-three" -> 3; "4-parity" -> 4
        else -> 0
    }

    /**
     * The moves from a solved cube to the start of [step] played with case [case]: every later
     * step's first case undone, last first, then this case undone.
     */
    fun movesToStart(n: Int, step: Int, case: Int = 0): List<Move> {
        val steps = forSize(n)
        val out = ArrayList<Move>()
        for (k in steps.lastIndex downTo step + 1) out += steps[k].cases[0].moves.inverted()
        out += steps[step].cases[case.coerceIn(0, steps[step].cases.lastIndex)].moves.inverted()
        return out
    }

    fun start(n: Int, step: Int, case: Int = 0): Cube = Cube.solved(n).apply(movesToStart(n, step, case))

    /** The cube after [played] moves of the case. */
    fun at(n: Int, step: Int, case: Int, played: Int): Cube {
        val c = forSize(n)[step].cases[case]
        return start(n, step, case).apply(c.moves.take(played))
    }

    /** Stickers that stay bright under [focus], for the cube after [played] moves of the case. */
    fun focusStickers(n: Int, focus: DemoFocus, step: Int, case: Int, played: Int): Set<Int>? {
        if (focus == DemoFocus.FULL) return null
        val home = homeStickers(n, focus)
        val moves = movesToStart(n, step, case) + forSize(n)[step].cases[case].moves.take(played)
        return Tracker.trace(n, home, moves).toSet()
    }

    /** Where the pieces [focus] is about live on a solved cube. */
    fun homeStickers(n: Int, focus: DemoFocus): IntArray {
        val g = Cube.geometry(n)
        val m = n - 1
        fun outer(i: Int) = g[i].position.count { abs(it) == m }
        val pieces = g.indices.groupBy { g[it].position.toList() }
        return g.indices.filter { i ->
            val p = g[i].position
            val centre = outer(i) == 1
            when (focus) {
                DemoFocus.FULL -> true
                DemoFocus.CROSS -> centre || (pieces[p.toList()]!!.size == 2 && p[1] == -m)
                DemoFocus.LAYER1 -> centre || p[1] == -m
                DemoFocus.F2L -> centre || p[1] < m
                DemoFocus.CENTRES_WY -> centre && g[i].normal[1] != 0
                DemoFocus.CENTRES -> centre
                DemoFocus.EDGES -> centre || outer(i) == 2
            }
        }.toIntArray()
    }

    /** Whether [goal] holds on [cube]. */
    fun reached(cube: Cube, goal: DemoGoal): Boolean {
        val n = cube.n
        val m = n - 1
        val g = Cube.geometry(n)
        val solved = Cube.solved(n)
        val all = g.indices
        fun outer(i: Int) = g[i].position.count { abs(it) == m }
        fun same(i: Int) = cube.colourAt(i) == solved.colourAt(i)
        val centres = all.filter { outer(it) == 1 }
        return when (goal) {
            DemoGoal.CROSS -> homeStickers(n, DemoFocus.CROSS).all(::same)
            DemoGoal.LAYER1 -> homeStickers(n, DemoFocus.LAYER1).all(::same)
            DemoGoal.F2L -> homeStickers(n, DemoFocus.F2L).all(::same)
            DemoGoal.YELLOW_CROSS, DemoGoal.TOP_EDGES_UP ->
                all.filter { g[it].normal[1] == 1 && outer(it) == 2 }.all { cube.colourAt(it) == Colour.YELLOW }
            DemoGoal.YELLOW_FACE -> all.filter { g[it].normal[1] == 1 }.all { cube.colourAt(it) == Colour.YELLOW }
            DemoGoal.TOP_EDGES -> all.filter { g[it].position[1] == m && outer(it) == 2 }.all(::same)
            DemoGoal.TOP_CORNERS_PLACED -> topCorners(n).all { st -> st.map(cube::colourAt).toSet() == st.map(solved::colourAt).toSet() }
            DemoGoal.WY_CENTRES -> centres.filter { g[it].normal[1] != 0 }.all(::same)
            DemoGoal.CENTRES -> centres.all(::same)
            DemoGoal.PAIRED -> dedges(n).all { d -> d.groupBy { g[it].normal.toList() }.values.all { s -> s.map(cube::colourAt).toSet().size == 1 } }
            DemoGoal.NO_PARITY -> {
                val corners = parity(topCorners(n).map { st -> st.map(cube::colourAt).toSet() }, topCorners(n).map { st -> st.map(solved::colourAt).toSet() })
                val edges = parity(topDedges(n).map { st -> st.map(cube::colourAt).toSet() }, topDedges(n).map { st -> st.map(solved::colourAt).toSet() })
                // -1 means the top pieces don't match up at all, which is never "no parity".
                corners >= 0 && edges >= 0 && corners == edges
            }
            DemoGoal.SOLVED -> cube.isSolved()
        }
    }

    private fun topCorners(n: Int): List<List<Int>> {
        val g = Cube.geometry(n)
        val m = n - 1
        return g.indices.groupBy { g[it].position.toList() }.filter { (p, s) -> s.size == 3 && p[1] == m }.values.toList()
    }

    /** Stickers of each whole edge (both halves on a 4×4), grouped by edge. */
    private fun dedges(n: Int): List<List<Int>> {
        val g = Cube.geometry(n)
        val m = n - 1
        return g.indices.filter { i -> g[i].position.count { abs(it) == m } == 2 }
            .groupBy { i -> g[i].position.map { if (abs(it) == m) it else 0 } }.values.toList()
    }

    private fun topDedges(n: Int): List<List<Int>> {
        val g = Cube.geometry(n)
        val m = n - 1
        // One half of each top edge stands for the pair.
        return dedges(n).filter { d -> g[d[0]].position[1] == m }.map { d ->
            val first = g[d[0]].position.toList()
            d.filter { g[it].position.toList() == first }
        }
    }

    /** Parity of the arrangement taking [now] to [home] (pieces named by their colours); -1 if they don't match up. */
    private fun parity(now: List<Set<Colour>>, home: List<Set<Colour>>): Int {
        val perm = now.map { c -> home.indexOf(c) }
        if (perm.any { it < 0 } || perm.toSet().size != perm.size) return -1
        val seen = BooleanArray(perm.size)
        var swaps = 0
        for (i in perm.indices) {
            var j = i
            var len = 0
            while (!seen[j]) { seen[j] = true; j = perm[j]; len++ }
            if (len > 0) swaps += len - 1
        }
        return swaps % 2
    }
}
