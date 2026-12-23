package com.cuberamble.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.engine.Colour
import com.cuberamble.engine.Face

private val NET = listOf(Face.U to (1 to 0), Face.L to (0 to 1), Face.F to (1 to 1), Face.R to (2 to 1), Face.B to (3 to 1), Face.D to (1 to 2))

@Composable
fun CheckScreen(model: AppModel) {
    val n = model.size
    var selected by remember { mutableStateOf(model.unsure.firstOrNull()?.first ?: Face.F) }
    var paint by remember { mutableStateOf(Colour.WHITE) }
    val target = n * n
    val counts = Colour.entries.associateWith { c -> model.faces.values.sumOf { list -> list.count { it == c } } }
    val wrong = counts.filter { it.value != target }
    val status = model.problem ?: if (wrong.isEmpty()) {
        "Each colour appears $target times."
    } else {
        wrong.entries.joinToString(", ") { "${it.key.label.replaceFirstChar(Char::uppercase)} has ${it.value}" } + ". Each needs $target."
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            TopBar("Check colours", { model.back() }) {
                // Checking a cube against the Coach plan: the size is the plan's, so it can't change here.
                if (model.verifying) Text("$n×$n", style = monoStyle(15), modifier = Modifier.padding(end = 8.dp))
                else Segmented(listOf("2×2", "3×3", "4×4"), n - 2, { model.chooseSize(it + 2) }, Modifier.width(150.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Dot(if (wrong.isEmpty() && model.problem == null) Ink.Good else Ink.Accent)
                Text(
                    model.notice ?: (status + if (model.unsure.isNotEmpty()) " Dashed stickers look unsure." else ""),
                    style = bodyStyle(14),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Colour.entries.forEach { c ->
                    val bad = counts.getValue(c) != target
                    Row(
                        Modifier
                            .weight(1f)
                            .height(30.dp)
                            .border(1.dp, if (bad) Ink.Accent else Ink.Line, RoundedCornerShape(8.dp))
                            .semantics { contentDescription = "${c.label}: ${counts.getValue(c)} of $target" },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    ) {
                        Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(c.ui()))
                        Text("${counts.getValue(c)}", style = monoStyle(13, if (bad) Ink.Accent else Ink.Soft))
                    }
                }
            }
            Box(Modifier.align(Alignment.CenterHorizontally).size(217.dp, 162.dp)) {
                NET.forEach { (face, pos) ->
                    NetFace(
                        face, n, model.faces.getValue(face), face == selected,
                        Modifier.padding(start = (pos.first * 55).dp, top = (pos.second * 55).dp),
                    ) { selected = face }
                }
            }
            Text("${selected.label.replaceFirstChar(Char::uppercase)} face", style = bodyStyle(14, FontWeight.SemiBold, Ink.Soft), modifier = Modifier.align(Alignment.CenterHorizontally))
            Editor(model, selected, paint, Modifier.align(Alignment.CenterHorizontally))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Colour.entries.forEach { c ->
                    val on = c == paint
                    Box(
                        Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.ui())
                            .border(if (on) BorderStroke(4.dp, Ink.Text) else BorderStroke(0.dp, c.ui()), RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { paint = c }
                            .semantics { contentDescription = "Paint with ${c.label}" },
                        contentAlignment = Alignment.Center,
                    ) { Text(c.letter.toString(), style = bodyStyle(16, FontWeight.Bold, c.onUi())) }
                }
            }
        }
        if (model.problem != null && !model.solving) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Scan again", { model.rescan() }, Modifier.weight(1f))
                SecondaryButton("Fix it for me", { model.autoFix() }, Modifier.weight(1f))
            }
        }
        if (wrong.isEmpty() && !model.verifying && model.problem == null) {
            SecondaryButton("Move pieces where I want", { model.go(com.cuberamble.app.Screen.PickPieces) }, Modifier.padding(top = 10.dp))
        }
        PrimaryButton(
            when {
                model.solving -> "Working…"
                model.verifying -> "Compare with my plan"
                wrong.isEmpty() -> "Solve this cube"
                else -> "Fix the colours to solve"
            },
            { model.solveEntered() },
            Modifier.padding(top = 10.dp),
            enabled = wrong.isEmpty() && !model.solving,
        )
    }
}

@Composable
private fun NetFace(face: Face, n: Int, colours: List<Colour>, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .size(52.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Ink.Deep)
            .border(2.dp, if (selected) Ink.Accent else Ink.Line, RoundedCornerShape(7.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(3.dp)
            .semantics { contentDescription = "Edit ${face.label} face" },
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        for (r in 0 until n) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            for (c in 0 until n) Box(Modifier.weight(1f).fillMaxSize().background(colours[r * n + c].ui()))
        }
    }
}

@Composable
private fun Editor(model: AppModel, face: Face, paint: Colour, modifier: Modifier) {
    val n = model.size
    val cell = when (n) { 4 -> 50; 3 -> 66; else -> 100 }
    val colours = model.faces.getValue(face)
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(Ink.Deep).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        for (r in 0 until n) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (c in 0 until n) {
                val i = r * n + c
                val colour = colours[i]
                val doubtful = (face to i) in model.unsure
                Box(
                    Modifier
                        .size(cell.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colour.ui())
                        .then(if (doubtful) Modifier.dashed() else Modifier)
                        .clickable(role = Role.Button) { model.paint(face, i, paint) }
                        .semantics { contentDescription = "Row ${r + 1}, column ${c + 1}, ${colour.label}" },
                    contentAlignment = Alignment.Center,
                ) { Text(colour.letter.toString(), style = bodyStyle(15, FontWeight.Bold, colour.onUi())) }
            }
        }
    }
}

/** Dashed outline for stickers the scanner wasn't sure about. */
private fun Modifier.dashed(): Modifier = drawWithContent {
    drawContent()
    val width = 3.dp.toPx()
    drawRoundRect(
        color = Ink.OnAccent,
        cornerRadius = CornerRadius(8.dp.toPx()),
        style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
    )
}
