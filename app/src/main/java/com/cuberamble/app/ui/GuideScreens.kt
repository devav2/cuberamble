package com.cuberamble.app.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.DrillSession
import com.cuberamble.app.Guide
import com.cuberamble.app.Level
import com.cuberamble.app.MethodLink
import com.cuberamble.app.Screen
import com.cuberamble.app.SpeedMethod
import com.cuberamble.app.formatSeconds
import com.cuberamble.engine.AlgCase
import com.cuberamble.engine.AlgSet
import com.cuberamble.engine.Algorithms
import com.cuberamble.engine.Colour
import com.cuberamble.engine.TopPlace
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val LevelInk = mapOf(
    Level.BEGINNER to Color(0xFF46E6A6), Level.INTERMEDIATE to Color(0xFF7DE3FF),
    Level.ADVANCED to Color(0xFFB9A2FF), Level.PRO to Color(0xFFFF9FCB),
)
private val Violet = Color(0xFFB9A2FF)
private val CardBg = Color(0xFF10121A)
private val CardEdge = Color(0xFF1E212B)
private val Track = Color(0xFF14161E)

// ---------------------------------------------------------------- Speed tab: methods by level

@Composable
fun SpeedScreen(model: AppModel) {
    var size by remember { mutableIntStateOf(3) }
    var open by remember { mutableStateOf<String?>(null) }
    val methods = Guide.forSize(size)
    val firstOpen = Level.entries.indexOfFirst { lv ->
        methods.filter { it.level == lv }.any { m -> !isDone(m, model) }
    }.let { if (it < 0) Level.entries.size else it }

    Column(Modifier.fillMaxSize().background(Ink.Night)) {
        Column(Modifier.safeDrawingPadding().weight(1f)) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Speedcubing", style = titleStyle(24), modifier = Modifier.weight(1f))
                    model.averageOf5(size)?.let {
                        Text("Ao5 ", style = bodyStyle(13, color = Ink.Dim))
                        Text(it, style = monoStyle(13, Ink.Neon))
                    }
                    IconAction(Glyph.Gear, "Settings", { model.go(Screen.Settings) })
                }
                NeonTabs(listOf("2×2", "3×3", "4×4"), size - 2) { size = it + 2; open = null }
                Text(Guide.intro(size), style = bodyStyle(14, color = Ink.Dim))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp)) {
                Level.entries.forEachIndexed { i, lv ->
                    val ink = LevelInk.getValue(lv)
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(Modifier.width(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .padding(top = 3.dp)
                                    .size(14.dp)
                                    .then(if (i == firstOpen) Modifier.neonGlow(ink, 8.dp, CircleShape) else Modifier)
                                    .clip(CircleShape)
                                    .background(if (i < firstOpen) ink else Color.Transparent)
                                    .border(2.dp, ink, CircleShape),
                            )
                        }
                        Column(Modifier.weight(1f).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(lv.title, style = bodyStyle(12, FontWeight.Bold, ink), modifier = Modifier.weight(1f))
                                Text(lv.note, style = bodyStyle(12, color = Ink.Dim))
                            }
                            methods.filter { it.level == lv }.forEach { m ->
                                MethodCard(m, model, expanded = open == m.name) { open = if (open == m.name) null else m.name }
                            }
                        }
                    }
                }
            }
        }
        BottomNav(active = 2, model = model)
    }
}

private fun isDone(m: SpeedMethod, model: AppModel): Boolean = Guide.isDone(m, model.learned, model.doneLessonIds)

@Composable
private fun MethodCard(m: SpeedMethod, model: AppModel, expanded: Boolean, onToggle: () -> Unit) {
    val p = Guide.progress(m, model.learned)
    val doing = p != null && p.first in 1 until p.second
    val (tag, tagInk) = when {
        isDone(m, model) -> "Done" to Ink.NeonGood
        p != null && p.first > 0 -> "${p.first} of ${p.second}" to Ink.Neon
        m.alternative -> "Alternative" to Violet
        m.level == Level.PRO -> "Later" to Ink.Dim
        else -> "Next" to Ink.Text
    }
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (doing) Modifier.neonGlow(Ink.Neon, 10.dp, RoundedCornerShape(16.dp)) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .border(1.dp, if (doing) Ink.Neon else CardEdge, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.name, style = bodyStyle(16, FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text(
                tag, style = bodyStyle(12, FontWeight.SemiBold, tagInk),
                modifier = Modifier.border(1.dp, tagInk.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 2.dp),
            )
        }
        Text(m.about, style = bodyStyle(13, color = Ink.Soft))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(m.algorithms, style = bodyStyle(12, color = Ink.Dim))
            Text(m.time, style = bodyStyle(12, color = Ink.Dim))
        }
        if (p != null && p.first > 0) ProgressLine(p.first.toFloat() / p.second, Ink.Neon)
        if (expanded) {
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                m.steps.forEachIndexed { i, s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${i + 1}", style = monoStyle(13, LevelInk.getValue(m.level)), modifier = Modifier.width(16.dp))
                        Text(s, style = bodyStyle(14))
                    }
                }
                m.sample?.let { sample ->
                    val start = remember(sample) { sample.start() }
                    MovePreview(start, sample.moves, sample.label, height = 200.dp, pace = model.pace, showLetters = model.showLetters)
                }
                val action: Pair<String, () -> Unit>? = when (m.link) {
                    MethodLink.LEARN -> "Open the lessons" to { model.tab(Screen.Learn) }
                    MethodLink.CFOP -> "Open CFOP" to { model.go(Screen.Method) }
                    MethodLink.OLL_TRAINER -> "Open OLL trainer" to { model.go(Screen.Trainer(AlgSet.OLL)) }
                    MethodLink.PLL_TRAINER -> "Open PLL trainer" to { model.go(Screen.Trainer(AlgSet.PLL)) }
                    MethodLink.NONE -> null
                }
                if (action != null) NeonButton(action.first, Modifier.padding(top = 4.dp), primary = true, onClick = action.second)
                else Text("Guided lessons for this method are coming.", style = bodyStyle(13, color = Ink.Dim))
            }
        }
    }
}

// ---------------------------------------------------------------- CFOP page

@Composable
fun MethodScreen(model: AppModel) {
    var full by remember { mutableStateOf(Guide.progress(Guide.threeByThree[1], model.learned)?.let { it.first == it.second } == true) }
    val ollIds = if (full) Algorithms.oll.map { it.id } else (Algorithms.ollEdges + Algorithms.oll.filter { it.twoLook }).map { it.id }
    val pllIds = if (full) Algorithms.pll.map { it.id } else Algorithms.pll.filter { it.twoLook }.map { it.id }
    fun count(ids: List<String>) = ids.count { it in model.learned }

    Column(Modifier.fillMaxSize().background(Ink.Night).safeDrawingPadding()) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.Back, "Back", { model.back() })
            Text("3×3 · Intermediate to advanced", style = bodyStyle(13, color = Ink.Dim))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("CFOP", style = titleStyle(30))
            Text("Cross, First two layers, Orient the last layer, Permute the last layer. The method most speedcubers use.", style = bodyStyle(14, color = Ink.Soft))
            NeonTabs(listOf("4-look · 16 algorithms", "Full · 78 algorithms"), if (full) 1 else 0) { full = it == 1 }
            Column {
                StageRow("C", "Cross", "Intuitive", "Solve the four edges around one centre, on the bottom, so you can see the next step.",
                    if (full) "Plan the whole cross in the 15 s inspection. Aim for 8 moves or fewer, and try an X-cross." else "Plan the whole cross before you start the timer. Aim for 8 moves or fewer.",
                    null, Ink.NeonGood, "Practise with the timer" to { model.tab(Screen.Timer) }, null, last = false, sample = Guide.cfopStageSample('C', full), pace = model.pace)
                StageRow("F", "First two layers", "41 cases, intuitive", "Pair each corner with its edge in the top layer, then drop the pair into its slot. Four pairs.",
                    if (full) "Watch for the next pair while you insert this one." else "Learn it by understanding, not memory. Slow, smooth turns beat fast pauses.",
                    null, Ink.Neon, "Watch a pair travel" to { model.go(Screen.Journeys) }, null, last = false, sample = Guide.cfopStageSample('F', full), pace = model.pace)
                StageRow("O", if (full) "OLL" else "2-look OLL", if (full) "57 algorithms" else "3 + 7 algorithms",
                    if (full) "Make the whole top one colour in a single algorithm." else "First make a cross on top (3 algorithms), then turn the corners up (7, including Sune).",
                    if (full) "Learn the 2-look ones first, then fill in the rest a family at a time." else "Sune, R U R′ U R U2 R′, is the one you’ll use most.",
                    count(ollIds) to ollIds.size, Ink.Neon, "Open trainer" to { model.go(Screen.Trainer(AlgSet.OLL)) },
                    { model.go(Screen.Drill(AlgSet.OLL)) }, last = false, sample = Guide.cfopStageSample('O', full), pace = model.pace)
                StageRow("P", if (full) "PLL" else "2-look PLL", if (full) "21 algorithms" else "2 + 4 algorithms",
                    if (full) "Move every last-layer piece home in a single algorithm." else "Put the corners in place (T and Y), then the edges (Ua, Ub, H and Z).",
                    if (full) "Learn to spot each case from two sides, so you never turn the cube to look." else "T-perm doubles as the corner swap, so learn it first.",
                    count(pllIds) to pllIds.size, Ink.Neon, "Open trainer" to { model.go(Screen.Trainer(AlgSet.PLL)) },
                    { model.go(Screen.Drill(AlgSet.PLL)) }, last = true, sample = Guide.cfopStageSample('P', full), pace = model.pace)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).border(1.dp, CardEdge, RoundedCornerShape(16.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("HABITS THAT MAKE YOU FAST", style = bodyStyle(12, FontWeight.Bold, Violet))
                listOf(
                    "Turn slower, pause less" to "Smooth turning with no stops is faster than bursts of speed.",
                    "Look ahead" to "While one pair goes in, find the next one with your eyes.",
                    "Finger tricks" to "Flick U turns with your index finger and keep your grip, so you don’t regrip mid-algorithm.",
                    "Average of 5 and 12" to "Track averages, not single solves. The timer shows both.",
                ).forEach { (t, d) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(t, style = bodyStyle(14, FontWeight.SemiBold))
                        Text(d, style = bodyStyle(13, color = Ink.Soft))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StageRow(
    letter: String, title: String, count: String, about: String, tip: String,
    progress: Pair<Int, Int>?, ring: Color, primary: Pair<String, () -> Unit>, drill: (() -> Unit)?, last: Boolean,
    sample: com.cuberamble.app.Sample? = null, pace: com.cuberamble.app.Pace = com.cuberamble.app.Pace.NORMAL,
) {
    var showSample by remember(sample) { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.width(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(30.dp).clip(CircleShape).border(1.5.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
                Text(letter, style = bodyStyle(13, FontWeight.Bold, ring))
            }
            if (!last) Box(Modifier.padding(vertical = 4.dp).width(2.dp).height(if (showSample) 400.dp else 150.dp).background(Color(0xFF20232D)))
        }
        Column(Modifier.weight(1f).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = bodyStyle(17, FontWeight.SemiBold), modifier = Modifier.weight(1f))
                Text(count, style = bodyStyle(12, color = Ink.Dim))
            }
            Text(about, style = bodyStyle(13, color = Ink.Soft))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("›", style = bodyStyle(13, color = Ink.Neon))
                Text(tip, style = bodyStyle(13))
            }
            if (progress != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { ProgressLine(progress.first.toFloat() / progress.second, ring) }
                    Text("${progress.first} / ${progress.second}", style = monoStyle(12, Ink.Dim))
                }
            }
            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonButton(primary.first, primary = true, onClick = primary.second)
                if (drill != null) NeonButton("Drill with timer", onClick = drill)
                if (sample != null) SeeItButton(showSample) { showSample = !showSample }
            }
            if (sample != null && showSample) {
                val start = remember(sample) { sample.start() }
                MovePreview(start, sample.moves, sample.label, height = 200.dp, pace = pace)
            }
        }
    }
}

// ---------------------------------------------------------------- trainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainerScreen(model: AppModel, set: AlgSet) {
    var current by remember(set) { mutableStateOf(set) }
    var twoLookOnly by remember { mutableStateOf(false) }
    val cases = remember(current, twoLookOnly) {
        val base = if (current == AlgSet.OLL) (if (twoLookOnly) Algorithms.ollEdges else emptyList()) + Algorithms.oll else Algorithms.pll
        if (twoLookOnly) base.filter { it.twoLook } else base
    }
    var pickId by remember(current) { mutableStateOf(if (current == AlgSet.PLL) "PLLT" else "OLL27") }
    val pick = cases.firstOrNull { it.id == pickId } ?: cases.first()
    // Count what the grid shows, so the 2-look edge cases count too when they're listed.
    val learnedHere = cases.count { model.isLearned(it) }

    Column(Modifier.fillMaxSize().background(Ink.Night).safeDrawingPadding()) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.Back, "Back", { model.back() })
            Box(Modifier.weight(1f))
            Text("$learnedHere of ${cases.size} learned", style = bodyStyle(13, color = Ink.Dim), modifier = Modifier.padding(end = 10.dp))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("${current.title} trainer", style = titleStyle(26))
            NeonTabs(listOf("OLL · 57", "PLL · 21"), current.ordinal) { current = AlgSet.entries[it] }
            NeonTabs(listOf("All cases", "2-look only"), if (twoLookOnly) 1 else 0) { twoLookOnly = it == 1 }
            CaseDetail(pick, model)
            cases.groupBy { if (it.id.startsWith("EO-")) "Edges first" else it.group }.forEach { (group, list) ->
                Text(group.uppercase(), style = bodyStyle(12, FontWeight.Bold, Violet))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { c -> CaseTile(c, c.id == pick.id, model.isLearned(c)) { pickId = c.id } }
                }
            }
            Box(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CaseTile(case: AlgCase, on: Boolean, learned: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) Ink.Neon.copy(alpha = 0.10f) else CardBg)
            .border(1.dp, if (on) Ink.Neon else CardEdge, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = on; contentDescription = case.name + if (learned) ", learned" else "" }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CaseDiagram(case, 56.dp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(case.name.removeSuffix(" perm").removePrefix("OLL "), style = monoStyle(12, if (on) Ink.Neon else Ink.Text))
            if (learned) Box(Modifier.size(5.dp).clip(CircleShape).background(Ink.NeonGood))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaseDetail(case: AlgCase, model: AppModel) {
    val learned = model.isLearned(case)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardBg).border(1.dp, CardEdge, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CaseDiagram(case, 128.dp)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(case.name, style = bodyStyle(22, FontWeight.Bold))
                case.nickname?.let { Text(it, style = bodyStyle(14, FontWeight.SemiBold, Ink.Neon)) }
                Text(describe(case), style = bodyStyle(13, color = Ink.Soft))
                if (!case.id.startsWith("EO-")) Text("Comes up 1 in ${case.chanceIn} solves", style = bodyStyle(12, color = Ink.Dim))
            }
        }
        MovePreview(case.state, case.playMoves, "${case.name} in 3D · tap to pause", height = 220.dp, pace = model.pace, showLetters = true)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.semantics { contentDescription = "Algorithm: " + case.algorithm },
        ) {
            case.algorithm.split(" ").forEach { m ->
                Box(
                    Modifier.heightIn(min = 34.dp).width(40.dp).clip(RoundedCornerShape(9.dp)).border(1.dp, Ink.NightLine, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(m.replace("'", "′"), style = monoStyle(14)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton("Step through it", Modifier.weight(1f), primary = true) { model.playAlgorithm(case) }
            NeonButton(if (learned) "Learned ✓" else "I know this one", Modifier.weight(1f), good = learned) { model.toggleLearned(case) }
        }
    }
}

private fun describe(case: AlgCase): String = when {
    case.set == AlgSet.OLL -> case.group + " shape. Make the top all yellow."
    else -> {
        val t = case.travels
        val edges = t.count { !it.from.isCorner }
        val corners = t.count { it.from.isCorner }
        listOfNotNull(
            if (edges > 0) "$edges edges move" else null,
            if (corners > 0) "$corners corners move" else null,
        ).joinToString(", ").replaceFirstChar { it.uppercase() } + "."
    }
}

/**
 * The case as speedcubers draw it: the top from above, back at the top, with a strip for each
 * side. OLL shows yellow and grey; PLL shows real colours with arrows for where pieces go.
 */
@Composable
fun CaseDiagram(case: AlgCase, size: Dp) {
    val view = case.topView
    val oll = case.set == AlgSet.OLL
    val travels = case.travels
    Canvas(Modifier.size(size).semantics { contentDescription = "Diagram of ${case.name}" }) {
        val s = this.size.width
        val strip = s * 0.08f
        val gap = s * 0.025f
        val inner = s - 2 * (strip + gap)
        val cell = (inner - 2 * gap) / 3f
        val origin = strip + gap
        fun ink(c: Colour): Color = if (oll) (if (c == Colour.YELLOW) Colour.YELLOW.ui() else Color(0xFF2A2E3A)) else c.ui()
        drawRoundRect(Color(0xFF0B0C12), cornerRadius = CornerRadius(s * 0.1f))
        for (r in 0 until 3) for (c in 0 until 3) {
            drawRoundRect(
                ink(view.top[r * 3 + c]), topLeft = Offset(origin + c * (cell + gap), origin + r * (cell + gap)),
                size = Size(cell, cell), cornerRadius = CornerRadius(cell * 0.16f),
            )
        }
        for (i in 0 until 3) {
            val along = origin + i * (cell + gap)
            drawRoundRect(ink(view.back[i]), Offset(along, gap * 0.5f), Size(cell, strip), CornerRadius(strip * 0.4f))
            drawRoundRect(ink(view.front[i]), Offset(along, s - strip - gap * 0.5f), Size(cell, strip), CornerRadius(strip * 0.4f))
            drawRoundRect(ink(view.left[i]), Offset(gap * 0.5f, along), Size(strip, cell), CornerRadius(strip * 0.4f))
            drawRoundRect(ink(view.right[i]), Offset(s - strip - gap * 0.5f, along), Size(strip, cell), CornerRadius(strip * 0.4f))
        }
        if (!oll) {
            fun centre(p: TopPlace) = Offset(origin + p.col * (cell + gap) + cell / 2, origin + p.row * (cell + gap) + cell / 2)
            val drawn = HashSet<Pair<TopPlace, TopPlace>>()
            for (t in travels) {
                if (t.to to t.from in drawn) continue
                val swap = travels.any { it.from == t.to && it.to == t.from }
                arrow(centre(t.from), centre(t.to), both = swap, width = s * 0.03f)
                drawn += t.from to t.to
            }
        }
    }
}

private fun DrawScope.arrow(a: Offset, b: Offset, both: Boolean, width: Float) {
    val dx = b.x - a.x; val dy = b.y - a.y
    val l = hypot(dx, dy)
    if (l < 1f) return
    val ux = dx / l; val uy = dy / l
    val inset = width * 2.2f
    val start = Offset(a.x + ux * inset, a.y + uy * inset)
    val end = Offset(b.x - ux * inset, b.y - uy * inset)
    val ink = Color(0xFF06070B)
    drawLine(ink, start, end, strokeWidth = width, cap = StrokeCap.Round)
    fun head(tip: Offset, angle: Float) {
        val h = width * 3.2f
        val p = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(tip.x - h * cos(angle - 0.5f), tip.y - h * sin(angle - 0.5f))
            lineTo(tip.x - h * cos(angle + 0.5f), tip.y - h * sin(angle + 0.5f))
            close()
        }
        drawPath(p, ink)
    }
    val ang = atan2(dy, dx)
    head(end, ang)
    if (both) head(start, ang + Math.PI.toFloat())
}

// ---------------------------------------------------------------- drill

private enum class DrillPhase { READY, RECOGNISE, SOLVE, REVEAL }

@Composable
fun DrillScreen(model: AppModel, set: AlgSet) {
    val session = remember(set) { DrillSession(DrillSession.poolFor(Algorithms.set(set), model.learned)) }
    var phase by remember { mutableStateOf(DrillPhase.READY) }
    var started by remember { mutableLongStateOf(0L) }
    var seen by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(0L) }
    var tick by remember { mutableIntStateOf(0) }  // forces recomposition after record()
    var summary by remember { mutableStateOf(false) }
    LaunchedEffect(phase) {
        while (phase == DrillPhase.RECOGNISE || phase == DrillPhase.SOLVE) { now = SystemClock.elapsedRealtime(); delay(30) }
    }
    val last = session.results.lastOrNull()

    Column(Modifier.fillMaxSize().background(Ink.Night).safeDrawingPadding().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.Back, "Back", { model.back() })
            Text("${set.title} drill", style = bodyStyle(17, FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text(if (session.finished) "Done" else "${session.round} / ${session.rounds}", style = monoStyle(13, Ink.Dim))
        }
        // The last round still gets its reveal; the summary comes after "See results".
        if (summary) {
            DrillSummary(session) { model.back() }
            return@Column
        }
        val shown = remember(tick, phase) {
            when (phase) {
                DrillPhase.READY -> com.cuberamble.engine.Cube.solved(3)
                // record() has already picked the next case: show the one being revealed.
                DrillPhase.REVEAL -> last?.case?.state ?: session.shown()
                else -> session.shown()
            }
        }
        CubeCanvas(shown, Modifier.fillMaxWidth().weight(1f), pitchOverride = 58f, background = Ink.Night)
        val timing = when (phase) {
            DrillPhase.RECOGNISE -> now - started
            DrillPhase.SOLVE -> now - seen
            else -> 0L
        }
        Column(Modifier.fillMaxWidth().heightIn(min = 140.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (phase) {
                DrillPhase.READY -> {
                    Text("Scramble into each case, spot it, then solve it.", style = bodyStyle(15, color = Ink.Soft), textAlign = TextAlign.Center)
                    Text("Tap when you’re ready to see the first case.", style = bodyStyle(13, color = Ink.Dim), textAlign = TextAlign.Center)
                }
                DrillPhase.RECOGNISE -> {
                    Text(formatSeconds(timing), style = monoStyle(40, Ink.Neon))
                    Text("Which case is it? Tap the moment you know.", style = bodyStyle(14, color = Ink.Soft))
                }
                DrillPhase.SOLVE -> {
                    Text(formatSeconds(timing), style = monoStyle(40, Ink.Text))
                    Text("Do the algorithm on your cube, then tap Done.", style = bodyStyle(14, color = Ink.Soft))
                }
                DrillPhase.REVEAL -> if (last != null) {
                    Text(last.case.name, style = bodyStyle(20, FontWeight.Bold))
                    Text(last.case.algorithm.replace("'", "′"), style = monoStyle(14, Ink.Soft), textAlign = TextAlign.Center)
                    Text("Spotted in ${formatSeconds(last.recogniseMs)} · solved in ${formatSeconds(last.executeMs)}", style = bodyStyle(13, color = Ink.Dim))
                }
            }
        }
        val (label, action) = when (phase) {
            DrillPhase.READY -> "Show the case" to { started = SystemClock.elapsedRealtime(); now = started; phase = DrillPhase.RECOGNISE }
            DrillPhase.RECOGNISE -> "I know it" to { seen = SystemClock.elapsedRealtime(); now = seen; phase = DrillPhase.SOLVE }
            DrillPhase.SOLVE -> "Done" to {
                val end = SystemClock.elapsedRealtime()
                session.record(seen - started, end - seen); tick += 1; phase = DrillPhase.REVEAL
            }
            DrillPhase.REVEAL -> (if (session.finished) "See results" else "Next case") to {
                if (session.finished) summary = true else {
                    started = SystemClock.elapsedRealtime(); now = started; tick += 1
                    phase = DrillPhase.RECOGNISE
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (phase == DrillPhase.SOLVE) Ink.Neon else Ink.Neon.copy(alpha = 0.10f))
                .border(1.5.dp, Ink.Neon, RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = action),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = bodyStyle(17, FontWeight.Bold, if (phase == DrillPhase.SOLVE) Ink.Night else Ink.Neon)) }
    }
}

@Composable
private fun DrillSummary(session: DrillSession, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Drill done", style = titleStyle(28))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Spot" to formatSeconds(session.averageRecogniseMs()),
                "Solve" to formatSeconds(session.averageExecuteMs()),
                "Slowest" to (session.slowest()?.name?.removeSuffix(" perm") ?: "–"),
            ).forEach { (k, v) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Track).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(k, style = bodyStyle(11, color = Ink.Dim))
                    Text(v, style = monoStyle(16))
                }
            }
        }
        Text("Averages per case. Practise your slowest one a few times, then drill again.", style = bodyStyle(14, color = Ink.Soft))
        NeonButton("Finish", Modifier.fillMaxWidth(), primary = true, onClick = onDone)
    }
}

// ---------------------------------------------------------------- shared bits

@Composable
fun NeonTabs(options: List<String>, chosen: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Track).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, o ->
            val on = i == chosen
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) Ink.Neon.copy(alpha = 0.10f) else Color.Transparent)
                    .border(1.dp, if (on) Ink.Neon else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .semantics { selected = on }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) { Text(o, style = bodyStyle(14, FontWeight.SemiBold, if (on) Ink.Neon else Ink.Soft), textAlign = TextAlign.Center) }
        }
    }
}

@Composable
fun NeonButton(text: String, modifier: Modifier = Modifier, primary: Boolean = false, good: Boolean = false, onClick: () -> Unit) {
    val edge = when { good -> Ink.NeonGood.copy(alpha = 0.6f); primary -> Ink.Neon; else -> Ink.NightLine }
    val ink = when { good -> Ink.NeonGood; primary -> Ink.Neon; else -> Ink.Text }
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (primary) Ink.Neon.copy(alpha = 0.08f) else Color.Transparent)
            .border(1.dp, edge, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = bodyStyle(13, FontWeight.SemiBold, ink), textAlign = TextAlign.Center) }
}

@Composable
private fun ProgressLine(fraction: Float, ink: Color) {
    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF20232D))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(3.dp).clip(RoundedCornerShape(2.dp)).background(ink))
    }
}
