package com.cuberamble.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Face
import com.cuberamble.engine.PieceGoal
import com.cuberamble.engine.PieceMover
import com.cuberamble.engine.Tracker

/** Colours that tell chosen piece 1 and piece 2 apart, on the cube and in the lists. */
val PieceColours = listOf(Color(0xFFFFD21F), Color(0xFF7FB4FF))

private data class Pick(val from: Int, val to: Int? = null)

private val NET = listOf(Face.U to (1 to 0), Face.L to (0 to 1), Face.F to (1 to 1), Face.R to (2 to 1), Face.B to (3 to 1), Face.D to (1 to 2))

private fun facing(n: Int, sticker: Int): String = when (Face.entries[sticker / (n * n)]) {
    Face.U -> "up"; Face.D -> "down"; Face.F -> "towards you"; Face.B -> "away from you"; Face.R -> "right"; Face.L -> "left"
}

@Composable
fun PickPiecesScreen(model: AppModel) {
    val cube = remember { model.enteredCube() }
    val n = cube.n
    var picks by remember { mutableStateOf(listOf<Pick>()) }
    var adding by remember { mutableStateOf(true) }
    var keep by remember { mutableStateOf(true) }
    val placing = picks.indexOfFirst { it.to == null }
    val active = picks.getOrNull(placing)
    val choosing = placing < 0 && adding && picks.size < 2
    val done = picks.isNotEmpty() && picks.all { it.to != null }
    val pickedPieces = picks.map { PieceMover.pieceOf(n, it.from).toSet() }
    // Spots another piece is already going to: two pieces can't end in the same place.
    val takenSpots = picks.filterIndexed { i, p -> i != placing && p.to != null }.map { PieceMover.pieceOf(n, it.to!!).toSet() }
    fun free(sticker: Int) = takenSpots.none { sticker in it }

    fun tap(sticker: Int) {
        model.clearPlanProblem()
        if (active != null) {
            if (!PieceMover.canReach(n, active.from, sticker) || !free(sticker)) return
            picks = picks.toMutableList().also { it[placing] = active.copy(to = sticker) }
            adding = false
        } else if (choosing) {
            if (!PieceMover.movable(n, sticker) || pickedPieces.any { sticker in it }) return
            picks = picks + Pick(sticker)
        }
    }

    fun usable(sticker: Int): Boolean = when {
        active != null -> PieceMover.canReach(n, active.from, sticker) && free(sticker)
        choosing -> PieceMover.movable(n, sticker) && pickedPieces.none { sticker in it }
        else -> false
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar("Move pieces", { model.back() }) {
            Box(
                Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) { picks = emptyList(); adding = true; model.clearPlanProblem() }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Start over", style = bodyStyle(14, FontWeight.SemiBold)) }
        }
        val stepIndex = if (active != null) 1 else if (done) 2 else 0
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Pick", "Choose a spot", "Follow").forEachIndexed { i, label ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= stepIndex) Ink.Accent else Ink.Line))
                    Text(label, style = bodyStyle(12, FontWeight.Bold, if (i == stepIndex) Ink.Text else Ink.Muted))
                }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.heightIn(min = 64.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val (title, hint) = when {
                    active != null -> "Where should piece ${placing + 1} go?" to
                        "Tap the spot where the ${cube.colourAt(active.from).label} sticker should end up. Only spots that fit this piece light up."
                    choosing -> (if (picks.isEmpty()) "Tap a piece you want to move" else "Pick a second piece") to
                        "Tap any sticker on it. Corners and edges work. Centres stay put."
                    else -> "Ready to go" to "Tap Show me how and the app will work out a route."
                }
                Text(title, style = bodyStyle(18, FontWeight.Bold))
                Text(hint, style = bodyStyle(14, color = Ink.Soft))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = 4.dp
                val faceSize = (maxWidth - gap * 3) / 4
                Box(Modifier.fillMaxWidth().height(faceSize * 3 + gap * 2)) {
                    NET.forEach { (face, pos) ->
                        PickFace(
                            cube, face, faceSize,
                            Modifier.offset(x = (faceSize + gap) * pos.first, y = (faceSize + gap) * pos.second),
                            picks, pickedPieces, ::usable, active != null || choosing, ::tap,
                        )
                    }
                }
            }
            picks.forEachIndexed { i, p ->
                val piece = PieceMover.pieceOf(n, p.from)
                val name = piece.joinToString(" and ") { cube.colourAt(it).label } + if (piece.size == 3) " corner" else " edge"
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(Ink.Surface).padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(PieceColours[i]), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = bodyStyle(14, FontWeight.ExtraBold, Ink.OnAccent))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(name.replaceFirstChar(Char::uppercase), style = bodyStyle(14, FontWeight.Bold))
                        val to = p.to
                        Text(
                            if (to == null) "Now tap where it should go"
                            else "From the ${Tracker.placeName(n, piece)} to the ${Tracker.placeName(n, PieceMover.pieceOf(n, to))}, ${cube.colourAt(p.from).label} facing ${facing(n, to)}",
                            style = bodyStyle(13, color = Ink.Soft),
                        )
                    }
                    IconAction(Glyph.Close, "Remove $name", {
                        picks = picks.filterIndexed { j, _ -> j != i }
                        adding = picks.isEmpty()
                        model.clearPlanProblem()
                    }, Ink.Soft)
                }
            }
            SettingToggle("Keep pieces that are already in place", keep, { keep = !keep; model.clearPlanProblem() }, Modifier.fillMaxWidth())
            model.planProblem?.let { Text(it, style = bodyStyle(14, FontWeight.SemiBold, Ink.Accent)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (done && picks.size < 2 && !adding) {
                SecondaryButton("Add a 2nd piece", { adding = true }, Modifier.weight(1f))
            }
            PrimaryButton(
                when {
                    model.planning -> "Working out a route…"
                    done && !choosing -> "Show me how"
                    active != null -> "Choose a spot first"
                    else -> "Pick a piece first"
                },
                { model.planMoves(picks.map { PieceGoal(it.from, it.to!!) }, keep) },
                Modifier.weight(1f),
                enabled = done && !choosing && !model.planning,
            )
        }
    }
}

@Composable
private fun PickFace(
    cube: Cube, face: Face, size: Dp, modifier: Modifier,
    picks: List<Pick>, pieces: List<Set<Int>>, usable: (Int) -> Boolean, dimming: Boolean, onTap: (Int) -> Unit,
) {
    val n = cube.n
    val gap = if (n == 4) 2.dp else 3.dp
    Column(
        modifier.size(size).clip(RoundedCornerShape(8.dp)).background(Ink.Deep).padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (r in 0 until n) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (c in 0 until n) {
                val i = face.ordinal * n * n + r * n + c
                val colour = cube.colourAt(i)
                val src = pieces.indexOfFirst { i in it }
                val dst = picks.indexOfFirst { it.to == i }
                val ok = usable(i)
                val dim = dimming && !ok && src < 0
                val label = if (dst >= 0) "${dst + 1}" else if (src >= 0 && picks[src].from == i) "${src + 1}" else ""
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (dim) colour.ui().copy(alpha = 0.25f) else colour.ui())
                        .then(
                            when {
                                dst >= 0 -> Modifier.dashedBorder(PieceColours[dst])
                                src >= 0 -> Modifier.border(3.dp, PieceColours[src], RoundedCornerShape(4.dp))
                                else -> Modifier
                            },
                        )
                        .clickable(enabled = ok, role = Role.Button) { onTap(i) }
                        .semantics { contentDescription = "${face.label} side, ${colour.label} sticker" },
                    contentAlignment = Alignment.Center,
                ) { if (label.isNotEmpty()) Text(label, style = bodyStyle(if (n == 4) 11 else 14, FontWeight.ExtraBold, colour.onUi())) }
            }
        }
    }
}

private fun Modifier.dashedBorder(colour: Color): Modifier = drawWithContent {
    drawContent()
    drawRoundRect(
        color = colour,
        cornerRadius = CornerRadius(4.dp.toPx()),
        style = Stroke(width = 3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
    )
}
