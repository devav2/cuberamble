package com.cuberamble.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cuberamble.app.AppModel
import com.cuberamble.app.view.ScanRules
import com.cuberamble.app.camera.CameraGate
import com.cuberamble.app.camera.Lens
import com.cuberamble.app.camera.ScanGate
import com.cuberamble.app.camera.StickerSampler
import com.cuberamble.engine.CellSample
import com.cuberamble.engine.Colour
import com.cuberamble.engine.Cube
import com.cuberamble.engine.Face
import com.cuberamble.engine.FaceLock
import com.cuberamble.engine.FaceReading
import com.cuberamble.engine.Rgb
import com.cuberamble.engine.ScanHint
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import kotlin.math.roundToInt

private const val GUIDE = 0.82f

private data class ScanFace(val face: Face, val fixedTip: String, val freeTip: String)

private val ORDER = listOf(
    ScanFace(Face.F, "Show the green centre, with white on top.", "Show any side. Remember which side is on top."),
    ScanFace(Face.R, "Turn the cube left to show the red centre. White stays on top.", "Turn the whole cube a quarter to the left."),
    ScanFace(Face.B, "Turn left again to show the blue centre. White stays on top.", "Turn left again, keeping the same side on top."),
    ScanFace(Face.L, "Turn left again to show the orange centre. White stays on top.", "Turn left once more."),
    ScanFace(Face.U, "Back to green, then tip the cube towards you to show the white centre.", "Back to the first side, then tip the top towards you."),
    ScanFace(Face.D, "Back to green, then tip the cube away to show the yellow centre.", "Back to the first side, then tip the bottom towards you."),
)

/** What's kept for a finished side: raw samples for solving and colours for the "not turned" check. */
private class Captured(val samples: List<Rgb>, val colours: List<Colour?>)

private fun hintText(reading: FaceReading?, expected: Colour?): String = when (reading?.hint) {
    null, ScanHint.FIND_CUBE -> "Fit the cube inside the frame."
    ScanHint.TOO_DARK -> "It's a bit dark. Try more light or the torch."
    ScanHint.HOLD_STILL -> "Reading the colours. Hold still."
    ScanHint.WRONG_SIDE -> "That looks like the ${reading.seenCentre?.label} side. Show the ${expected?.label} centre."
    ScanHint.NOT_TURNED -> "That's the side you just scanned. Turn the cube."
    ScanHint.LOCKED -> "Got it."
}

@Composable
fun ScanScreen(model: AppModel) {
    val context = LocalContext.current
    val n = model.size
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        asked = true
    }
    LaunchedEffect(Unit) { if (CameraGate.shouldAsk(hasCamera, allowed)) request.launch(Manifest.permission.CAMERA) }
    val gate = CameraGate.gate(hasCamera, allowed, asked, failed)
    val live = gate == ScanGate.READY

    var index by remember { mutableIntStateOf(0) }
    var torch by remember { mutableStateOf(false) }
    val captured = remember { mutableStateMapOf<Face, Captured>() }
    val finished = index >= ORDER.size
    val current = ORDER[index.coerceAtMost(ORDER.size - 1)]
    val expected = if (n % 2 == 1) Cube.SCAN_FRAME.getValue(current.face) else null

    var reading by remember(index) { mutableStateOf<FaceReading?>(null) }
    var locked by remember(index) { mutableStateOf<Captured?>(null) }
    var slow by remember(index) { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val lock = remember(index, n, attempt) {
        val before = ORDER.getOrNull(index - 1)?.let { captured[it.face]?.colours }
        FaceLock(n, expected, before)
    }
    LaunchedEffect(index, attempt) { delay(7000); slow = true }

    fun onCells(cells: List<CellSample>) {
        if (locked != null || finished) return
        val r = lock.offer(cells)
        reading = r
        if (r.hint == ScanHint.LOCKED) locked = Captured(r.samples, r.colours)
    }

    fun capturedIndices(): Set<Int> = ORDER.indices.filter { ORDER[it].face in captured }.toSet()

    fun nextSide() {
        locked?.let { captured[current.face] = it }
        index = ScanRules.next(index, capturedIndices(), ORDER.size)
    }

    Column(
        Modifier.fillMaxSize().background(Ink.Deep).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar(null, { model.back() }) {
            Text("$n×$n", style = monoStyle(15), modifier = Modifier.padding(end = 8.dp))
            if (live) IconAction(Glyph.Bolt, if (torch) "Turn torch off" else "Turn torch on", { torch = !torch }, if (torch) Ink.Accent else Ink.Text)
        }
        Text(
            when {
                finished -> "All six sides read"
                locked != null -> "Side ${index + 1} of 6 done"
                else -> "Side ${index + 1} of 6"
            },
            style = titleStyle(30),
        )
        Text(
            when {
                finished -> "Next, check the colours before solving."
                locked != null -> "Colours recognised. Move on when you're ready."
                n % 2 == 1 -> current.fixedTip
                else -> current.freeTip
            },
            style = bodyStyle(16, color = Ink.Soft),
        )
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Color(0xFF17191D)),
            contentAlignment = Alignment.Center,
        ) {
            val done = locked
            if (finished) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TickBadge()
                    Text("Ready to check", style = bodyStyle(18, FontWeight.SemiBold))
                }
            } else if (done != null) {
                LockedFace(n, done.colours)
            } else if (live) {
                CameraFeed(n, torch, onUnavailable = { failed = true }) { onCells(it) }
                GridGuide(n, reading)
            } else {
                CameraGate.message(gate)?.let { Text(it, style = bodyStyle(16), modifier = Modifier.padding(24.dp)) }
            }
        }
        if (!finished && locked == null && live) {
            val progress by animateFloatAsState(reading?.progress ?: 0f, label = "reading")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Ink.Line)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress).clip(RoundedCornerShape(3.dp)).background(Ink.Accent))
                }
                Text(hintText(reading, expected), style = bodyStyle(15, FontWeight.SemiBold))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ORDER.forEachIndexed { i, f ->
                val has = f.face in captured
                val here = i == index
                val colour = Cube.SCAN_FRAME.getValue(f.face)
                val showColour = has && n % 2 == 1
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (showColour) colour.ui() else if (has) Ink.Raised else Color.Transparent)
                        .border(2.dp, if (here) Ink.Accent else if (has) Ink.Raised else Ink.Line, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { index = i }
                        .semantics { contentDescription = (if (has) "Rescan side " else "Side ") + (i + 1) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (has) {
                        GlyphIcon(Glyph.Check, if (showColour) colour.onUi() else Ink.Text, 20.dp)
                    } else {
                        Text("${i + 1}", style = bodyStyle(15, FontWeight.Bold, Ink.Soft))
                    }
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
        ) {
            when {
                finished -> PrimaryButton(if (model.solving) "Working out the cube…" else "Check colours", { model.finishScan(captured.mapValues { it.value.samples }) }, enabled = !model.solving && ScanRules.complete(capturedIndices(), ORDER.size))
                locked != null -> {
                    val last = ScanRules.isLast(index, capturedIndices(), ORDER.size)
                    PrimaryButton(if (last) "Finish" else "Next side", { nextSide() }, glyph = Glyph.Forward)
                    SecondaryButton("Scan this side again", { locked = null; slow = false; reading = null; attempt += 1 })
                }
                else -> {
                    val r = reading
                    if (slow && r != null) {
                        SecondaryButton("Use this reading anyway", { locked = Captured(r.samples, r.colours) })
                    }
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clickable(role = Role.Button) { val verify = model.verifying; model.back(); model.startManual(verify) },
                        contentAlignment = Alignment.Center,
                    ) { Text("Type the colours in instead", style = bodyStyle(15, FontWeight.SemiBold)) }
                }
            }
        }
    }
}

@Composable
private fun TickBadge() {
    Box(Modifier.size(72.dp).clip(CircleShape).background(Ink.Good), contentAlignment = Alignment.Center) {
        GlyphIcon(Glyph.Check, Color.White, 44.dp, 3f)
    }
}

/** The frozen result for a side: the stickers as read, with a large tick over them. */
@Composable
private fun LockedFace(n: Int, colours: List<Colour?>) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxSize(GUIDE).clip(RoundedCornerShape(14.dp)).background(Ink.Deep).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            for (r in 0 until n) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (c in 0 until n) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colours[r * n + c]?.ui()?.copy(alpha = 0.55f) ?: Ink.Line),
                    )
                }
            }
        }
        TickBadge()
    }
}

@Composable
private fun CameraFeed(n: Int, torch: Boolean, onUnavailable: () -> Unit, onCells: (List<CellSample>) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    // TextureView-backed, so the flip below that undoes the front camera's mirror actually applies:
    // the default SurfaceView draws on its own layer and ignores Compose transforms.
    val view = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    // The front camera's preview is drawn mirrored like a selfie, but the frames we read are not.
    // Undo the mirror so the cube on screen, the live dots and the saved side all match.
    var front by remember { mutableStateOf(false) }
    val latest = remember { arrayOf(onCells) }
    latest[0] = onCells

    DisposableEffect(n, owner) {
        val executor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener({
          // The screen may have closed before the camera was ready: don't open it then.
          if (disposed) return@addListener
          // Any camera failure (none fitted, in use, blocked) falls back to typing the colours in.
          try {
            val p = future.get()
            provider = p
            val lens = CameraGate.lens(p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA), p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA))
            front = lens == Lens.FRONT
            val selector = when (lens) {
                Lens.BACK -> CameraSelector.DEFAULT_BACK_CAMERA
                Lens.FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
                null -> { onUnavailable(); return@addListener }
            }
            val ratio = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
            val preview = Preview.Builder().setResolutionSelector(ratio).build().also { it.surfaceProvider = view.surfaceProvider }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(ratio)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(executor, StickerSampler(n, GUIDE) { cells -> mainExecutor.execute { latest[0](cells) } })
            p.unbindAll()
            val bound = p.bindToLifecycle(owner, selector, preview, analysis)
            camera = bound
            // A cube's dark body fools auto exposure into washing out the stickers, so hold it a little lower.
            val exposure = bound.cameraInfo.exposureState
            if (exposure.isExposureCompensationSupported) {
                val steps = (-1f / exposure.exposureCompensationStep.toFloat()).roundToInt()
                bound.cameraControl.setExposureCompensationIndex(steps.coerceIn(exposure.exposureCompensationRange.lower, exposure.exposureCompensationRange.upper))
            }
          } catch (e: Exception) {
            onUnavailable()
          }
        }, mainExecutor)
        onDispose {
            disposed = true
            provider?.unbindAll()
            camera = null
            executor.shutdown()
        }
    }
    LaunchedEffect(camera, torch) {
        val c = camera ?: return@LaunchedEffect
        if (c.cameraInfo.hasFlashUnit()) c.cameraControl.enableTorch(torch)
    }
    AndroidView(factory = { view }, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = if (front) -1f else 1f })
}

/** The frame to fit the cube in, with a live colour reading in each cell. */
@Composable
private fun GridGuide(n: Int, reading: FaceReading?) {
    Canvas(Modifier.fillMaxSize()) {
        val side = size.width * GUIDE
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val cell = side / n
        val grid = Color.White.copy(alpha = 0.5f)
        for (i in 0..n) {
            drawLine(grid, Offset(left + i * cell, top), Offset(left + i * cell, top + side), 2f)
            drawLine(grid, Offset(left, top + i * cell), Offset(left + side, top + i * cell), 2f)
        }
        val arm = 32.dp.toPx()
        val stroke = 4.dp.toPx()
        val corners = listOf(
            Offset(left, top) to Offset(1f, 1f), Offset(left + side, top) to Offset(-1f, 1f),
            Offset(left, top + side) to Offset(1f, -1f), Offset(left + side, top + side) to Offset(-1f, -1f),
        )
        corners.forEach { (p, d) ->
            drawLine(Ink.Accent, p, Offset(p.x + d.x * arm, p.y), stroke)
            drawLine(Ink.Accent, p, Offset(p.x, p.y + d.y * arm), stroke)
        }
        reading?.colours?.forEachIndexed { i, colour ->
            val dot = cell * 0.26f
            val x = left + (i % n + 0.5f) * cell - dot / 2
            val y = top + (i / n + 0.5f) * cell - dot / 2
            if (colour != null) drawRoundRect(colour.ui(), Offset(x, y), Size(dot, dot), CornerRadius(dot / 4))
            drawRoundRect(if (colour != null) Ink.Deep else Color.White, Offset(x, y), Size(dot, dot), CornerRadius(dot / 4), style = Stroke(3f))
        }
    }
}
