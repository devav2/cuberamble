package com.cuberamble.app.ui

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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.LessonData
import com.cuberamble.app.Lessons
import com.cuberamble.app.MoveGuide
import com.cuberamble.app.Screen
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Move
import com.cuberamble.engine.StepDemos
import com.cuberamble.engine.notation
import com.cuberamble.engine.plain
import kotlinx.coroutines.launch

@Composable
fun LearnScreen(model: AppModel) {
    var n by remember { mutableIntStateOf(model.size) }
    val lessons = Lessons.forSize(n)
    val nextIndex = lessons.indexOfFirst { !model.isDone(it) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text("Learn to solve it yourself", style = titleStyle(32), modifier = Modifier.weight(1f))
                IconAction(Glyph.Gear, "Settings", { model.go(Screen.Settings) })
            }
            Segmented(listOf("2×2", "3×3", "4×4"), n - 2, { n = it + 2 }, Modifier.fillMaxWidth())
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ink.NightRaised)
                    .border(1.dp, Ink.Neon.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { model.go(Screen.StepDemo(n, 0)) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlyphIcon(Glyph.Layers, Ink.Neon, 26.dp)
                Column(Modifier.weight(1f)) {
                    Text("Watch it solve, step by step", style = bodyStyle(16, FontWeight.SemiBold))
                    Text(
                        "${StepDemos.forSize(n).size} steps on one 3D cube, from a mix to solved",
                        style = bodyStyle(14, color = Ink.Soft),
                    )
                }
                GlyphIcon(Glyph.Forward, size = 20.dp)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ink.Surface)
                    .clickable(role = Role.Button) { model.go(Screen.Notation) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("How to read moves", style = bodyStyle(16, FontWeight.SemiBold))
                    Text("A guided lesson: every move shown turning in 3D", style = bodyStyle(14, color = Ink.Soft))
                }
                Text("R U'", style = monoStyle(18, Ink.Accent))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ink.AccentTint)
                    .clickable(role = Role.Button) { model.go(Screen.Journeys) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlyphIcon(Glyph.Route, Ink.Accent, 26.dp)
                Column(Modifier.weight(1f)) {
                    Text("Watch a piece travel", style = bodyStyle(16, FontWeight.SemiBold))
                    Text("See where one piece goes, with no move letters", style = bodyStyle(14, color = Ink.Soft))
                }
                GlyphIcon(Glyph.Forward, size = 20.dp)
            }
            lessons.forEachIndexed { i, lesson ->
                val done = model.isDone(lesson)
                val now = i == nextIndex
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { model.go(Screen.Lesson(lesson)) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (done) Ink.Accent else Color.Transparent)
                                .border(2.dp, if (done || now) Ink.Accent else Ink.Line, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) GlyphIcon(Glyph.Check, Ink.OnAccent, 20.dp, 2.6f)
                            else Text("${i + 1}", style = monoStyle(15, if (now) Ink.Accent else Ink.Soft))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(lesson.title, style = bodyStyle(17, FontWeight.SemiBold))
                            Text(lesson.about, style = bodyStyle(14, color = Ink.Soft))
                        }
                    }
                    Row(Modifier.padding(start = 52.dp)) {
                        SeeItButton(false, "See it in the 3D demo") { model.go(Screen.StepDemo(lesson.size, StepDemos.stepForLesson(lesson.id))) }
                    }
                }
            }
        }
        BottomNav(active = 1, model = model)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonScreen(model: AppModel, lesson: LessonData) {
    val moves = remember(lesson) { lesson.moves }
    val start = remember(lesson) { lesson.startCube() }
    var step by remember(lesson) { mutableIntStateOf(model.startStep(lesson)) }
    LaunchedEffect(lesson, step) { model.noteLessonStep(lesson, step) }
    var turning by remember { mutableStateOf<Move?>(null) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val done = step >= moves.size
    val cube = remember(lesson, step) { start.copy().apply(moves.take(step)) }
    val next = moves.getOrNull(step)
    val note = lesson.notes.getOrNull(step)
    val sameLesson = Lessons.forSize(lesson.size)
    val position = sameLesson.indexOf(lesson) + 1

    fun advance() {
        val m = moves.getOrNull(step) ?: return
        if (turning != null) return
        // Set before launching, so a second tap in the same frame sees the turn under way.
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

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar(null, { model.back() }) {
            Text("${lesson.size}×${lesson.size}, lesson $position of ${sameLesson.size}", style = bodyStyle(14, color = Ink.Soft))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(lesson.title, style = titleStyle(30))
            Text(lesson.intro, style = bodyStyle(16, color = Ink.Soft))
            Row {
                SeeItButton(false, "See it in the 3D demo") { model.go(Screen.StepDemo(lesson.size, StepDemos.stepForLesson(lesson.id))) }
            }
            CubeCanvas(cube, Modifier.fillMaxWidth().height(260.dp), turning, spin.value, if (turning == null) next else null)
            Column(Modifier.fillMaxWidth().heightIn(min = 74.dp), verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                Text(
                    if (done) "Move set complete" else note?.first ?: next!!.plain.words,
                    style = bodyStyle(18, FontWeight.Bold),
                )
                Text(
                    if (done) lesson.finish else (note?.let { it.second + " " } ?: "") + next!!.plain.words + "." + if (model.showLetters) " Move ${next.notationFor(lesson.size)}." else "",
                    style = bodyStyle(15, color = Ink.Soft),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                moves.forEachIndexed { i, m ->
                    MoveChip(
                        m.notationFor(lesson.size), i == step, i < step, { if (turning == null) step = i }, Modifier.width(48.dp),
                        arrow = m.plain.arrow.glyph(), showText = model.showLetters, label = m.plain.words,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Back", { if (turning == null && step > 0) step -= 1 }, Modifier.weight(1f))
                PrimaryButton(
                    if (done) "Start again" else "Next move",
                    { if (done) { step = 0; model.markDone(lesson) } else advance() },
                    Modifier.weight(1f),
                )
            }
        }
        val after = sameLesson.getOrNull(position)
        if (done) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clickable(role = Role.Button) {
                        model.markDone(lesson)
                        model.back()
                        if (after != null) model.go(Screen.Lesson(after))
                    },
                contentAlignment = Alignment.Center,
            ) { Text(if (after != null) "Next lesson: ${after.title}" else "Finish", style = bodyStyle(16, FontWeight.SemiBold)) }
        }
    }
}

/**
 * "How to read moves" as a guided lesson: one move per page, each shown turning on its own 3D cube
 * with the turn arrows, the plain words and a short explanation. Back and Next step through.
 */
@Composable
fun NotationScreen(model: AppModel) {
    val pages = MoveGuide.pages
    var page by remember { mutableIntStateOf(0) }
    val p = pages[page]
    val start = remember(page) { p.start() }
    val moves = remember(page) { p.moves }
    Page {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TopBar(null, { model.back() }) {
                Text("How to read moves · ${page + 1} of ${pages.size}", style = bodyStyle(14, color = Ink.Soft))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clickable(role = Role.Button) { page = i }
                            .semantics { contentDescription = "Go to ${pages[i].symbol}: ${pages[i].title}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= page) Ink.Accent else Ink.Line))
                    }
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(Ink.AccentTint),
                        contentAlignment = Alignment.Center,
                    ) { Text(p.symbol.replace("'", "′"), style = monoStyle(26, Ink.Accent)) }
                    Column {
                        Text(p.title, style = bodyStyle(20, FontWeight.Bold))
                        Text(if (p.size == 4) "On a 4×4" else "On a 3×3", style = bodyStyle(13, color = Ink.Soft))
                    }
                }
                MovePreview(start, moves, "Tap the cube to pause", height = 260.dp, pace = model.pace)
                Text(p.explain, style = bodyStyle(16))
                Text("Try it on your own cube, then tap Next.", style = bodyStyle(14, color = Ink.Soft))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Back", { if (page > 0) page -= 1 }, Modifier.weight(1f))
                PrimaryButton(if (page == pages.lastIndex) "Done" else "Next", { if (page < pages.lastIndex) page += 1 else model.back() }, Modifier.weight(1f))
            }
        }
    }
}
