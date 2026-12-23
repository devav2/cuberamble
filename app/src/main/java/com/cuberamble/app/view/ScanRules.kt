package com.cuberamble.app.view

/**
 * Which side the scan goes to next. Sides are numbered 0..5 in scan order; [captured] holds the
 * ones already read. Sides can be tapped in any order, so the next side is the first one not yet
 * read after the current one, wrapping round to the start; once all six are read it is [total].
 */
object ScanRules {
    fun next(index: Int, captured: Set<Int>, total: Int = 6): Int {
        if (captured.size >= total) return total
        val after = ((index + 1) until total).firstOrNull { it !in captured }
        return after ?: (0 until total).firstOrNull { it !in captured && it != index } ?: total
    }

    /** True when keeping the side on screen leaves nothing else to read, so the button says Finish. */
    fun isLast(index: Int, captured: Set<Int>, total: Int = 6): Boolean =
        (0 until total).all { it == index || it in captured }

    /** All six sides are read, so the colours can be checked. */
    fun complete(captured: Set<Int>, total: Int = 6): Boolean = (0 until total).all { it in captured }
}
