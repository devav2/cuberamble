package com.cuberamble.engine

/** The beginner's layer-by-layer method. Every step is chosen from moves a person can learn. */
internal object LayerMethod {
    private val TURNS = listOf("U", "U'", "U2").map { parseMoves(it) }
    internal const val RIGHT_INSERT = "U R U' R' U' F' U F"
    internal const val LEFT_INSERT = "U' L' U L U F U' F'"
    internal const val YELLOW_CROSS = "F R U R' U' F'"
    internal const val SUNE = "R U R' U R U2 R'"
    internal const val ANTI_SUNE = "R' U' R U' R' U2 R"
    internal const val CORNER_CYCLE = "R' F R' B2 R F' R' B2 R2"
    internal const val EDGE_CYCLE = "R U' R U R U R U' R' U' R2"
    internal val TRIGGERS = listOf("R U R'", "R U' R'", "R U2 R'", "F' U F", "F' U' F", "F' U2 F")

    internal fun allSides(vararg algs: String): List<List<Move>> =
        algs.flatMap { a -> (0..3).map { parseMoves(a).spunAroundY(it) } }

    private fun macros(n: Int, lists: List<List<Move>>): List<Macro> = lists.map { Macro.of(n, it) }

    /** Tracks the working cube and which stickers must stay correct. */
    private class Work(val cube: Cube) {
        val n = cube.n
        val target: Cube = Cube.solved(n)
        val locked = ArrayList<Int>()
        val search = MacroSearch(n)

        fun holds(s: ByteArray, set: IntArray): Boolean {
            for (i in set) if (s[i] != target.stickers[i]) return false
            return true
        }

        fun lockedArray() = locked.toIntArray()

        fun play(path: List<Macro>): List<Move> {
            val moves = simplify(path.flatMap { it.moves })
            cube.apply(moves)
            return moves
        }
    }

    private fun Work.group(
        pieces: List<IntArray>, macroSet: List<Macro>, maxDepth: Int, describe: (IntArray) -> Step,
    ): List<Step> {
        val remaining = pieces.toMutableList()
        val steps = ArrayList<Step>()
        while (remaining.isNotEmpty()) {
            val done = remaining.filter { holds(cube.stickers, it) && holds(cube.stickers, lockedArray()) }
            if (done.isNotEmpty()) {
                done.forEach { locked += it.toList() }
                remaining -= done.toSet()
                continue
            }
            val lockedNow = lockedArray()
            val path = search.find(cube.stickers, macroSet, maxDepth) { s ->
                holds(s, lockedNow) && remaining.any { holds(s, it) }
            } ?: error("No path for piece in ${cube}")
            val before = cube.copy()
            val moves = play(path)
            val solved = remaining.first { holds(cube.stickers, it) }
            steps += describe(solved).copy(moves = moves, piece = solved).withLocation(before, solved, target)
        }
        return steps
    }

    private fun Step.withLocation(before: Cube, piece: IntArray, target: Cube): Step {
        val colours = piece.map { target.colourAt(it) }
        val pool = if (piece.size == 2) Cubie.EDGES.toList() else CornerMap(before.n).corners.toList()
        val at = PieceText.locate(before, colours.toSet(), pool) ?: return this
        return copy(whichPiece = "The ${PieceText.nameOf(colours)} piece is at $at. It belongs at ${PieceText.slotName(piece, before.n)}.")
    }

    private fun Work.whole(
        title: String, where: String, which: String, why: String,
        macroSet: List<Macro>, maxDepth: Int, stickers: IntArray,
    ): Step {
        val lockedNow = lockedArray()
        val path = search.find(cube.stickers, macroSet, maxDepth) { s -> holds(s, lockedNow) && holds(s, stickers) }
            ?: error("No path for $title in $cube")
        val moves = play(path)
        locked += stickers.toList()
        return Step(title, moves, where, which, why)
    }

    /** Like [whole] but compares to one colour, for steps where pieces just need to face up. */
    private fun Work.faceUp(
        title: String, where: String, which: String, why: String,
        macroSet: List<Macro>, maxDepth: Int, stickers: IntArray,
    ): Step {
        val lockedNow = lockedArray()
        val yellow = Colour.YELLOW.ordinal.toByte()
        val path = search.find(cube.stickers, macroSet, maxDepth) { s ->
            holds(s, lockedNow) && stickers.all { s[it] == yellow }
        } ?: error("No path for $title in $cube")
        return Step(title, play(path), where, which, why)
    }

    fun solve3x3(start: Cube): List<Stage> = solveThree(start.copy())

    /** Solves any cube that behaves as a 3x3. Moves are outer turns, so they also fit a reduced 4x4. */
    fun solveThree(cube: Cube): List<Stage> {
        val w = Work(cube)
        w.locked += (0 until 6).map { it * 9 + 4 }

        val singleTurns = macros(3, Face.entries.flatMap { f -> (1..3).map { listOf(Move(f, it)) } })
        val crossPieces = Cubie.EDGES.slice(4..7)
        val cross = w.group(crossPieces, singleTurns, 6) { p ->
            Step("Add a cross piece", emptyList(), "Look for an edge with white on it.", "",
                "Each edge must match its side centre as well as the white centre.")
        }

        val triggers = macros(3, TURNS + TRIGGERS.flatMap { t -> (0..3).map { parseMoves(t).spunAroundY(it) } })
        val cornerPieces = Cubie.CORNERS.slice(4..7)
        val corners = w.group(cornerPieces, triggers, 5) { p ->
            Step("Insert a white corner", emptyList(), "Look for a corner with white on it.", "",
                "A short lift-and-return tucks the corner in while the cross comes back.")
        }

        val inserts = macros(3, TURNS + allSides(RIGHT_INSERT, LEFT_INSERT))
        val middle = w.group(Cubie.EDGES.slice(8..11), inserts, 4) { p ->
            Step("Insert a middle edge", emptyList(), "Find an edge in the top layer with no yellow on it.", "",
                "The first half lifts a white corner out. The second half puts it back with the edge.")
        }

        val crossMacros = macros(3, TURNS + allSides(YELLOW_CROSS))
        val yellowEdges = intArrayOf(1, 3, 5, 7)
        val yellowCross = w.faceUp(
            "Make the yellow cross", "Look only at the yellow stickers on the top face.",
            "You may see a dot, an L or a line. Repeat the moves until the cross forms.",
            "These moves flip top edges without touching the two finished layers.",
            crossMacros, 6, yellowEdges,
        )

        val suneMacros = macros(3, TURNS + allSides(SUNE, ANTI_SUNE))
        val yellowFace = w.faceUp(
            "Finish the yellow face", "Count the top corners that already show yellow.",
            "One yellow corner tells you where to start. Otherwise any corner will do.",
            "These moves twist top corners while the finished layers return to place.",
            suneMacros, 6, (0 until 9).toList().toIntArray(),
        )

        val cornerIds = Cubie.CORNERS.slice(0..3).flatMap { it.toList() }.toIntArray()
        val cornerMoves = macros(3, TURNS + allSides(CORNER_CYCLE) + allSides(CORNER_CYCLE).map { it.inverted() })
        val finalCorners = w.whole(
            "Move the corners home", "Find two top corners with matching side colours.",
            "Those two stay together. The moves cycle the other corners around them.",
            "This cycle moves three corners and leaves everything else as it was.",
            cornerMoves, 4, cornerIds,
        )
        val edgeMoves = macros(3, TURNS + allSides(EDGE_CYCLE) + allSides(EDGE_CYCLE).map { it.inverted() })
        val finalEdges = w.whole(
            "Move the edges home", "Find a side whose edge is already correct.",
            "Keep that side at the back. The other three edges will cycle.",
            "This cycle moves three edges and the corners stay where they are.",
            edgeMoves, 3, IntArray(54) { it },
        )

        return listOf(
            Stage("White cross", "Line up four white edges on the bottom.", cross),
            Stage("White corners", "Complete the first layer.", corners),
            Stage("Second layer", "Slot in the four middle edges.", middle),
            Stage("Yellow cross", "Make a cross on the top.", listOf(yellowCross)),
            Stage("Yellow corners", "Finish the yellow face.", listOf(yellowFace)),
            Stage("Last layer", "Move the final pieces home.", listOf(finalCorners, finalEdges)),
        ).map { s -> s.copy(steps = s.steps.filter { it.moves.isNotEmpty() }) }.filter { it.steps.isNotEmpty() }
    }

    fun solve2x2(start: Cube): List<Stage> {
        val w = Work(start.copy())
        val map = CornerMap(2).corners
        w.locked += map[6].toList()
        val triggers = macros(2, TURNS + TRIGGERS.flatMap { t -> (0..3).map { parseMoves(t).spunAroundY(it) } })
        val layer = w.group(listOf(map[4], map[5], map[7]), triggers, 5) { p ->
            Step("Insert a white corner", emptyList(), "Look for a corner with white on it.", "",
                "Each corner must match the white corner beside it on the side faces.")
        }
        val sune = macros(2, TURNS + allSides(SUNE, ANTI_SUNE))
        val face = w.faceUp(
            "Finish the yellow face", "Count the top corners that already show yellow.",
            "One yellow corner tells you where to start. Otherwise any corner will do.",
            "These moves twist top corners while the white layer returns to place.",
            sune, 6, intArrayOf(0, 1, 2, 3),
        )
        val cycle = macros(2, TURNS + allSides(CORNER_CYCLE) + allSides(CORNER_CYCLE).map { it.inverted() })
        val last = w.whole(
            "Move the corners home", "Find two top corners with matching side colours.",
            "Those two stay together. The moves cycle the others around them.",
            "This cycle moves three corners and leaves the white layer as it was.",
            cycle, 4, IntArray(24) { it },
        )
        return listOf(
            Stage("First layer", "Finish one face and its sides.", layer),
            Stage("Yellow face", "Turn the last corners yellow side up.", listOf(face)),
            Stage("Final corners", "Swap corners into place.", listOf(last)),
        ).map { s -> s.copy(steps = s.steps.filter { it.moves.isNotEmpty() }) }.filter { it.steps.isNotEmpty() }
    }
}
