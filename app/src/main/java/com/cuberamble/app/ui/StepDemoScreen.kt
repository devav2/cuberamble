package com.cuberamble.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.view.DemoCamera
import com.cuberamble.app.view.DemoRules
import com.cuberamble.app.view.DemoSpeed
import com.cuberamble.app.view.DemoTone
import com.cuberamble.engine.DemoView
import com.cuberamble.engine.Move
import com.cuberamble.engine.StepDemos
import com.cuberamble.engine.plain
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The demo's own palette: slate panels, sky for what moves, green for done, amber for tips. */
private object Demo {
    val Ground = Color(0xFF090E1A)
    val Stage = Color(0xFF0B1222)
    val Panel = Color(0xFF0D1424)
    val Card = Color(0xFF111A2E)
    val Glass = Color(0xFF0F172A).copy(alpha = 0.86f)
    val Line = Color(0xFF94A3B8).copy(alpha = 0.18f)
    val Chip = Color(0xFF0B1120)
    val Text = Color(0xFFF1F5F9)
    val Soft = Color(0xFFCBD5E1)
    val Dim = Color(0xFF94A3B8)
    val Sky = Color(0xFF38BDF8)
    val SkyInk = Color(0xFF082F49)
    val SkySoft = Color(0xFF7DD3FC)
    val SkyTint = Color(0xFF38BDF8).copy(alpha = 0.16f)
    val Green = Color(0xFF22C55E)
    val GreenSoft = Color(0xFF86EFAC)
    val GreenTint = Color(0xFF22C55E).copy(alpha = 0.18f)
    val Amber = Color(0xFFFBBF24)
    val AmberSoft = Color(0xFFFDE68A)
    val AmberTint = Color(0xFFF59E0B).copy(alpha = 0.10f)
}

/**
 * The layer-by-layer demo, one step at a time on one cube that carries on from step to step:
 * pick a step (and a case), then play it, pause it, or step move by move, forwards and back.
 * Each move chip lights up as it turns. Focus dims the pieces the step isn't about, the view
 * buttons swing the camera to the bottom, the top or the front, and the last step ends solved.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StepDemoScreen(model: AppModel, startSize: Int, startStep: Int) {
    var n by remember { mutableIntStateOf(startSize.coerceIn(2, 4)) }
    val steps = StepDemos.forSize(n)
    var stepIdx by remember { mutableIntStateOf(startStep.coerceIn(0, steps.lastIndex)) }
    var caseIdx by remember { mutableIntStateOf(0) }
    var played by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var turning by remember { mutableStateOf<Move?>(null) }
    var view by remember { mutableStateOf(steps[stepIdx].view) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val sounds = rememberTurnSounds()
    // Autoplay and a single Step tap each keep their own job, so both can always be cancelled.
    val auto = remember { arrayOfNulls<Job>(1) }
    val single = remember { arrayOfNulls<Job>(1) }

    val step = steps[stepIdx.coerceIn(0, steps.lastIndex)]
    val case = step.cases[caseIdx.coerceIn(0, step.cases.lastIndex)]
    val moves = remember(n, stepIdx, caseIdx) { case.moves }
    val cube = remember(n, stepIdx, caseIdx, played) { StepDemos.at(n, stepIdx, caseIdx, played) }
    val focus = remember(n, stepIdx, caseIdx, played, model.demoFocus) {
        if (model.demoFocus) StepDemos.focusStickers(n, step.focus, stepIdx, caseIdx, played) else null
    }
    val last = stepIdx == steps.lastIndex
    val next = moves.getOrNull(played)

    fun autoRunning() = auto[0]?.isActive == true
    fun stepRunning() = single[0]?.isActive == true

    /** Stops autoplay and any queued or running step, and settles the layer. */
    fun cancelAll() {
        auto[0]?.cancel(); auto[0] = null
        single[0]?.cancel(); single[0] = null
        playing = false
        turning = null
        scope.launch { spin.snapTo(0f) }
    }

    suspend fun turn(m: Move) {
        if (model.turnSounds) sounds?.click()
        turning = m
        spin.snapTo(0f)
        spin.animateTo(1f, tween(DemoSpeed.turnMs(model.demoSpeed, m.quarterTurns == 2), easing = FastOutSlowInEasing))
    }

    suspend fun forward(): Boolean {
        val m = moves.getOrNull(played) ?: return false
        turn(m)
        played += 1
        turning = null
        spin.snapTo(0f)
        if (played >= moves.size && last && model.turnSounds) sounds?.chime()
        return true
    }

    suspend fun backward() {
        if (played == 0) return
        turn(moves[played - 1].inverse)
        played -= 1
        turning = null
        spin.snapTo(0f)
    }

    /**
     * One Step back or forward. While autoplay is playing it pauses, waits for its turn to finish,
     * then steps. Only one step is ever queued: extra taps while one is pending are ignored.
     */
    fun stepOnce(block: suspend () -> Unit) {
        if (stepRunning()) return
        playing = false
        val playingJob = auto[0]
        single[0] = scope.launch {
            playingJob?.join()
            block()
        }
    }

    fun load(size: Int, newStep: Int, newCase: Int = 0) {
        cancelAll()
        n = size
        val list = StepDemos.forSize(size)
        stepIdx = newStep.coerceIn(0, list.lastIndex)
        caseIdx = newCase
        played = 0
        view = list[stepIdx].view
    }

    fun playOrPause() {
        if (playing) { playing = false; return }
        // A step is queued or turning: let it finish rather than racing it.
        if (stepRunning()) return
        // Paused but the last turn is still finishing: carry straight on.
        if (autoRunning()) { playing = true; return }
        if (played >= moves.size) played = 0
        playing = true
        auto[0] = scope.launch {
            try {
                while (playing && forward()) {
                    if (playing && played < moves.size) delay(DemoSpeed.restMs(model.demoSpeed))
                }
            } finally {
                // A cancelled run finishing late must not stop a newer one.
                if (auto[0] === coroutineContext[Job]) playing = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Demo.Ground).safeDrawingPadding()) {
        // Header: back, title, size, focus and sound.
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.Back, "Back", { model.back() }, Demo.Text)
            Column(Modifier.weight(1f)) {
                Text("$n×$n · Layer by layer", style = bodyStyle(17, FontWeight.Bold, Demo.Text))
                Text("White on the bottom · yellow on top", style = bodyStyle(12, color = Demo.Dim))
            }
            HeaderPill(
                if (model.demoFocus) "Focus on" else "Focus", model.demoFocus,
                "Dim pieces this step isn't about",
            ) { model.toggleDemoFocus() }
            Box(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Demo.Line, RoundedCornerShape(10.dp))
                    .background(Demo.Card)
                    .clickable(role = Role.Switch) { model.toggleTurnSounds() }
                    .semantics { contentDescription = "Turn sounds"; stateDescription = if (model.turnSounds) "On" else "Off" },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(if (model.turnSounds) Glyph.SoundOn else Glyph.SoundOff, Demo.Soft, 18.dp) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            SizeSwitch(n) { load(it, 0) }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val stageHeight: Dp = (maxHeight * 0.5f).coerceIn(240.dp, 460.dp)
            Column(Modifier.fillMaxSize()) {
                // The 3D stage.
                Box(Modifier.fillMaxWidth().height(stageHeight).background(Demo.Stage)) {
                    CubeCanvas(
                        cube, Modifier.fillMaxSize(), turning, spin.value,
                        highlight = if (turning == null) next else null,
                        focus = focus,
                        yawOverride = DemoCamera.yaw(view),
                        pitchOverride = DemoCamera.pitch(view),
                        showHidden = false, follow = false, background = Demo.Stage,
                    )
                    Row(
                        Modifier.align(Alignment.TopStart).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(DemoRules.status(n, step.number, step.shortTitle, played, moves.size, playing, last))
                        val showing = turning
                        if (showing != null) {
                            Text(
                                showing.notationFor(n),
                                style = monoStyle(13, Demo.SkySoft),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Demo.SkyTint)
                                    .border(1.dp, Demo.Sky.copy(alpha = 0.5f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    Column(
                        Modifier.align(Alignment.TopEnd).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        DemoView.entries.forEach { v -> CameraPill(v.label, v == view) { view = v } }
                    }
                    Text(
                        "DRAG TO LOOK AROUND",
                        style = bodyStyle(10, FontWeight.Medium, Demo.Dim.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
                // Playback bar.
                PlaybackBar(
                    playLabel = DemoRules.playLabel(playing, played, moves.size),
                    playing = playing,
                    canBack = DemoRules.canStepBack(played),
                    canForward = DemoRules.canStepForward(played, moves.size),
                    speed = model.demoSpeed,
                    onReset = { load(n, stepIdx, caseIdx) },
                    onBack = { stepOnce { backward() } },
                    onPlay = { playOrPause() },
                    onForward = { stepOnce { forward() } },
                    onSpeed = { model.chooseDemoSpeed(it) },
                )
                // The guide.
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Demo.Panel)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Label("Pick a step", Modifier.weight(1f))
                            Text("Step ${step.number} of ${steps.size}", style = bodyStyle(12, FontWeight.Medium, Demo.Sky))
                        }
                        steps.forEachIndexed { i, s ->
                            StepRow(s.number, s.shortTitle, DemoRules.casesLabel(s.cases.size), i == stepIdx) { load(n, i) }
                        }
                    }

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Demo.Card)
                            .border(1.dp, Demo.Line, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    step.layer.uppercase(),
                                    style = bodyStyle(10, FontWeight.SemiBold, Demo.SkySoft),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Demo.SkyTint)
                                        .border(1.dp, Demo.Sky.copy(alpha = 0.3f), RoundedCornerShape(50))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                                Text(step.title, style = bodyStyle(19, FontWeight.Bold, Color.White))
                            }
                            SmallButton("← Prev", stepIdx > 0) { load(n, stepIdx - 1) }
                            Box(Modifier.width(4.dp))
                            SmallButton("Next →", !last) { load(n, stepIdx + 1) }
                        }
                        Text("${step.description} ${case.note}", style = bodyStyle(14, color = Demo.Soft))

                        if (step.cases.size > 1) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Label("Try a case")
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    step.cases.forEachIndexed { ci, c -> CaseChip(c.label, ci == caseIdx) { load(n, stepIdx, ci) } }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Label("Demo move sequence", Modifier.weight(1f))
                                Text(DemoRules.counter(played, moves.size), style = monoStyle(11, Demo.Dim))
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                moves.forEachIndexed { i, m ->
                                    val state = when { i == played -> 2; i < played -> 1; else -> 0 }
                                    MoveTile(m.notationFor(n), state, m.plain.words) {
                                        cancelAll()
                                        played = i
                                    }
                                }
                            }
                            Text(
                                DemoRules.nextLine(n, step.number, next?.notationFor(n), next?.plain?.words, last),
                                style = bodyStyle(13, FontWeight.Medium, if (next == null) Demo.GreenSoft else Demo.SkySoft),
                                modifier = Modifier.heightIn(min = 18.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Demo.AmberTint)
                                .border(1.dp, Demo.Amber.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GlyphIcon(Glyph.Bulb, Demo.Amber, 18.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("WHAT TO WATCH", style = bodyStyle(11, FontWeight.SemiBold, Demo.Amber))
                                Text(step.tip, style = bodyStyle(13, color = Demo.AmberSoft.copy(alpha = 0.9f)))
                            }
                        }

                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Demo.Chip)
                                .border(1.dp, Demo.Line, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("MOVE NOTATION", style = bodyStyle(10, FontWeight.SemiBold, Demo.Dim))
                            DemoRules.notationKey(n).chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth()) {
                                    pair.forEach { (sym, meaning) ->
                                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(sym, style = monoStyle(12, Color.White))
                                            Text(meaning, style = bodyStyle(12, color = Demo.Soft))
                                        }
                                    }
                                    if (pair.size == 1) Box(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = bodyStyle(11, FontWeight.SemiBold, Demo.Dim), modifier = modifier)
}

@Composable
private fun HeaderPill(text: String, on: Boolean, description: String, onClick: () -> Unit) {
    Row(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) Demo.SkyTint else Demo.Card)
            .border(1.dp, if (on) Demo.Sky.copy(alpha = 0.5f) else Demo.Line, RoundedCornerShape(10.dp))
            .clickable(role = Role.Switch, onClick = onClick)
            .semantics { contentDescription = description; stateDescription = if (on) "On" else "Off" }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (on) Demo.Sky else Demo.Dim.copy(alpha = 0.6f)))
        Text(text, style = bodyStyle(12, FontWeight.Medium, if (on) Demo.SkySoft else Demo.Soft))
    }
}

@Composable
private fun SizeSwitch(n: Int, onPick: (Int) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Demo.Card)
            .border(1.dp, Demo.Line, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        (2..4).forEach { size ->
            val on = size == n
            Box(
                Modifier
                    .height(32.dp)
                    .widthIn(min = 54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) Demo.Sky else Color.Transparent)
                    .clickable(role = Role.Tab) { onPick(size) }
                    .semantics { stateDescription = if (on) "Selected" else "" },
                contentAlignment = Alignment.Center,
            ) { Text("$size×$size", style = bodyStyle(13, FontWeight.Bold, if (on) Demo.SkyInk else Demo.Dim)) }
        }
    }
}

@Composable
private fun StatusPill(status: com.cuberamble.app.view.DemoStatus) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "glow")
    val dot = when (status.tone) {
        DemoTone.READY -> Demo.Amber
        DemoTone.PLAYING -> Demo.Sky.copy(alpha = glow)
        DemoTone.DONE, DemoTone.SOLVED -> Demo.Green
    }
    val ring = if (status.tone == DemoTone.SOLVED) Demo.Green.copy(alpha = 0.25f + 0.5f * glow) else Demo.Line
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Demo.Glass)
            .border(if (status.tone == DemoTone.SOLVED) 2.dp else 1.dp, ring, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(dot))
        Text(status.text, style = bodyStyle(12, FontWeight.Medium, Demo.Text))
    }
}

@Composable
private fun CameraPill(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = bodyStyle(11, FontWeight.Medium, if (on) Demo.SkySoft else Demo.Soft),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Demo.Glass)
            .border(1.dp, if (on) Demo.Sky.copy(alpha = 0.45f) else Demo.Line, RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "View: $text"; stateDescription = if (on) "Selected" else "" }
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun PlaybackBar(
    playLabel: String,
    playing: Boolean,
    canBack: Boolean,
    canForward: Boolean,
    speed: Float,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onForward: () -> Unit,
    onSpeed: (Float) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Demo.Glass)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            BarIcon(Glyph.Undo, "Reset this step", true, onReset)
            BarIcon(Glyph.SkipBack, "Undo the last move", canBack, onBack)
            Row(
                Modifier
                    .height(42.dp)
                    .widthIn(min = 128.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Demo.Sky)
                    .clickable(role = Role.Button, onClick = onPlay)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            ) {
                GlyphIcon(if (playing) Glyph.Pause else Glyph.Play, Demo.SkyInk, 18.dp)
                Text(playLabel, style = bodyStyle(14, FontWeight.SemiBold, Demo.SkyInk))
            }
            BarIcon(Glyph.SkipForward, "Play the next move", canForward, onForward)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Speed", style = bodyStyle(11, color = Demo.Dim))
            Slider(
                value = speed,
                onValueChange = { onSpeed(DemoSpeed.snap(it)) },
                valueRange = DemoSpeed.MIN..DemoSpeed.MAX,
                steps = DemoSpeed.steps,
                colors = SliderDefaults.colors(
                    thumbColor = Demo.Sky,
                    activeTrackColor = Demo.Sky,
                    inactiveTrackColor = Demo.Dim.copy(alpha = 0.3f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f).height(32.dp).semantics { stateDescription = DemoSpeed.label(speed) },
            )
            Text(DemoSpeed.label(speed), style = monoStyle(11, Demo.SkySoft), modifier = Modifier.width(36.dp))
        }
    }
}

@Composable
private fun BarIcon(glyph: Glyph, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, if (enabled) Demo.Text else Demo.Dim.copy(alpha = 0.35f), 18.dp) }
}

@Composable
private fun StepRow(number: Int, title: String, cases: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Demo.SkyTint else Demo.Chip.copy(alpha = 0.6f))
            .border(1.dp, if (active) Demo.Sky.copy(alpha = 0.5f) else Demo.Line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { stateDescription = if (active) "Selected" else "" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(if (active) Demo.Sky else Demo.Card),
            contentAlignment = Alignment.Center,
        ) { Text("$number", style = bodyStyle(11, FontWeight.Bold, if (active) Demo.SkyInk else Demo.Dim)) }
        Text(title, style = bodyStyle(14, if (active) FontWeight.SemiBold else FontWeight.Normal, if (active) Color.White else Demo.Soft), modifier = Modifier.weight(1f))
        Text(cases, style = bodyStyle(11, color = if (active) Demo.SkySoft else Demo.Dim))
    }
}

@Composable
private fun SmallButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = bodyStyle(12, FontWeight.Medium, if (enabled) Demo.Soft else Demo.Dim.copy(alpha = 0.4f)),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Demo.Chip)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

@Composable
private fun CaseChip(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = bodyStyle(12, FontWeight.Medium, if (on) Demo.SkySoft else Demo.Dim),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (on) Demo.SkyTint else Demo.Chip)
            .border(1.dp, if (on) Demo.Sky.copy(alpha = 0.5f) else Demo.Line, RoundedCornerShape(8.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { stateDescription = if (on) "Selected" else "" }
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

/** One move of the sequence: 0 still to come, 1 done (green), 2 the one turning or next (sky glow). */
@Composable
private fun MoveTile(text: String, state: Int, words: String, onClick: () -> Unit) {
    val bg = when (state) { 2 -> Demo.Sky; 1 -> Demo.GreenTint; else -> Demo.Chip }
    val ink = when (state) { 2 -> Demo.SkyInk; 1 -> Demo.GreenSoft; else -> Demo.Soft }
    val edge = when (state) { 2 -> Demo.SkySoft; 1 -> Demo.Green.copy(alpha = 0.45f); else -> Demo.Line }
    Box(
        Modifier
            .padding(top = if (state == 2) 0.dp else 2.dp, bottom = if (state == 2) 2.dp else 0.dp)
            .height(38.dp)
            .widthIn(min = 40.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, edge, RoundedCornerShape(9.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$text: $words" }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = monoStyle(14, ink)) }
}
