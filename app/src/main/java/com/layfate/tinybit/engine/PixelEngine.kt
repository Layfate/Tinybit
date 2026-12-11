package com.layfate.tinybit.engine

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class EngineOptions(
    /** 32 or 64 to skip the automatic choice. */
    val forceSize: Int? = null,
    /** The label says animal / building / vehicle / plant: always 64×64. */
    val preferLarge: Boolean = false,
    /** Convert the whole frame (no cut-out) inside a pixel frame. */
    val scene: Boolean = false,
    /** Add a small specular glint (shiny objects and food). */
    val glint: Boolean = true,
)

data class EngineResult(
    val sprite: PixelImage,
    val size: Int,
    val scene: Boolean,
    /** 0..1: edge density, colour variety, silhouette and fill combined. */
    val complexity: Float,
    /** 0..1: how many distinct colour families the subject has. */
    val colorVariety: Float,
    val colors: Int,
)

/**
 * Turns a photo (plus a subject mask) into a hand-made-looking pixel-art item: stylise first, then
 * pixelate. See the Tinybit plan, section 4. Everything here is plain Kotlin on arrays.
 */
object PixelEngine {
    const val SMALL = 32
    const val LARGE = 64
    const val COMPLEXITY_THRESHOLD = 0.62f
    private const val GROUND = 0xFF1B1B2A.toInt()

    /** The signature from the plan: convert with a fixed size. */
    fun convert(image: PixelImage, mask: FloatArray?, size: Int): PixelImage =
        convert(image, mask, EngineOptions(forceSize = size)).sprite

    fun convert(image: PixelImage, mask: FloatArray?, options: EngineOptions = EngineOptions()): EngineResult {
        if (options.scene || mask == null) return convertScene(image)
        val subject = MaskOps.mainSubject(mask, image.width, image.height)
        val fill = subject.count { it }.toFloat() / (image.width * image.height)
        if (fill < 0.012f) return convertScene(image)
        return convertSubject(image, subject, fill, options)
    }

    // ---------------------------------------------------------------- subject items

    private fun convertSubject(image: PixelImage, subject: BooleanArray, fill: Float, options: EngineOptions): EngineResult {
        val bb = MaskOps.boundingBox(subject, image.width, image.height)!!
        val side = max(bb[2] - bb[0] + 1, bb[3] - bb[1] + 1).toFloat()
        val left = (bb[0] + bb[2] + 1) / 2f - side / 2f
        val top = (bb[1] + bb[3] + 1) / 2f - side / 2f

        val analysis = sample(image, subject, left, top, side, 128)
        val variety = colorVariety(analysis)
        val complexity = complexity(analysis, variety, fill)
        val size = options.forceSize ?: if (options.preferLarge || complexity >= COMPLEXITY_THRESHOLD) LARGE else SMALL
        val margin = if (size == SMALL) 2 else 3
        val content = size - 2 * margin

        // Erode the mask a little: soft mask edges carry the photo background (a white halo).
        val erodeBy = 1.5f
        val dist = MaskOps.distanceInside(subject, image.width, image.height)
        val core = BooleanArray(subject.size) { subject[it] && dist[it] > erodeBy }

        val work = sample(image, core, left, top, side, content * 4)
        preClean(work)
        val small = contrastAwareDownscale(work, content)
        cleanAlpha(small)

        // Place on the final canvas with an empty margin (room for the outline).
        val canvas = Work(size)
        for (y in 0 until content) for (x in 0 until content) {
            val s = y * content + x
            val d = (y + margin) * size + x + margin
            canvas.l[d] = small.l[s]; canvas.a[d] = small.a[s]; canvas.b[d] = small.b[s]; canvas.alpha[d] = small.alpha[s]
        }
        val opaque = BooleanArray(size * size) { canvas.alpha[it] >= 0.5f }

        // Light the continuous colours first (form shading from the top-left, hue-shifted ramps),
        // then reduce to a small palette, so the shading becomes clean flat shapes.
        val light = lightField(opaque, size)
        val points = ArrayList<Lab>()
        val lit = arrayOfNulls<Lab>(size * size)
        for (i in opaque.indices) {
            if (!opaque[i]) continue
            // Lift the deepest photo shadows: pixel art keeps its darks for the outline.
            val base = Lab(0.15f + canvas.l[i] * 0.85f, canvas.a[i] * 1.1f, canvas.b[i] * 1.1f)
            val c = Palette.shiftBy(base, light[i])
            lit[i] = c
            points.add(c)
        }
        val k = if (size == SMALL) 7 + (variety * 4).roundToInt() else 12 + (variety * 6).roundToInt()
        val palette = Palette.kMeans(points, k)
        val index = IntArray(size * size) { i -> lit[i]?.let { Palette.nearest(it, palette) } ?: -1 }
        smoothIndices(index, size, if (size == SMALL) 1 else 2)

        // Crisp rims: a 1-px highlight on top-left edges, a shadow step on bottom-right edges.
        val steps = rimSteps(opaque, size)
        if (options.glint) addGlint(opaque, steps, index, palette, size)

        val ramp = HashMap<Int, Int>()
        val out = IntArray(size * size)
        for (i in out.indices) {
            if (index[i] < 0) continue
            val key = index[i] * 16 + (steps[i] + 4)
            out[i] = ramp.getOrPut(key) { ColorMath.toArgb(Palette.shift(palette[index[i]], steps[i])) }
        }
        removeColorOrphans(out, size)
        outline(out, size)
        val colors = out.filter { ColorMath.alpha(it) > 0 }.toSet().size
        return EngineResult(PixelImage(size, size, out), size, false, complexity, variety, colors)
    }

    // ---------------------------------------------------------------- scenes

    private fun convertScene(image: PixelImage): EngineResult {
        val size = LARGE
        val frame = 2
        val content = size - 2 * frame
        val side = min(image.width, image.height).toFloat()
        val left = (image.width - side) / 2f
        val top = (image.height - side) / 2f

        val analysis = sample(image, null, left, top, side, 128)
        val variety = colorVariety(analysis)
        val work = sample(image, null, left, top, side, content * 4)
        preClean(work)
        for (i in 0 until work.n * work.n) { work.a[i] *= 1.12f; work.b[i] *= 1.12f }
        val small = contrastAwareDownscale(work, content)
        val points = (0 until content * content).map { Lab(small.l[it], small.a[it], small.b[it]) }
        val palette = Palette.kMeans(points, 12 + (variety * 4).roundToInt(), mergeBelow = 0.025f)
        val paletteArgb = palette.map { ColorMath.toArgb(it) }

        val out = IntArray(size * size)
        for (y in 0 until content) for (x in 0 until content) {
            val p = points[y * content + x]
            out[(y + frame) * size + x + frame] = paletteArgb[ditheredIndex(p, palette, x, y)]
        }
        removeColorOrphans(out, size)
        drawSceneFrame(out, size)
        val colors = out.filter { ColorMath.alpha(it) > 0 }.toSet().size
        return EngineResult(PixelImage(size, size, out), size, true, 1f, variety, colors)
    }

    /** Ordered (Bayer 4×4) dithering, only between two close colours, so gradients like skies read smooth. */
    private fun ditheredIndex(p: Lab, palette: List<Lab>, x: Int, y: Int): Int {
        var first = 0
        var second = -1
        var d1 = Float.MAX_VALUE
        var d2 = Float.MAX_VALUE
        for (c in palette.indices) {
            val d = Palette.distance(p, palette[c])
            if (d < d1) { d2 = d1; second = first; d1 = d; first = c } else if (d < d2) { d2 = d; second = c }
        }
        if (second < 0) return first
        val gap = Palette.distance(palette[first], palette[second])
        if (gap > 0.14f || d1 + d2 <= 1e-6f) return first
        val t = d1 / (d1 + d2) // 0 = exactly the first colour, 0.5 = halfway
        return if (BAYER4[(y and 3) * 4 + (x and 3)] < t * 0.9f) second else first
    }

    private fun drawSceneFrame(out: IntArray, size: Int) {
        val light = 0xFFE9E1C9.toInt()
        val mid = 0xFFB9AC8C.toInt()
        val dark = 0xFF7D7059.toInt()
        for (y in 0 until size) for (x in 0 until size) {
            val edge = min(min(x, y), min(size - 1 - x, size - 1 - y))
            if (edge >= 2) continue
            val i = y * size + x
            val corner = (x == 0 || x == size - 1) && (y == 0 || y == size - 1)
            out[i] = when {
                corner -> 0
                edge == 0 -> GROUND
                x == size - 2 || y == size - 2 -> dark
                x == 1 || y == 1 -> light
                else -> mid
            }
        }
        // Inner corners of the frame, so the photo sits in a bevelled mount.
        for ((x, y) in listOf(2 to 2, size - 3 to 2, 2 to size - 3, size - 3 to size - 3)) out[y * size + x] = mid
    }

    // ---------------------------------------------------------------- sampling and pre-clean

    private class Work(val n: Int) {
        val l = FloatArray(n * n)
        val a = FloatArray(n * n)
        val b = FloatArray(n * n)
        val alpha = FloatArray(n * n)
    }

    /**
     * Area-averages the square [left, top, side] of [image] into n×n, averaging in linear light.
     * Pixels outside the subject (or the image) count as transparent.
     */
    private fun sample(image: PixelImage, subject: BooleanArray?, left: Float, top: Float, side: Float, n: Int): Work {
        val w = Work(n)
        val step = side / n
        val px = image.pixels
        for (v in 0 until n) {
            val sy0 = top + v * step
            val ys = floor(sy0).toInt()
            val ye = max(ys + 1, ceil(sy0 + step).toInt())
            for (u in 0 until n) {
                val sx0 = left + u * step
                val xs = floor(sx0).toInt()
                val xe = max(xs + 1, ceil(sx0 + step).toInt())
                var r = 0f
                var g = 0f
                var bl = 0f
                var inside = 0
                var total = 0
                for (y in ys until ye) for (x in xs until xe) {
                    total++
                    if (x < 0 || y < 0 || x >= image.width || y >= image.height) continue
                    val i = y * image.width + x
                    if (subject != null && !subject[i]) continue
                    val c = px[i]
                    r += ColorMath.linear(ColorMath.red(c))
                    g += ColorMath.linear(ColorMath.green(c))
                    bl += ColorMath.linear(ColorMath.blue(c))
                    inside++
                }
                val o = v * n + u
                if (inside > 0) {
                    val lab = ColorMath.linearToLab(r / inside, g / inside, bl / inside)
                    w.l[o] = lab.l; w.a[o] = lab.a; w.b[o] = lab.b
                }
                w.alpha[o] = inside.toFloat() / total
            }
        }
        return w
    }

    /** Median filter, +25% saturation and local contrast, so colours survive the downscale. */
    private fun preClean(w: Work) {
        val n = w.n
        val opaque = BooleanArray(n * n) { w.alpha[it] >= 0.5f }
        for (channel in listOf(w.l, w.a, w.b)) {
            val src = channel.copyOf()
            val buf = FloatArray(9)
            for (y in 0 until n) for (x in 0 until n) {
                val i = y * n + x
                if (!opaque[i]) continue
                var c = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx
                    val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= n || yy >= n || !opaque[yy * n + xx]) continue
                    buf[c++] = src[yy * n + xx]
                }
                buf.sort(0, c)
                channel[i] = buf[c / 2]
            }
        }
        for (i in 0 until n * n) {
            w.a[i] *= 1.25f
            w.b[i] *= 1.25f
        }
        // Local contrast: unsharp mask on lightness, then a gentle global stretch for flat photos.
        val blur = boxBlur(w.l, opaque, n, max(2, n / 16))
        for (i in 0 until n * n) if (opaque[i]) w.l[i] = (w.l[i] + 0.5f * (w.l[i] - blur[i])).coerceIn(0f, 1f)
        val ls = (0 until n * n).filter { opaque[it] }.map { w.l[it] }.sorted()
        if (ls.size > 16) {
            val lo = ls[(ls.size * 0.03f).toInt()]
            val hi = ls[(ls.size * 0.97f).toInt()]
            val range = hi - lo
            if (range in 0.05f..0.6f) {
                val mean = (lo + hi) / 2f
                val gain = min(1.35f, 0.6f / range)
                for (i in 0 until n * n) if (opaque[i]) w.l[i] = (mean + (w.l[i] - mean) * gain).coerceIn(0.02f, 0.98f)
            }
        }
    }

    private fun boxBlur(src: FloatArray, opaque: BooleanArray, n: Int, r: Int): FloatArray {
        val tmp = FloatArray(n * n)
        val tmpW = FloatArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            var s = 0f
            var c = 0f
            for (xx in max(0, x - r)..min(n - 1, x + r)) {
                val i = y * n + xx
                if (opaque[i]) { s += src[i]; c += 1f }
            }
            tmp[y * n + x] = s
            tmpW[y * n + x] = c
        }
        val out = FloatArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            var s = 0f
            var c = 0f
            for (yy in max(0, y - r)..min(n - 1, y + r)) {
                s += tmp[yy * n + x]
                c += tmpW[yy * n + x]
            }
            out[y * n + x] = if (c > 0f) s / c else src[y * n + x]
        }
        return out
    }

    // ---------------------------------------------------------------- downscale

    /**
     * Contrast-aware downscale by 4 (the PixelOE idea): each output pixel takes the median colour of
     * its block, except when the block holds a thin dark line on an edge, where it takes the dark
     * colour. Plain averaging would wash out handles, rims and stems.
     */
    private fun contrastAwareDownscale(w: Work, out: Int): Work {
        val f = w.n / out
        val res = Work(out)
        val medL = FloatArray(out * out)
        val darkL = FloatArray(out * out)
        val darkA = FloatArray(out * out)
        val darkB = FloatArray(out * out)
        val darkCount = IntArray(out * out)
        val ls = FloatArray(f * f)
        val aa = FloatArray(f * f)
        val bs = FloatArray(f * f)
        for (by in 0 until out) for (bx in 0 until out) {
            var c = 0
            var cover = 0f
            var minL = 2f
            for (y in by * f until (by + 1) * f) for (x in bx * f until (bx + 1) * f) {
                val i = y * w.n + x
                cover += w.alpha[i]
                if (w.alpha[i] < 0.5f) continue
                ls[c] = w.l[i]; aa[c] = w.a[i]; bs[c] = w.b[i]
                if (w.l[i] < minL) minL = w.l[i]
                c++
            }
            val o = by * out + bx
            res.alpha[o] = cover / (f * f)
            if (c == 0 || res.alpha[o] < 0.5f) { res.alpha[o] = 0f; continue }
            res.alpha[o] = 1f
            // Median per channel.
            val sl = ls.copyOf(c).also { it.sort() }
            val sa = aa.copyOf(c).also { it.sort() }
            val sb = bs.copyOf(c).also { it.sort() }
            res.l[o] = sl[c / 2]; res.a[o] = sa[c / 2]; res.b[o] = sb[c / 2]
            medL[o] = sl[c / 2]
            // The dark tail of the block.
            var dl = 0f
            var da = 0f
            var db = 0f
            var dc = 0
            for (j in 0 until c) if (ls[j] <= minL + 0.05f) { dl += ls[j]; da += aa[j]; db += bs[j]; dc++ }
            darkL[o] = dl / dc; darkA[o] = da / dc; darkB[o] = db / dc
            darkCount[o] = dc
        }
        // Second pass: thin dark lines win over the median.
        val threshold = 0.13f
        val thin = f * f / 2
        for (by in 0 until out) for (bx in 0 until out) {
            val o = by * out + bx
            if (res.alpha[o] == 0f) continue
            var nb = 0f
            var nc = 0
            for ((dx, dy) in NEIGHBORS4) {
                val x = bx + dx
                val y = by + dy
                if (x < 0 || y < 0 || x >= out || y >= out) continue
                val q = y * out + x
                if (res.alpha[q] == 0f) continue
                nb += medL[q]; nc++
            }
            val around = if (nc > 0) nb / nc else medL[o]
            if (medL[o] - darkL[o] > threshold && around - darkL[o] > threshold && darkCount[o] <= thin) {
                res.l[o] = darkL[o]; res.a[o] = darkA[o]; res.b[o] = darkB[o]
            }
        }
        return res
    }

    /** Removes single-pixel specks and fills single-pixel notches in the silhouette, then tiny islands. */
    private fun cleanAlpha(w: Work) {
        val n = w.n
        repeat(2) {
            val src = w.alpha.copyOf()
            for (y in 0 until n) for (x in 0 until n) {
                val i = y * n + x
                var on = 0
                var sl = 0f
                var sa = 0f
                var sb = 0f
                for ((dx, dy) in NEIGHBORS4) {
                    val xx = x + dx
                    val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= n || yy >= n) continue
                    val q = yy * n + xx
                    if (src[q] > 0f) { on++; sl += w.l[q]; sa += w.a[q]; sb += w.b[q] }
                }
                if (src[i] > 0f && on <= 1) w.alpha[i] = 0f
                if (src[i] == 0f && on >= 3) {
                    w.alpha[i] = 1f; w.l[i] = sl / on; w.a[i] = sa / on; w.b[i] = sb / on
                }
            }
        }
        val mask = BooleanArray(n * n) { w.alpha[it] > 0f }
        val kept = MaskOps.keepMainBlobs(mask, n, n, keepRatio = 0.04f, minPixels = 4)
        for (i in 0 until n * n) if (!kept[i]) w.alpha[i] = 0f
    }

    // ---------------------------------------------------------------- shading

    /**
     * Continuous ramp offset per pixel (about -1.6..+1), light from the top-left. A height field from
     * the distance to the silhouette gives each pixel a normal, so round things get a lit side and a
     * shadowed side.
     */
    private fun lightField(opaque: BooleanArray, size: Int): FloatArray {
        val dist = MaskOps.distanceInside(opaque, size, size)
        val r = size / 4.5f
        var height = FloatArray(size * size) { if (opaque[it]) sqrt(min(dist[it], r) / r) else 0f }
        repeat(2) { height = blur3(height, size) }
        val lx = -0.55f
        val ly = -0.75f
        val lz = 0.9f
        val ln = sqrt(lx * lx + ly * ly + lz * lz)
        val out = FloatArray(size * size)
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (!opaque[i]) continue
            val gx = (h(height, size, x + 1, y) - h(height, size, x - 1, y)) * 0.5f * r
            val gy = (h(height, size, x, y + 1) - h(height, size, x, y - 1)) * 0.5f * r
            val nl = sqrt(gx * gx + gy * gy + 1f)
            val lambert = (-gx * lx - gy * ly + lz) / (nl * ln)
            val flat = lz / ln
            out[i] = if (lambert >= flat) 0.8f * ((lambert - flat) / 0.25f).coerceAtMost(1f)
            else 0.65f * ((lambert - flat) / 0.4f).coerceAtLeast(-2f)
        }
        return out
    }

    /** Mode filter on palette indices: pixels with at most [maxSame] matching neighbours join the majority. */
    private fun smoothIndices(index: IntArray, size: Int, maxSame: Int) {
        val src = index.copyOf()
        val counts = HashMap<Int, Int>()
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (src[i] < 0) continue
            counts.clear()
            var same = 0
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val xx = x + dx
                val yy = y + dy
                if (xx < 0 || yy < 0 || xx >= size || yy >= size) continue
                val c = src[yy * size + xx]
                if (c < 0) continue
                if (c == src[i]) same++
                counts[c] = (counts[c] ?: 0) + 1
            }
            if (same <= maxSame && counts.isNotEmpty()) {
                val top = counts.maxBy { it.value }
                if (top.value >= 3) index[i] = top.key
            }
        }
    }

    /** ±1 steps on the silhouette: highlight where the top-left is open, shadow where the bottom-right is. */
    private fun rimSteps(opaque: BooleanArray, size: Int): IntArray {
        val steps = IntArray(size * size)
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (!opaque[i]) continue
            val topLeftOpen = !op(opaque, size, x, y - 1) || !op(opaque, size, x - 1, y)
            val bottomRightOpen = !op(opaque, size, x, y + 1) || !op(opaque, size, x + 1, y)
            if (topLeftOpen && !bottomRightOpen) steps[i] = max(steps[i], 1)
            if (bottomRightOpen && !topLeftOpen) steps[i] = min(steps[i], -1)
        }
        return steps
    }

    /** A small specular glint toward the top-left of the main body (+2 ramp step). */
    private fun addGlint(opaque: BooleanArray, steps: IntArray, index: IntArray, palette: List<Lab>, size: Int) {
        val bb = MaskOps.boundingBox(opaque, size, size) ?: return
        val dist = MaskOps.distanceInside(opaque, size, size)
        val tx = bb[0] + (bb[2] - bb[0]) * 0.3f
        val ty = bb[1] + (bb[3] - bb[1]) * 0.26f
        var best = -1
        var bestD = Float.MAX_VALUE
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (!opaque[i] || dist[i] < 2.5f) continue
            val d = (x - tx) * (x - tx) + (y - ty) * (y - ty)
            if (d < bestD) { bestD = d; best = i }
        }
        if (best < 0 || bestD > (size * size) / 25f) return
        val bx = best % size
        val by = best / size
        val shape = if (size == SMALL) listOf(0 to 0, 0 to 1) else listOf(0 to 0, 1 to 0, 0 to 1, 0 to 2)
        for ((dx, dy) in shape) {
            val x = bx + dx
            val y = by + dy
            if (!op(opaque, size, x, y)) continue
            val i = y * size + x
            if (palette[index[i]].l < 0.9f && dist[i] >= 2f) steps[i] = 2
        }
    }

    // ---------------------------------------------------------------- clean-up and outline

    /** A pixel that differs from all four neighbours takes the most common colour around it. */
    private fun removeColorOrphans(px: IntArray, size: Int) {
        val src = px.copyOf()
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val i = y * size + x
            if (ColorMath.alpha(src[i]) == 0) continue
            val nbs = NEIGHBORS4.map { (dx, dy) -> src[(y + dy) * size + x + dx] }
            if (nbs.any { ColorMath.alpha(it) == 0 } || nbs.any { it == src[i] }) continue
            val counts = HashMap<Int, Int>()
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val c = src[(y + dy) * size + x + dx]
                if (ColorMath.alpha(c) != 0) counts[c] = (counts[c] ?: 0) + 1
            }
            val top = counts.maxBy { it.value }
            if (top.value >= 3) px[i] = top.key
        }
    }

    /**
     * 1-px selective outline: a dark, cool shade of the neighbouring body colour on the top and left,
     * pure ground colour on the bottom and right. Corners stay open, so silhouettes read rounded.
     */
    private fun outline(px: IntArray, size: Int) {
        val src = px.copyOf()
        fun body(x: Int, y: Int): Int =
            if (x < 0 || y < 0 || x >= size || y >= size) 0 else src[y * size + x]
        val cache = HashMap<Int, Int>()
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (ColorMath.alpha(src[i]) != 0) continue
            val above = body(x, y - 1)
            val leftOf = body(x - 1, y)
            val below = body(x, y + 1)
            val rightOf = body(x + 1, y)
            if (ColorMath.alpha(above) != 0 || ColorMath.alpha(leftOf) != 0) {
                px[i] = GROUND
                continue
            }
            var darkest = 0
            var darkestL = 2f
            for (c in listOf(below, rightOf)) {
                if (ColorMath.alpha(c) == 0) continue
                val o = cache.getOrPut(c) { ColorMath.toArgb(Palette.outlineOf(ColorMath.toLab(c))) }
                val l = ColorMath.luma(o)
                if (l < darkestL) { darkestL = l; darkest = o }
            }
            if (darkest != 0) px[i] = darkest
        }
    }

    // ---------------------------------------------------------------- analysis

    /** 0..1 from the number of colour families covering at least 1.5% of the subject. */
    private fun colorVariety(w: Work): Float {
        val counts = HashMap<Int, Int>()
        var total = 0
        for (i in 0 until w.n * w.n) {
            if (w.alpha[i] < 0.5f) continue
            val lq = (w.l[i] * 6).toInt().coerceIn(0, 5)
            val aq = ((w.a[i] + 0.25f) / 0.5f * 6).toInt().coerceIn(0, 5)
            val bq = ((w.b[i] + 0.25f) / 0.5f * 6).toInt().coerceIn(0, 5)
            val key = (lq * 6 + aq) * 6 + bq
            counts[key] = (counts[key] ?: 0) + 1
            total++
        }
        if (total == 0) return 0f
        val families = counts.values.count { it >= total * 0.015f }
        return ((families - 3) / 18f).coerceIn(0f, 1f)
    }

    /** Edge density + colour variety + silhouette irregularity + how much of the frame the subject fills. */
    private fun complexity(w: Work, variety: Float, fill: Float): Float {
        val n = w.n
        val opaque = BooleanArray(n * n) { w.alpha[it] >= 0.5f }
        var edges = 0
        var inner = 0
        for (y in 1 until n - 1) for (x in 1 until n - 1) {
            val i = y * n + x
            if (!opaque[i] || !opaque[i - 1] || !opaque[i + 1] || !opaque[i - n] || !opaque[i + n]) continue
            inner++
            val gx = (w.l[i - n + 1] + 2 * w.l[i + 1] + w.l[i + n + 1]) - (w.l[i - n - 1] + 2 * w.l[i - 1] + w.l[i + n - 1])
            val gy = (w.l[i + n - 1] + 2 * w.l[i + n] + w.l[i + n + 1]) - (w.l[i - n - 1] + 2 * w.l[i - n] + w.l[i - n + 1])
            if (sqrt(gx * gx + gy * gy) > 0.25f) edges++
        }
        val edgeDensity = if (inner == 0) 0f else edges.toFloat() / inner
        val silhouette = ((MaskOps.shapeIrregularity(opaque, n, n) - 15f) / 35f).coerceIn(0f, 1f)
        val fillScore = ((fill - 0.1f) / 0.5f).coerceIn(0f, 1f)
        return (0.4f * (edgeDensity / 0.3f).coerceIn(0f, 1f) + 0.3f * variety + 0.18f * silhouette + 0.12f * fillScore)
            .coerceIn(0f, 1f)
    }

    // ---------------------------------------------------------------- small helpers

    private fun h(a: FloatArray, n: Int, x: Int, y: Int): Float =
        if (x < 0 || y < 0 || x >= n || y >= n) 0f else a[y * n + x]

    private fun op(m: BooleanArray, n: Int, x: Int, y: Int): Boolean =
        x in 0 until n && y in 0 until n && m[y * n + x]

    private fun blur3(src: FloatArray, n: Int): FloatArray = FloatArray(n * n) { i ->
        val x = i % n
        val y = i / n
        if (src[i] == 0f) 0f else {
            var s = 0f
            for (dy in -1..1) for (dx in -1..1) s += h(src, n, x + dx, y + dy)
            s / 9f
        }
    }

    private val NEIGHBORS4 = listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)

    val BAYER4 = floatArrayOf(
        0f, 8f, 2f, 10f,
        12f, 4f, 14f, 6f,
        3f, 11f, 1f, 9f,
        15f, 7f, 13f, 5f,
    ).map { (it + 0.5f) / 16f }.toFloatArray()
}
