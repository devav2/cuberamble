package com.cuberamble.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cuberamble.app.Pace
import com.cuberamble.app.view.MiniCube
import com.cuberamble.app.view.MiniRole
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Move
import com.cuberamble.engine.plain
import kotlinx.coroutines.delay

/**
 * A 3D sample that plays [moves] from [start] over and over: the arrows show each turn, it turns,
 * then after the last move it rests and starts again. Tap to pause or carry on.
 */
@Composable
fun MovePreview(
    start: Cube,
    moves: List<Move>,
    caption: String,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
    pace: Pace = Pace.NORMAL,
    showLetters: Boolean = false,
) {
    var step by remember(start, moves) { mutableIntStateOf(0) }
    var turning by remember(start, moves) { mutableStateOf<Move?>(null) }
    var paused by remember { mutableStateOf(false) }
    val spin = remember { Animatable(0f) }
    val cube = remember(start, moves, step) { start.copy().apply(moves.take(step)) }
    LaunchedEffect(start, moves, paused) {
        // A pause can land mid-turn: settle the layer before carrying on.
        turning = null
        spin.snapTo(0f)
        while (!paused) {
            if (step >= moves.size) { delay(1400); step = 0; delay(500); continue }
            delay(pace.lookMs)
            if (paused) break
            turning = moves[step]
            spin.snapTo(0f)
            spin.animateTo(1f, tween(pace.turnMs, easing = FastOutSlowInEasing))
            step += 1
            turning = null
            spin.snapTo(0f)
            delay(pace.settleMs)
        }
    }
    val next = moves.getOrNull(step)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(16.dp))
                .background(Ink.Night)
                .clickable(role = Role.Button) { paused = !paused }
                .semantics { contentDescription = "3D sample: $caption"; stateDescription = if (paused) "Paused" else "Playing" },
        ) {
            CubeCanvas(
                cube, Modifier.fillMaxWidth().height(height), turning, spin.value,
                highlight = if (turning == null) next else null, background = Ink.Night,
                onTap = { paused = !paused },
            )
            if (paused) {
                Box(Modifier.align(Alignment.Center).size(56.dp).clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Play, Ink.Neon, 26.dp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(caption, style = bodyStyle(13, FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text(
                if (next == null) "Done" else "${step + 1}/${moves.size}" + if (showLetters) " · ${next.notationFor(start.n)}" else "",
                style = monoStyle(12, Ink.Dim),
            )
        }
        if (next != null) Text(next.plain.words, style = bodyStyle(13, color = Ink.Soft))
    }
}

/** A small "See it in 3D" toggle used on list rows. */
@Composable
fun SeeItButton(open: Boolean, label: String = "See it in 3D", onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, if (open) Ink.Neon else Ink.Line, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = if (open) "Showing" else "Hidden" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlyphIcon(Glyph.Cube, if (open) Ink.Neon else Ink.Soft, 16.dp)
        Text(if (open) "Hide 3D" else label, style = bodyStyle(13, FontWeight.SemiBold, if (open) Ink.Neon else Ink.Text))
    }
}

/**
 * A tiny isometric cube in the same style as the 3D view of a journey: the travelling piece in full
 * colour, where it belongs outlined with dashes, everything else faint.
 */
@Composable
fun MiniCubeIcon(cube: Cube, piece: Set<Int>, home: Set<Int>, size: Dp = 56.dp, outline: Color = Ink.Accent) {
    val stickers = remember(cube, piece, home) { MiniCube.stickers(cube, piece, home) }
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        for (s in stickers) {
            val path = Path().apply {
                s.corners.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * w, y * w) else lineTo(x * w, y * w) }
                close()
            }
            val base = s.colour.ui()
            val fill = when (s.role) {
                MiniRole.PIECE -> base
                MiniRole.HOME -> base.copy(alpha = 0.22f)
                MiniRole.OTHER -> base.copy(alpha = 0.22f)
            }
            drawPath(path, fill)
            if (s.role == MiniRole.HOME) {
                drawPath(path, outline, style = Stroke(width = w * 0.03f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.05f, w * 0.035f))))
            }
        }
    }
}

/** A sticker swatch for legends, drawn like the stickers on the 3D cube. */
@Composable
fun StickerSwatch(colour: Color, alpha: Float = 1f, dashed: Boolean = false, outline: Color = Ink.Accent) {
    Canvas(Modifier.size(16.dp)) {
        val r = this.size.width
        drawRoundRect(colour.copy(alpha = alpha), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.2f))
        if (dashed) drawRoundRect(
            outline, topLeft = Offset(r * 0.06f, r * 0.06f), size = androidx.compose.ui.geometry.Size(r * 0.88f, r * 0.88f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.2f),
            style = Stroke(width = r * 0.12f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(r * 0.2f, r * 0.14f))),
        )
    }
}
