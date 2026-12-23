package com.cuberamble.engine

import kotlin.math.pow
import kotlin.math.sqrt

/** One camera sample, 0..255 per channel. */
data class Rgb(val r: Int, val g: Int, val b: Int)

/** Result for one sticker. [unsure] marks stickers the Check colours screen should flag. */
data class ResolvedSticker(val colour: Colour, val unsure: Boolean)

/**
 * Turns averaged sticker samples into colours. A single reading of a sticker is unreliable,
 * orange and red especially, so all stickers are resolved together: a cube has exactly n² of each
 * colour, and that constraint settles most close calls.
 */
object ColourResolver {
    private val NOMINAL: Map<Colour, Rgb> = mapOf(
        Colour.WHITE to Rgb(225, 228, 225),
        Colour.YELLOW to Rgb(235, 215, 40),
        Colour.RED to Rgb(190, 30, 40),
        Colour.ORANGE to Rgb(240, 120, 30),
        Colour.BLUE to Rgb(25, 80, 190),
        Colour.GREEN to Rgb(25, 160, 80),
    )

    private class Lab(val l: Double, val a: Double, val b: Double) {
        fun distance(o: Lab): Double {
            val dl = (l - o.l) * 0.6 // Brightness varies with light far more than hue does.
            return sqrt(dl * dl + (a - o.a) * (a - o.a) + (b - o.b) * (b - o.b))
        }
    }

    private fun lab(c: Rgb): Lab {
        fun lin(v: Int): Double { val s = v / 255.0; return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
        val r = lin(c.r); val g = lin(c.g); val b = lin(c.b)
        val x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047
        val y = 0.2126 * r + 0.7152 * g + 0.0722 * b
        val z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883
        fun f(t: Double) = if (t > 0.008856) Math.cbrt(t) else 7.787 * t + 16.0 / 116
        return Lab(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
    }

    fun nominal(c: Colour): Rgb = NOMINAL.getValue(c)

    /** Fast single-sticker guess for the live overlay while the camera is running. */
    fun nearest(sample: Rgb): Colour {
        val s = lab(sample)
        return NOMINAL.minByOrNull { (_, v) -> s.distance(lab(v)) }!!.key
    }

    /**
     * [samples] is every sticker in storage order. When [anchors] gives known colours (the fixed
     * centres of a 3x3), they calibrate the reference for each colour under the current light.
     */
    fun resolve(n: Int, samples: List<Rgb>, anchors: Map<Int, Colour> = emptyMap()): List<ResolvedSticker> {
        val points = samples.map { lab(it) }
        val quota = n * n
        val refs = NOMINAL.mapValues { lab(it.value) }.toMutableMap()
        // Start from how this cube actually looks under this light, not from ideal colours.
        for (c in Colour.entries) {
            val first = samples.indices.filter { StickerClassifier.read(samples[it]) == c }
            if (first.size >= quota / 2) refs[c] = mean(first.map { points[it] })
        }
        anchors.forEach { (i, c) -> refs[c] = points[i] }
        var assigned = IntArray(points.size) { -1 }
        repeat(4) {
            assigned = balanced(points, refs, quota, anchors)
            for (c in Colour.entries) {
                val members = points.indices.filter { assigned[it] == c.ordinal }
                if (members.isNotEmpty()) refs[c] = mean(members.map { points[it] })
            }
        }
        return points.indices.map { i ->
            val c = Colour.entries[assigned[i]]
            val ranked = refs.values.map { points[i].distance(it) }.sorted()
            val own = points[i].distance(refs.getValue(c))
            val unsure = i !in anchors && (own > ranked[0] + 1e-9 || ranked[1] < ranked[0] * 1.35)
            ResolvedSticker(c, unsure)
        }
    }

    /** Distance from every sticker to each colour, using this cube's colours under this light. */
    internal fun distances(samples: List<Rgb>, read: List<Colour>, anchors: Map<Int, Colour>): Array<DoubleArray> {
        val points = samples.map { lab(it) }
        val refs = Colour.entries.associateWith { c ->
            val members = points.indices.filter { read[it] == c && (it !in anchors || anchors[it] == c) }
            if (members.isEmpty()) lab(NOMINAL.getValue(c)) else mean(members.map { points[it] })
        }
        return Array(points.size) { i -> DoubleArray(6) { c -> points[i].distance(refs.getValue(Colour.entries[c])) } }
    }

    private fun mean(list: List<Lab>) =
        Lab(list.sumOf { it.l } / list.size, list.sumOf { it.a } / list.size, list.sumOf { it.b } / list.size)

    private fun balanced(points: List<Lab>, refs: Map<Colour, Lab>, quota: Int, anchors: Map<Int, Colour>): IntArray {
        val out = IntArray(points.size) { -1 }
        val left = IntArray(6) { quota }
        anchors.forEach { (i, c) -> out[i] = c.ordinal; left[c.ordinal]-- }
        class Option(val sticker: Int, val colour: Int, val cost: Double)
        val options = ArrayList<Option>(points.size * 6)
        for (i in points.indices) if (out[i] < 0) {
            val costs = Colour.entries.map { points[i].distance(refs.getValue(it)) }
            val best = costs.min()
            Colour.entries.forEach { c -> options += Option(i, c.ordinal, costs[c.ordinal] - best) }
        }
        options.sortBy { it.cost }
        for (o in options) {
            if (out[o.sticker] < 0 && left[o.colour] > 0) { out[o.sticker] = o.colour; left[o.colour]-- }
        }
        return out
    }
}
