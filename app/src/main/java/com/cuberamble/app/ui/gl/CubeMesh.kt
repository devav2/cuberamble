package com.cuberamble.app.ui.gl

import com.cuberamble.engine.Cube
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Static geometry for an n×n cube: a bevelled plastic body for every outer piece plus a rounded
 * sticker on each visible side. Each vertex carries its piece's centre so the shader can turn a
 * whole layer, and stickers know which sticker index (and which part) they belong to.
 */
internal class CubeMesh(val n: Int) {
    /** Interleaved position (3), normal (3), piece centre (3). */
    val data: FloatArray
    val vertexCount: Int
    /** Sticker index per vertex, or -1 for the plastic body. */
    val sticker: IntArray
    /** 0 body, 1 sticker face, 2 sticker rim. */
    val part: ByteArray

    private val pos = ArrayList<Float>()
    private val stk = ArrayList<Int>()
    private val prt = ArrayList<Byte>()

    init {
        val m = n - 1
        val range = (0 until n).map { (2 * it - m).toFloat() }
        for (x in range) for (y in range) for (z in range) {
            if (abs(x) != m.toFloat() && abs(y) != m.toFloat() && abs(z) != m.toFloat()) continue
            body(floatArrayOf(x, y, z))
        }
        Cube.geometry(n).forEachIndexed { i, g ->
            val c = floatArrayOf(g.position[0].toFloat(), g.position[1].toFloat(), g.position[2].toFloat())
            val nrm = floatArrayOf(g.normal[0].toFloat(), g.normal[1].toFloat(), g.normal[2].toFloat())
            sticker(c, nrm, i)
        }
        data = pos.toFloatArray()
        vertexCount = data.size / 9
        sticker = stk.toIntArray()
        part = prt.toByteArray()
    }

    private fun vertex(p: FloatArray, nrm: FloatArray, centre: FloatArray, s: Int, kind: Int) {
        pos += p[0]; pos += p[1]; pos += p[2]
        pos += nrm[0]; pos += nrm[1]; pos += nrm[2]
        pos += centre[0]; pos += centre[1]; pos += centre[2]
        stk += s; prt += kind.toByte()
    }

    private fun tri(a: FloatArray, b: FloatArray, c: FloatArray, nrm: FloatArray, centre: FloatArray, s: Int = -1, kind: Int = 0) {
        vertex(a, nrm, centre, s, kind); vertex(b, nrm, centre, s, kind); vertex(c, nrm, centre, s, kind)
    }

    private fun quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, nrm: FloatArray, centre: FloatArray, s: Int = -1, kind: Int = 0) {
        tri(a, b, c, nrm, centre, s, kind); tri(a, c, d, nrm, centre, s, kind)
    }

    private fun unit(i: Int, sign: Float) = FloatArray(3).also { it[i] = sign }

    private fun point(c: FloatArray, vararg parts: Pair<Int, Float>): FloatArray {
        val p = c.copyOf()
        for ((axis, v) in parts) p[axis] += v
        return p
    }

    /** A bevelled box of half-size [H] with bevel [B]: six faces, twelve edge strips and eight corner caps. */
    private fun body(c: FloatArray) {
        val h = H; val i = H - B
        for (a in 0..2) for (s in listOf(-1f, 1f)) {
            val (t1, t2) = listOf(0, 1, 2).filter { it != a }
            quad(
                point(c, a to s * h, t1 to -i, t2 to -i), point(c, a to s * h, t1 to i, t2 to -i),
                point(c, a to s * h, t1 to i, t2 to i), point(c, a to s * h, t1 to -i, t2 to i),
                unit(a, s), c,
            )
        }
        for (a1 in 0..2) for (a2 in a1 + 1..2) {
            val t = 3 - a1 - a2
            for (s1 in listOf(-1f, 1f)) for (s2 in listOf(-1f, 1f)) {
                val nrm = FloatArray(3).also { it[a1] = s1 * INV_SQRT2; it[a2] = s2 * INV_SQRT2 }
                quad(
                    point(c, a1 to s1 * h, a2 to s2 * i, t to -i), point(c, a1 to s1 * h, a2 to s2 * i, t to i),
                    point(c, a1 to s1 * i, a2 to s2 * h, t to i), point(c, a1 to s1 * i, a2 to s2 * h, t to -i),
                    nrm, c,
                )
            }
        }
        for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) for (sz in listOf(-1f, 1f)) {
            val k = 1f / sqrt(3f)
            tri(
                point(c, 0 to sx * h, 1 to sy * i, 2 to sz * i),
                point(c, 0 to sx * i, 1 to sy * h, 2 to sz * i),
                point(c, 0 to sx * i, 1 to sy * i, 2 to sz * h),
                floatArrayOf(sx * k, sy * k, sz * k), c,
            )
        }
    }

    /** Rounded-rectangle outline, anticlockwise, in the face's own 2D coordinates. */
    private fun outline(half: Float, radius: Float): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>()
        val corners = listOf(1f to 1f, -1f to 1f, -1f to -1f, 1f to -1f)
        corners.forEachIndexed { k, (sx, sy) ->
            val cx = sx * (half - radius); val cy = sy * (half - radius)
            for (j in 0..SEGMENTS) {
                val a = (k * 0.5 * PI + j * 0.5 * PI / SEGMENTS).toFloat()
                out += (cx + radius * cos(a)) to (cy + radius * sin(a))
            }
        }
        return out
    }

    private fun sticker(c: FloatArray, nrm: FloatArray, index: Int) {
        val axis = nrm.indexOfFirst { it != 0f }
        val u = FloatArray(3).also { it[(axis + 1) % 3] = 1f }
        val v = floatArrayOf(
            nrm[1] * u[2] - nrm[2] * u[1], nrm[2] * u[0] - nrm[0] * u[2], nrm[0] * u[1] - nrm[1] * u[0],
        )
        val lift = H + 0.012f
        val centre = FloatArray(3) { c[it] + nrm[it] * lift }
        fun at(p: Pair<Float, Float>) = FloatArray(3) { centre[it] + u[it] * p.first + v[it] * p.second }
        val inner = outline(0.70f, 0.16f).map { at(it) }
        val outer = outline(0.86f, 0.24f).map { at(it) }
        for (k in inner.indices) {
            val a = inner[k]; val b = inner[(k + 1) % inner.size]
            tri(centre, a, b, nrm, c, index, 1)
            quad(a, outer[k], outer[(k + 1) % outer.size], b, nrm, c, index, 2)
        }
    }

    companion object {
        const val H = 0.97f
        const val B = 0.14f
        const val SEGMENTS = 4
        private val INV_SQRT2 = (1 / sqrt(2.0)).toFloat()
        private val cache = HashMap<Int, CubeMesh>()

        @Synchronized
        fun of(n: Int): CubeMesh = cache.getOrPut(n) { CubeMesh(n) }
    }
}
