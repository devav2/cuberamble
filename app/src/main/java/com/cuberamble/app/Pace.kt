package com.cuberamble.app

/**
 * How fast the solution plays. [lookMs] is the pause showing which layer turns next, [turnMs] how
 * long the turn takes, and [settleMs] the rest after it. Slow is the default for beginners.
 */
enum class Pace(val label: String, val lookMs: Long, val turnMs: Int, val settleMs: Long) {
    SLOW("Slow", 1600, 900, 900),
    NORMAL("Normal", 700, 500, 450),
    FAST("Fast", 150, 250, 200),
}
