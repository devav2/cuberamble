package com.cuberamble.app.view

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Makes the demo's sounds as 16-bit mono samples, so no sound files ship with the app: a short
 * speedcube click for each turn (a band-passed noise tick over a falling low thump, 45 ms) and a
 * four-note rising chime when the cube is solved.
 */
object TurnSynth {
    const val RATE = 22050

    fun click(rate: Int = RATE, seed: Int = 7): ShortArray {
        val len = (rate * 0.045).roundToInt()
        val random = Random(seed)
        val out = FloatArray(len)
        // Band-pass biquad around 1.5 kHz, Q 2.2.
        val f0 = 1500.0
        val q = 2.2
        val w = 2 * PI * f0 / rate
        val alpha = sin(w) / (2 * q)
        val a0 = 1 + alpha
        val b0 = alpha / a0
        val b2 = -alpha / a0
        val a1 = -2 * kotlin.math.cos(w) / a0
        val a2 = (1 - alpha) / a0
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / rate
            val noise = (random.nextDouble() * 2 - 1) * exp(-i / (len * 0.22))
            val y = b0 * noise + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = noise; y2 = y1; y1 = y
            // Triangle thump falling 240 Hz -> 85 Hz over 35 ms.
            var thump = 0.0
            if (t < 0.035) {
                val f = 240 * (85.0 / 240).pow(t / 0.035)
                phase += f / rate
                val tri = 4 * abs(phase - kotlin.math.floor(phase + 0.5)) - 1
                thump = tri * 0.58 * exp(-t / 0.012)
            }
            out[i] = (y + thump * 0.6).toFloat()
        }
        return toPcm(out, peak = 0.55f)
    }

    fun chime(rate: Int = RATE): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
        val gap = 0.075
        val each = 0.46
        val len = ((gap * (notes.size - 1) + each) * rate).roundToInt()
        val out = FloatArray(len)
        notes.forEachIndexed { k, f ->
            val start = (k * gap * rate).roundToInt()
            val n = (each * rate).roundToInt()
            for (i in 0 until n) {
                val t = i.toDouble() / rate
                val env = if (t < 0.02) t / 0.02 else exp(-(t - 0.02) / 0.1)
                val j = start + i
                if (j < len) out[j] += (sin(2 * PI * f * t) * env).toFloat()
            }
        }
        return toPcm(out, peak = 0.45f)
    }

    private fun toPcm(x: FloatArray, peak: Float): ShortArray {
        val max = x.maxOf { abs(it) }.takeIf { it > 0f } ?: 1f
        val g = peak / max
        // Short fade at the end so the sound never stops on a click of its own.
        val fade = minOf(64, x.size)
        return ShortArray(x.size) { i ->
            val tail = if (i >= x.size - fade) (x.size - 1 - i).toFloat() / fade else 1f
            (x[i] * g * tail * Short.MAX_VALUE).roundToInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
