package com.cuberamble.app.ui

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.view.AfterTurn
import com.cuberamble.app.view.PlayerRules
import com.cuberamble.engine.Move
import com.cuberamble.engine.SolveMode
import com.cuberamble.engine.plain
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The solution player, kept to the essentials: the cube, one plain instruction, a thin progress
 * line and three buttons. Playback settings live behind the ⋯ button. The glowing arrow on the
 * cube shows which layer turns and which way, and the view swings round by itself for sides you
 * can't see from the front.
 */
@Composable
fun SolutionScreen(model: AppModel) {
    val plan = model.solution ?: return
    val moves = remember(plan) { plan.moves }
    var step by remember(plan) { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var waiting by remember(plan) { mutableStateOf(false) }
    var turning by remember { mutableStateOf<Move?>(null) }
    var sheet by remember { mutableStateOf(false) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val total = moves.size
    val done = step >= total
    val cube = remember(plan, step) { plan.start.copy().apply(moves.take(step)) }
    val next = moves.getOrNull(step)

    // Claim the next move at once, before any coroutine runs, so a second tap in the same frame
    // (or Play during a Next turn) sees a turn under way and doesn't start another.
    fun claim(): Move? {
        if (turning != null) return null
        val m = moves.getOrNull(step) ?: return null
        turning = m
        return m
    }

    suspend fun advance(m: Move) {
        waiting = false
        try {
            spin.snapTo(0f)
            spin.animateTo(1f, tween(model.pace.turnMs, easing = FastOutSlowInEasing))
            step += 1
        } finally {
            // Pause can cancel this mid-turn: never leave a turn hanging, or every button stays locked.
            turning = null
        }
        spin.snapTo(0f)
        if (PlayerRules.afterTurn(step, total, model.waitForMe) == AfterTurn.WAIT_FOR_YOU) waiting = true
    }

    LaunchedEffect(playing) {
        while (playing && step < total) {
            delay(model.pace.lookMs)
            // A turn started with Next may still be running: let it finish first.
            snapshotFlow { turning }.first { it == null }
            if (!playing || step >= total) break
            val m = claim() ?: break
            advance(m)
            if (model.waitForMe) break
            delay(model.pace.settleMs)
        }
        playing = false
    }

    fun jump(to: Int) {
        if (turning != null) return
        playing = false; waiting = false
        step = PlayerRules.jump(to, total)
    }

    Box(Modifier.fillMaxSize().background(Ink.Night)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconAction(Glyph.Back, "Back", { model.back() })
                Text(
                    PlayerRules.counter(step, total),
                    style = bodyStyle(13, FontWeight.Medium, Ink.Dim),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconAction(Glyph.More, "Playback settings", { sheet = true })
            }

            CubeCanvas(
                cube,
                Modifier.fillMaxWidth().weight(1f),
                turning = turning,
                progress = spin.value,
                highlight = if (turning == null && !done) next else null,
                background = Ink.Night,
            )

            // One instruction, in words.
            Column(
                Modifier.fillMaxWidth().heightIn(min = 120.dp).semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val p = next?.plain
                GlyphIcon(if (done) Glyph.Check else p!!.arrow.glyph(), if (done) Ink.NeonGood else Ink.Neon, 32.dp, 2f)
                Text(
                    if (done) "Solved" else p!!.words,
                    style = bodyStyle(21, FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (model.showLetters && next != null) {
                        Text(
                            next.notationFor(plan.start.n),
                            style = monoStyle(13, Ink.Soft),
                            modifier = Modifier
                                .border(1.dp, Ink.NightLine, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        PlayerRules.hint(step, total, waiting, playing, turning != null, plan.holdInstruction),
                        style = bodyStyle(14, color = Ink.Dim),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Thin progress line; each segment jumps to that move.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                moves.forEachIndexed { i, m ->
                    val current = i == step && !done
                    val c by animateColorAsState(
                        when { i < step -> Ink.Soft; current -> Ink.Neon; else -> Ink.NightLine }, tween(400), label = "seg",
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable(role = Role.Button) { jump(i) }
                            .semantics { contentDescription = "Go to move ${i + 1}: ${m.plain.words}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .then(if (current) Modifier.neonGlow(Ink.Neon, 8.dp, RoundedCornerShape(2.dp)) else Modifier)
                                .clip(RoundedCornerShape(2.dp))
                                .background(c),
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(34.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuietButton(Glyph.Back, "Previous move", lit = false) { jump(step - 1) }
                NeonPlayButton(playing, if (playing) "Pause" else if (done) "Play again" else "Play moves") {
                    when {
                        playing -> playing = false
                        done -> jump(0)
                        else -> { waiting = false; playing = true }
                    }
                }
                QuietButton(Glyph.Forward, "Next move", lit = waiting) {
                    if (!done) { playing = false; claim()?.let { m -> scope.launch { advance(m) } } }
                }
            }
        }

        PlaybackSheet(
            open = sheet,
            model = model,
            teaching = if (model.practice != null) null else false,
            onTeach = { sheet = false; model.switchMode(SolveMode.TEACH) },
            onFewest = {},
            onClose = { sheet = false },
        )
    }
}

/** A plain round button that glows when it's the one to press. */
@Composable
fun QuietButton(glyph: Glyph, label: String, lit: Boolean, onClick: () -> Unit) {
    val ink by animateColorAsState(if (lit) Ink.Neon else Ink.Dim, tween(400), label = "ink")
    Box(
        Modifier
            .size(52.dp)
            .then(if (lit) Modifier.neonGlow(Ink.Neon, 16.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .border(1.5.dp, if (lit) Ink.Neon else Color.Transparent, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, ink, 26.dp, 2f) }
}

@Composable
fun NeonPlayButton(playing: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(76.dp)
            .neonGlow(Ink.Neon, 22.dp, CircleShape)
            .clip(CircleShape)
            .background(Ink.Neon.copy(alpha = 0.08f))
            .border(1.5.dp, Ink.Neon, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(if (playing) Glyph.Pause else Glyph.Play, Ink.Neon, 26.dp, 2f) }
}

@Composable
fun RoundButton(glyph: Glyph, label: String, size: Int, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(if (primary) Ink.Accent else Ink.Surface)
            .then(if (primary) Modifier else Modifier.border(1.dp, Ink.Line, CircleShape))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, if (primary) Ink.OnAccent else Ink.Text, if (primary) 28.dp else 24.dp, 2.2f) }
}
