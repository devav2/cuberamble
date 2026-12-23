package com.cuberamble.app.ui

import android.opengl.GLSurfaceView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cuberamble.app.ui.gl.ArrowSpec
import com.cuberamble.app.ui.gl.CubeRenderer
import com.cuberamble.app.ui.gl.InsetRect
import com.cuberamble.app.ui.gl.Scene
import com.cuberamble.app.ui.gl.SmoothConfigChooser
import com.cuberamble.app.view.ViewRules
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Face
import com.cuberamble.engine.Move
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI

/** How cubes are shown across the app. Set once in the app from the person's settings. */
data class CubeViewSettings(val showHidden: Boolean = true, val follow: Boolean = false, val arrowScale: Float = 1.15f)

val LocalCubeView = compositionLocalOf { CubeViewSettings() }

/** An outline drawn round one sticker: solid for where a piece is, dashed (pulsing) for where it's going. */
data class Mark(val colour: Color, val dashed: Boolean)

private const val HOME_YAW = ViewRules.HOME_YAW
private const val HOME_PITCH = ViewRules.HOME_PITCH
private fun outward(face: Face) = ViewRules.outward(face)
private fun inLayer(move: Move, p: IntArray, n: Int) = ViewRules.inLayer(move, p, n)
private fun arrowLayer(move: Move, n: Int) = ViewRules.arrowLayer(move, n)
private fun layerRange(move: Move, n: Int) = ViewRules.layerRange(move, n)
private fun yawFor(move: Move?) = ViewRules.yawFor(move)
private fun pitchFor(move: Move?) = ViewRules.pitchFor(move)

/**
 * The cube in real 3D, drawn with OpenGL. [turning] rotates a layer by [progress] (0 to 1) of its
 * full turn and [highlight] lights the layer about to turn, with a curved arrow showing which way.
 * By default the view stays as the person holds the cube, and a small window shows it from behind
 * so turns on hidden sides are never missed. Drag to look around; it eases back when let go.
 * Double-tap to reset straight away.
 */
@Composable
fun CubeCanvas(
    cube: Cube,
    modifier: Modifier = Modifier,
    turning: Move? = null,
    progress: Float = 0f,
    highlight: Move? = null,
    focus: Set<Int>? = null,
    target: Set<Int>? = null,
    yawOverride: Float? = null,
    pitchOverride: Float? = null,
    outlines: Map<Int, Mark>? = null,
    showHidden: Boolean = LocalCubeView.current.showHidden,
    follow: Boolean = LocalCubeView.current.follow,
    background: Color = Ink.Ground,
    arrowScale: Float = LocalCubeView.current.arrowScale,
    /** A single tap on the cube. The cube's own touch layer takes taps, so a parent's clickable never sees them. */
    onTap: (() -> Unit)? = null,
) {
    val n = cube.n
    val lookAt = turning ?: highlight
    val yaw by animateFloatAsState(yawOverride ?: if (follow) yawFor(lookAt) else HOME_YAW, tween(700), label = "yaw")
    val pitch by animateFloatAsState(pitchOverride ?: if (follow) pitchFor(lookAt) else HOME_PITCH, tween(700), label = "pitch")
    val dragYaw = remember { Animatable(0f) }
    val dragPitch = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // The touch layer starts once; read the latest tap handler through this.
    val currentOnTap by rememberUpdatedState(onTap)
    suspend fun settleDrag() {
        delay(1200)
        kotlinx.coroutines.coroutineScope {
            launch { dragYaw.animateTo(0f, spring(stiffness = 120f)) }
            dragPitch.animateTo(0f, spring(stiffness = 120f))
        }
    }
    val returnJob = remember { arrayOfNulls<Job>(1) }

    // Sticker colours, dimming and outlines only change with the cube's state, not every frame.
    val colours = remember(cube, highlight, focus, target, outlines) {
        val area = 6 * n * n
        val face = FloatArray(area * 4)
        val rim = FloatArray(area * 4)
        val geometry = Cube.geometry(n)
        for (i in 0 until area) {
            val base = cube.colourAt(i).ui()
            val lit = highlight != null && inLayer(highlight, geometry[i].position, n)
            val strength = when {
                focus != null -> when { i in focus -> 1f; lit -> 0.55f; else -> 0.2f }
                else -> ViewRules.brightness(lit, highlight != null)
            }
            val c = mix(base, Ink.Deep, strength)
            face[i * 4] = c.red; face[i * 4 + 1] = c.green; face[i * 4 + 2] = c.blue; face[i * 4 + 3] = 1f
            val mark = outlines?.get(i)
                ?: if (target != null && i in target && (focus == null || i !in focus)) Mark(Ink.Accent, dashed = true) else null
            val r = mark?.colour ?: c
            rim[i * 4] = r.red; rim[i * 4 + 1] = r.green; rim[i * 4 + 2] = r.blue
            rim[i * 4 + 3] = if (mark?.dashed == true) 2f else 1f
        }
        face to rim
    }

    val renderer = remember { CubeRenderer() }
    val surface = remember { arrayOfNulls<GLSurfaceView>(1) }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val insetSide = minOf(maxWidth, maxHeight) * 0.38f
        val withInset = showHidden && maxHeight >= 170.dp && maxWidth >= 240.dp
        val inset = if (withInset) {
            with(density) {
                InsetRect(
                    left = (maxWidth - insetSide - 6.dp).roundToPx(),
                    top = (maxHeight - insetSide - 6.dp).roundToPx(),
                    size = insetSide.roundToPx(),
                )
            }
        } else {
            null
        }

        val angle = turning?.let { -(if (it.quarterTurns == 3) -1 else it.quarterTurns) * progress * (PI.toFloat() / 2f) } ?: 0f
        val range = turning?.let { layerRange(it, n) } ?: (1e9f to -1e9f)
        val arrowMove = turning ?: highlight
        val bg = floatArrayOf(background.red, background.green, background.blue)
        renderer.scene = Scene(
            n = n,
            stickerColours = colours.first,
            rimColours = colours.second,
            axis = turning?.let { outward(it.face) } ?: floatArrayOf(0f, 1f, 0f),
            layerMin = range.first,
            layerMax = range.second,
            angle = angle,
            yaw = yaw + dragYaw.value,
            pitch = (pitch + dragPitch.value).coerceIn(-85f, 85f),
            inset = inset,
            arrow = arrowMove?.let { ArrowSpec(outward(it.face), clockwise = it.quarterTurns != 3, twice = it.quarterTurns == 2, scale = arrowScale, layer = arrowLayer(it, n)) },
            background = bg,
        )

        // Draw on demand: only arrows and dashed outlines move by themselves, so only they need a
        // steady frame rate. Turns and drags redraw through recomposition, which requests a frame.
        val animated = arrowMove != null || colours.second.let { r -> (3 until r.size step 4).any { r[it] > 1.5f } }
        val animatedNow = remember { booleanArrayOf(true) }
        animatedNow[0] = animated
        SideEffect {
            surface[0]?.let { v ->
                val mode = if (animated) GLSurfaceView.RENDERMODE_CONTINUOUSLY else GLSurfaceView.RENDERMODE_WHEN_DIRTY
                if (v.renderMode != mode) v.renderMode = mode
                v.requestRender()
            }
        }

        val lifecycle = LocalLifecycleOwner.current.lifecycle
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).also { surface[0] = it }.apply {
                    setEGLContextClientVersion(2)
                    setEGLConfigChooser(SmoothConfigChooser())
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = if (animatedNow[0]) GLSurfaceView.RENDERMODE_CONTINUOUSLY else GLSurfaceView.RENDERMODE_WHEN_DIRTY
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { it.onPause() },
        ) { }
        // Pause drawing while the app is in the background.
        DisposableEffect(lifecycle) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> surface[0]?.onPause()
                    Lifecycle.Event.ON_RESUME -> surface[0]?.onResume()
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }

        // Touch layer above the GL surface: drag to look around, double-tap to reset.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { returnJob[0]?.cancel() },
                        onDragEnd = { returnJob[0] = scope.launch { settleDrag() } },
                        // A parent scroll can take the gesture over: ease back just the same.
                        onDragCancel = { returnJob[0] = scope.launch { settleDrag() } },
                    ) { change, drag ->
                        change.consume()
                        scope.launch { dragYaw.snapTo(dragYaw.value + drag.x * 0.4f) }
                        // Keep the tilt inside what can be shown, so dragging back responds at once.
                        scope.launch { dragPitch.snapTo((dragPitch.value + drag.y * 0.4f).coerceIn(-85f - pitch, 85f - pitch)) }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { currentOnTap?.invoke() }, onDoubleTap = {
                        returnJob[0]?.cancel()
                        scope.launch { dragYaw.animateTo(0f, tween(400)) }
                        scope.launch { dragPitch.animateTo(0f, tween(400)) }
                    })
                }
                .semantics { contentDescription = "$n by $n cube. Drag to look around; double-tap to reset the view." },
        )

        if (inset != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 6.dp)
                    .size(insetSide)
                    .border(1.dp, Ink.Line, RoundedCornerShape(10.dp)),
            ) {
                Text(
                    "Behind",
                    style = bodyStyle(11, FontWeight.Bold, Ink.Soft),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Ink.Ground.copy(alpha = 0.7f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

private fun mix(c: Color, under: Color, strength: Float): Color = Color(
    red = c.red * strength + under.red * (1 - strength),
    green = c.green * strength + under.green * (1 - strength),
    blue = c.blue * strength + under.blue * (1 - strength),
)
