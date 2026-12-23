package com.cuberamble.app.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.Pace
import com.cuberamble.app.view.About
import com.cuberamble.app.view.ConfirmGate

/** Every tweak in one place, reached from the gear: playback, timer, progress, and about the app. */
@Composable
fun SettingsScreen(model: AppModel) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
    val gate = remember { ConfirmGate() }
    var tick by remember { mutableIntStateOf(0) }  // redraws after a tap so the confirm label updates
    // When the confirm window runs out, redraw so the button goes back to normal.
    LaunchedEffect(tick) {
        val left = gate.msLeft(SystemClock.elapsedRealtime())
        if (left > 0) { delay(left + 50); tick += 1 }
    }

    fun danger(action: String, label: String, done: () -> Unit): Pair<String, () -> Unit> {
        val armed = tick >= 0 && gate.isArmed(action, SystemClock.elapsedRealtime())
        return (if (armed) "Tap again to $label" else label.replaceFirstChar { it.uppercase() }) to {
            if (gate.tap(action, SystemClock.elapsedRealtime())) done()
            tick += 1
        }
    }

    Column(Modifier.fillMaxSize().background(Ink.Night).safeDrawingPadding()) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.Back, "Back", { model.back() })
            Text("Settings", style = titleStyle(22))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section("PLAYBACK") {
                NeonChoice("Speed", Pace.entries.map { it.label }, model.pace.ordinal) { model.choosePace(Pace.entries[it]) }
                NeonSwitch("Pause after each move", "Wait for you before the next turn", model.waitForMe) { model.toggleWaitForMe() }
                NeonSwitch("Show move letters", "Add R, U′ and so on under each step", model.showLetters) { model.toggleLetters() }
                NeonSwitch("Turn sounds", "A click on each turn in the step demo, and a chime when it solves", model.turnSounds) { model.toggleTurnSounds() }
                NeonSwitch("Focus in the step demo", "Dim the pieces a step isn't about", model.demoFocus) { model.toggleDemoFocus() }
                ArrowSizeSlider(model.arrowScale) { model.chooseArrowScale(it) }
            }
            Section("TIMER") {
                NeonSwitch("15-second inspection", "Count down before each timed solve, with competition penalties", model.inspection) { model.toggleInspection() }
            }
            Section("YOUR PROGRESS") {
                Text("${model.doneLessonCount} lessons finished · ${model.learned.size} algorithms learned", style = bodyStyle(14, color = Ink.Soft))
                val lessons = danger("lessons", "reset lessons") { model.resetLessons() }
                val algs = danger("learned", "clear learned algorithms") { model.resetLearned() }
                val solves = danger("solves", "delete all timed solves") { model.clearAllSolves() }
                listOf(lessons, algs, solves).forEach { (label, action) -> DangerButton(label, action) }
            }
            Section("ABOUT") {
                Text("Cuberamble", style = bodyStyle(18, FontWeight.Bold))
                Text(About.versionLine(version), style = monoStyle(13, Ink.Dim))
                Text(About.TAGLINE, style = bodyStyle(14, color = Ink.Soft))
                Text("Privacy", style = bodyStyle(15, FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp))
                About.privacy.forEach { Bullet(it) }
                Text("Credits", style = bodyStyle(15, FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp))
                About.credits.forEach { Bullet(it) }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ink.NightRaised).border(1.dp, Ink.NightLine, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = bodyStyle(12, FontWeight.Bold, Ink.NeonViolet))
        content()
    }
}

@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", style = bodyStyle(14, color = Ink.Neon))
        Text(text, style = bodyStyle(14, color = Ink.Soft))
    }
}

@Composable
private fun DangerButton(label: String, onClick: () -> Unit) {
    val armed = label.startsWith("Tap again")
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, if (armed) Ink.Danger else Ink.NightLine, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, style = bodyStyle(14, FontWeight.SemiBold, if (armed) Ink.Danger else Ink.Text)) }
}
