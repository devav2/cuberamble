package com.cuberamble.app.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.Lessons
import com.cuberamble.app.Screen
import com.cuberamble.engine.Move
import com.cuberamble.engine.SolveMode
import com.cuberamble.engine.Step
import com.cuberamble.engine.plain

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachScreen(model: AppModel) {
    val plan = model.solution ?: return
    val steps = remember(plan) { model.coachSteps }
    val index = model.coachStep
    val cube = remember(plan, index) { model.coachCube() } ?: return
    var level by remember(plan, index) { mutableIntStateOf(1) }
    val finished = index >= steps.size
    val stages = plan.stages
    val stageIndex = if (finished) stages.size else stages.indexOf(steps[index].first)

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar(if (finished) "Solved" else steps[index].first.title, { model.back() }) {
            if (!finished) Text("Stage ${stageIndex + 1} of ${stages.size}", style = bodyStyle(14, color = Ink.Soft))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            stages.indices.forEach { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (i < stageIndex) Ink.Accent else if (i == stageIndex) Ink.Text else Ink.Line),
                )
            }
        }
        Segmented(listOf("Fastest", "Teach me"), 1, { if (it == 0) model.switchMode(SolveMode.FASTEST) }, Modifier.fillMaxWidth())
        model.verifyMessage?.let { Text(it, style = bodyStyle(14, FontWeight.SemiBold, Ink.Accent)) }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (index == 0) Text(plan.holdInstruction, style = bodyStyle(14, color = Ink.Soft))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CubeCanvas(cube, Modifier.size(170.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (finished) "Well done" else "Your goal", style = bodyStyle(13, FontWeight.Bold, Ink.Accent))
                    Text(
                        if (finished) "Every face is one colour." else goalLine(steps[index].first.goal, steps[index].second),
                        style = bodyStyle(17, FontWeight.SemiBold),
                    )
                }
            }
            if (!finished) {
                val step = steps[index].second
                val hints = hintsFor(step)
                hints.take(level.coerceAtMost(hints.size)).forEach { (title, text) -> HintCard(title, text) }
                if (level > hints.size) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ink.Surface).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("The moves", style = bodyStyle(13, FontWeight.Bold, Ink.Soft))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            step.moves.forEach { MoveTag(it, model.showLetters) }
                        }
                        step.moves.firstOrNull()?.let { Text("First: ${it.plain.words.lowercase()}.", style = bodyStyle(14)) }
                        if (step.why.isNotEmpty()) Text(step.why, style = bodyStyle(14, color = Ink.Soft))
                    }
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, Color(0xFF70747E), RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { level += 1 },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (level >= hints.size) "Show the moves" else "Show the next hint", style = bodyStyle(16, FontWeight.SemiBold))
                    }
                }
            }
        }
        if (finished) {
            PrimaryButton("Back to home", { model.clearVerifyMessage(); model.home() })
        } else {
            val lesson = Lessons.forSize(cube.n).firstOrNull { it.title == steps[index].first.title }
            val trip = remember(plan, index) { model.coachTrip() }
            if (lesson != null || trip != null) {
                Row(Modifier.fillMaxWidth()) {
                    if (trip != null) {
                        Row(
                            Modifier.weight(1f).height(44.dp).clickable(role = Role.Button) { model.go(Screen.Journey(trip)) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            GlyphIcon(Glyph.Route, Ink.Accent, 20.dp)
                            Text("Watch it travel", style = bodyStyle(15, FontWeight.SemiBold))
                        }
                    }
                    if (lesson != null) {
                        Box(
                            Modifier.weight(1f).height(44.dp).clickable(role = Role.Button) { model.go(Screen.Lesson(lesson)) },
                            contentAlignment = Alignment.Center,
                        ) { Text("Learn this step", style = bodyStyle(15, FontWeight.SemiBold)) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Check my cube", { model.verifyCube() }, Modifier.weight(1f))
                PrimaryButton("I did it", { model.clearVerifyMessage(); model.nextCoachStep() }, Modifier.weight(1f))
            }
        }
    }
}

private fun goalLine(stageGoal: String, step: Step): String = if (step.title.isEmpty()) stageGoal else step.title

private fun hintsFor(step: Step): List<Pair<String, String>> = buildList {
    if (step.whereToLook.isNotEmpty()) add("Where to look" to step.whereToLook)
    if (step.whichPiece.isNotEmpty()) add("Which piece" to step.whichPiece)
}

@Composable
private fun HintCard(title: String, text: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ink.Surface).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(title, style = bodyStyle(13, FontWeight.Bold, Ink.Soft))
        Text(text, style = bodyStyle(15))
    }
}

@Composable
private fun MoveTag(move: Move, letters: Boolean) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Ink.Raised).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        GlyphIcon(move.plain.arrow.glyph(), Ink.Text, 18.dp, 2.4f)
        if (letters) Text(move.notation, style = monoStyle(14))
    }
}
