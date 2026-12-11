package com.layfate.tinybit.engine

import kotlin.math.sqrt

/** Palette building in OKLab: k-means++ with near-duplicate merging, and colour ramps. */
object Palette {

    /** OKLab distance with the hue/chroma axes weighted by [chromaWeight] so distinct hues survive. */
    fun distance(p: Lab, q: Lab, chromaWeight: Float = 1.4f): Float {
        val dl = p.l - q.l
        val da = (p.a - q.a) * chromaWeight
        val db = (p.b - q.b) * chromaWeight
        return sqrt(dl * dl + da * da + db * db)
    }

    fun kMeans(
        points: List<Lab>,
        k: Int,
        chromaWeight: Float = 1.4f,
        seed: Long = 1234L,
        iterations: Int = 12,
        mergeBelow: Float = 0.03f,
    ): List<Lab> {
        if (points.isEmpty()) return emptyList()
        val n = points.size
        val rng = SeededRandom(seed)
        val centers = ArrayList<Lab>()
        centers.add(points[rng.nextInt(n)])
        val best = FloatArray(n) { Float.MAX_VALUE }
        // k-means++ seeding: far-away colours (small accents like a red cherry) get a centre too.
        while (centers.size < k) {
            val last = centers.last()
            var total = 0.0
            for (i in 0 until n) {
                val d = distance(points[i], last, chromaWeight)
                val d2 = d * d
                if (d2 < best[i]) best[i] = d2
                total += best[i]
            }
            if (total <= 1e-9) break
            var target = rng.nextFloat() * total
            var pick = n - 1
            for (i in 0 until n) {
                target -= best[i]
                if (target <= 0) { pick = i; break }
            }
            centers.add(points[pick])
        }

        val assign = IntArray(n)
        repeat(iterations) {
            for (i in 0 until n) assign[i] = nearest(points[i], centers, chromaWeight)
            val sl = DoubleArray(centers.size)
            val sa = DoubleArray(centers.size)
            val sb = DoubleArray(centers.size)
            val cnt = IntArray(centers.size)
            for (i in 0 until n) {
                val c = assign[i]
                sl[c] += points[i].l.toDouble(); sa[c] += points[i].a.toDouble(); sb[c] += points[i].b.toDouble()
                cnt[c]++
            }
            for (c in centers.indices) {
                if (cnt[c] > 0) centers[c] = Lab((sl[c] / cnt[c]).toFloat(), (sa[c] / cnt[c]).toFloat(), (sb[c] / cnt[c]).toFloat())
            }
        }

        // Count members, drop empty centres, merge near-duplicates (weighted by membership).
        for (i in 0 until n) assign[i] = nearest(points[i], centers, chromaWeight)
        val weights = IntArray(centers.size)
        for (a in assign) weights[a]++
        val merged = ArrayList<Pair<Lab, Int>>()
        centers.indices.filter { weights[it] > 0 }.sortedByDescending { weights[it] }.forEach { c ->
            val near = merged.indexOfFirst { distance(it.first, centers[c], chromaWeight) < mergeBelow }
            if (near < 0) {
                merged.add(centers[c] to weights[c])
            } else {
                val (m, w) = merged[near]
                val t = weights[c].toFloat() / (w + weights[c])
                merged[near] = ColorMath.mix(m, centers[c], t) to (w + weights[c])
            }
        }
        return merged.map { it.first }
    }

    fun nearest(p: Lab, centers: List<Lab>, chromaWeight: Float = 1.4f): Int {
        var best = 0
        var bestD = Float.MAX_VALUE
        for (c in centers.indices) {
            val d = distance(p, centers[c], chromaWeight)
            if (d < bestD) { bestD = d; best = c }
        }
        return best
    }

    /**
     * One step along a hand-painted ramp. Shadows get darker and drift toward blue-purple, highlights
     * get lighter and drift toward warm yellow, so shading never looks like plain black/white mixing.
     */
    fun shift(c: Lab, step: Int): Lab {
        if (step == 0) return c
        val l0 = c.l
        val chroma = c.chroma
        val hue = c.hueDeg
        val grey = chroma < 0.02f
        return if (step < 0) {
            val n = -step
            val l = (l0 - 0.085f * n * (0.65f + 0.45f * l0)).coerceIn(0.04f, 0.97f)
            val h = if (grey) 285f else ColorMath.rotateHueToward(hue, 285f, 9f * n)
            val ch = if (grey) chroma + 0.014f * n else chroma * (1f + 0.05f * n)
            Lab.lch(l, ch, h)
        } else {
            val l = (l0 + 0.08f * step * (1f - 0.45f * l0)).coerceIn(0.04f, 0.985f)
            val h = if (grey) 95f else ColorMath.rotateHueToward(hue, 95f, 8f * step)
            val ch = if (grey) chroma + 0.008f * step else chroma * (1f - 0.06f * step)
            Lab.lch(l, ch, h)
        }
    }

    /** [shift] with a fractional step: blends the two neighbouring ramp steps. */
    fun shiftBy(c: Lab, amount: Float): Lab {
        val lo = kotlin.math.floor(amount).toInt()
        val t = amount - lo
        val a = shift(c, lo)
        return if (t < 1e-3f) a else ColorMath.mix(a, shift(c, lo + 1), t)
    }

    /** The selective-outline colour next to a body colour: much darker, cooler, still tinted. */
    fun outlineOf(c: Lab): Lab {
        val l = (c.l * 0.4f).coerceIn(0.1f, 0.3f)
        val h = if (c.chroma < 0.02f) 285f else ColorMath.rotateHueToward(c.hueDeg, 285f, 14f)
        return Lab.lch(l, (c.chroma * 0.85f).coerceAtLeast(0.02f), h)
    }
}
