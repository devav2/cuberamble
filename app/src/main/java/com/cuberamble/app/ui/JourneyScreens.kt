package com.cuberamble.app.ui

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.Screen
import com.cuberamble.engine.Colour
import com.cuberamble.engine.Journeys
import com.cuberamble.engine.Move
import com.cuberamble.engine.Tracker
import com.cuberamble.engine.Trip
import com.cuberamble.engine.parseMoves
import com.cuberamble.engine.plain
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun JourneysScreen(model: AppModel) {
    var filter by remember { mutableIntStateOf(0) }
    val sizes = listOf(0, 2, 3, 4)
    val list = Journeys.all.filter { sizes[filter] == 0 || it.size == sizes[filter] }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TopBar(null, { model.back() })
        Text("Watch a piece travel", style = titleStyle(32))
        Text(
            "No move letters to learn. Pick a piece, then watch it go from where it is to where it belongs.",
            style = bodyStyle(16, color = Ink.Soft),
        )
        JourneyLegend(Colour.RED.ui())
        Segmented(listOf("All", "2×2", "3×3", "4×4"), filter, { filter = it }, Modifier.fillMaxWidth())
        list.forEachIndexed { i, j ->
            val trip = remember(j) { j.trip() }
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Ink.Surface)
                    .clickable(role = Role.Button) { model.go(Screen.Journey(trip)) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // The same look as the journey's 3D view: the piece bright, its home dashed, the rest faint.
                Box(
                    Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)).background(Ink.Deep),
                    contentAlignment = Alignment.Center,
                ) {
                    MiniCubeIcon(
                        trip.cubeAt(0),
                        piece = trip.at(0).flatMap { it.toList() }.toSet(),
                        home = trip.home.flatMap { it.toList() }.toSet(),
                        size = 52.dp,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(j.title, style = bodyStyle(16, FontWeight.Bold))
                    Text("${j.about} ${parseMoves(j.algorithm).size} turns.", style = bodyStyle(14, color = Ink.Soft))
                }
                Text(
                    if (i == 0 && filter == 0) "Start" else "${j.size}×${j.size}",
                    style = bodyStyle(13, FontWeight.Bold, if (i == 0 && filter == 0) Ink.Accent else Ink.Muted),
                )
            }
        }
    }
}

/** Camera angle that keeps a piece in view when it sits on a side that is normally hidden. */
private fun yawFor(trip: Trip, stickers: IntArray): Float? {
    val p = Tracker.position(trip.n, stickers)
    val top = trip.n - 1
    if (p[1] == top) return null
    return when {
        p[0] < 0 -> -38f
        p[2] < 0 -> 130f
        else -> null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JourneyScreen(model: AppModel, trip: Trip) {
    var step by remember(trip) { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var turning by remember { mutableStateOf<Move?>(null) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val total = trip.moves.size
    val done = step >= total
    val cube = remember(trip, step) { trip.cubeAt(step) }
    val pieces = remember(trip, step) { trip.at(step) }
    val count = if (trip.labelled) trip.from.size else 1
    val routes = remember(trip) { (0 until count).map { trip.route(it) } }
    val homeNames = trip.home.map { Tracker.placeName(trip.n, it) }
    val bottomHomes = trip.home.any { Tracker.position(trip.n, it)[1] == -(trip.n - 1) }
    var below by remember(trip) { mutableStateOf(trip.labelled && bottomHomes) }
    val next = trip.moves.getOrNull(step)

    // Claim the next move at once, so a second tap or Play during a Next turn can't start another.
    fun claim(): Move? {
        if (turning != null) return null
        val m = trip.moves.getOrNull(step) ?: return null
        turning = m
        return m
    }

    suspend fun advance(m: Move) {
        try {
            spin.snapTo(0f)
            spin.animateTo(1f, tween(model.pace.turnMs, easing = FastOutSlowInEasing))
            step += 1
        } finally {
            // Pause can cancel this mid-turn: never leave a turn hanging, or every button stays locked.
            turning = null
        }
        spin.snapTo(0f)
    }
    LaunchedEffect(playing) {
        while (playing && step < total) {
            delay(model.pace.lookMs)
            // A turn started with Next may still be running: let it finish first.
            snapshotFlow { turning }.first { it == null }
            if (!playing || step >= total) break
            val m = claim() ?: break
            advance(m)
            delay(model.pace.settleMs)
        }
        playing = false
    }

    val outlines: Map<Int, Mark>? = if (trip.labelled) {
        buildMap<Int, Mark> {
            trip.home.forEachIndexed { i, h -> h.forEach { put(it, Mark(PieceColours[i % 2], dashed = true)) } }
            pieces.forEachIndexed { i, p -> p.forEach { put(it, Mark(if (done) Color.White else PieceColours[i % 2], dashed = false)) } }
        }
    } else {
        null
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TopBar(null, { model.back() }) {
            Text(if (done) "Arrived" else "Turn ${step + 1} of $total", style = bodyStyle(14, color = Ink.Soft))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(trip.title, style = titleStyle(24))
            if (trip.labelled) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("$total turns")
                    if (model.lastPlanKept > 0) Chip("${model.lastPlanKeptPieces} finished pieces stay put", Ink.Good)
                }
            } else {
                Text("Follow the ${trip.pieceName}.", style = bodyStyle(15, color = Ink.Soft))
                JourneyLegend(cube.colourAt(pieces.first().first()).ui())
            }
            Box {
                CubeCanvas(
                    cube, Modifier.fillMaxWidth().height(280.dp), turning, spin.value,
                    highlight = if (turning == null) next else null,
                    focus = pieces.flatMap { it.toList() }.toSet(),
                    target = trip.home.flatMap { it.toList() }.toSet(),
                    yawOverride = pieces.firstNotNullOfOrNull { yawFor(trip, it) },
                    pitchOverride = if (below) -28f else null,
                    outlines = outlines,
                )
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Ink.Surface)
                        .border(1.dp, Ink.Line, RoundedCornerShape(20.dp))
                        .clickable(role = Role.Button) { below = !below }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(if (below) "View from above" else "View from below", style = bodyStyle(13, FontWeight.SemiBold)) }
            }
            if (done) {
                val text = if (trip.labelled && count > 1) "Piece 1 is at the ${homeNames[0]} and piece 2 at the ${homeNames[1]}."
                else "It's in place at the ${homeNames[0]}, and everything else is where it should be."
                MoveCard(Glyph.Check, if (count > 1) "Both pieces are in place" else "In place", text, good = true)
            } else {
                val p = next!!.plain
                val moved = if (step == 0) emptyList() else (0 until count).filter { trip.carries(step - 1, it) }
                val detail = when {
                    step == 0 && count > 1 -> "Piece 1 starts at the ${routes[0].first().first} and piece 2 at the ${routes[1].first().first}."
                    step == 0 -> "Your piece starts at the ${routes[0].first().first}. It needs to reach the ${homeNames[0]}."
                    count > 1 && moved.isNotEmpty() -> "Last turn: " + moved.joinToString(", ") { "piece ${it + 1} went to the ${Tracker.placeName(trip.n, pieces[it])}" } + "."
                    count > 1 -> "Last turn made room. Neither piece moved."
                    moved.isNotEmpty() -> "Your piece rode along to the ${Tracker.placeName(trip.n, pieces[0])}."
                    else -> "Your piece stayed put. That turn made room for it."
                } + if (model.showLetters) " Move ${next.notationFor(trip.n)}." else ""
                MoveCard(p.arrow.glyph(), if (trip.labelled) p.words else p.watched, detail)
            }
            routes.forEachIndexed { r, route ->
                val here = route.indexOfLast { it.second <= step }
                val accent = if (trip.labelled) PieceColours[r % 2] else Ink.Accent
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (trip.labelled) {
                        Box(Modifier.padding(top = 3.dp).size(24.dp).clip(RoundedCornerShape(7.dp)).background(accent), contentAlignment = Alignment.Center) {
                            Text("${r + 1}", style = bodyStyle(13, FontWeight.ExtraBold, Ink.OnAccent))
                        }
                    } else {
                        Text("Its route", style = bodyStyle(13, FontWeight.Bold, Ink.Soft), modifier = Modifier.padding(top = 6.dp))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        route.forEachIndexed { i, (name, _) ->
                            val now = i == here
                            val last = i == route.size - 1
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    Modifier
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(if (now) accent else Color.Transparent)
                                        .border(if (now || last) 2.dp else 1.dp, if (now || last) accent else Ink.Line, RoundedCornerShape(15.dp))
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val mark = if (!trip.labelled && i == 0) "A  " else if (!trip.labelled && last) "B  " else ""
                                    Text(mark + name, style = bodyStyle(13, FontWeight.Bold, if (now) Ink.OnAccent else if (i < here) Ink.Muted else Ink.Text))
                                }
                                if (!last) Text("›", style = bodyStyle(14, color = Ink.Muted))
                            }
                        }
                    }
                }
            }
            PaceRow(model)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Glyph.Back, "Previous turn", 56, false) { if (turning == null) { playing = false; if (step > 0) step -= 1 } }
            RoundButton(if (playing) Glyph.Pause else Glyph.Play, if (playing) "Pause" else "Play", 72, true) {
                if (done) step = 0
                playing = !playing
            }
            RoundButton(Glyph.Forward, "Next turn", 56, false) {
                if (!done) { playing = false; claim()?.let { m -> scope.launch { advance(m) } } }
            }
        }
    }
}

@Composable
private fun Chip(text: String, colour: Color = Ink.Text) {
    Box(
        Modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).background(Ink.Surface).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = bodyStyle(13, FontWeight.Bold, colour)) }
}

/**
 * What the colours on the cube mean, drawn exactly as the 3D view draws them: the piece in full colour,
 * its home with a dashed outline, the layer about to turn half-lit, everything else faint.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JourneyLegend(piece: Color) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LegendItem("Your piece") { StickerSwatch(piece) }
        LegendItem("Where it belongs") { StickerSwatch(piece, alpha = 0.22f, dashed = true) }
        LegendItem("Turns next") { StickerSwatch(Ink.Text, alpha = 0.55f) }
        LegendItem("Everything else") { StickerSwatch(Ink.Text, alpha = 0.2f) }
    }
}

@Composable
private fun LegendItem(label: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        swatch()
        Text(label, style = bodyStyle(13, color = Ink.Soft))
    }
}
