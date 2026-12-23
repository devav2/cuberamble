package com.cuberamble.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cuberamble.app.view.ArrowScale
import com.cuberamble.app.view.DemoSpeed
import com.cuberamble.app.view.LearningRules
import com.cuberamble.app.view.Resume
import com.cuberamble.engine.AlgCase
import com.cuberamble.engine.AlgSet
import com.cuberamble.engine.Colour
import com.cuberamble.engine.Stage
import com.cuberamble.engine.Step
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Face
import com.cuberamble.engine.Prepared
import com.cuberamble.engine.Rgb
import com.cuberamble.engine.PieceResolver
import com.cuberamble.engine.ScanResult
import com.cuberamble.engine.SolveMode
import com.cuberamble.engine.SolveResult
import com.cuberamble.engine.Solution
import com.cuberamble.engine.Solver
import com.cuberamble.engine.Trip
import com.cuberamble.engine.Move
import com.cuberamble.engine.MovePlan
import com.cuberamble.engine.Penalty
import com.cuberamble.engine.PieceGoal
import com.cuberamble.engine.PieceMover
import com.cuberamble.engine.Scrambler
import com.cuberamble.engine.Solve
import com.cuberamble.engine.TimeStats
import com.cuberamble.engine.notation
import com.cuberamble.engine.Validator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data object Scan : Screen
    data object Check : Screen
    data object Solution : Screen
    data object Coach : Screen
    data object Learn : Screen
    data object Notation : Screen
    data class Lesson(val lesson: LessonData) : Screen
    data object Journeys : Screen
    data object PickPieces : Screen
    data object Timer : Screen
    data object Stats : Screen
    data object ScrambleGuide : Screen
    data class Journey(val trip: Trip) : Screen
    data object Speed : Screen
    data object Settings : Screen
    /** The layer-by-layer demo for an [n]×[n] cube, opened at [step] (0-based). */
    data class StepDemo(val n: Int, val step: Int = 0) : Screen
    data object Method : Screen
    data class Trainer(val set: AlgSet) : Screen
    data class Drill(val set: AlgSet) : Screen
}

/** How quickly moves play. [lookMs] shows the layer before it turns, [turnMs] is the turn itself. */

/** Holds all app state in one place so rotation and back navigation never lose a cube. */
class AppModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("cuberamble", Context.MODE_PRIVATE)

    private val stack = mutableStateListOf<Screen>(Screen.Home)
    val screen: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    var size by mutableStateOf(3)
        private set

    /** Colours under edit on Check colours, one list per face. */
    var faces by mutableStateOf(blank(3))
        private set
    var unsure by mutableStateOf(emptySet<Pair<Face, Int>>())
        private set

    var solving by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var solution by mutableStateOf<Solution?>(null)
        private set
    var coachStep by mutableStateOf(0)
        private set
    var verifying by mutableStateOf(false)
        private set
    var verifyMessage by mutableStateOf<String?>(null)
        private set

    /** Beginner-friendly playback settings, kept between launches. */
    var pace by mutableStateOf(Pace.entries.firstOrNull { it.name == prefs.getString("pace", null) } ?: Pace.SLOW)
        private set
    var waitForMe by mutableStateOf(prefs.getBoolean("waitForMe", true))
        private set
    var showLetters by mutableStateOf(prefs.getBoolean("showLetters", false))
        private set


    fun choosePace(p: Pace) { pace = p; prefs.edit().putString("pace", p.name).apply() }
    fun toggleWaitForMe() { waitForMe = !waitForMe; prefs.edit().putBoolean("waitForMe", waitForMe).apply() }
    fun toggleLetters() { showLetters = !showLetters; prefs.edit().putBoolean("showLetters", showLetters).apply() }

    /** Algorithm cases the person has marked as learned, by id (for example "PLLT"). */
    var learned by mutableStateOf(prefs.getStringSet("learned", emptySet())?.toSet() ?: emptySet())
        private set
    fun isLearned(case: AlgCase): Boolean = case.id in learned
    fun toggleLearned(case: AlgCase) {
        learned = if (case.id in learned) learned - case.id else learned + case.id
        prefs.edit().putStringSet("learned", learned).apply()
    }

    /** The algorithm being played on the solution player, when it came from the trainer. */
    var practice by mutableStateOf<AlgCase?>(null)
        private set

    /** Plays [case] on the cube: starts from the case and turns through its algorithm. */
    fun playAlgorithm(case: AlgCase) {
        solution = Solution(
            case.state.copy(),
            "Hold yellow on top and green in front.",
            listOf(Stage(case.name, "Do the algorithm until the top is " + (if (case.set == AlgSet.OLL) "all yellow." else "solved."),
                listOf(Step(case.name, case.playMoves, "", "", "")))),
        )
        practice = case
        go(Screen.Solution)
    }

    /** Size and thickness of the turn arrows on the cube, from 0.85 (thinner) to 1.55 (bolder). */
    var arrowScale by mutableStateOf(ArrowScale.snap(prefs.getFloat("arrowScale", ArrowScale.DEFAULT)))
        private set
    fun chooseArrowScale(v: Float) { arrowScale = ArrowScale.snap(v); prefs.edit().putFloat("arrowScale", arrowScale).apply() }

    /** The layer demo's speed, 0.5× to 2.5×. Until the person picks one it follows the playback pace. */
    val demoSpeed: Float get() = demoSpeedPicked?.let(DemoSpeed::snap) ?: DemoSpeed.forPace(pace)
    private var demoSpeedPicked by mutableStateOf(if (prefs.contains("demoSpeed")) prefs.getFloat("demoSpeed", 1f) else null)
    fun chooseDemoSpeed(v: Float) {
        val snapped = DemoSpeed.snap(v)
        demoSpeedPicked = snapped
        prefs.edit().putFloat("demoSpeed", snapped).apply()
    }

    /** A click on each turn and a chime when the demo solves the cube. */
    var turnSounds by mutableStateOf(prefs.getBoolean("turnSounds", true))
        private set
    fun toggleTurnSounds() { turnSounds = !turnSounds; prefs.edit().putBoolean("turnSounds", turnSounds).apply() }

    /** Dim the pieces the current demo step isn't about. Off by default, so every colour shows. */
    var demoFocus by mutableStateOf(prefs.getBoolean("demoFocus", false))
        private set
    fun toggleDemoFocus() { demoFocus = !demoFocus; prefs.edit().putBoolean("demoFocus", demoFocus).apply() }

    /** The trip for the Coach's current step, when that step places one piece. */
    fun coachTrip(): Trip? {
        val (stage, step) = coachSteps.getOrNull(coachStep) ?: return null
        val piece = step.piece ?: return null
        val start = coachCube() ?: return null
        return Trip.of(stage.title, start, step.moves, listOf(piece))
    }

    private var doneLessons by mutableStateOf(prefs.getStringSet("done", emptySet()).orEmpty().toSet())

    init {
        viewModelScope.launch(Dispatchers.Default) { Solver.warmUp(sizes = setOf(2, 3)) }
    }

    private fun blank(n: Int) = Face.entries.associateWith { f ->
        List(n * n) { Cube.SCAN_FRAME.getValue(f) }
    }

    fun go(s: Screen) { stack.add(s) }

    fun back() {
        if (stack.size > 1) {
            if (work?.isActive == true) cancelWork()
            stack.removeAt(stack.size - 1)
        }
    }

    private fun replaceTop(s: Screen) { stack[stack.size - 1] = s }

    fun home() { cancelWork(); stack.clear(); stack.add(Screen.Home) }

    /** Bottom tabs sit on top of Home, so Back from a tab returns there. */
    fun tab(s: Screen) { stack.clear(); stack.add(Screen.Home); if (s != Screen.Home) stack.add(s) }

    private var fourWarm = false

    /** The 4×4 tables are large, so they are only built once a 4×4 is chosen. */
    private fun warmFourByFour() {
        if (fourWarm) return
        fourWarm = true
        viewModelScope.launch(Dispatchers.Default) { Solver.warmUp(sizes = setOf(4)) }
    }

    /** Work started from one screen (reading a scan, fixing colours, solving, planning). */
    private var work: kotlinx.coroutines.Job? = null

    /** Stops that work, so its result can't land on a different screen or cube size. */
    private fun cancelWork() {
        work?.cancel()
        work = null
        solving = false
        planning = false
    }

    fun chooseSize(n: Int) {
        if (n == size) return
        cancelWork()
        if (n == 4) warmFourByFour()
        size = n
        faces = blank(n)
        unsure = emptySet()
        problem = null
    }

    fun startScan() { verifying = false; go(Screen.Scan) }

    /** Leaves Check colours and starts the camera again from the first side. */
    fun rescan() { problem = null; notice = null; replaceTop(Screen.Scan) }

    /** Types the colours in by hand. [verify] keeps checking the cube against the Coach plan. */
    fun startManual(verify: Boolean = false) {
        verifying = verify
        faces = blank(size)
        unsure = emptySet()
        problem = null
        notice = null
        go(Screen.Check)
    }

    fun verifyCube() { verifying = true; verifyMessage = null; go(Screen.Scan) }

    fun paint(face: Face, index: Int, colour: Colour) {
        faces = faces + (face to faces.getValue(face).toMutableList().also { it[index] = colour })
        unsure = unsure - (face to index)
        problem = null
        notice = null
    }

    /** Called with samples in storage order (U R F D L B) once all six faces are captured. */
    fun finishScan(samples: Map<Face, List<Rgb>>) {
        if (solving) return
        val n = size
        val area = n * n
        if (Face.entries.any { samples[it]?.size != area }) {
            problem = "A side is missing. Scan all six sides first."
            return
        }
        val flat = Face.entries.flatMap { samples.getValue(it) }
        val anchors = if (n % 2 == 1) {
            Face.entries.associate { f -> f.ordinal * area + area / 2 to Cube.SCAN_FRAME.getValue(f) }
        } else {
            emptyMap()
        }
        solving = true
        problem = null
        val from = stack.last()
        work = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { PieceResolver.resolve(n, flat, anchors) }
            solving = false
            if (size != n || stack.last() != from) return@launch
            show(result)
            replaceTop(Screen.Check)
        }
    }

    private fun show(result: ScanResult) {
        faces = result.faces
        unsure = result.unsure
        notice = when {
            !result.valid -> null
            result.corrected == 0 -> null
            else -> "${result.corrected} stickers were corrected to make a real cube. Compare the dashed ones with your cube."
        }
    }

    /** Asks the engine to find the nearest real cube to the colours on screen. */
    fun autoFix() {
        if (solving) return
        val cube = currentCube()
        val from = stack.last()
        solving = true
        work = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { PieceResolver.repair(cube) }
            solving = false
            if (size != cube.n || stack.last() != from) return@launch
            if (result.valid) { problem = null; show(result) } else {
                problem = "I couldn't find a real cube close to these colours. Please scan again."
            }
        }
    }

    private fun currentCube(): Cube = Cube.of(size, faces)

    /** The cube on Check colours, exactly as the person holds it. */
    fun enteredCube(): Cube = currentCube()

    // ---- Move pieces where I want ----

    var planning by mutableStateOf(false)
        private set
    var planProblem by mutableStateOf<String?>(null)
        private set
    /** Stickers and pieces the last plan was asked to keep in place. */
    var lastPlanKept by mutableStateOf(0)
        private set
    var lastPlanKeptPieces by mutableStateOf(0)
        private set

    fun clearPlanProblem() { planProblem = null }

    fun planMoves(goals: List<PieceGoal>, keep: Boolean) {
        if (planning) return
        val cube = currentCube()
        if (Validator.prepare(cube) is Prepared.Invalid) {
            planProblem = "These colours don't make a real cube yet. Check them first."
            return
        }
        planning = true
        planProblem = null
        val from = stack.last()
        work = viewModelScope.launch {
            val plan = withContext(Dispatchers.Default) { PieceMover.plan(cube, goals, keep) }
            planning = false
            if (size != cube.n || stack.last() != from) return@launch
            when (plan) {
                is MovePlan.Found -> {
                    lastPlanKept = plan.kept
                    lastPlanKeptPieces = plan.keptPieces
                    go(Screen.Journey(plan.trip))
                }
                is MovePlan.NotFound -> planProblem = plan.message
            }
        }
    }

    // ---- Timer ----

    var timerSize by mutableStateOf(prefs.getInt("timerSize", 3))
        private set
    var inspection by mutableStateOf(prefs.getBoolean("inspection", true))
        private set
    var scramble by mutableStateOf<List<Move>?>(null)
        private set
    var solves by mutableStateOf(loadSolves(prefs.getInt("timerSize", 3)))
        private set
    /** Set by the scramble guide so the timer begins inspection on arrival. */
    var inspectOnReturn by mutableStateOf(false)

    private var scrambleJob: kotlinx.coroutines.Job? = null

    fun newScramble() {
        val n = timerSize
        scramble = null
        scrambleJob?.cancel()
        scrambleJob = viewModelScope.launch {
            val moves = withContext(Dispatchers.Default) { Scrambler.scramble(n) }
            if (n == timerSize) scramble = moves
        }
    }

    fun chooseTimerSize(n: Int) {
        if (n == timerSize) return
        timerSize = n
        prefs.edit().putInt("timerSize", n).apply()
        solves = loadSolves(n)
        newScramble()
    }

    fun toggleInspection() { inspection = !inspection; prefs.edit().putBoolean("inspection", inspection).apply() }

    fun addSolve(ms: Long, penalty: Penalty) {
        val text = scramble?.notation().orEmpty()
        solves = solves + Solve(ms, penalty, text, System.currentTimeMillis())
        saveSolves()
        newScramble()
    }

    fun setPenalty(index: Int, p: Penalty, n: Int = timerSize) {
        val list = solvesFor(n).toMutableList()
        val s = list.getOrNull(index) ?: return
        list[index] = s.copy(penalty = if (s.penalty == p) Penalty.NONE else p)
        writeSolves(n, list)
    }

    fun deleteSolve(index: Int, n: Int = timerSize) {
        val list = solvesFor(n)
        if (index !in list.indices) return
        writeSolves(n, list.filterIndexed { i, _ -> i != index })
    }

    /** Average of the last five timed solves for an [n]×[n] cube, ready to show, or null with too few. */
    fun averageOf5(n: Int): String? = ao5Cache.getOrPut(n) {
        TimeStats.average(loadSolves(n), 5)?.takeIf { it != Long.MAX_VALUE }?.let { TimeStats.format(it) }
    }

    /** Ao5 per size, worked out once and dropped whenever solves change, so screens don't reread storage. */
    private val ao5Cache = HashMap<Int, String?>()

    /** Solves for any size, for the stats screen, without changing the timer's own size. */
    fun solvesFor(n: Int): List<Solve> {
        statsVersion // read so screens showing another size redraw after an edit
        return if (n == timerSize) solves else loadSolves(n)
    }

    private var statsVersion by mutableStateOf(0)

    private fun loadSolves(n: Int): List<Solve> =
        prefs.getString("solves$n", "").orEmpty().lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split('|')
            if (f.size < 4) null else runCatching { Solve(f[0].toLong(), Penalty.valueOf(f[1]), f[2], f[3].toLong()) }.getOrNull()
        }

    private fun saveSolves() = writeSolves(timerSize, solves)

    private fun writeSolves(n: Int, list: List<Solve>) {
        prefs.edit().putString("solves$n", list.joinToString("\n") { "${it.ms}|${it.penalty.name}|${it.scramble}|${it.at}" }).apply()
        ao5Cache.remove(n)
        if (n == timerSize) solves = list
        statsVersion += 1
    }

    /** Solves as CSV for sharing. */
    fun solvesCsv(n: Int = timerSize): String = buildString {
        append("number,time,penalty,result,scramble,date\n")
        solvesFor(n).forEachIndexed { i, s ->
            append("${i + 1},${TimeStats.format(s.ms)},${s.penalty.name},${TimeStats.format(s.result ?: Long.MAX_VALUE)},\"${s.scramble}\",${java.time.Instant.ofEpochMilli(s.at)}\n")
        }
    }

    /** Solves what's on Check colours. In verify mode it compares with the plan first. */
    fun solveEntered(mode: SolveMode = SolveMode.FASTEST) {
        if (verifying) { compareWithPlan(); return }
        run(currentCube(), mode) { go(if (mode == SolveMode.TEACH) Screen.Coach else Screen.Solution) }
    }

    fun switchMode(mode: SolveMode) {
        run(currentCube(), mode) {
            replaceTop(if (mode == SolveMode.TEACH) Screen.Coach else Screen.Solution)
        }
    }

    private fun run(cube: Cube, mode: SolveMode, then: () -> Unit) {
        if (solving) return
        solving = true
        problem = null
        val from = stack.last()
        work = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { Solver.solve(cube, mode) }
            solving = false
            if (size != cube.n || stack.last() != from) return@launch
            when (result) {
                is SolveResult.Failed -> problem = result.problem.message
                is SolveResult.Solved -> {
                    solution = result.solution
                    practice = null
                    coachStep = 0
                    then()
                }
            }
        }
    }

    val coachSteps get() = solution?.stages.orEmpty().flatMap { stage -> stage.steps.map { stage to it } }

    /** The cube as it should look at the start of the current Coach step. */
    fun coachCube(): Cube? {
        val plan = solution ?: return null
        val cube = plan.start.copy()
        coachSteps.take(coachStep).forEach { (_, s) -> cube.apply(s.moves) }
        return cube
    }

    fun nextCoachStep() { coachStep = (coachStep + 1).coerceAtMost(coachSteps.size) }
    fun previousCoachStep() { coachStep = (coachStep - 1).coerceAtLeast(0) }

    private fun compareWithPlan() {
        val prepared = Validator.prepare(currentCube())
        if (prepared is Prepared.Invalid) { problem = prepared.problem.message; return }
        val scanned = (prepared as Prepared.Ready).cube
        val steps = coachSteps
        // The person may have finished this step, or still be on it.
        val cube = coachCube() ?: return
        val afterStep = cube.copy().apply(steps.getOrNull(coachStep)?.second?.moves.orEmpty())
        verifying = false
        when (scanned) {
            afterStep -> { nextCoachStep(); verifyMessage = "That matches. On to the next step."; popToCoach() }
            cube -> { verifyMessage = "Your cube is still at the start of this step."; popToCoach() }
            else -> run(currentCube(), SolveMode.TEACH) {
                verifyMessage = "Your cube had moved off the plan, so I made a new one from here."
                popToCoach()
            }
        }
    }

    private fun popToCoach() { while (stack.size > 1 && stack.last() != Screen.Coach) stack.removeAt(stack.size - 1) }

    fun clearVerifyMessage() { verifyMessage = null }

    fun isDone(lesson: LessonData) = lesson.id in doneLessons

    fun markDone(lesson: LessonData) {
        doneLessons = doneLessons + lesson.id
        val e = prefs.edit().putStringSet("done", doneLessons)
        if (lessonInProgress == lesson.id) { lessonInProgress = null; e.remove("lessonInProgress") }
        e.apply()
    }

    /** The lesson left part-way, if any, and the move reached. Home offers it as "Continue learning". */
    private var lessonInProgress by mutableStateOf(prefs.getString("lessonInProgress", null))
    private var lessonStep by mutableStateOf(prefs.getInt("lessonStep", 0))

    fun resumeLesson(): Resume? = LearningRules.resume(lessonInProgress, lessonStep, doneLessons, Lessons.all)

    /** Where to start [lesson]: the saved move if it's the one in progress, else the beginning. */
    fun startStep(lesson: LessonData): Int = resumeLesson()?.takeIf { it.lesson.id == lesson.id }?.step ?: 0

    fun noteLessonStep(lesson: LessonData, step: Int) {
        val keep = LearningRules.remember(lesson, step)
        if (keep != null) {
            lessonInProgress = keep; lessonStep = step
            prefs.edit().putString("lessonInProgress", keep).putInt("lessonStep", step).apply()
        } else if (lessonInProgress == lesson.id && step > 0) {
            lessonInProgress = null
            prefs.edit().remove("lessonInProgress").apply()
        }
    }

    /** Settings: start the lessons again from scratch. */
    fun resetLessons() {
        doneLessons = emptySet(); lessonInProgress = null
        prefs.edit().remove("done").remove("lessonInProgress").remove("lessonStep").apply()
    }

    /** Settings: clear every algorithm marked as learned. */
    fun resetLearned() {
        learned = emptySet()
        prefs.edit().remove("learned").apply()
    }

    /** Settings: forget all timed solves for every cube size. */
    fun clearAllSolves() {
        prefs.edit().apply { listOf(2, 3, 4).forEach { remove("solves$it") } }.apply()
        ao5Cache.clear()
        solves = emptyList()
        statsVersion += 1
    }

    val doneLessonCount: Int get() = doneLessons.size
    val doneLessonIds: Set<String> get() = doneLessons
}
