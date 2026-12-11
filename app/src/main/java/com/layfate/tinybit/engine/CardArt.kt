package com.layfate.tinybit.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/**
 * The pixel-art item card, rendered at low resolution (48 "background pixels" across) and drawn with
 * nearest-neighbour scaling, so its pixels line up with the item sprite. Layers stay separate:
 * background (with glow) → item sprite → frame/label → animated sparkles.
 */
object CardArt {
    const val W = 48
    const val H = 60

    /** Where the 32-cell sprite area sits (a 64×64 sprite fills it at two sprite pixels per cell). */
    const val SPRITE_X = 8
    const val SPRITE_Y = 6
    const val SPRITE_SPAN = 32

    /** First row of the name plate. */
    const val PLATE_TOP = 44

    private const val BANDS = 6
    private const val GLOW_X = 23.5f
    private const val GLOW_Y = 21.5f

    data class Sparkle(val x: Int, val y: Int, val phase: Float, val big: Boolean)

    /** Number of pre-rendered frames in one revolution of the UR rainbow. */
    const val UR_FRAMES = 192

    /** Colours in the UR rainbow; one full set spans the card's diagonal. */
    private const val RAINBOW = 12

    /** [hueShift] in degrees; for UR, 360 turns the rainbow pinwheel by one full revolution. */
    fun background(rarity: Rarity, hueShift: Float = 0f): IntArray {
        if (rarity == Rarity.UR) return rainbow(hueShift / 360f)
        val out = IntArray(W * H)
        val bands = gradientBands(rarity)
        val glowLight = glowColors(rarity, bands)
        for (y in 0 until H) for (x in 0 until W) {
            // Diagonal bands, light at the top-left, dithered where one band meets the next.
            val t = (x + y * 1.15f) / (W - 1 + (H - 1) * 1.15f)
            val v = t * (BANDS - 1)
            var band = floor(v).toInt().coerceIn(0, BANDS - 1)
            val frac = v - band
            if (frac > 0.55f && band < BANDS - 1 && bayer(x, y) < (frac - 0.55f) / 0.45f) band++
            var color = bands[band]

            // Soft glow block behind the item: a rounded square, two dithered steps.
            val dx = abs(x - GLOW_X)
            val dy = abs(y - GLOW_Y)
            val d = (dx.pow(3) + dy.pow(3)).pow(1f / 3f)
            val glow = when {
                d < 9f -> 2
                d < 11.5f -> if (bayer(x, y) < (11.5f - d) / 2.5f) 2 else 1
                d < 15f -> 1
                d < 18.5f -> if (bayer(x, y) < (18.5f - d) / 3.5f) 1 else 0
                else -> 0
            }
            if (glow > 0) color = glowLight[glow - 1][band]
            out[y * W + x] = color
        }
        return out
    }

    private fun gradientBands(rarity: Rarity): IntArray {
        val light = ColorMath.toLab(rarity.light)
        val dark = ColorMath.toLab(rarity.dark)
        return IntArray(BANDS) { k ->
            val t = k / (BANDS - 1f)
            val m = ColorMath.mix(light, dark, t)
            // Darker bands drift cooler, like the item shading.
            val hue = if (m.chroma < 0.02f) m.hueDeg else ColorMath.rotateHueToward(m.hueDeg, 285f, 10f * t)
            ColorMath.toArgb(Lab.lch(m.l, m.chroma, hue))
        }
    }

    /** The UR rainbow hues, for UI that should match the UR card. */
    fun rainbowPalette(): IntArray = rainbowColors.copyOf()

    private val rainbowColors: IntArray by lazy {
        IntArray(RAINBOW) { k -> ColorMath.toArgb(Lab.lch(0.74f, 0.17f, k * 360f / RAINBOW + 20f)) }
    }

    /** Lighter rainbow for the two glow steps behind the item. */
    private val rainbowGlow: Array<IntArray> by lazy {
        Array(2) { step ->
            IntArray(RAINBOW) { k ->
                val c = ColorMath.toLab(rainbowColors[k])
                val m = ColorMath.mix(c, ColorMath.toLab(0xFFFFFFFF.toInt()), 0.28f + 0.18f * step)
                ColorMath.toArgb(m)
            }
        }
    }

    /**
     * UR: a rainbow pinwheel circling around the item. Twelve hue wedges with a slight swirl and
     * dithered seams; [phase] 0..1 turns it by one full revolution, so the frames loop seamlessly.
     */
    private fun rainbow(phase: Float): IntArray {
        val out = IntArray(W * H)
        val turn = phase - floor(phase)
        for (y in 0 until H) for (x in 0 until W) {
            val dx = x - GLOW_X
            val dy = y - GLOW_Y
            val radius = kotlin.math.sqrt(dx * dx + dy * dy)
            // Angle 0..1 around the centre, minus the rotation, plus a gentle swirl outwards.
            val angle = (kotlin.math.atan2(dy, dx) / (2 * kotlin.math.PI)).toFloat() + 0.5f
            val v = (angle - turn + radius * 0.012f) * RAINBOW
            var band = floor(v).toInt()
            val frac = v - band
            if (frac > 0.6f && bayer(x, y) < (frac - 0.6f) / 0.4f) band++
            val k = Math.floorMod(band, RAINBOW)
            val d = (abs(dx).pow(3) + abs(dy).pow(3)).pow(1f / 3f)
            val glow = when {
                d < 9f -> 2
                d < 11.5f -> if (bayer(x, y) < (11.5f - d) / 2.5f) 2 else 1
                d < 15f -> 1
                d < 18.5f -> if (bayer(x, y) < (18.5f - d) / 3.5f) 1 else 0
                else -> 0
            }
            out[y * W + x] = if (glow > 0) rainbowGlow[glow - 1][k] else rainbowColors[k]
        }
        return out
    }

    /** Lighter versions of every band for the two glow steps. */
    private fun glowColors(rarity: Rarity, bands: IntArray): Array<IntArray> {
        val tint = ColorMath.toLab(if (rarity == Rarity.UR) 0xFFFFFFFF.toInt() else rarity.light)
        return Array(2) { step ->
            IntArray(BANDS) { k ->
                val base = ColorMath.toLab(bands[k])
                val m = ColorMath.mix(base, tint, 0.3f + 0.2f * step)
                ColorMath.toArgb(Lab(m.l + 0.05f + 0.04f * step, m.a, m.b))
            }
        }
    }

    /** The frame, the name plate and the tier badge, transparent everywhere else. */
    fun frame(rarity: Rarity): IntArray {
        val out = IntArray(W * H)
        val light = ColorMath.toLab(rarity.light)
        val dark = ColorMath.toLab(rarity.dark)
        val outer = ColorMath.toArgb(Lab(dark.l * 0.45f, dark.a * 0.7f, dark.b * 0.7f))
        val bevelLight = ColorMath.toArgb(Palette.shift(light, 1))
        val bevelDark = ColorMath.toArgb(Palette.shift(dark, 0))
        val plate = ColorMath.toArgb(Lab(dark.l * 0.62f, dark.a * 0.8f, dark.b * 0.8f))
        val plateLine = ColorMath.toArgb(ColorMath.mix(light, dark, 0.35f))

        for (y in 0 until H) for (x in 0 until W) {
            val edge = minOf(x, y, W - 1 - x, H - 1 - y)
            val i = y * W + x
            val cornerX = x == 0 || x == W - 1
            val cornerY = y == 0 || y == H - 1
            when {
                edge == 0 && cornerX && cornerY -> out[i] = 0
                edge == 0 -> out[i] = outer
                edge == 1 -> out[i] = if (x == W - 2 || y == H - 2) bevelDark else bevelLight
                y >= PLATE_TOP && y <= H - 3 -> out[i] = if (y == PLATE_TOP) plateLine else plate
            }
        }
        // Round the inside corners of the bevel.
        for ((x, y) in listOf(2 to 2, W - 3 to 2)) out[y * W + x] = bevelLight
        for ((x, y) in listOf(2 to H - 3, W - 3 to H - 3)) out[y * W + x] = bevelDark

        // Tier badge in a 3×5 pixel font, top-left.
        val code = rarity.code
        val bw = code.length * 4 + 3
        val bx = 3
        val by = 3
        val textColor = ColorMath.toArgb(Palette.shift(light, 2))
        for (y in by until by + 9) for (x in bx until bx + bw) {
            val ring = x == bx || x == bx + bw - 1 || y == by || y == by + 8
            val corner = (x == bx || x == bx + bw - 1) && (y == by || y == by + 8)
            if (!corner) out[y * W + x] = if (ring) outer else plate
        }
        code.forEachIndexed { n, ch -> glyph(out, ch, bx + 2 + n * 4, by + 2, textColor) }
        return out
    }

    /** Sparkle pixels: twinkle on SSR and up, drift on UR. Positions avoid the item. */
    fun sparkles(rarity: Rarity): List<Sparkle> {
        val rng = SeededRandom(rarity.ordinal * 977L + 13)
        val count = when (rarity) {
            Rarity.C, Rarity.UC -> 2
            Rarity.R, Rarity.SR -> 3
            Rarity.SSR, Rarity.LR -> 5
            Rarity.UR -> 8
        }
        val result = ArrayList<Sparkle>()
        var guard = 0
        while (result.size < count && guard++ < 500) {
            val x = rng.nextInt(4, W - 5)
            val y = rng.nextInt(4, PLATE_TOP - 4)
            val inItem = x in SPRITE_X - 1..SPRITE_X + SPRITE_SPAN && y in SPRITE_Y - 1..SPRITE_Y + SPRITE_SPAN
            if (inItem && rarity != Rarity.UR) continue
            if (x < 3 + 4 * rarity.code.length + 4 && y < 13) continue
            if (result.any { abs(it.x - x) + abs(it.y - y) < 7 }) continue
            result.add(Sparkle(x, y, rng.nextFloat(), big = rarity >= Rarity.SR && rng.nextFloat() < 0.6f))
        }
        return result
    }

    /** The card back shown before the flip: dark lattice, lime frame, a big pixel question mark. */
    fun back(): IntArray {
        val out = IntArray(W * H)
        val base = 0xFF1B1F2A.toInt()
        val lattice = 0xFF262C3B.toInt()
        val lime = 0xFFB5E853.toInt()
        val limeDark = 0xFF5E8A1E.toInt()
        for (y in 0 until H) for (x in 0 until W) {
            val edge = minOf(x, y, W - 1 - x, H - 1 - y)
            val i = y * W + x
            val corner = (x == 0 || x == W - 1) && (y == 0 || y == H - 1)
            out[i] = when {
                corner -> 0
                edge == 0 -> 0xFF0E1016.toInt()
                edge == 1 -> if (x == W - 2 || y == H - 2) limeDark else lime
                (x + y) % 6 == 0 || (x - y + 120) % 6 == 0 -> lattice
                else -> base
            }
        }
        val q = listOf(".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#..")
        val scale = 3
        val ox = (W - 5 * scale) / 2
        val oy = (H - 7 * scale) / 2
        for ((row, line) in q.withIndex()) for ((col, c) in line.withIndex()) {
            if (c != '#') continue
            for (sy in 0 until scale) for (sx in 0 until scale) {
                out[(oy + row * scale + sy) * W + ox + col * scale + sx] = lime
                // Drop shadow one pixel down-right.
                val shx = ox + col * scale + sx + 1
                val shy = oy + row * scale + sy + 1
                if (out[shy * W + shx] != lime) out[shy * W + shx] = limeDark
            }
        }
        return out
    }

    private val FONT = mapOf(
        'C' to listOf("111", "100", "100", "100", "111"),
        'U' to listOf("101", "101", "101", "101", "111"),
        'R' to listOf("110", "101", "110", "101", "101"),
        'S' to listOf("111", "100", "111", "001", "111"),
        'L' to listOf("100", "100", "100", "100", "111"),
    )

    private fun glyph(out: IntArray, ch: Char, x0: Int, y0: Int, color: Int) {
        val rows = FONT[ch] ?: return
        for ((r, line) in rows.withIndex()) for ((c, bit) in line.withIndex()) {
            if (bit == '1') out[(y0 + r) * W + x0 + c] = color
        }
    }

    private fun bayer(x: Int, y: Int): Float = PixelEngine.BAYER4[(y and 3) * 4 + (x and 3)]
}
