package com.cuberamble.app.ui.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Pixel rectangle measured from the view's top-left, as Compose lays it out. */
data class InsetRect(val left: Int, val top: Int, val size: Int)

/**
 * Everything the renderer needs for one frame. Compose builds a new one whenever something
 * changes; the GL thread picks up the latest. [stickerColours] holds r, g, b and a material code
 * per sticker for the face, and [rimColours] the same for the sticker's edge (an outline colour
 * when a sticker is marked). Material: 1 glossy sticker, 2 pulsing outline.
 */
class Scene(
    val n: Int,
    val stickerColours: FloatArray,
    val rimColours: FloatArray,
    val axis: FloatArray,
    val layerMin: Float,
    val layerMax: Float,
    val angle: Float,
    val yaw: Float,
    val pitch: Float,
    val inset: InsetRect?,
    val arrow: ArrowSpec?,
    val background: FloatArray,
)

/**
 * Turn arrows for the layer on [normal]'s side (outward normal): chevrons on the four outer sides of
 * that layer, sliding the way it turns. Clockwise means as seen from that side. [scale] sets the
 * chevrons' size and thickness (0.85 to 1.55).
 */
data class ArrowSpec(val normal: FloatArray, val clockwise: Boolean, val twice: Boolean, val scale: Float = 1.15f, val layer: Float = Float.NaN) {
    override fun equals(other: Any?) = other is ArrowSpec && normal.contentEquals(other.normal) &&
        clockwise == other.clockwise && twice == other.twice && scale == other.scale && layer.equals(other.layer)
    override fun hashCode() = (((normal.contentHashCode() * 31 + clockwise.hashCode()) * 31 + twice.hashCode()) * 31 + scale.hashCode()) * 31 + layer.hashCode()
}

class CubeRenderer : GLSurfaceView.Renderer {
    @Volatile var scene: Scene? = null

    private var program = 0
    private var meshN = -1
    private var staticBuffer = 0
    private var colourBuffer = 0
    private var arrowBuffer = 0
    private var arrowColourBuffer = 0
    private var vertexCount = 0
    private var arrowCount = 0
    private var lastColours: FloatArray? = null
    private var lastRims: FloatArray? = null
    private var lastArrow: ArrowSpec? = null
    private var arrowBuilt = false
    private var width = 1
    private var height = 1
    private val start = SystemClock.elapsedRealtime()

    private val view = FloatArray(16)
    private val proj = FloatArray(16)
    private val shift = FloatArray(16)
    private val shifted = FloatArray(16)
    private val normalMat = FloatArray(9)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = link(VERTEX, FRAGMENT)
        val ids = IntArray(4)
        GLES20.glGenBuffers(4, ids, 0)
        staticBuffer = ids[0]; colourBuffer = ids[1]; arrowBuffer = ids[2]; arrowColourBuffer = ids[3]
        meshN = -1; lastColours = null; lastRims = null; arrowBuilt = false
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = max(1, w); height = max(1, h)
    }

    override fun onDrawFrame(gl: GL10?) {
        val s = scene
        val bg = s?.background ?: floatArrayOf(0.07f, 0.075f, 0.086f)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(bg[0], bg[1], bg[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (s == null) return
        prepare(s)

        // Main view: the cube as the person holds it, nudged away from the inset when one is shown.
        val aspect = width.toFloat() / height
        val inset = s.inset
        draw(s, s.yaw, s.pitch, aspect, if (inset != null) 1.18f else 1f, if (inset != null) -0.14f else 0f, if (inset != null) 0.08f else 0f)

        if (inset != null) {
            val y = height - inset.top - inset.size
            GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
            GLES20.glScissor(inset.left, y, inset.size, inset.size)
            GLES20.glViewport(inset.left, y, inset.size, inset.size)
            GLES20.glClearColor(0.114f, 0.122f, 0.141f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            // Seen from the opposite corner: the three sides hidden in the main view.
            draw(s, s.yaw + 180f, -s.pitch, 1f, 1.05f, 0f, 0f)
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        }
    }

    private fun prepare(s: Scene) {
        if (s.n != meshN) {
            val mesh = CubeMesh.of(s.n)
            upload(staticBuffer, mesh.data)
            vertexCount = mesh.vertexCount
            meshN = s.n
            lastColours = null
            arrowBuilt = false
        }
        if (s.stickerColours !== lastColours || s.rimColours !== lastRims) {
            val mesh = CubeMesh.of(s.n)
            val c = FloatArray(mesh.vertexCount * 4)
            for (v in 0 until mesh.vertexCount) {
                val st = mesh.sticker[v]
                val src = when {
                    st < 0 -> null
                    mesh.part[v].toInt() == 2 -> s.rimColours
                    else -> s.stickerColours
                }
                if (src == null) {
                    c[v * 4] = BODY[0]; c[v * 4 + 1] = BODY[1]; c[v * 4 + 2] = BODY[2]; c[v * 4 + 3] = 0f
                } else {
                    for (k in 0..3) c[v * 4 + k] = src[st * 4 + k]
                }
            }
            upload(colourBuffer, c)
            lastColours = s.stickerColours; lastRims = s.rimColours
        }
        if (!arrowBuilt || s.arrow != lastArrow) {
            val (geo, col) = arrowMesh(s.n, s.arrow)
            arrowCount = geo.size / 9
            if (arrowCount > 0) { upload(arrowBuffer, geo); upload(arrowColourBuffer, col) }
            lastArrow = s.arrow; arrowBuilt = true
        }
    }

    private fun draw(s: Scene, yaw: Float, pitch: Float, aspect: Float, zoom: Float, dx: Float, dy: Float) {
        val n = s.n.toFloat()
        val fitHeight = n * 6.9f
        val distance = max(fitHeight, fitHeight / aspect) * zoom
        Matrix.perspectiveM(proj, 0, 30f, aspect, distance - n * 3f, distance + n * 3f)
        Matrix.setIdentityM(shift, 0)
        Matrix.translateM(shift, 0, dx, dy, 0f)
        Matrix.multiplyMM(shifted, 0, shift, 0, proj, 0)
        Matrix.setIdentityM(view, 0)
        Matrix.translateM(view, 0, 0f, 0f, -distance)
        Matrix.rotateM(view, 0, pitch, 1f, 0f, 0f)
        Matrix.rotateM(view, 0, -yaw, 0f, 1f, 0f)
        for (r in 0..2) for (c in 0..2) normalMat[c * 3 + r] = view[c * 4 + r]

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(loc("uView"), 1, false, view, 0)
        GLES20.glUniformMatrix4fv(loc("uProj"), 1, false, shifted, 0)
        GLES20.glUniformMatrix3fv(loc("uNormal"), 1, false, normalMat, 0)
        GLES20.glUniform3f(loc("uAxis"), s.axis[0], s.axis[1], s.axis[2])
        GLES20.glUniform1f(loc("uMin"), s.layerMin)
        GLES20.glUniform1f(loc("uMax"), s.layerMax)
        GLES20.glUniform1f(loc("uAngle"), s.angle)
        val ms = SystemClock.elapsedRealtime() - start
        GLES20.glUniform1f(loc("uTime"), (ms % 600_000L) / 1000f)
        // Chevrons glide one piece-width every 0.59 s, like the design.
        GLES20.glUniform1f(loc("uSlide"), (ms % 594L) / 594f * PIECE)
        GLES20.glUniform1f(loc("uSpan"), s.n * PIECE)
        val arrow = s.arrow
        if (arrow != null) {
            val k = if (arrow.clockwise) -1f else 1f
            GLES20.glUniform3f(loc("uArrowAxis"), arrow.normal[0] * k, arrow.normal[1] * k, arrow.normal[2] * k)
            val c = if (arrow.clockwise) SKY else ROSE
            GLES20.glUniform3f(loc("uAccent"), c[0], c[1], c[2])
        }

        bind(staticBuffer, colourBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        if (arrowCount > 0) {
            bind(arrowBuffer, arrowColourBuffer)
            // Dark tracks first, then the chevrons over them, both see-through.
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, arrowCount)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    private fun bind(geometry: Int, colours: Int) {
        val stride = 9 * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, geometry)
        attrib("aPos", 3, stride, 0)
        attrib("aNormal", 3, stride, 12)
        attrib("aCentre", 3, stride, 24)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, colours)
        attrib("aColour", 4, 16, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun attrib(name: String, size: Int, stride: Int, offset: Int) {
        val l = attribs.getOrPut(name) { GLES20.glGetAttribLocation(program, name) }
        if (l < 0) return
        GLES20.glEnableVertexAttribArray(l)
        GLES20.glVertexAttribPointer(l, size, GLES20.GL_FLOAT, false, stride, offset)
    }

    // Looked up once per program: names are constants, so no strings are built each frame.
    private val locations = HashMap<String, Int>()
    private val attribs = HashMap<String, Int>()
    private fun loc(name: String): Int = locations.getOrPut(name) { GLES20.glGetUniformLocation(program, name) }

    private fun upload(buffer: Int, data: FloatArray) {
        val fb: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, fb, GLES20.GL_DYNAMIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    /**
     * Decal arrows: on each of the four outer sides of the turning layer, a faint see-through track
     * with one white chevron per piece, pointing the way that side moves. The vertex shader slides
     * the chevrons along and fades them at the ends; they turn with the layer because they carry the
     * layer's centre. Chevron vertices carry (centre offset along the track, 0, 0, kind 5); tracks
     * carry kind 6.
     */
    private fun arrowMesh(n: Int, spec: ArrowSpec?): Pair<FloatArray, FloatArray> {
        if (spec == null) return FloatArray(0) to FloatArray(0)
        val nrm = spec.normal
        val axis = nrm.indexOfFirst { it != 0f }
        val k = if (spec.clockwise) -1f else 1f
        val turnAxis = FloatArray(3) { nrm[it] * k }
        // Centre of the moving layers along the turn axis: the outer layer unless told otherwise (slices, wide turns).
        val along = if (spec.layer.isNaN()) (n - 1).toFloat() else spec.layer
        val layerCentre = FloatArray(3) { nrm[it] * along }
        val geo = ArrayList<Float>()
        val col = ArrayList<Float>()
        fun put(p: FloatArray, face: FloatArray, r: Float, kind: Float, outline: Float = 0f) {
            geo += p[0]; geo += p[1]; geo += p[2]
            geo += face[0]; geo += face[1]; geo += face[2]
            geo += layerCentre[0]; geo += layerCentre[1]; geo += layerCentre[2]
            col += r; col += outline; col += 0f; col += kind
        }
        fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        val sc = spec.scale
        for (other in 0..2) {
            if (other == axis) continue
            for (sign in floatArrayOf(1f, -1f)) {
                val face = FloatArray(3).also { it[other] = sign }
                val along = cross(turnAxis, face)          // which way this side moves
                val centre = FloatArray(3) { layerCentre[it] + face[it] * (n + 0.084f) }
                fun at(x: Float, y: Float, lift: Float) = FloatArray(3) { centre[it] + nrm[it] * x + along[it] * y + face[it] * lift }
                // Track across the whole side of the layer.
                val half = n * PIECE / 2f
                val w = 0.76f * sc
                val t1 = at(-w, -half, 0f); val t2 = at(w, -half, 0f); val t3 = at(w, half, 0f); val t4 = at(-w, half, 0f)
                put(t1, face, 0f, 6f); put(t2, face, 0f, 6f); put(t3, face, 0f, 6f)
                put(t1, face, 0f, 6f); put(t3, face, 0f, 6f); put(t4, face, 0f, 6f)
                // One chevron per piece, pointing along the turn; a half turn (R2) gets a double
                // chevron, two smaller ones nose to tail, so it reads differently from R.
                // Pair spacing 0.34 of a piece, gap to the next pair 0.66, so each pair reads as one.
                val marks = if (spec.twice) listOf(-0.17f * PIECE, 0.17f * PIECE) else listOf(0f)
                val size = if (spec.twice) 0.74f else 1f
                for (i in 0 until n) for (shiftBy in marks) {
                    val base = (i - (n - 1) / 2f) * PIECE + shiftBy
                    // A slightly bigger dark chevron first, so the white one reads on white and yellow stickers.
                    for ((grow, lift, outline) in listOf(Triple(1.22f, 0.040f, 1f), Triple(1f, 0.046f, 0f))) {
                        val hw = 0.66f * sc * grow; val hh = 0.52f * sc * grow * size; val notch = 1.04f * sc * 0.28f * grow * size
                        val tip = at(0f, base + hh, lift); val right = at(hw, base - hh, lift)
                        val mid = at(0f, base - hh + notch, lift); val left = at(-hw, base - hh, lift)
                        put(tip, face, base, 5f, outline); put(right, face, base, 5f, outline); put(mid, face, base, 5f, outline)
                        put(tip, face, base, 5f, outline); put(mid, face, base, 5f, outline); put(left, face, base, 5f, outline)
                    }
                }
            }
        }
        return geo.toFloatArray() to col.toFloatArray()
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("Shader failed: $log")
        }
        return shader
    }

    private fun link(vs: String, fs: String): Int {
        val p = GLES20.glCreateProgram()
        val v = compile(GLES20.GL_VERTEX_SHADER, vs)
        val f = compile(GLES20.GL_FRAGMENT_SHADER, fs)
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        // The program keeps what it needs; the shader objects can go.
        GLES20.glDetachShader(p, v); GLES20.glDetachShader(p, f)
        GLES20.glDeleteShader(v); GLES20.glDeleteShader(f)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(p)
            GLES20.glDeleteProgram(p)
            error("Program failed to link: $log")
        }
        locations.clear()
        attribs.clear()
        return p
    }

    companion object {
        private val BODY = floatArrayOf(0.055f, 0.058f, 0.068f)
        /** One piece's width in cube coordinates times 0.92, the design's chevron spacing. */
        private const val PIECE = 1.84f
        private val SKY = floatArrayOf(0.22f, 0.74f, 0.97f)   // clockwise turns
        private val ROSE = floatArrayOf(0.96f, 0.25f, 0.37f)  // anticlockwise turns

        private const val VERTEX = """
            uniform mat4 uView;
            uniform mat4 uProj;
            uniform mat3 uNormal;
            uniform vec3 uAxis;
            uniform float uMin;
            uniform float uMax;
            uniform float uAngle;
            uniform float uSlide;
            uniform float uSpan;
            uniform vec3 uArrowAxis;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aCentre;
            attribute vec4 aColour;
            varying vec3 vNormal;
            varying vec3 vView;
            varying vec4 vColour;
            varying float vFade;
            vec3 turn(vec3 p) {
                float c = cos(uAngle);
                float s = sin(uAngle);
                return p * c + cross(uAxis, p) * s + uAxis * dot(uAxis, p) * (1.0 - c);
            }
            void main() {
                vec3 p = aPos;
                vec3 n = aNormal;
                vFade = 1.0;
                if (aColour.a > 4.5 && aColour.a < 5.5) {
                    vec3 along = cross(uArrowAxis, aNormal);
                    float base = aColour.r;
                    float y = base + uSlide;
                    float halfSpan = uSpan * 0.5;
                    if (y > halfSpan) y -= uSpan;
                    p += along * (y - base);
                    vFade = clamp(1.0 - pow(abs(y) / (halfSpan + 0.04), 3.0), 0.05, 0.98);
                }
                float k = dot(aCentre, uAxis);
                if (k >= uMin && k <= uMax) { p = turn(p); n = turn(n); }
                vec4 v = uView * vec4(p, 1.0);
                vView = v.xyz;
                vNormal = uNormal * n;
                vColour = aColour;
                gl_Position = uProj * v;
            }
        """

        private const val FRAGMENT = """
            precision mediump float;
            uniform float uTime;
            uniform vec3 uAccent;
            varying float vFade;
            varying vec3 vNormal;
            varying vec3 vView;
            varying vec4 vColour;
            void main() {
                float kind = vColour.a;
                vec3 base = vColour.rgb;
                if (kind > 5.5) { gl_FragColor = vec4(0.035, 0.051, 0.086, 0.16); return; }
                if (kind > 4.5 && vColour.g > 0.5) { gl_FragColor = vec4(0.02, 0.03, 0.05, 0.55 * vFade); return; }
                if (kind > 4.5) {
                    float lit = max(dot(normalize(vNormal), normalize(vec3(-0.35, 0.8, 0.55))), 0.0);
                    vec3 c = mix(vec3(1.0), uAccent, 0.22) * (0.62 + 0.38 * lit) + uAccent * 0.30;
                    gl_FragColor = vec4(min(c, vec3(1.0)), 0.96 * vFade);
                    return;
                }
                vec3 n = normalize(vNormal);
                vec3 l = normalize(vec3(-0.35, 0.8, 0.55));
                vec3 fill = normalize(vec3(0.6, -0.2, 0.5));
                vec3 e = normalize(-vView);
                vec3 h = normalize(l + e);
                float diffuse = max(dot(n, l), 0.0) * 0.62 + max(dot(n, fill), 0.0) * 0.18;
                float gloss = kind > 0.5 ? pow(max(dot(n, h), 0.0), 60.0) * 0.5 : pow(max(dot(n, h), 0.0), 18.0) * 0.18;
                vec3 colour = base * (0.42 + diffuse) + vec3(gloss);
                if (kind > 1.5) colour *= 0.6 + 0.4 * (0.5 + 0.5 * sin(uTime * 5.0));
                gl_FragColor = vec4(colour, 1.0);
            }
        """
    }
}

/** Asks for 4× multisampling so sticker edges stay smooth, falling back when a device can't. */
class SmoothConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val attempts = listOf(
            intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, 4, EGL10.EGL_NONE),
            intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE),
            intArrayOf(EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE),
        )
        for (spec in attempts) {
            val count = IntArray(1)
            val configs = arrayOfNulls<EGLConfig>(1)
            if (egl.eglChooseConfig(display, spec, configs, 1, count) && count[0] > 0 && configs[0] != null) return configs[0]!!
        }
        error("No OpenGL ES 2 configuration available")
    }
}
