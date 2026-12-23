package com.cuberamble.app.ui

import androidx.activity.compose.BackHandler
import android.content.Intent
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.Screen
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Face
import com.cuberamble.engine.Move
import com.cuberamble.engine.Penalty
import com.cuberamble.engine.TimeStats
import com.cuberamble.engine.notation
import com.cuberamble.engine.plain
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Phase { IDLE, INSPECTING, SOLVING, DONE }

/** How long a finger must rest on the pad before letting go starts the clock, as on a real timer. */
private const val HOLD_MS = 300L

@Composable
fun TimerScreen(model: AppModel) {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(model.timerSize) { if (model.scramble == null) model.newScramble() }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(Phase.IDLE) }
    var t0 by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(0L) }
    var inspectionPenalty by remember { mutableStateOf(Penalty.NONE) }
    var holding by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    var warned by remember { mutableIntStateOf(0) }
    var armJob by remember { mutableStateOf<Job?>(null) }

    fun startInspection() {
        phase = Phase.INSPECTING
        t0 = SystemClock.elapsedRealtime(); now = t0; warned = 0
    }
    fun startSolve() {
        val nowMs = SystemClock.elapsedRealtime()
        // Inspection that already started counts, even if the switch changes meanwhile.
        inspectionPenalty = if (phase == Phase.INSPECTING) TimeStats.inspectionPenalty(nowMs - t0) else Penalty.NONE
        phase = Phase.SOLVING
        t0 = nowMs; now = nowMs
    }
    fun stopSolve(penalty: Penalty = inspectionPenalty) {
        val ms = SystemClock.elapsedRealtime() - t0
        phase = Phase.DONE
        model.addSolve(ms, penalty)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Back during a solve keeps it as a DNF (change it under "Last solve"), and Back during
    // inspection just cancels it: neither leaves the screen and loses the attempt.
    BackHandler(enabled = phase == Phase.SOLVING || phase == Phase.INSPECTING) {
        armJob?.cancel(); holding = false; armed = false
        if (phase == Phase.SOLVING) stopSolve(Penalty.DNF) else phase = Phase.IDLE
    }

    LaunchedEffect(Unit) {
        if (model.inspectOnReturn) { model.inspectOnReturn = false; startInspection() }
    }
    LaunchedEffect(phase) {
        while (phase == Phase.SOLVING || phase == Phase.INSPECTING) {
            withFrameNanos { }
            now = SystemClock.elapsedRealtime()
            if (phase == Phase.INSPECTING) {
                val s = (now - t0) / 1000
                if (s >= 8 && warned < 1) { warned = 1; haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
                if (s >= 12 && warned < 2) { warned = 2; haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
            }
        }
    }

    val currentPhase by rememberUpdatedState(phase)
    val padColour by animateColorAsState(
        when {
            armed -> Color(0xFF1D3A27)
            holding -> Color(0xFF3A1F1F)
            phase == Phase.SOLVING -> Ink.Deep
            phase == Phase.INSPECTING && now - t0 >= 12_000 -> Color(0xFF3A1F1F)
            phase == Phase.INSPECTING && now - t0 >= 8_000 -> Color(0xFF3A3215)
            else -> Ink.Surface
        },
        label = "pad",
    )
    val solving = phase == Phase.SOLVING
    // While inspecting or solving, only the pad works: no scramble refresh, guide, stats, tabs or switches.
    val busy = solving || phase == Phase.INSPECTING
    val last = model.solves.lastOrNull()

    Column(Modifier.fillMaxSize().background(if (solving) Ink.Deep else Ink.Ground).safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!busy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Segmented(listOf("2×2", "3×3", "4×4"), model.timerSize - 2, {
                        model.chooseTimerSize(it + 2); phase = Phase.IDLE
                    }, Modifier.weight(1f))
                    Row(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(Ink.Surface)
                            .clickable(role = Role.Button) { model.go(Screen.Stats) }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GlyphIcon(Glyph.Chart, size = 18.dp)
                        Text("Stats", style = bodyStyle(14, FontWeight.Bold))
                    }
                    IconAction(Glyph.Gear, "Settings", { model.go(Screen.Settings) })
                }
                ScrambleCard(model)
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(padColour)
                    .semantics {
                        contentDescription = when (phase) {
                            Phase.SOLVING -> "Timer running. Tap to stop."
                            Phase.INSPECTING -> "Inspecting. Hold, then let go to start."
                            else -> if (model.inspection) "Tap to start inspection" else "Hold, then let go to start"
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            when (currentPhase) {
                                Phase.SOLVING -> { stopSolve(); tryAwaitRelease() }
                                // No scramble yet: nothing to time.
                                Phase.IDLE, Phase.DONE -> if (model.scramble == null) {
                                    tryAwaitRelease()
                                } else if (model.inspection) {
                                    if (tryAwaitRelease() && model.scramble != null) startInspection()
                                } else {
                                    holding = true
                                    armJob = scope.launch { delay(HOLD_MS); armed = true }
                                    val released = tryAwaitRelease()
                                    armJob?.cancel()
                                    if (released && armed) startSolve()
                                    holding = false; armed = false
                                }
                                Phase.INSPECTING -> {
                                    holding = true
                                    armJob = scope.launch { delay(HOLD_MS); armed = true }
                                    val released = tryAwaitRelease()
                                    armJob?.cancel()
                                    if (released && armed) startSolve()
                                    holding = false; armed = false
                                }
                            }
                        })
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val inspectMs = now - t0
                    val (label, big, hint) = when (phase) {
                        Phase.IDLE -> Triple(
                            if (model.scramble == null) "Preparing scramble" else "Ready",
                            "0.00",
                            if (model.inspection) "Tap to start inspection" else "Hold until green, then let go",
                        )
                        Phase.INSPECTING -> Triple(
                            "Inspection",
                            when {
                                inspectMs < 15_000 -> "${15 - inspectMs / 1000}"
                                inspectMs < 17_000 -> "+2"
                                else -> "DNF"
                            },
                            when {
                                armed -> "Let go to start"
                                holding -> "Keep holding…"
                                inspectMs >= 12_000 -> "12 seconds"
                                inspectMs >= 8_000 -> "8 seconds"
                                else -> "Hold until green, then let go"
                            },
                        )
                        Phase.SOLVING -> Triple("Solving", TimeStats.format(now - t0), "Tap anywhere to stop")
                        Phase.DONE -> Triple(
                            when (last?.penalty) { Penalty.PLUS_TWO -> "Solved · +2"; Penalty.DNF -> "Did not finish"; else -> "Solved" },
                            TimeStats.format(last?.result ?: Long.MAX_VALUE),
                            if (model.inspection) "Tap for the next solve" else "Hold until green for the next solve",
                        )
                    }
                    val isPb = phase == Phase.DONE && last?.result != null && last.result == TimeStats.best(model.solves) && model.solves.size > 1
                    Text(label.uppercase(), style = bodyStyle(14, FontWeight.Bold, Ink.Soft))
                    Text(
                        if (holding && phase != Phase.INSPECTING) "0.00" else big,
                        style = monoStyle(if (solving) 80 else 68, if (armed) Ink.Good else if (isPb) Ink.Accent else Ink.Text),
                    )
                    Text(if (isPb) "New best single!" else hint, style = bodyStyle(15, FontWeight.SemiBold, if (isPb) Ink.Accent else Ink.Soft))
                }
            }
            if (!busy) {
                if (phase == Phase.DONE && last != null) {
                    val i = model.solves.size - 1
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Last solve", style = bodyStyle(14, color = Ink.Soft), modifier = Modifier.weight(1f))
                        PenaltyButton("+2", last.penalty == Penalty.PLUS_TWO) { model.setPenalty(i, Penalty.PLUS_TWO) }
                        PenaltyButton("DNF", last.penalty == Penalty.DNF) { model.setPenalty(i, Penalty.DNF) }
                        IconAction(Glyph.Close, "Delete last solve", { model.deleteSolve(i); phase = Phase.IDLE })
                    }
                }
                StatTiles(model)
                SettingToggle("15-second inspection", model.inspection, { model.toggleInspection() }, Modifier.fillMaxWidth())
            }
        }
        if (!busy) BottomNav(active = 3, model = model)
    }
}

@Composable
private fun PenaltyButton(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (on) Ink.Accent else Ink.Line, RoundedCornerShape(10.dp))
            .background(if (on) Ink.AccentTint else Color.Transparent)
            .clickable(role = Role.Switch, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = monoStyle(13, if (on) Ink.Accent else Ink.Text)) }
}

@Composable
private fun StatTiles(model: AppModel) {
    val s = model.solves
    val tiles = listOf(
        "Ao5" to TimeStats.format(TimeStats.average(s, 5)),
        "Ao12" to TimeStats.format(TimeStats.average(s, 12)),
        "Best" to TimeStats.format(TimeStats.best(s)),
        "Solves" to "${s.size}",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tiles.forEach { (label, value) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Ink.Surface).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(label, style = bodyStyle(12, FontWeight.Bold, Ink.Soft))
                Text(value, style = monoStyle(16))
            }
        }
    }
}

@Composable
private fun ScrambleCard(model: AppModel) {
    val moves = model.scramble
    val cube = remember(moves, model.timerSize) { moves?.let { Cube.solved(model.timerSize, Cube.SCAN_FRAME).apply(it) } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ink.Surface).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Scramble · white on top, green in front", style = bodyStyle(13, FontWeight.Bold, Ink.Soft), modifier = Modifier.weight(1f))
            IconAction(Glyph.Refresh, "New scramble", { model.newScramble() })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                moves?.notation() ?: "Preparing a random scramble…",
                style = monoStyle(if (model.timerSize == 4) 12 else 15),
                modifier = Modifier.weight(1f),
            )
            if (cube != null) ScrambleNet(cube, Modifier.width(124.dp))
        }
        if (moves != null) {
            Row(
                Modifier.heightIn(min = 36.dp).clickable(role = Role.Button) { model.go(Screen.ScrambleGuide) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlyphIcon(Glyph.Forward, Ink.Accent, 16.dp, 2.2f)
                Text("Guide me through this scramble", style = bodyStyle(14, FontWeight.SemiBold, Ink.Accent))
            }
        }
    }
}

/** The cube unfolded flat: top above, then left, front, right and back, bottom below. */
@Composable
fun ScrambleNet(cube: Cube, modifier: Modifier = Modifier) {
    val n = cube.n
    val layout = listOf(Face.U to (1 to 0), Face.L to (0 to 1), Face.F to (1 to 1), Face.R to (2 to 1), Face.B to (3 to 1), Face.D to (1 to 2))
    Canvas(modifier.aspectRatio(4f / 3f).semantics { contentDescription = "Scrambled cube, unfolded" }) {
        val gap = size.width * 0.015f
        val face = (size.width - gap * 3) / 4
        val cell = face / n
        for ((f, pos) in layout) {
            val ox = pos.first * (face + gap)
            val oy = pos.second * (face + gap)
            for (i in 0 until n * n) {
                val c = cube.colourAt(f.ordinal * n * n + i)
                drawRect(
                    c.ui(),
                    topLeft = Offset(ox + (i % n) * cell + 0.5f, oy + (i / n) * cell + 0.5f),
                    size = Size(cell - 1f, cell - 1f),
                )
            }
        }
    }
}

@Composable
fun ScrambleGuideScreen(model: AppModel) {
    val moves = model.scramble
    if (moves == null) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            TopBar("Scramble my cube", { model.back() })
            Text("Preparing a scramble…", style = bodyStyle(16, color = Ink.Soft))
        }
        return
    }
    val n = model.timerSize
    var step by remember(moves) { mutableIntStateOf(0) }
    var turning by remember { mutableStateOf<Move?>(null) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val total = moves.size
    val done = step >= total
    val cube = remember(moves, step) { Cube.solved(n, Cube.SCAN_FRAME).apply(moves.take(step)) }
    val next = moves.getOrNull(step)

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar("Scramble my cube", { model.back() }) {
            Text(if (done) "Done" else "Turn ${step + 1} of $total", style = bodyStyle(14, color = Ink.Soft))
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Ink.Line)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(step / total.toFloat()).background(Ink.Accent))
        }
        Text("Start from a solved cube with white on top and green facing you.", style = bodyStyle(14, color = Ink.Soft))
        CubeCanvas(cube, Modifier.fillMaxWidth().height(270.dp), turning, spin.value, if (turning == null) next else null)
        if (done) {
            MoveCard(Glyph.Check, "Scrambled", "Put the cube down, then start inspection. You get 15 seconds to look before solving.", good = true)
        } else {
            val p = next!!.plain
            Row(
                Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(16.dp)).background(Ink.Surface).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    Modifier.size(74.dp).clip(RoundedCornerShape(16.dp)).background(Ink.AccentTint),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    GlyphIcon(p.arrow.glyph(), Ink.Accent, 28.dp, 2.4f)
                    Text(next.notation, style = monoStyle(18, Ink.Accent))
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(p.words, style = bodyStyle(17, FontWeight.Bold))
                    Text("The bright layer is the one to turn.", style = bodyStyle(14, color = Ink.Soft))
                }
            }
        }
        Text(
            moves.mapIndexed { i, m -> if (i == step) "[${m.notation}]" else m.notation }.joinToString(" "),
            style = monoStyle(14, Ink.Soft),
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Undo", { if (turning == null && step > 0) step -= 1 }, Modifier.width(110.dp))
            if (done) {
                PrimaryButton("Start inspection", { model.inspectOnReturn = true; model.back() }, Modifier.weight(1f))
            } else {
                PrimaryButton("I made this turn", {
                    if (turning == null) {
                        // Set before launching, so a second tap in the same frame can't start another turn.
                        val m = moves[step]
                        turning = m
                        scope.launch {
                            try {
                                spin.snapTo(0f)
                                spin.animateTo(1f, tween(model.pace.turnMs, easing = FastOutSlowInEasing))
                                step += 1
                            } finally {
                                turning = null
                            }
                            spin.snapTo(0f)
                        }
                    }
                }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun StatsScreen(model: AppModel) {
    val context = LocalContext.current
    // Looking at another size's stats doesn't change the timer's size or scramble.
    var size by remember { mutableIntStateOf(model.timerSize) }
    val solves = model.solvesFor(size)
    var open by remember { mutableIntStateOf(-1) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar("Stats", { model.back() }) {
            if (solves.isNotEmpty()) {
                Row(
                    Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "Cuberamble ${size}×$size solves")
                            putExtra(Intent.EXTRA_TEXT, model.solvesCsv(size))
                        }
                        context.startActivity(Intent.createChooser(send, "Export solves"))
                    }.padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlyphIcon(Glyph.Share, size = 18.dp)
                    Text("Export", style = bodyStyle(14, FontWeight.SemiBold))
                }
            }
        }
        Segmented(listOf("2×2", "3×3", "4×4"), size - 2, { size = it + 2; open = -1 }, Modifier.fillMaxWidth())
        if (solves.isEmpty()) {
            Text("No solves yet for this size. Time a few and your stats will show here.", style = bodyStyle(16, color = Ink.Soft))
            return@Column
        }
        val cards = listOf(
            Triple("Best single", TimeStats.format(TimeStats.best(solves)), Ink.Good),
            Triple("Current Ao5", TimeStats.format(TimeStats.average(solves, 5)), Ink.Accent),
            Triple("Best Ao5", TimeStats.format(TimeStats.bestAverage(solves, 5)), Ink.Text),
            Triple("Best Ao12", TimeStats.format(TimeStats.bestAverage(solves, 12)), Ink.Text),
            Triple("Mean", TimeStats.format(TimeStats.mean(solves)), Ink.Text),
            Triple("Solves", "${solves.size}", Ink.Text),
        )
        cards.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value, colour) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Ink.Surface).padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(label, style = bodyStyle(12, FontWeight.Bold, Ink.Soft))
                        Text(value, style = monoStyle(22, colour))
                    }
                }
            }
        }
        TrendChart(solves)
        Spread(solves)
        Text("Recent", style = bodyStyle(13, FontWeight.Bold, Ink.Soft))
        val recent = solves.indices.reversed().take(25)
        recent.forEach { i ->
            val s = solves[i]
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { open = if (open == i) -1 else i }
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("#${i + 1}", style = bodyStyle(12, color = Ink.Muted), modifier = Modifier.width(36.dp))
                    val best = s.result != null && s.result == TimeStats.best(solves)
                    Text(
                        TimeStats.format(s.result ?: Long.MAX_VALUE) + if (s.penalty == Penalty.PLUS_TWO) "+" else "",
                        style = monoStyle(15, if (best) Ink.Good else if (s.penalty == Penalty.DNF) Color(0xFFE5342B) else Ink.Text),
                        modifier = Modifier.width(84.dp),
                    )
                    Text(s.scramble, style = monoStyle(11, Ink.Muted), maxLines = 1, modifier = Modifier.weight(1f))
                }
                if (open == i) {
                    Text(s.scramble, style = monoStyle(12, Ink.Soft))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PenaltyButton("+2", s.penalty == Penalty.PLUS_TWO) { model.setPenalty(i, Penalty.PLUS_TWO, size) }
                        PenaltyButton("DNF", s.penalty == Penalty.DNF) { model.setPenalty(i, Penalty.DNF, size) }
                        PenaltyButton("Delete", false) { model.deleteSolve(i, size); open = -1 }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendChart(solves: List<com.cuberamble.engine.Solve>) {
    val shown = solves.takeLast(50)
    val values = shown.map { it.result }
    val finite = values.filterNotNull()
    if (finite.size < 2) return
    val ao5 = shown.indices.map { i -> TimeStats.average(shown, 5, i + 1)?.takeIf { it != Long.MAX_VALUE } }
    val lo = finite.min() / 1000 * 1000
    val hi = (finite.max() / 1000 + 1) * 1000
    val bestIndex = values.indexOf(finite.min())
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ink.Surface).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Last ${shown.size} solves", style = bodyStyle(13, FontWeight.Bold, Ink.Soft), modifier = Modifier.weight(1f))
            Text("— single  ", style = bodyStyle(12, color = Color(0xFF70747E)))
            Text("━ Ao5  ", style = bodyStyle(12, color = Ink.Accent))
            Text("● best", style = bodyStyle(12, color = Ink.Good))
        }
        Row {
            Column(Modifier.height(150.dp).padding(end = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text("${hi / 1000}s", style = bodyStyle(10, color = Ink.Muted))
                Text("${lo / 1000}s", style = bodyStyle(10, color = Ink.Muted))
            }
            Canvas(Modifier.weight(1f).height(150.dp).semantics { contentDescription = "Trend of your last ${shown.size} solve times" }) {
                val w = size.width; val h = size.height
                val x = { i: Int -> if (shown.size == 1) w / 2 else i * w / (shown.size - 1) }
                val y = { ms: Long -> h - (ms - lo).toFloat() / (hi - lo) * h }
                drawLine(Ink.Raised, Offset(0f, 0f), Offset(w, 0f)); drawLine(Ink.Raised, Offset(0f, h), Offset(w, h))
                val singles = Path(); var started = false
                values.forEachIndexed { i, v -> if (v != null) { if (!started) { singles.moveTo(x(i), y(v)); started = true } else singles.lineTo(x(i), y(v)) } }
                drawPath(singles, Color(0xFF70747E), style = Stroke(width = 3f, join = StrokeJoin.Round))
                val avg = Path(); started = false
                ao5.forEachIndexed { i, v -> if (v != null) { if (!started) { avg.moveTo(x(i), y(v)); started = true } else avg.lineTo(x(i), y(v)) } }
                drawPath(avg, Ink.Accent, style = Stroke(width = 6f, join = StrokeJoin.Round))
                if (bestIndex >= 0) {
                    drawCircle(Ink.Ground, 11f, Offset(x(bestIndex), y(finite.min())))
                    drawCircle(Ink.Good, 8f, Offset(x(bestIndex), y(finite.min())))
                }
            }
        }
    }
}

@Composable
private fun Spread(solves: List<com.cuberamble.engine.Solve>) {
    val finite = solves.mapNotNull { it.result }
    if (finite.size < 3) return
    val lo = finite.min(); val hi = finite.max()
    val buckets = 5
    val width = maxOf(1L, (hi - lo) / buckets + 1)
    val counts = IntArray(buckets).also { c -> finite.forEach { c[((it - lo) / width).toInt().coerceAtMost(buckets - 1)]++ } }
    val top = counts.max().coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("How your times spread", style = bodyStyle(13, FontWeight.Bold, Ink.Soft))
        counts.forEachIndexed { b, count ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(TimeStats.format(lo + b * width) + "+", style = monoStyle(12, Ink.Soft), modifier = Modifier.width(72.dp))
                Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(Ink.Surface)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(count / top.toFloat()).clip(RoundedCornerShape(4.dp)).background(Ink.Accent))
                }
                Text("$count", style = bodyStyle(12, color = Ink.Soft), modifier = Modifier.width(24.dp), textAlign = TextAlign.End)
            }
        }
    }
}
