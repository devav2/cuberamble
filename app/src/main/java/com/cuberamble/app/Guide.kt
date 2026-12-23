package com.cuberamble.app

import com.cuberamble.engine.AlgSet
import com.cuberamble.engine.Algorithms
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Move
import com.cuberamble.engine.inverted
import com.cuberamble.engine.parseAlgorithm
import com.cuberamble.engine.parseMoves

/**
 * A short 3D sample of a method or stage: a real algorithm from it, played from the case it solves.
 * 4×4 samples use 4×4 notation (lower case is the inner slice).
 */
data class Sample(val label: String, val algorithm: String, val size: Int = 3) {
    val moves: List<Move> get() = if (size == 4) parseMoves(algorithm) else parseAlgorithm(algorithm)
    /** The cube before the sample, so playing it ends solved. */
    fun start(): Cube = Algorithms.normalisedIf3(Cube.solved(size).apply(moves.inverted()))
}

enum class Level(val title: String, val note: String) {
    BEGINNER("BEGINNER", "Start here"),
    INTERMEDIATE("INTERMEDIATE", "Next big jump"),
    ADVANCED("ADVANCED", "Getting serious"),
    PRO("PRO", "Competition level"),
}

/** Where tapping a method leads. */
enum class MethodLink { LEARN, CFOP, OLL_TRAINER, PLL_TRAINER, NONE }

/**
 * One way of solving. [ids] are the algorithm cases it uses, for progress; empty when it isn't
 * tracked. [alternative] marks a different route at the same level (Roux, ZZ).
 */
class SpeedMethod(
    val name: String,
    val about: String,
    val algorithms: String,
    val time: String,
    val level: Level,
    val steps: List<String>,
    val link: MethodLink = MethodLink.NONE,
    val ids: List<String> = emptyList(),
    val alternative: Boolean = false,
    /** For a method the Learn tab teaches: the cube size whose lessons, once all done, mark it done. */
    val lessonSize: Int? = null,
    val sample: Sample? = null,
)

/** The guide content: methods by cube size, from beginner to pro. Times are typical, not targets. */
object Guide {
    val threeByThree = listOf(
        SpeedMethod(
            "Layer by layer", "Cross, corners, middle layer, then the last layer in four short steps.",
            "~8 move sets", "Typical 1–2 min", Level.BEGINNER,
            listOf("White cross", "White corners", "Middle layer edges", "Yellow cross", "Yellow edges", "Yellow corners into place", "Turn the yellow corners"),
            link = MethodLink.LEARN, lessonSize = 3,
            sample = Sample("Slotting a second-layer edge", "U R U' R' U' F' U F"),
        ),
        SpeedMethod(
            "4-look CFOP", "Intuitive F2L, then 2-look OLL and 2-look PLL. The big jump in speed.",
            "16 algorithms", "Typical 30–60 s", Level.INTERMEDIATE,
            listOf("Cross on the bottom", "First two layers, pair by pair", "OLL edges, then corners", "PLL corners, then edges"),
            link = MethodLink.CFOP, ids = Algorithms.fourLook.map { it.id },
            sample = Sample("Yellow cross from a line (2-look OLL)", Algorithms.byId("EO-line")!!.algorithm),
        ),
        SpeedMethod(
            "Full CFOP", "Cross, F2L, then the last layer in two looks: all 57 OLL and 21 PLL.",
            "78 algorithms", "Sub-20 s", Level.ADVANCED,
            listOf("Cross in 8 moves or fewer", "F2L with look-ahead", "One OLL algorithm", "One PLL algorithm"),
            link = MethodLink.CFOP, ids = (Algorithms.oll + Algorithms.pll).map { it.id },
            sample = Sample("T-perm, one of the 21 PLLs", Algorithms.byId("PLLT")!!.algorithm),
        ),
        SpeedMethod(
            "Roux", "Two side blocks, CMLL, then the last six edges with M turns. Very few rotations.",
            "42 algorithms", "Sub-20 s", Level.ADVANCED,
            listOf("First block: a 1×2×3 on the left", "Second block on the right", "CMLL: the top corners in one algorithm", "Last six edges with M and U turns"),
            alternative = true,
            sample = Sample("Sune, which twists the top corners as in CMLL", Algorithms.byId("OLL27")!!.algorithm),
        ),
        SpeedMethod(
            "ZZ", "Orient every edge first (EOLine), then build the rest without rotations.",
            "28 algorithms", "Sub-20 s", Level.ADVANCED,
            listOf("EOLine: orient all edges and place two", "Build the first two layers with R, U and L only", "OCLL: the top corners up", "PLL"),
            alternative = true,
            sample = Sample("Antisune, one of the OCLL cases ZZ uses", Algorithms.byId("OLL26")!!.algorithm),
        ),
        SpeedMethod(
            "Pro extensions", "X-cross in inspection, look-ahead, finger tricks, Winter Variation, COLL and ZBLL.",
            "COLL 42 · ZBLL 493", "Sub-10 s", Level.PRO,
            listOf("Plan the cross and first pair in the 15 s inspection", "Never stop turning: look ahead", "Finger tricks for every algorithm", "Skip steps with COLL, Winter Variation and ZBLL"),
        ),
    )

    val twoByTwo = listOf(
        SpeedMethod("Layer by layer", "One side, then the last layer in a few steps. Already in Learn.", "4 move sets", "Typical 20–40 s", Level.BEGINNER,
            listOf("Solve one layer", "Turn the top corners up", "Put the top corners in place"), link = MethodLink.LEARN, lessonSize = 2,
            sample = Sample("Dropping a corner into the first layer", "U R U' R'", size = 2)),
        SpeedMethod("Ortega", "Make one face, orient the last layer, then fix both layers at once.", "12 algorithms", "Typical 5–10 s", Level.INTERMEDIATE,
            listOf("One face (not a full layer)", "OLL: the opposite face up (7 algorithms)", "PBL: both layers at once (5 algorithms)"),
            sample = Sample("Sune, one of Ortega’s 7 OLL cases", "R U R' U R U2 R'", size = 2)),
        SpeedMethod("CLL", "Build the first layer, then solve the whole last layer in one go.", "42 algorithms", "Typical 3–5 s", Level.ADVANCED,
            listOf("First layer", "One algorithm for the whole last layer")),
        SpeedMethod("EG-1 and EG-2", "Solve from a face that isn’t a full layer. Fewer moves, more recognition.", "84 more algorithms", "Sub-3 s", Level.PRO,
            listOf("One face", "Recognise the bottom layer too", "One algorithm finishes both layers")),
    )

    val fourByFour = listOf(
        SpeedMethod("Reduction", "Make the centres, pair up the edges, then solve it like a 3×3.", "2 parity fixes", "Typical 3–5 min", Level.BEGINNER,
            listOf("Six centres", "Twelve edge pairs", "Solve as a 3×3", "Fix OLL or PLL parity if it comes up"), link = MethodLink.LEARN, lessonSize = 4,
            sample = Sample("Moving centre pieces with an inner slice", "r U r'", size = 4)),
        SpeedMethod("Yau", "Two opposite centres, three cross edges, the other centres, then edges. The usual speed method.", "Parity + 3×3", "Typical 1–2 min", Level.INTERMEDIATE,
            listOf("White and yellow centres", "Three cross edges", "The last four centres", "Last cross edge, then the rest of the edges", "Solve as a 3×3"),
            sample = Sample("PLL parity, needed in every 4×4 method", "r2 U2 r2 Uw2 r2 Uw2", size = 4)),
        SpeedMethod("Fast edge pairing", "Pair edges three at a time and finish with a quick last-two-edges set.", "L2E cases", "Sub-1 min", Level.ADVANCED,
            listOf("Pair edges in threes", "Last two edges with a set of short cases"),
            sample = Sample("Pairing an edge across a slice", "Dw R F' U R' F Dw'", size = 4)),
        SpeedMethod("Hoya and Yau-Hoya", "Build a cross early with the centres, for fewer rotations at top level.", "Full CFOP", "Sub-40 s", Level.PRO,
            listOf("Centres and cross together", "Edges", "Full CFOP")),
    )

    fun forSize(n: Int): List<SpeedMethod> = when (n) { 2 -> twoByTwo; 4 -> fourByFour; else -> threeByThree }

    fun intro(n: Int): String = when (n) {
        2 -> "Most 2×2 solvers learn Ortega first, then CLL. EG is what the fastest use."
        4 -> "Bigger cubes are reduced to a 3×3, then solved as one. The new part is parity."
        else -> "CFOP is the path most speedcubers take. Roux and ZZ are strong alternatives with fewer algorithms or fewer rotations."
    }

    /** How many of [method]'s cases are learned, or null when it isn't tracked. */
    /**
     * Whether a method counts as done: every algorithm case learned or, for a method the Learn tab
     * teaches, every lesson of its size finished. Untracked methods are never done.
     */
    fun isDone(method: SpeedMethod, learned: Set<String>, doneLessons: Set<String>): Boolean {
        progress(method, learned)?.let { return it.first == it.second }
        val n = method.lessonSize ?: return false
        val lessons = Lessons.forSize(n)
        return lessons.isNotEmpty() && lessons.all { it.id in doneLessons }
    }

    fun progress(method: SpeedMethod, learned: Set<String>): Pair<Int, Int>? =
        if (method.ids.isEmpty()) null else method.ids.count { it in learned } to method.ids.size

    /** One sample per CFOP stage, for the 3D previews on the method page. */
    fun cfopStageSample(stage: Char, full: Boolean): Sample = when (stage) {
        'C' -> Sample("Line an edge up, then turn it down", "U' F2")
        'F' -> Sample("Join a corner to its slot", "U R U' R'")
        'O' -> if (full) Sample("Sune, OLL 27", Algorithms.byId("OLL27")!!.algorithm) else Sample("Yellow cross from a line", Algorithms.byId("EO-line")!!.algorithm)
        else -> Sample("T-perm", Algorithms.byId("PLLT")!!.algorithm)
    }

    fun trainerFor(link: MethodLink): AlgSet? = when (link) {
        MethodLink.OLL_TRAINER -> AlgSet.OLL
        MethodLink.PLL_TRAINER -> AlgSet.PLL
        else -> null
    }
}
