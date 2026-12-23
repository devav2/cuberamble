package com.cuberamble.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cuberamble.engine.Colour

object Ink {
    val Ground = Color(0xFF121316)
    val Deep = Color(0xFF08090B)
    val Surface = Color(0xFF1D1F24)
    val Raised = Color(0xFF2A2C33)
    val Line = Color(0xFF33363E)
    val Text = Color(0xFFF4F3EF)
    val Soft = Color(0xFFC9CBD1)
    val Muted = Color(0xFFA9ACB4)
    val Accent = Color(0xFFFFD21F)
    val OnAccent = Color(0xFF15140F)
    val AccentTint = Color(0xFF2A2719)
    val Good = Color(0xFF1FA85B)

    // The minimal player: near-black ground, quiet greys and one neon accent for what moves.
    val Night = Color(0xFF06070B)
    val NightRaised = Color(0xFF10121A)
    val NightLine = Color(0xFF2A2E3A)
    val Dim = Color(0xFF8E94A6)
    val Neon = Color(0xFF7DE3FF)
    val NeonViolet = Color(0xFFB9A2FF)
    val NeonGood = Color(0xFF46E6A6)
    val Danger = Color(0xFFFF6B6B)
}

fun Colour.ui(): Color = when (this) {
    Colour.WHITE -> Color(0xFFF5F5F0)
    Colour.YELLOW -> Color(0xFFFFD21F)
    Colour.RED -> Color(0xFFE5342B)
    Colour.ORANGE -> Color(0xFFFF8A1E)
    Colour.BLUE -> Color(0xFF2B6BE6)
    Colour.GREEN -> Color(0xFF1FA85B)
}

fun Colour.onUi(): Color = if (this == Colour.BLUE) Color.White else Ink.OnAccent

val Display: FontFamily = FontFamily.SansSerif
val Body: FontFamily = FontFamily.SansSerif
val Mono: FontFamily = FontFamily.Monospace

fun titleStyle(size: Int) = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size * 1.12f).sp, color = Ink.Text)
fun bodyStyle(size: Int = 16, weight: FontWeight = FontWeight.Normal, color: Color = Ink.Text) =
    TextStyle(fontFamily = Body, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 1.35f).sp, color = color)
fun monoStyle(size: Int, color: Color = Ink.Text) = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = size.sp, color = color)

enum class Glyph(val path: String, val filled: Boolean = false) {
    Back("M15 5l-7 7 7 7"),
    Forward("M9 5l7 7-7 7"),
    Sliders("M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0"),
    Camera("M4 8h3l2-3h6l2 3h3v11H4zM8.5 13a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0"),
    Bolt("M13 3L5 14h6l-1 7 8-11h-6z"),
    Cube("M12 3l8 4.5v9L12 21l-8-4.5v-9zM4 7.5l8 4.5 8-4.5M12 12v9"),
    Book("M12 6c-2-1.5-5-2-8-2v14c3 0 6 .5 8 2 2-1.5 5-2 8-2V4c-3 0-6 .5-8 2zM12 6v14"),
    Check("M5 13l4 4L19 7"),
    Play("M8 5l11 7-11 7z", filled = true),
    Pause("M6 5h4v14H6zM14 5h4v14h-4z", filled = true),
    ArrowLeft("M19 12H5M11 6l-6 6 6 6"),
    ArrowRight("M5 12h14M13 6l6 6-6 6"),
    ArrowUp("M12 19V5M6 11l6-6 6 6"),
    ArrowDown("M12 5v14M6 13l6 6 6-6"),
    TurnRight("M20 12a8 8 0 1 1-2.3-5.7M20 4v5h-5"),
    TurnLeft("M4 12a8 8 0 1 0 2.3-5.7M4 4v5h5"),
    Clock("M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 9v4l2 2M10 2h4"),
    Refresh("M20 12a8 8 0 1 1-2.3-5.7M20 4v5h-5"),
    Chart("M4 20V10M10 20V4M16 20v-7M22 20H2"),
    Share("M12 3v12M7 8l5-5 5 5M5 21h14"),
    Close("M6 6l12 12M18 6L6 18"),
    Route("M6 19a2 2 0 1 0 0-.01M18 5a2 2 0 1 0 0-.01M6 17V9a4 4 0 0 1 4-4h2M18 7v8a4 4 0 0 1-4 4h-2"),
    Gear("M12 2.5l1.6 2.3 2.7-.8.5 2.8 2.7.9-.9 2.7 2 1.9-2 1.9.9 2.7-2.7.9-.5 2.8-2.7-.8L12 21.5l-1.6-2.3-2.7.8-.5-2.8-2.7-.9.9-2.7-2-1.9 2-1.9-.9-2.7 2.7-.9.5-2.8 2.7.8zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z"),
    Bulb("M9 18h6M10 21h4M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2.1h5c0-.9.4-1.6 1-2.1A6 6 0 0 0 12 3z"),
    SkipBack("M6 6h2v12H6zM9.5 12l8.5 6V6z", filled = true),
    SkipForward("M6 18l8.5-6L6 6v12zM16 6v12h2V6h-2z", filled = true),
    Undo("M3 10h10a5 5 0 0 1 5 5v2M3 10l5-5M3 10l5 5"),
    SoundOn("M11 5L6 9H2v6h4l5 4V5zM15.54 8.46a5 5 0 0 1 0 7.07M19.07 4.93a10 10 0 0 1 0 14.14"),
    SoundOff("M11 5L6 9H2v6h4l5 4V5zM23 9l-6 6M17 9l6 6"),
    Layers("M12 3l9 5-9 5-9-5zM3 13l9 5 9-5M3 17.5l9 5 9-5"),
    More("M3.3 12a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0zM10.3 12a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0zM17.3 12a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0z", filled = true),
}

fun com.cuberamble.engine.Arrow.glyph(): Glyph = when (this) {
    com.cuberamble.engine.Arrow.LEFT -> Glyph.ArrowLeft
    com.cuberamble.engine.Arrow.RIGHT -> Glyph.ArrowRight
    com.cuberamble.engine.Arrow.UP -> Glyph.ArrowUp
    com.cuberamble.engine.Arrow.DOWN -> Glyph.ArrowDown
    com.cuberamble.engine.Arrow.CLOCKWISE -> Glyph.TurnRight
    com.cuberamble.engine.Arrow.COUNTER_CLOCKWISE -> Glyph.TurnLeft
}

@Composable
fun GlyphIcon(glyph: Glyph, tint: Color = Ink.Text, size: Dp = 24.dp, width: Float = 2f) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        scale(s, s, pivot = Offset.Zero) {
            if (glyph.filled) {
                drawPath(path, tint)
            } else {
                drawPath(path, tint, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
fun IconAction(glyph: Glyph, label: String, onClick: () -> Unit, tint: Color = Ink.Text) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, tint) }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, glyph: Glyph? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) Ink.Accent else Ink.Surface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        val ink = if (enabled) Ink.OnAccent else Ink.Muted
        if (glyph != null) GlyphIcon(glyph, ink, 22.dp, 2.2f)
        Text(text, style = bodyStyle(17, FontWeight.Bold, ink))
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Ink.Surface)
            .border(BorderStroke(1.dp, Ink.Line), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = bodyStyle(16, FontWeight.SemiBold)) }
}

@Composable
fun TopBar(title: String?, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(end = 0.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(Glyph.Back, "Back", onBack)
        if (title != null) Text(title, style = titleStyle(22), modifier = Modifier.padding(start = 4.dp).weight(1f))
        else Box(Modifier.weight(1f))
        trailing()
    }
}

/** The 2×2 / 3×3 / 4×4 picker used wherever size matters. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(Ink.Surface).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (on) Ink.Accent else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = bodyStyle(15, FontWeight.Bold, if (on) Ink.OnAccent else Ink.Text)) }
        }
    }
}

@Composable
fun MoveChip(
    text: String, current: Boolean, past: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    arrow: Glyph? = null, showText: Boolean = true, label: String = text,
) {
    val bg = if (current) Ink.Accent else if (past) Ink.Raised else Color.Transparent
    val ink = if (current) Ink.OnAccent else if (past) Ink.Muted else Ink.Text
    Box(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, if (current) Ink.Accent else Ink.Line, RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Go to move: $label" },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (arrow != null) GlyphIcon(arrow, ink, 18.dp, 2.4f)
            if (showText || arrow == null) Text(text, style = monoStyle(14, ink))
        }
    }
}
