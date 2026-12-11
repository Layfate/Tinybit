package com.layfate.tinybit.engine

import kotlin.math.PI
import kotlin.math.cos

/** The seven tiers from the plan (section 5). Colours are the light → dark ends of the card gradient. */
enum class Rarity(
    val code: String,
    val title: String,
    val chance: Float,
    val minValue: Int,
    val maxValue: Int,
    val light: Int,
    val dark: Int,
    val xp: Int,
) {
    C("C", "Common", 0.45f, 5, 15, 0xFF6B7280.toInt(), 0xFF3A3F47.toInt(), 10),
    UC("UC", "Uncommon", 0.27f, 20, 50, 0xFF3FBF6B.toInt(), 0xFF1C5E35.toInt(), 15),
    R("R", "Rare", 0.15f, 75, 150, 0xFF3B82F6.toInt(), 0xFF1E3A8A.toInt(), 25),
    SR("SR", "Super Rare", 0.08f, 200, 400, 0xFFA855F7.toInt(), 0xFF4C1D95.toInt(), 40),
    SSR("SSR", "Super Super Rare", 0.035f, 500, 1000, 0xFFF5B82E.toInt(), 0xFF8A4B0F.toInt(), 70),
    LR("LR", "Legendary Rare", 0.013f, 2000, 5000, 0xFFF0506E.toInt(), 0xFF7A1230.toInt(), 120),
    UR("UR", "Ultra Rare", 0.002f, 10000, 25000, 0xFFF4F1FF.toInt(), 0xFF5B4BB5.toInt(), 250);

    /** SSR and up twinkle; UR also shifts hue. */
    val animated: Boolean get() = this >= SSR

    val next: Rarity get() = entries[minOf(ordinal + 1, entries.size - 1)]

    /** The colour the UI uses for text and accents of this tier. */
    val accent: Int get() = if (this == UR) 0xFFB6F0FF.toInt() else light

    val valueLabel: String
        get() = if (this == UR) "%,d+".format(minValue) else "%,d–%,d".format(minValue, maxValue)
}

data class Roll(val rarity: Rarity, val value: Int, val upgraded: Boolean)

/**
 * Seeded rarity: `seed = pHash xor dayIndex`, so the same photo on the same day always rolls the
 * same result and retaking a picture cannot farm UR. Complexity, colour variety and a first-time
 * label bonus can nudge the roll up one tier at most.
 */
object RarityEngine {
    fun seed(pHash: Long, dayIndex: Long): Long = pHash xor (dayIndex * -0x61c8864680b583ebL)

    fun roll(pHash: Long, dayIndex: Long, complexity: Float, colorVariety: Float, firstTimeLabel: Boolean): Roll {
        val rng = SeededRandom(seed(pHash, dayIndex))
        var rarity = pick(rng.nextFloat())
        val bonus = 0.12f * complexity.coerceIn(0f, 1f) + 0.08f * colorVariety.coerceIn(0f, 1f) +
            if (firstTimeLabel) 0.08f else 0f
        val upgraded = rarity != Rarity.UR && rng.nextFloat() < bonus
        if (upgraded) rarity = rarity.next
        return Roll(rarity, value(rarity, rng), upgraded)
    }

    fun pick(u: Float): Rarity {
        var acc = 0f
        for (r in Rarity.entries) {
            acc += r.chance
            if (u < acc) return r
        }
        return Rarity.UR
    }

    fun value(rarity: Rarity, rng: SeededRandom): Int {
        // Skewed toward the low end, so the top of the range feels lucky.
        val t = rng.nextFloat().let { it * it }
        return rarity.minValue + (t * (rarity.maxValue - rarity.minValue)).toInt()
    }

    /** Local day number (days since 1970-01-01 in the phone's time zone). */
    fun today(): Long = java.time.LocalDate.now().toEpochDay()
}

/** 64-bit DCT perceptual hash: similar photos give hashes a few bits apart. */
object PHash {
    private const val N = 32
    private val cosTable = Array(8) { u -> DoubleArray(N) { x -> cos((2 * x + 1) * u * PI / (2 * N)) } }

    fun of(image: PixelImage): Long {
        val g = DoubleArray(N * N)
        val cnt = IntArray(N * N)
        for (y in 0 until image.height) {
            val gy = y * N / image.height
            for (x in 0 until image.width) {
                val gx = x * N / image.width
                val c = image.pixels[y * image.width + x]
                val l = 0.299 * ColorMath.red(c) + 0.587 * ColorMath.green(c) + 0.114 * ColorMath.blue(c)
                g[gy * N + gx] += l
                cnt[gy * N + gx]++
            }
        }
        for (i in g.indices) if (cnt[i] > 0) g[i] /= cnt[i].toDouble()
        val dct = DoubleArray(64)
        for (v in 0 until 8) for (u in 0 until 8) {
            var s = 0.0
            for (y in 0 until N) {
                val cy = cosTable[v][y]
                for (x in 0 until N) s += g[y * N + x] * cosTable[u][x] * cy
            }
            dct[v * 8 + u] = s
        }
        val ac = dct.copyOfRange(1, 64).sorted()
        val median = (ac[31] + ac[32]) / 2.0
        var hash = 0L
        for (i in 1 until 64) if (dct[i] > median) hash = hash or (1L shl i)
        return hash
    }

    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /** Close enough to call it the same photo. */
    const val SAME_PHOTO = 8
}
