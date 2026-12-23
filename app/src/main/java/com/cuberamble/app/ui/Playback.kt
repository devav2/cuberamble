package com.cuberamble.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cuberamble.app.AppModel
import com.cuberamble.app.Pace
import com.cuberamble.app.view.ArrowScale
import kotlin.math.roundToInt

/** Slow / Normal / Fast, shared by every screen that plays moves. */
@Composable
fun PaceRow(model: AppModel, modifier: Modifier = Modifier) {
    Segmented(Pace.entries.map { it.label }, model.pace.ordinal, { model.choosePace(Pace.entries[it]) }, modifier.fillMaxWidth())
}

@Composable
fun SettingToggle(label: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, if (on) Ink.Accent else Ink.Line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch, onClick = onClick)
            .semantics { stateDescription = if (on) "On" else "Off" }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Box(
            Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(if (on) Ink.Accent else Ink.Line),
            contentAlignment = Alignment.Center,
        ) { if (on) GlyphIcon(Glyph.Check, Ink.OnAccent, 14.dp, 3f) }
        Text(label, style = bodyStyle(14, FontWeight.SemiBold))
    }
}

/** A soft neon halo drawn behind an element: round for circles, a band for thin bars. */
fun Modifier.neonGlow(colour: Color, radius: Dp, shape: Shape): Modifier = drawBehind {
    val r = radius.toPx()
    if (shape == CircleShape) {
        val outer = size.minDimension / 2 + r
        drawCircle(
            Brush.radialGradient(
                0f to colour.copy(alpha = 0.45f),
                (size.minDimension / 2) / outer to colour.copy(alpha = 0.28f),
                1f to Color.Transparent,
                center = center, radius = outer,
            ),
            radius = outer,
        )
    } else {
        drawRoundRect(
            Brush.verticalGradient(
                0f to Color.Transparent, 0.5f to colour.copy(alpha = 0.4f), 1f to Color.Transparent,
                startY = -r, endY = size.height + r,
            ),
            topLeft = Offset(-r / 2, -r), size = Size(size.width + r, size.height + 2 * r),
            cornerRadius = CornerRadius(r, r),
        )
    }
}

/**
 * Everything about how moves play, kept off the player itself. Opens from the ⋯ button as a sheet
 * over the screen; tap outside, press back or Done to close.
 */
@Composable
fun PlaybackSheet(
    open: Boolean,
    model: AppModel,
    teaching: Boolean?,
    onTeach: () -> Unit,
    onFewest: () -> Unit,
    onClose: () -> Unit,
) {
    if (open) BackHandler(onBack = onClose)
    AnimatedVisibility(open, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            open,
            enter = slideInVertically(tween(260)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(200)),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(Ink.NightRaised)
                    .border(1.dp, Ink.Neon.copy(alpha = 0.28f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .clickable(remember { MutableInteractionSource() }, indication = null) { }
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text("Playback", style = bodyStyle(17, FontWeight.SemiBold))
                NeonChoice("Speed", Pace.entries.map { it.label }, model.pace.ordinal) { model.choosePace(Pace.entries[it]) }
                if (teaching != null) {
                    NeonChoice("Solution", listOf("Fewest moves", "Teach me"), if (teaching) 1 else 0) {
                        if (it == 1 && !teaching) onTeach() else if (it == 0 && teaching) onFewest()
                    }
                }
                ArrowSizeSlider(model.arrowScale) { model.chooseArrowScale(it) }
                NeonSwitch("Pause after each move", "Wait for you before the next turn", model.waitForMe) { model.toggleWaitForMe() }
                NeonSwitch("Show move letters", "Add R, U′ and so on under each step", model.showLetters) { model.toggleLetters() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Ink.NightLine, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("Done", style = bodyStyle(15, FontWeight.SemiBold)) }
            }
        }
    }
}

@Composable
internal fun NeonChoice(label: String, options: List<String>, chosen: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = bodyStyle(13, color = Ink.Dim))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Ink.NightLine.copy(alpha = 0.5f)).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEachIndexed { i, o ->
                val on = i == chosen
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (on) Ink.Neon.copy(alpha = 0.10f) else Color.Transparent)
                        .border(1.dp, if (on) Ink.Neon else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable(role = Role.Tab) { onSelect(i) }
                        .semantics { selected = on },
                    contentAlignment = Alignment.Center,
                ) { Text(o, style = bodyStyle(14, FontWeight.Medium, if (on) Ink.Neon else Ink.Soft)) }
            }
        }
    }
}

@Composable
internal fun NeonSwitch(label: String, about: String, on: Boolean, onFlip: () -> Unit) {
    val knob by animateDpAsState(if (on) 21.dp else 3.dp, tween(220), label = "knob")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Switch, onClick = onFlip)
            .semantics { stateDescription = if (on) "On" else "Off" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = bodyStyle(15, FontWeight.Medium))
            Text(about, style = bodyStyle(13, color = Ink.Dim))
        }
        Box(
            Modifier
                .width(46.dp)
                .height(28.dp)
                .then(if (on) Modifier.neonGlow(Ink.Neon, 6.dp, RoundedCornerShape(14.dp)) else Modifier)
                .clip(RoundedCornerShape(14.dp))
                .background(if (on) Ink.Neon.copy(alpha = 0.18f) else Ink.NightLine.copy(alpha = 0.5f))
                .border(1.dp, if (on) Ink.Neon else Ink.NightLine, RoundedCornerShape(14.dp)),
        ) {
            Box(
                Modifier
                    .offset(x = knob, y = 3.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (on) Ink.Neon else Ink.Dim),
            )
        }
    }
}

/** Arrow size and thickness, 0.85× to 1.55× in steps of 0.05. The arrows on the cube change as you drag. */
@Composable
internal fun ArrowSizeSlider(value: Float, onChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Arrow size and thickness", style = bodyStyle(15, FontWeight.Medium), modifier = Modifier.weight(1f))
            Text(ArrowScale.label(value), style = monoStyle(14, Ink.Neon))
        }
        Slider(
            value = value,
            onValueChange = { onChange(ArrowScale.snap(it)) },
            valueRange = ArrowScale.MIN..ArrowScale.MAX,
            steps = ArrowScale.steps,
            colors = SliderDefaults.colors(
                thumbColor = Ink.Neon,
                activeTrackColor = Ink.Neon,
                inactiveTrackColor = Ink.NightLine,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier.semantics { stateDescription = "%.2f times".format(value) },
        )
        Row(Modifier.fillMaxWidth()) {
            Text("Thinner", style = bodyStyle(12, color = Ink.Dim), modifier = Modifier.weight(1f))
            Text("Bolder", style = bodyStyle(12, color = Ink.Dim))
        }
    }
}

/** The ⋯ button that opens [PlaybackSheet]. */
@Composable
fun MoreButton(onClick: () -> Unit) = IconAction(Glyph.More, "Playback settings", onClick)

/** The big card that says what to do next, with an arrow for the direction. */
@Composable
fun MoveCard(glyph: Glyph, title: String, detail: String, good: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Ink.Surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(62.dp).clip(RoundedCornerShape(14.dp)).background(if (good) Ink.Good else Ink.AccentTint),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(glyph, if (good) Color.White else Ink.Accent, 38.dp, 2.4f) }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = bodyStyle(18, FontWeight.Bold))
            if (detail.isNotEmpty()) Text(detail, style = bodyStyle(14, color = Ink.Soft))
        }
    }
}
