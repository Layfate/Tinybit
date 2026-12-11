package com.layfate.tinybit.engine

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A plain ARGB image. No Android types, so the engine runs (and is tested) on the desktop JVM. */
class PixelImage(val width: Int, val height: Int, val pixels: IntArray = IntArray(width * height)) {
    operator fun get(x: Int, y: Int): Int = pixels[y * width + x]
    operator fun set(x: Int, y: Int, argb: Int) {
        pixels[y * width + x] = argb
    }
}

/** A colour in OKLab. L is 0..1, a and b are roughly -0.4..0.4. */
data class Lab(val l: Float, val a: Float, val b: Float) {
    val chroma: Float get() = sqrt(a * a + b * b)
    val hueDeg: Float get() = (Math.toDegrees(atan2(b, a).toDouble()).toFloat() + 360f) % 360f

    fun dist2(o: Lab): Float {
        val dl = l - o.l
        val da = a - o.a
        val db = b - o.b
        return dl * dl + da * da + db * db
    }

    companion object {
        fun lch(l: Float, c: Float, hueDeg: Float): Lab {
            val h = Math.toRadians(hueDeg.toDouble())
            return Lab(l, (c * cos(h)).toFloat(), (c * sin(h)).toFloat())
        }
    }
}

object ColorMath {
    private val toLinear = FloatArray(256) { i ->
        val c = i / 255f
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
    }

    fun alpha(c: Int) = (c ushr 24) and 0xFF
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    fun linear(channel: Int): Float = toLinear[channel]

    fun toSrgbChannel(linear: Float): Int {
        val v = linear.coerceIn(0f, 1f)
        val s = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.toDouble().pow(1.0 / 2.4).toFloat() - 0.055f
        return (s * 255f).roundToInt().coerceIn(0, 255)
    }

    fun linearToLab(r: Float, g: Float, b: Float): Lab {
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        return Lab(
            0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
            1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
            0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
        )
    }

    fun toLab(argb: Int): Lab = linearToLab(linear(red(argb)), linear(green(argb)), linear(blue(argb)))

    /** OKLab to linear sRGB (may fall outside 0..1). */
    fun labToLinear(c: Lab): FloatArray {
        val l = c.l + 0.3963377774f * c.a + 0.2158037573f * c.b
        val m = c.l - 0.1055613458f * c.a - 0.0638541728f * c.b
        val s = c.l - 0.0894841775f * c.a - 1.2914855480f * c.b
        val l3 = l * l * l
        val m3 = m * m * m
        val s3 = s * s * s
        return floatArrayOf(
            4.0767416621f * l3 - 3.3077115913f * m3 + 0.2309699292f * s3,
            -1.2684380046f * l3 + 2.6097574011f * m3 - 0.3413193965f * s3,
            -0.0041960863f * l3 - 0.7034186147f * m3 + 1.7076147010f * s3,
        )
    }

    /** OKLab to an opaque ARGB int. Out-of-gamut colours lose chroma until they fit, so hues stay true. */
    fun toArgb(c: Lab, alpha: Int = 255): Int {
        var lab = Lab(c.l.coerceIn(0f, 1f), c.a, c.b)
        var rgb = labToLinear(lab)
        var tries = 0
        while (tries < 12 && rgb.any { it < -0.002f || it > 1.002f }) {
            lab = Lab(lab.l, lab.a * 0.85f, lab.b * 0.85f)
            rgb = labToLinear(lab)
            tries++
        }
        return argb(alpha, toSrgbChannel(rgb[0]), toSrgbChannel(rgb[1]), toSrgbChannel(rgb[2]))
    }

    fun luma(argb: Int): Float = toLab(argb).l

    fun hex(rgb: Int): Int = 0xFF000000.toInt() or rgb

    /** Moves [from] toward [to] (degrees) by at most [amount] degrees, the short way round. */
    fun rotateHueToward(from: Float, to: Float, amount: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val step = if (abs(diff) < amount) diff else amount * kotlin.math.sign(diff)
        return (from + step + 360f) % 360f
    }

    fun mix(a: Lab, b: Lab, t: Float) = Lab(a.l + (b.l - a.l) * t, a.a + (b.a - a.a) * t, a.b + (b.b - a.b) * t)

    fun mixArgb(c1: Int, c2: Int, t: Float): Int = toArgb(mix(toLab(c1), toLab(c2), t))
}

/** Deterministic SplitMix64, so a seed gives the same roll on every device. */
class SeededRandom(seed: Long) {
    private var state = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    /** Uniform in [0, 1). */
    fun nextFloat(): Float = ((nextLong() ushr 40).toFloat()) / (1L shl 24).toFloat()

    fun nextInt(bound: Int): Int = ((nextLong() ushr 1) % bound).toInt()

    fun nextInt(from: Int, untilInclusive: Int): Int = from + nextInt(untilInclusive - from + 1)
}
