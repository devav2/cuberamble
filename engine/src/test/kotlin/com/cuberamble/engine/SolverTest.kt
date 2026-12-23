package com.cuberamble.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SolverTest {
    private fun scramble(n: Int, rnd: Random, length: Int = 40): Cube {
        val c = Cube.solved(n, Cube.SCAN_FRAME)
        repeat(length) {
            val face = Face.entries[rnd.nextInt(6)]
            val depth = if (n == 4 && rnd.nextBoolean()) 2 else 1
            c.apply(Move(face, rnd.nextInt(3) + 1, depth))
        }
        return c
    }

    private fun check(n: Int, mode: SolveMode, runs: Int, seed: Int): Int {
        val rnd = Random(seed)
        var longest = 0
        repeat(runs) {
            val input = scramble(n, rnd)
            val result = Solver.solve(input, mode)
            assertTrue("failed: $result", result is SolveResult.Solved)
            val plan = (result as SolveResult.Solved).solution
            val end = plan.start.copy().apply(plan.moves)
            assertTrue("not solved $n $mode: $input", end.isSolved())
            longest = maxOf(longest, plan.moves.size)
        }
        println("  $n×$n $mode longest $longest moves")
        return longest
    }

    @Test fun faceTurnsHaveOrderFour() {
        for (n in 2..4) for (f in Face.entries) {
            val c = Cube.solved(n)
            repeat(4) { c.apply(Move(f, 1)) }
            assertEquals(Cube.solved(n), c)
        }
    }

    @Test fun sexyMoveHasOrderSix() {
        for (n in 2..4) {
            val c = Cube.solved(n)
            repeat(6) { c.apply("R U R' U'") }
            assertEquals(Cube.solved(n), c)
        }
    }

    @Test fun simplifyMergesAndCancels() {
        assertEquals("U2", simplify(parseMoves("U U")).notation())
        assertEquals("", simplify(parseMoves("R R'")).notation())
        assertEquals("U'", simplify(parseMoves("U2 U")).notation())
    }

    @Test fun solves2x2Fastest() { assertTrue(check(2, SolveMode.FASTEST, 300, 1) <= 11) }
    @Test fun solves2x2Teach() { check(2, SolveMode.TEACH, 300, 2) }
    @Test fun solves3x3Fastest() { assertTrue(check(3, SolveMode.FASTEST, 100, 3) <= 24) }
    @Test fun solves3x3Teach() { check(3, SolveMode.TEACH, 300, 4) }
    @Test fun solves4x4Fastest() { check(4, SolveMode.FASTEST, 25, 5) }
    @Test fun solves4x4Teach() { check(4, SolveMode.TEACH, 25, 6) }

    @Test fun rejectsTwistedCorner() {
        val c = Cube.solved(3)
        val corner = Cubie.CORNERS[0]
        val s = c.stickers
        val t = s[corner[0]]; s[corner[0]] = s[corner[1]]; s[corner[1]] = s[corner[2]]; s[corner[2]] = t
        assertTrue(Validator.prepare(c) is Prepared.Invalid)
    }

    @Test fun rejectsFlippedEdge() {
        val c = Cube.solved(3)
        val e = Cubie.EDGES[0]
        val t = c.stickers[e[0]]; c.stickers[e[0]] = c.stickers[e[1]]; c.stickers[e[1]] = t
        assertTrue(Validator.prepare(c) is Prepared.Invalid)
    }

    @Test fun rejectsSwappedEdges() {
        val c = Cube.solved(3).apply("R U R' U'")
        val e1 = Cubie.EDGES[0]; val e2 = Cubie.EDGES[1]
        for (i in 0..1) { val t = c.stickers[e1[i]]; c.stickers[e1[i]] = c.stickers[e2[i]]; c.stickers[e2[i]] = t }
        assertFalse(Validator.prepare(c) is Prepared.Ready)
    }

    @Test fun rejectsWrongColourCount() {
        val c = Cube.solved(3)
        c.stickers[0] = Colour.RED.ordinal.toByte()
        val p = Validator.prepare(c)
        assertTrue(p is Prepared.Invalid)
        assertTrue((p as Prepared.Invalid).problem.message.contains("should have 9"))
    }

    @Test fun acceptsEveryHoldingOrientation() {
        val base = scramble(3, Random(9))
        for (m in listOf("", "Rw", "Fw2").map { parseMoves(it).map { x -> x.copy(depth = 3) } }) {
            assertNotNull((Solver.solve(base.copy().apply(m), SolveMode.FASTEST) as? SolveResult.Solved))
        }
    }

    @Test fun coloursResolveUnderTintedLight() {
        val rnd = Random(11)
        val cube = scramble(3, rnd)
        val base = mapOf(
            Colour.WHITE to Rgb(205, 200, 180), Colour.YELLOW to Rgb(215, 190, 40), Colour.RED to Rgb(170, 40, 35),
            Colour.ORANGE to Rgb(215, 100, 35), Colour.BLUE to Rgb(35, 70, 150), Colour.GREEN to Rgb(40, 140, 70),
        )
        fun noise(v: Int) = (v + rnd.nextInt(-12, 13)).coerceIn(0, 255)
        val samples = (0 until 54).map { i -> base.getValue(cube.colourAt(i)).let { Rgb(noise(it.r), noise(it.g), noise(it.b)) } }
        val anchors = (0 until 6).associate { f -> f * 9 + 4 to cube.colourAt(f * 9 + 4) }
        val out = ColourResolver.resolve(3, samples, anchors)
        assertEquals((0 until 54).map { cube.colourAt(it) }, out.map { it.colour })
    }

    // Sticker colours as a phone camera tends to report them, with channel gains for each light.
    private val lights = mapOf(
        "daylight" to floatArrayOf(1f, 1f, 1f),
        "warm bulb" to floatArrayOf(1.08f, 0.98f, 0.72f),
        "cool led" to floatArrayOf(0.9f, 1f, 1.1f),
        "dim" to floatArrayOf(0.55f, 0.55f, 0.52f),
    )
    private val seen = mapOf(
        Colour.WHITE to Rgb(215, 218, 212), Colour.YELLOW to Rgb(222, 205, 50), Colour.RED to Rgb(178, 32, 38),
        Colour.ORANGE to Rgb(228, 105, 32), Colour.BLUE to Rgb(28, 72, 170), Colour.GREEN to Rgb(30, 150, 80),
    )

    private fun photo(c: Colour, gain: FloatArray, rnd: Random, noise: Int = 10): Rgb {
        val b = seen.getValue(c)
        fun ch(v: Int, g: Float) = (v * g + rnd.nextInt(-noise, noise + 1)).toInt().coerceIn(0, 255)
        return Rgb(ch(b.r, gain[0]), ch(b.g, gain[1]), ch(b.b, gain[2]))
    }

    @Test fun classifierReadsEveryColourFamilyInEveryLight() {
        val rnd = Random(21)
        for ((name, gain) in lights) for (c in Colour.entries) repeat(200) {
            val read = StickerClassifier.read(photo(c, gain, rnd))
            assertNotNull(read)
            assertEquals("$name $c", "$name ${if (StickerClassifier.family(c) == StickerClassifier.family(read!!)) c else read}")
        }
    }

    @Test fun wholeCubeResolvesInEveryLightWithoutAnchors() {
        val rnd = Random(22)
        for ((_, gain) in lights) for (n in 2..4) repeat(30) {
            val cube = scramble(n, rnd)
            // Kept samples are averages over several frames, so they carry less noise.
            val samples = (0 until 6 * n * n).map { photo(cube.colourAt(it), gain, rnd, 4) }
            val anchors = if (n == 3) (0 until 6).associate { f -> f * 9 + 4 to cube.colourAt(f * 9 + 4) } else emptyMap()
            val out = ColourResolver.resolve(n, samples, anchors)
            assertEquals((0 until 6 * n * n).map { cube.colourAt(it) }, out.map { it.colour })
        }
    }

    @Test fun faceLocksAfterSteadyFramesOnly() {
        val rnd = Random(23)
        val cube = scramble(3, rnd)
        val face = cube.faceColours(Face.F)
        val lock = FaceLock(3, expectedCentre = face[4])
        fun frame() = face.map { CellSample(photo(it, lights.getValue("daylight"), rnd), 10) }
        val readings = List(12) { lock.offer(frame()) }
        assertFalse(readings[5].hint == ScanHint.LOCKED)
        assertEquals(ScanHint.LOCKED, readings.last().hint)
    }

    @Test fun faceRefusesWrongSideAndUnturnedCube() {
        val rnd = Random(24)
        val face = List(9) { Colour.GREEN }
        val frame = { face.map { CellSample(photo(it, lights.getValue("daylight"), rnd), 10) } }
        val wrong = FaceLock(3, expectedCentre = Colour.BLUE)
        assertEquals(ScanHint.WRONG_SIDE, List(12) { wrong.offer(frame()) }.last().hint)
        val same = FaceLock(3, previous = face)
        assertEquals(ScanHint.NOT_TURNED, List(12) { same.offer(frame()) }.last().hint)
    }

    @Test fun blackBackgroundIsNotACube() {
        val lock = FaceLock(3)
        val dark = List(9) { CellSample(Rgb(25, 25, 28), 8) }
        assertEquals(ScanHint.TOO_DARK, List(12) { lock.offer(dark) }.last().hint)
    }

    @Test fun repairFindsSidesHeldAtTheWrongAngle() {
        val rnd = Random(25)
        for (n in 2..4) repeat(5) {
            val cube = scramble(n, rnd)
            val truth = Face.entries.associateWith { cube.faceColours(it) }
            val turned = truth.toMutableMap()
            turned[Face.U] = ScanRepair.rotated(n, truth.getValue(Face.U), 1)
            turned[Face.D] = ScanRepair.rotated(n, truth.getValue(Face.D), 3)
            val fix = requireNotNull(ScanRepair.find(n, turned))
            val fixed = Cube.of(n, turned.mapValues { (f, l) -> ScanRepair.rotated(n, l, fix.getValue(f)) })
            assertTrue(Validator.prepare(fixed) is Prepared.Ready)
        }
    }

    @Test fun rotatedIndexMatchesRotatedColours() {
        val list = Colour.entries.take(4)
        val turned = ScanRepair.rotated(2, list, 1)
        list.indices.forEach { assertEquals(list[it], turned[ScanRepair.rotatedIndex(2, it, 1)]) }
    }

    private fun scanOf(cube: Cube, gain: FloatArray, rnd: Random, wrong: Int, turnsU: Int, turnsD: Int): List<Rgb> {
        val n = cube.n
        val faces = Face.entries.associateWith { cube.faceColours(it) }.toMutableMap()
        faces[Face.U] = ScanRepair.rotated(n, faces.getValue(Face.U), turnsU)
        faces[Face.D] = ScanRepair.rotated(n, faces.getValue(Face.D), turnsD)
        val colours = Face.entries.flatMap { faces.getValue(it) }.toMutableList()
        repeat(wrong) {
            val i = rnd.nextInt(colours.size)
            if (n % 2 == 0 || i % 9 != 4) colours[i] = Colour.entries[rnd.nextInt(6)]
        }
        return colours.map { photo(it, gain, rnd, 4) }
    }

    private fun anchorsOf(cube: Cube) =
        if (cube.n == 3) (0 until 6).associate { f -> f * 9 + 4 to cube.colourAt(f * 9 + 4) } else emptyMap()

    @Test fun cleanScansRecoverSidesHeldAtAnyAngle() {
        val rnd = Random(31)
        for (n in 2..4) repeat(15) {
            val cube = scramble(n, rnd)
            val gain = lights.values.toList()[rnd.nextInt(lights.size)]
            val out = PieceResolver.resolve(n, scanOf(cube, gain, rnd, 0, 1, 3), anchorsOf(cube))
            assertEquals(cube, Cube.of(n, out.faces))
        }
    }

    @Test fun misreadScansStillBecomeRealCubes() {
        val rnd = Random(33)
        var valid = 0; var total = 0
        for (n in 2..4) repeat(15) {
            val cube = scramble(n, rnd)
            val out = PieceResolver.resolve(n, scanOf(cube, lights.getValue("daylight"), rnd, 2, 1, 3), anchorsOf(cube))
            total++
            if (out.valid) valid++
        }
        assertTrue("only $valid of $total", valid >= total * 9 / 10)
    }

    @Test fun repairFixesImpossibleColoursOnScreen() {
        val rnd = Random(32)
        val cube = scramble(4, rnd)
        val broken = cube.copy()
        val u = Face.U.ordinal * 16
        val a = broken.stickers[u]; broken.stickers[u] = broken.stickers[u + 5]; broken.stickers[u + 5] = a
        val out = PieceResolver.repair(broken)
        assertTrue(out.valid)
    }

    @Test fun plainDirectionsMatchWhereFrontStickersGo() {
        val c = Cube.solved(3)
        fun goesTo(index: Int, move: String): Face = Face.entries[Tracker.trace(3, intArrayOf(index), parseMoves(move))[0] / 9]
        val f = Face.F.ordinal * 9
        val u = Face.U.ordinal * 9
        assertEquals(Face.L, goesTo(f + 1, "U")); assertEquals(Arrow.LEFT, parseMoves("U")[0].plain.arrow)
        assertEquals(Face.R, goesTo(f + 7, "D")); assertEquals(Arrow.RIGHT, parseMoves("D")[0].plain.arrow)
        assertEquals(Face.U, goesTo(f + 5, "R")); assertEquals(Arrow.UP, parseMoves("R")[0].plain.arrow)
        assertEquals(Face.D, goesTo(f + 3, "L")); assertEquals(Arrow.DOWN, parseMoves("L")[0].plain.arrow)
        assertEquals(Face.R, goesTo(u + 7, "F")); assertEquals(Arrow.CLOCKWISE, parseMoves("F")[0].plain.arrow)
        assertEquals(Face.L, goesTo(u + 1, "B")); assertEquals(Arrow.COUNTER_CLOCKWISE, parseMoves("B")[0].plain.arrow)
        assertEquals(Arrow.RIGHT, parseMoves("U'")[0].plain.arrow)
        assertTrue(parseMoves("U2")[0].plain.words.endsWith("twice"))
        assertTrue(c.isSolved())
    }

    @Test fun trackerAgreesWithStickerColours() {
        val rnd = Random(41)
        val cube = scramble(3, rnd)
        val moves = parseMoves("R U F' L2 D B'")
        val after = cube.copy().apply(moves)
        for (i in 0 until 54) {
            val to = Tracker.trace(3, intArrayOf(i), moves)[0]
            assertEquals(cube.colourAt(i), after.colourAt(to))
        }
    }

    @Test fun everyJourneyStartsAwayAndEndsHome() {
        for (j in Journeys.all) {
            val trip = j.trip()
            assertTrue("${j.id} has no piece", trip.home.isNotEmpty())
            assertFalse("${j.id} starts home", trip.from.zip(trip.home).all { (a, b) -> a.contentEquals(b) })
            assertTrue("${j.id} doesn't end home", trip.at(trip.moves.size).zip(trip.home).all { (a, b) -> a.contentEquals(b) })
            assertTrue(trip.cubeAt(trip.moves.size).isSolved())
            assertTrue("${j.id} route too short", trip.route().size >= 2)
            println("  ${j.id}: " + trip.route().joinToString(" > ") { it.first })
        }
    }

    @Test fun coachStepsKnowTheirPiece() {
        val rnd = Random(42)
        val cube = scramble(3, rnd)
        val plan = (Solver.solve(cube, SolveMode.TEACH) as SolveResult.Solved).solution
        var state = plan.start.copy()
        var checked = 0
        for (stage in plan.stages) for (step in stage.steps) {
            val piece = step.piece
            if (piece != null) {
                val trip = Trip.of(step.title, state, step.moves, listOf(piece))
                val after = state.copy().apply(step.moves)
                assertTrue(trip.at(step.moves.size)[0].contentEquals(piece))
                piece.forEach { assertEquals(Cube.solved(3).colourAt(it), after.colourAt(it)) }
                checked++
            }
            state = state.apply(step.moves)
        }
        assertTrue(checked >= 8)
    }

    @Test fun cubieRoundTrips() {
        val rnd = Random(51)
        repeat(50) {
            val cube = scramble(3, rnd).let { Validator.prepare(it) as Prepared.Ready }.cube
            assertEquals(cube, Cubie.toCube(Cubie.from(cube)!!))
        }
    }

    @Test fun scramblesAreValidAndReachTheirState() {
        val rnd = Random(52)
        repeat(20) {
            val moves = Scrambler.scramble(3, rnd)
            assertTrue(moves.size in 2..24)
            val cube = Cube.solved(3, Cube.SCAN_FRAME).apply(moves)
            assertTrue(Validator.prepare(cube) is Prepared.Ready)
            assertFalse(cube.isSolved())
        }
        repeat(50) {
            val moves = Scrambler.scramble(2, rnd)
            assertTrue(moves.size in 4..11)
            assertTrue(moves.all { it.face == Face.R || it.face == Face.U || it.face == Face.F })
        }
        val four = Scrambler.scramble(4, rnd)
        assertEquals(40, four.size)
        assertTrue(four.zipWithNext().none { (a, b) -> a.face == b.face })
    }

    @Test fun threeByThreeScramblesAreRandomState() {
        // A random state needs about 18 moves on average; random-move scrambles of 20 would too, so
        // check the spread of corner twist instead: every twist value should appear.
        val rnd = Random(53)
        val seen = HashSet<Int>()
        repeat(30) {
            val c = Validator.prepare(Cube.solved(3, Cube.SCAN_FRAME).apply(Scrambler.scramble(3, rnd))) as Prepared.Ready
            seen += Cubie.from(c.cube)!!.co[0]
        }
        assertEquals(3, seen.size)
    }

    @Test fun averagesFollowCompetitionRules() {
        fun s(ms: Long, p: Penalty = Penalty.NONE) = Solve(ms, p, "", 0)
        val five = listOf(s(10_000), s(12_000), s(11_000), s(30_000), s(9_000))
        assertEquals(11_000L, TimeStats.average(five, 5))
        // A DNF counts as the worst and is dropped: 10, 11 and 12 is wrong; 11, 12 and 30 remain.
        val oneDnf = five.take(4) + s(9_000, Penalty.DNF)
        assertEquals(17_666L, TimeStats.average(oneDnf, 5))
        val twoDnf = listOf(s(10_000, Penalty.DNF), s(12_000), s(11_000), s(30_000), s(9_000, Penalty.DNF))
        assertEquals(Long.MAX_VALUE, TimeStats.average(twoDnf, 5))
        assertEquals(12_000L, s(10_000, Penalty.PLUS_TWO).result)
        assertEquals("1:05.20", TimeStats.format(65_200))
        assertEquals("DNF", TimeStats.format(Long.MAX_VALUE))
        assertEquals(Penalty.PLUS_TWO, TimeStats.inspectionPenalty(16_000))
        assertEquals(Penalty.DNF, TimeStats.inspectionPenalty(17_500))
    }

    private fun randomGoal(cube: Cube, rnd: Random, exclude: Set<Int>): PieceGoal {
        val n = cube.n
        while (true) {
            val a = rnd.nextInt(6 * n * n); val b = rnd.nextInt(6 * n * n)
            if (a in exclude || b in exclude) continue
            if (PieceMover.canReach(n, a, b)) return PieceGoal(a, b)
        }
    }

    @Test fun pieceMoverPlacesPiecesAndKeepsFinishedOnes() {
        val rnd = Random(54)
        var found = 0; var total = 0
        for (n in 2..4) repeat(8) {
            val cube = scramble(n, rnd)
            val g1 = randomGoal(cube, rnd, emptySet())
            val used = (PieceMover.pieceOf(n, g1.from) + PieceMover.pieceOf(n, g1.to)).toSet()
            val g2 = randomGoal(cube, rnd, used)
            for (keep in listOf(false, true)) {
                val goals = if (n == 4) listOf(g1) else listOf(g1, g2)
                total++
                val t0 = System.currentTimeMillis()
                when (val plan = PieceMover.plan(cube, goals, keep)) {
                    is MovePlan.Found -> {
                        found++
                        val end = Tracker.trace(n, goals.map { it.from }.toIntArray(), plan.trip.moves)
                        goals.forEachIndexed { i, g -> assertEquals(g.to, end[i]) }
                        if (keep) {
                            val kept = PieceMover.inPlace(cube, goals.flatMap { (PieceMover.pieceOf(n, it.from) + PieceMover.pieceOf(n, it.to)).toList() }.toSet())
                            val after = cube.copy().apply(plan.trip.moves)
                            kept.forEach { assertEquals(cube.colourAt(it), after.colourAt(it)) }
                        }
                    }
                    is MovePlan.NotFound -> println("  not found n=$n keep=$keep: ${plan.message}")
                }
                val took = System.currentTimeMillis() - t0
                assertTrue("took $took ms", took < 8000)
            }
        }
        println("  piece plans found $found of $total")
        assertTrue(found >= total * 3 / 4)
    }

    @Test fun pieceMoverWorksOnNearlySolvedCubes() {
        val rnd = Random(55)
        var found = 0; var total = 0
        for (n in 2..3) repeat(12) {
            val cube = Cube.solved(n, Cube.SCAN_FRAME)
            repeat(3) { cube.apply(Move(Face.entries[rnd.nextInt(6)], rnd.nextInt(3) + 1)) }
            // Ask for a misplaced sticker to go home.
            val home = Cube.solved(n, Cube.SCAN_FRAME)
            val wrong = (0 until 6 * n * n).filter { PieceMover.movable(n, it) && cube.colourAt(it) != home.colourAt(it) }
            if (wrong.isEmpty()) return@repeat
            val a = wrong[rnd.nextInt(wrong.size)]
            val target = (0 until 6 * n * n).filter { PieceMover.canReach(n, a, it) && home.colourAt(it) == cube.colourAt(a) }
            if (target.isEmpty()) return@repeat
            total++
            val t0 = System.currentTimeMillis()
            val plan = PieceMover.plan(cube, listOf(PieceGoal(a, target[0])), keep = true)
            assertTrue(System.currentTimeMillis() - t0 < 8000)
            if (plan is MovePlan.Found) {
                found++
                assertEquals(target[0], Tracker.trace(n, intArrayOf(a), plan.trip.moves)[0])
                val kept = PieceMover.inPlace(cube, (PieceMover.pieceOf(n, a) + PieceMover.pieceOf(n, target[0])).toSet())
                val after = cube.copy().apply(plan.trip.moves)
                kept.forEach { assertEquals(cube.colourAt(it), after.colourAt(it)) }
            }
        }
        println("  nearly solved: found $found of $total")
        assertTrue(found >= total * 2 / 3)
    }
}
