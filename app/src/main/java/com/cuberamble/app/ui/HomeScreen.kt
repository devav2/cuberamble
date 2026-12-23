package com.cuberamble.app.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.Screen
import com.cuberamble.engine.Cube

private val DEMO = mapOf(
    2 to "R U R' F",
    3 to "R U' F R2 U F' R' U2 F R U' F'",
    4 to "R U' F R2 U F' R' U2 F R U' F'",
)

@Composable
fun HomeScreen(model: AppModel) {
    val n = model.size
    val demo = remember(n) { Cube.solved(n, Cube.SCAN_FRAME).apply(DEMO.getValue(n)) }
    // Only offer to continue a lesson that was left part-way; a fresh start shows nothing here.
    val resume = model.resumeLesson()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cuberamble", style = titleStyle(22), modifier = Modifier.weight(1f))
                IconAction(Glyph.Gear, "Settings", { model.go(Screen.Settings) })
            }
            Text("Which cube do you have?", style = titleStyle(32))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(2, 3, 4).forEach { size ->
                    SizeTile(size, size == n, Modifier.weight(1f)) { model.chooseSize(size) }
                }
            }
            CubeCanvas(demo, Modifier.fillMaxWidth().height(226.dp), showHidden = false)
            PrimaryButton("Scan with camera", { model.startScan() }, glyph = Glyph.Camera)
            SecondaryButton("Enter colours by hand", { model.startManual() })
            if (resume != null) {
                val l = resume.lesson
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.Surface)
                        .clickable(role = Role.Button) { model.go(Screen.Lesson(l)) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Continue learning", style = bodyStyle(13, color = Ink.Muted))
                        Text("${l.title} on the ${l.size}×${l.size}", style = bodyStyle(16, FontWeight.SemiBold))
                        Text("You stopped at move ${resume.step + 1} of ${l.moves.size}", style = bodyStyle(13, color = Ink.Soft))
                    }
                    GlyphIcon(Glyph.Forward, size = 20.dp)
                }
            }
        }
        BottomNav(active = 0, model = model)
    }
}

@Composable
private fun SizeTile(n: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .height(84.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Ink.AccentTint else Ink.Surface)
            .border(2.dp, if (selected) Ink.Accent else Ink.Line, RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        val tint: Color = if (selected) Ink.Accent else Color(0xFF70747E)
        Column(Modifier.size(30.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(n) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(n) { Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(2.dp)).background(tint)) }
                }
            }
        }
        Text("$n×$n", style = monoStyle(15))
    }
}
