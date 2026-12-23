package com.cuberamble.engine

/** Which way a turn looks to someone facing the front of the cube. */
enum class Arrow { LEFT, RIGHT, UP, DOWN, CLOCKWISE, COUNTER_CLOCKWISE;
    val opposite: Arrow get() = when (this) {
        LEFT -> RIGHT; RIGHT -> LEFT; UP -> DOWN; DOWN -> UP
        CLOCKWISE -> COUNTER_CLOCKWISE; COUNTER_CLOCKWISE -> CLOCKWISE
    }
}

/** A turn described without notation, for people who don't know the move letters yet. */
data class PlainMove(val arrow: Arrow, val words: String, val watched: String)

/** The turn in everyday words: which layer, and which way the stickers facing you travel. */
val Move.plain: PlainMove
    get() {
        val subject = when {
            isRotation -> "whole cube"
            sliceOnly -> when (face) {
                Face.U -> "inner layer under the top"
                Face.D -> "inner layer above the bottom"
                Face.R -> "inner layer next to the right side"
                Face.L -> "inner layer next to the left side"
                Face.F -> "inner layer behind the front"
                Face.B -> "inner layer in front of the back"
            }
            depth > 1 -> when (face) {
                Face.U -> "top two layers"; Face.D -> "bottom two layers"
                Face.R -> "right two layers"; Face.L -> "left two layers"
                Face.F -> "front two layers"; Face.B -> "back two layers"
            }
            else -> when (face) {
                Face.U -> "top layer"; Face.D -> "bottom layer"
                Face.R -> "right side"; Face.L -> "left side"
                Face.F -> "front"; Face.B -> "back layer"
            }
        }
        val clockwiseArrow = when (face) {
            Face.U -> Arrow.LEFT; Face.D -> Arrow.RIGHT
            Face.R -> Arrow.UP; Face.L -> Arrow.DOWN
            Face.F -> Arrow.CLOCKWISE; Face.B -> Arrow.COUNTER_CLOCKWISE
        }
        val arrow = if (quarterTurns == 3) clockwiseArrow.opposite else clockwiseArrow
        val way = when (arrow) {
            Arrow.LEFT -> "to the left"
            Arrow.RIGHT -> "to the right"
            Arrow.UP -> "up, away from you"
            Arrow.DOWN -> "down, towards you"
            Arrow.CLOCKWISE -> "like a steering wheel, to the right"
            Arrow.COUNTER_CLOCKWISE -> "like a steering wheel, to the left"
        }
        val seen = if (face == Face.B) ", as seen from the front" else ""
        val times = if (quarterTurns == 2) ", twice" else ""
        return PlainMove(arrow, "Turn the $subject $way$seen$times", "The $subject turns $way$seen$times")
    }

/** Follows stickers as moves are made, without needing their colours. */
object Tracker {
    /** Where each of [stickers] ends up after [moves]. */
    fun trace(n: Int, stickers: IntArray, moves: List<Move>): IntArray {
        val out = stickers.copyOf()
        for (m in moves) {
            val perm = Tables.of(n).permutation(m)
            for (i in out.indices) out[i] = perm[out[i]]
        }
        return out
    }

    /** Sticker groups of the pieces with exactly these colours on a solved cube held as [scheme]. */
    fun pieces(n: Int, colours: Set<Colour>, scheme: Map<Face, Colour> = Cube.STANDARD): List<IntArray> {
        val solved = Cube.solved(n, scheme)
        val g = Cube.geometry(n)
        return g.indices.groupBy { g[it].position.toList() }.values
            .filter { group -> group.size == colours.size && group.map { solved.colourAt(it) }.toSet() == colours }
            .map { it.toIntArray() }
    }

    /** Everyday name of the place a piece sits, such as "top front right". */
    fun placeName(n: Int, stickers: IntArray): String {
        val p = Cube.geometry(n)[stickers[0]].position
        val m = n - 1
        val words = ArrayList<String>()
        if (p[1] == m) words += "top" else if (p[1] == -m) words += "bottom"
        if (p[2] == m) words += "front" else if (p[2] == -m) words += "back"
        if (p[0] == m) words += "right" else if (p[0] == -m) words += "left"
        return if (words.isEmpty()) "middle" else words.joinToString(" ")
    }

    /** Position of the piece in cube coordinates (each axis -(n-1)..(n-1)). */
    fun position(n: Int, stickers: IntArray): IntArray = Cube.geometry(n)[stickers[0]].position.copyOf()
}

/**
 * One piece's trip. [start] is the cube before the first move, [from] the piece's stickers there
 * and [home] where those stickers belong. [pieceName] reads like "green and orange edge".
 */
data class Trip(
    val title: String,
    val pieceName: String,
    val start: Cube,
    val moves: List<Move>,
    val from: List<IntArray>,
    val home: List<IntArray>,
    /** True when each entry of [from] is a separate chosen piece, shown numbered with its own route. */
    val labelled: Boolean = false,
    val names: List<String> = emptyList(),
) {
    val n: Int get() = start.n

    /** The piece's stickers before move [step]. */
    fun at(step: Int): List<IntArray> = from.map { Tracker.trace(n, it, moves.take(step)) }

    fun cubeAt(step: Int): Cube = start.copy().apply(moves.take(step))

    /** Places a piece passes, merging turns where it stays put. Pairs are place to first step. */
    fun route(piece: Int = 0): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        for (i in 0..moves.size) {
            val name = Tracker.placeName(n, at(i)[piece])
            if (out.isEmpty() || out.last().first != name) out += name to i
        }
        return out
    }

    /** True when move [step] carries the piece somewhere new. */
    fun carries(step: Int, piece: Int = 0): Boolean = !at(step)[piece].contentEquals(at(step + 1)[piece])

    companion object {
        /** The trip that brings the piece at [home] there, starting from [start] with [moves]. */
        fun of(title: String, start: Cube, moves: List<Move>, home: List<IntArray>): Trip {
            val from = home.map { Tracker.trace(start.n, it, moves.inverted()) }
            val solved = Cube.solved(start.n)
            val colours = home.first().map { solved.colourAt(it) }
            val name = colours.joinToString(" and ") { it.label } + if (colours.size == 3) " corner" else " edge"
            return Trip(title, name, start, moves, from, home)
        }
    }
}

/** A ready-made trip for the Learn section. */
data class Journey(
    val id: String,
    val size: Int,
    val title: String,
    val about: String,
    val algorithm: String,
    val colours: Set<Colour>,
) {
    fun trip(): Trip {
        val moves = parseMoves(algorithm)
        val start = Cube.solved(size).apply(moves.inverted())
        return Trip.of(title, start, moves, Tracker.pieces(size, colours))
    }
}

object Journeys {
    val all: List<Journey> = listOf(
        Journey(
            "edge-middle", 3, "An edge slides into the middle layer", "From the top to between two sides.",
            "U R U' R' U' F' U F", setOf(Colour.GREEN, Colour.ORANGE),
        ),
        Journey(
            "corner-down", 3, "A white corner drops into place", "From the top down to the white layer.",
            "U R U' R'", setOf(Colour.WHITE, Colour.GREEN, Colour.ORANGE),
        ),
        Journey(
            "corner-twist", 3, "A top corner turns to show yellow", "It travels round and comes back twisted.",
            "R U R' U R U2 R'", setOf(Colour.YELLOW, Colour.BLUE, Colour.ORANGE),
        ),
        Journey(
            "corners-cycle", 2, "Three corners swap round", "Follow one corner on its long way round.",
            "R' F R' B2 R F' R' B2 R2", setOf(Colour.YELLOW, Colour.GREEN, Colour.ORANGE),
        ),
        Journey(
            "edge-pair", 4, "Two edge halves join up", "Matching halves meet and become one edge.",
            "Dw R F' U R' F Dw'", setOf(Colour.GREEN, Colour.ORANGE),
        ),
    )
}
