package com.layfate.tinybit.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Binary-mask helpers shared by the segmenter fallback and the pixel engine. */
object MaskOps {

    /**
     * Labels 4-connected components of [mask]. Returns the label per pixel (-1 = off) and the size of
     * each component.
     */
    fun components(mask: BooleanArray, w: Int, h: Int): Pair<IntArray, IntArray> {
        val labels = IntArray(w * h) { -1 }
        val sizes = ArrayList<Int>()
        val queue = IntArray(w * h)
        for (start in 0 until w * h) {
            if (!mask[start] || labels[start] != -1) continue
            val id = sizes.size
            var head = 0
            var tail = 0
            queue[tail++] = start
            labels[start] = id
            while (head < tail) {
                val p = queue[head++]
                val x = p % w
                val y = p / w
                if (x > 0 && mask[p - 1] && labels[p - 1] == -1) { labels[p - 1] = id; queue[tail++] = p - 1 }
                if (x < w - 1 && mask[p + 1] && labels[p + 1] == -1) { labels[p + 1] = id; queue[tail++] = p + 1 }
                if (y > 0 && mask[p - w] && labels[p - w] == -1) { labels[p - w] = id; queue[tail++] = p - w }
                if (y < h - 1 && mask[p + w] && labels[p + w] == -1) { labels[p + w] = id; queue[tail++] = p + w }
            }
            sizes.add(tail)
        }
        return labels to sizes.toIntArray()
    }

    /** Keeps the largest blob plus any blob at least [keepRatio] of its size. */
    fun keepMainBlobs(mask: BooleanArray, w: Int, h: Int, keepRatio: Float = 0.2f, minPixels: Int = 1): BooleanArray {
        val (labels, sizes) = components(mask, w, h)
        if (sizes.isEmpty()) return mask.copyOf()
        val largest = sizes.max()
        val keep = BooleanArray(sizes.size) { sizes[it] >= max(minPixels, (largest * keepRatio).toInt()) }
        return BooleanArray(w * h) { labels[it] >= 0 && keep[labels[it]] }
    }

    /** Fills holes (off pixels the image border cannot reach) up to [maxHoleFraction] of the mask's area. */
    fun fillHoles(mask: BooleanArray, w: Int, h: Int, maxHoleFraction: Float = 1f): BooleanArray {
        val outside = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var tail = 0
        fun seed(p: Int) {
            if (!mask[p] && !outside[p]) { outside[p] = true; queue[tail++] = p }
        }
        for (x in 0 until w) { seed(x); seed((h - 1) * w + x) }
        for (y in 0 until h) { seed(y * w); seed(y * w + w - 1) }
        var head = 0
        while (head < tail) {
            val p = queue[head++]
            val x = p % w
            val y = p / w
            if (x > 0) seed(p - 1)
            if (x < w - 1) seed(p + 1)
            if (y > 0) seed(p - w)
            if (y < h - 1) seed(p + w)
        }
        val holes = BooleanArray(w * h) { !mask[it] && !outside[it] }
        if (maxHoleFraction >= 1f) return BooleanArray(w * h) { mask[it] || holes[it] }
        // Only small holes are noise; big ones are real (a ring, a mug handle).
        val area = mask.count { it }
        val (labels, sizes) = components(holes, w, h)
        return BooleanArray(w * h) { mask[it] || (labels[it] >= 0 && sizes[labels[it]] <= area * maxHoleFraction) }
    }

    /** The subject: confidence above [threshold], main blobs only, holes filled. */
    fun mainSubject(confidence: FloatArray, w: Int, h: Int, threshold: Float = 0.5f): BooleanArray {
        val bin = BooleanArray(w * h) { confidence[it] >= threshold }
        return fillHoles(keepMainBlobs(bin, w, h), w, h, maxHoleFraction = 0.015f)
    }

    /** Chamfer distance (in pixels) from each on pixel to the nearest off pixel or the border. */
    fun distanceInside(mask: BooleanArray, w: Int, h: Int): FloatArray {
        val big = 1e6f
        val d = FloatArray(w * h) { if (mask[it]) big else 0f }
        val diag = 1.4142f
        fun at(x: Int, y: Int): Float = if (x < 0 || y < 0 || x >= w || y >= h) 0f else d[y * w + x]
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (d[i] == 0f) continue
            d[i] = minOf(d[i], at(x - 1, y) + 1f, at(x, y - 1) + 1f, at(x - 1, y - 1) + diag, at(x + 1, y - 1) + diag)
        }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) {
            val i = y * w + x
            if (d[i] == 0f) continue
            d[i] = minOf(d[i], at(x + 1, y) + 1f, at(x, y + 1) + 1f, at(x + 1, y + 1) + diag, at(x - 1, y + 1) + diag)
        }
        return d
    }

    /** Nearest-neighbour resize of a confidence mask. */
    fun resize(mask: FloatArray, w: Int, h: Int, nw: Int, nh: Int): FloatArray =
        FloatArray(nw * nh) { i ->
            val x = min(w - 1, (i % nw) * w / nw)
            val y = min(h - 1, (i / nw) * h / nh)
            mask[y * w + x]
        }

    /** Perimeter²/area: about 13–16 for round or square shapes, much higher for spiky ones. */
    fun shapeIrregularity(mask: BooleanArray, w: Int, h: Int): Float {
        var area = 0
        var perimeter = 0
        for (y in 0 until h) for (x in 0 until w) {
            if (!mask[y * w + x]) continue
            area++
            if (x == 0 || !mask[y * w + x - 1]) perimeter++
            if (x == w - 1 || !mask[y * w + x + 1]) perimeter++
            if (y == 0 || !mask[(y - 1) * w + x]) perimeter++
            if (y == h - 1 || !mask[(y + 1) * w + x]) perimeter++
        }
        if (area == 0) return 0f
        // Pixel perimeters overestimate diagonals by up to 4/π; scale back towards a true perimeter.
        val p = perimeter * 0.85f
        return p * p / area
    }

    fun boundingBox(mask: BooleanArray, w: Int, h: Int): IntArray? {
        var x0 = w
        var y0 = h
        var x1 = -1
        var y1 = -1
        for (y in 0 until h) for (x in 0 until w) {
            if (mask[y * w + x]) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
            }
        }
        return if (x1 < 0) null else intArrayOf(x0, y0, x1, y1)
    }

    fun rms(values: FloatArray): Float = sqrt(values.fold(0f) { acc, v -> acc + v * v } / max(1, values.size))
}

/**
 * Background removal without ML Kit, for when the segmentation module is not installed yet (and
 * for desktop tests). Models the background from the image border and flood-fills it inward.
 * Works on product-style photos (a subject on a fairly plain surface); returns null when it cannot
 * find a clear subject, which the pipeline treats as a scene.
 */
object FallbackSegmenter {
    private const val ANALYSIS = 160

    fun segment(image: PixelImage): FloatArray? {
        val w = image.width
        val h = image.height
        val scale = ANALYSIS.toFloat() / max(w, h)
        val sw = max(8, (w * scale).toInt())
        val sh = max(8, (h * scale).toInt())
        val lab = Array(sw * sh) { i ->
            val x = min(w - 1, ((i % sw) + 0.5f).div(scale).toInt())
            val y = min(h - 1, ((i / sw) + 0.5f).div(scale).toInt())
            ColorMath.toLab(image[x, y])
        }

        // Background colour clusters from a 3-pixel border ring.
        val ring = ArrayList<Lab>()
        for (y in 0 until sh) for (x in 0 until sw) {
            if (x < 3 || y < 3 || x >= sw - 3 || y >= sh - 3) ring.add(lab[y * sw + x])
        }
        val centers = Palette.kMeans(ring, 4, chromaWeight = 1.2f, seed = 7L)

        val bgDist = FloatArray(sw * sh) { i -> centers.minOf { c -> Palette.distance(lab[i], c, 1.2f) } }
        // Adaptive tolerance: a noisy border needs a wider tolerance.
        val ringNoise = ring.map { c -> centers.minOf { Palette.distance(c, it, 1.2f) } }.sorted()
        val tolerance = (ringNoise[(ringNoise.size * 0.9f).toInt().coerceAtMost(ringNoise.size - 1)] * 1.6f)
            .coerceIn(0.045f, 0.12f)

        // Flood from the border through background-coloured pixels, also stopping at strong edges.
        val background = BooleanArray(sw * sh)
        val queue = IntArray(sw * sh)
        var tail = 0
        fun seed(p: Int) {
            if (!background[p] && bgDist[p] < tolerance) { background[p] = true; queue[tail++] = p }
        }
        for (x in 0 until sw) { seed(x); seed((sh - 1) * sw + x) }
        for (y in 0 until sh) { seed(y * sw); seed(y * sw + sw - 1) }
        var head = 0
        while (head < tail) {
            val p = queue[head++]
            val x = p % sw
            val y = p / sw
            fun go(q: Int) {
                if (background[q] || bgDist[q] >= tolerance) return
                if (Palette.distance(lab[p], lab[q], 1f) > tolerance * 0.9f) return
                background[q] = true
                queue[tail++] = q
            }
            if (x > 0) go(p - 1)
            if (x < sw - 1) go(p + 1)
            if (y > 0) go(p - sw)
            if (y < sh - 1) go(p + sw)
        }

        var subject = BooleanArray(sw * sh) { !background[it] }
        subject = majority(subject, sw, sh)
        subject = MaskOps.keepMainBlobs(subject, sw, sh, keepRatio = 0.25f)
        subject = MaskOps.fillHoles(subject, sw, sh, maxHoleFraction = 0.015f)
        val fill = subject.count { it }.toFloat() / (sw * sh)
        if (fill < 0.02f || fill > 0.9f) return null
        // A subject glued to three or more borders is probably the scene itself.
        val bb = MaskOps.boundingBox(subject, sw, sh) ?: return null
        val touches = listOf(bb[0] == 0, bb[1] == 0, bb[2] == sw - 1, bb[3] == sh - 1).count { it }
        if (touches >= 3) return null

        // Full-resolution edges: where the coarse mask changes, decide each photo pixel by its own
        // distance to the background colours, so the cut-out does not carry a halo of background.
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val sy = min(sh - 1, (y * scale).toInt())
            for (x in 0 until w) {
                val sx = min(sw - 1, (x * scale).toInt())
                val here = subject[sy * sw + sx]
                var mixed = false
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = (sx + dx).coerceIn(0, sw - 1)
                    val yy = (sy + dy).coerceIn(0, sh - 1)
                    if (subject[yy * sw + xx] != here) mixed = true
                }
                out[y * w + x] = if (!mixed) {
                    if (here) 1f else 0f
                } else {
                    val c = ColorMath.toLab(image[x, y])
                    if (centers.minOf { Palette.distance(c, it, 1.2f) } >= tolerance) 1f else 0f
                }
            }
        }
        return out
    }

    private fun majority(mask: BooleanArray, w: Int, h: Int): BooleanArray = BooleanArray(w * h) { i ->
        val x = i % w
        val y = i / w
        var on = 0
        var all = 0
        for (dy in -1..1) for (dx in -1..1) {
            val xx = x + dx
            val yy = y + dy
            if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
            all++
            if (mask[yy * w + xx]) on++
        }
        on * 2 > all
    }
}
