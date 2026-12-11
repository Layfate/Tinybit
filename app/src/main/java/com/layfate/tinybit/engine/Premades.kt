package com.layfate.tinybit.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Premade shop items. Each one is drawn as flat shapes at 256×256 and then run through the same
 * pixel engine as photos, so shop loot has exactly the look of scanned loot.
 */
object Premades {
    data class Offer(val slot: Int, val noun: String, val category: Category, val rarity: Rarity, val price: Int, val seed: Long)

    private class Recipe(val noun: String, val category: Category, val draw: Canvas.(Int) -> Unit)

    private val colors = listOf(
        0xFFE0443E.toInt(), 0xFF3E8EE0.toInt(), 0xFF4CC26A.toInt(), 0xFFB04FE0.toInt(),
        0xFFF2B33D.toInt(), 0xFF33C9C1.toInt(), 0xFFF07AB0.toInt(),
    )
    private const val GOLD = 0xFFF2C14E.toInt()
    private const val GOLD_DARK = 0xFFC68A2E.toInt()
    private const val WOOD = 0xFF8A5530.toInt()
    private const val STEEL = 0xFFC9D3DD.toInt()
    private const val GLASS = 0xFFDDEFF5.toInt()
    private const val CREAM = 0xFFF2E6C9.toInt()

    private val recipes = listOf(
        Recipe("Potion", Category.OBJECT) { c ->
            rect(104, 34, 152, 58, WOOD)
            rect(110, 56, 146, 104, GLASS)
            circle(128, 162, 76, GLASS)
            circle(128, 170, 66, c)
            rect(62, 96, 194, 150, GLASS)
            circle(128, 162, 76, GLASS, ringOnly = 10)
        },
        Recipe("Gem", Category.OBJECT) { c ->
            polygon(listOf(78 to 70, 178 to 70, 222 to 118, 128 to 226, 34 to 118), c)
            polygon(listOf(92 to 78, 164 to 78, 186 to 112, 70 to 112), lighten(c))
        },
        Recipe("Apple", Category.FOOD) { c ->
            circle(100, 150, 72, c)
            circle(156, 150, 72, c)
            circle(128, 178, 64, c)
            rect(122, 40, 136, 92, WOOD)
            ellipse(162, 62, 30, 14, 0xFF4CA64C.toInt())
        },
        Recipe("Coin", Category.OBJECT) { _ ->
            circle(128, 128, 96, GOLD)
            circle(128, 128, 70, GOLD_DARK)
            circle(128, 128, 56, GOLD)
            rect(118, 88, 138, 168, GOLD_DARK)
        },
        Recipe("Key", Category.OBJECT) { c ->
            circle(78, 128, 50, GOLD)
            circle(78, 128, 22, 0)
            rect(118, 116, 226, 140, GOLD)
            rect(184, 140, 198, 170, GOLD)
            rect(206, 140, 222, 162, GOLD)
            circle(78, 128, 50, c, ringOnly = 6)
        },
        Recipe("Sword", Category.OBJECT) { c ->
            polygon(listOf(114 to 40, 142 to 40, 142 to 168, 114 to 168), STEEL)
            polygon(listOf(114 to 40, 142 to 40, 128 to 14), STEEL)
            rect(76, 166, 180, 184, GOLD)
            rect(118, 184, 138, 228, c)
            circle(128, 236, 14, GOLD)
        },
        Recipe("Shield", Category.OBJECT) { c ->
            polygon(listOf(46 to 36, 210 to 36, 210 to 120, 128 to 232, 46 to 120), STEEL)
            polygon(listOf(60 to 50, 196 to 50, 196 to 118, 128 to 214, 60 to 118), c)
            rect(118, 50, 138, 200, GOLD)
            rect(60, 100, 196, 118, GOLD)
        },
        Recipe("Mushroom", Category.FOOD) { c ->
            rect(100, 130, 156, 222, CREAM)
            ellipse(128, 128, 104, 76, c)
            rect(20, 128, 236, 210, 0)
            rect(100, 128, 156, 222, CREAM)
            circle(88, 92, 14, CREAM)
            circle(150, 80, 18, CREAM)
            circle(186, 116, 11, CREAM)
        },
        Recipe("Heart", Category.OBJECT) { c ->
            circle(88, 100, 56, c)
            circle(168, 100, 56, c)
            polygon(listOf(34 to 116, 222 to 116, 128 to 226), c)
        },
        Recipe("Ring", Category.OBJECT) { c ->
            circle(128, 146, 84, GOLD)
            circle(128, 146, 58, 0)
            polygon(listOf(100 to 54, 156 to 54, 172 to 76, 128 to 112, 84 to 76), c)
        },
        Recipe("Star", Category.OBJECT) { _ ->
            val pts = (0 until 10).map { i ->
                val r = if (i % 2 == 0) 112.0 else 50.0
                val a = -PI / 2 + i * PI / 5
                (128 + r * cos(a)).toInt() to (136 + r * sin(a)).toInt()
            }
            polygon(pts, GOLD)
        },
        Recipe("Tome", Category.OBJECT) { c ->
            rect(52, 40, 204, 220, c)
            rect(70, 52, 204, 208, CREAM)
            rect(52, 40, 76, 220, darken(c))
            rect(104, 96, 176, 112, GOLD)
        },
    )

    val nouns: List<String> get() = recipes.map { it.noun }

    fun category(noun: String): Category = recipes.first { it.noun == noun }.category

    /** The shop restocks every 30 minutes, at :00 and :30. */
    const val ROTATION_MS = 30 * 60 * 1000L

    /** Index of the 30-minute shop period containing [now] (epoch millis). */
    fun period(now: Long = System.currentTimeMillis()): Long = now / ROTATION_MS

    /** When [period] ends and the next stock arrives (epoch millis). */
    fun nextRotation(period: Long): Long = (period + 1) * ROTATION_MS

    /** Six offers for one 30-minute [period], the same on every phone. */
    fun stock(period: Long): List<Offer> {
        val rng = SeededRandom(period * 104729L + 3)
        val order = recipes.indices.toMutableList()
        return (0 until 6).map { slot ->
            val r = order.removeAt(rng.nextInt(order.size))
            val u = rng.nextFloat()
            val rarity = when {
                u < 0.35f -> Rarity.C
                u < 0.65f -> Rarity.UC
                u < 0.85f -> Rarity.R
                u < 0.95f -> Rarity.SR
                u < 0.99f -> Rarity.SSR
                else -> Rarity.LR
            }
            val price = RarityEngine.value(rarity, rng) * 2
            Offer(slot, recipes[r].noun, recipes[r].category, rarity, price, period * 31 + r * 7L + rng.nextInt(1000))
        }
    }

    /** Draws the offer's item and converts it to a 32×32 sprite. */
    fun sprite(offer: Offer): PixelImage {
        val recipe = recipes.first { it.noun == offer.noun }
        val canvas = Canvas(256)
        val color = colors[SeededRandom(offer.seed).nextInt(colors.size)]
        recipe.draw(canvas, color)
        val image = PixelImage(256, 256, IntArray(256 * 256) { i ->
            if (ColorMath.alpha(canvas.px[i]) == 0) 0xFFFFFFFF.toInt() else canvas.px[i]
        })
        val mask = FloatArray(256 * 256) { if (ColorMath.alpha(canvas.px[it]) != 0) 1f else 0f }
        return PixelEngine.convert(image, mask, EngineOptions(forceSize = PixelEngine.SMALL, glint = true)).sprite
    }

    private fun lighten(c: Int) = ColorMath.toArgb(Palette.shift(ColorMath.toLab(c), 2))
    private fun darken(c: Int) = ColorMath.toArgb(Palette.shift(ColorMath.toLab(c), -2))

    /** A tiny flat-shape rasterizer. Colour 0 erases. */
    private class Canvas(val n: Int) {
        val px = IntArray(n * n)

        fun set(x: Int, y: Int, c: Int) {
            if (x in 0 until n && y in 0 until n) px[y * n + x] = c
        }

        fun rect(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
            for (y in y0 until y1) for (x in x0 until x1) set(x, y, c)
        }

        fun circle(cx: Int, cy: Int, r: Int, c: Int, ringOnly: Int = 0) {
            for (y in cy - r..cy + r) for (x in cx - r..cx + r) {
                val d2 = (x - cx) * (x - cx) + (y - cy) * (y - cy)
                if (d2 > r * r) continue
                if (ringOnly > 0 && d2 < (r - ringOnly) * (r - ringOnly)) continue
                set(x, y, c)
            }
        }

        fun ellipse(cx: Int, cy: Int, rx: Int, ry: Int, c: Int) {
            for (y in cy - ry..cy + ry) for (x in cx - rx..cx + rx) {
                val dx = (x - cx).toFloat() / rx
                val dy = (y - cy).toFloat() / ry
                if (dx * dx + dy * dy <= 1f) set(x, y, c)
            }
        }

        /** Even-odd scanline fill. */
        fun polygon(points: List<Pair<Int, Int>>, c: Int) {
            val minY = points.minOf { it.second }
            val maxY = points.maxOf { it.second }
            for (y in minY..maxY) {
                val yc = y + 0.5f
                val xs = ArrayList<Float>()
                for (i in points.indices) {
                    val (x0, y0) = points[i]
                    val (x1, y1) = points[(i + 1) % points.size]
                    if ((y0 <= yc && y1 > yc) || (y1 <= yc && y0 > yc)) {
                        xs.add(x0 + (yc - y0) / (y1 - y0) * (x1 - x0))
                    }
                }
                xs.sort()
                var i = 0
                while (i + 1 < xs.size) {
                    for (x in xs[i].toInt()..xs[i + 1].toInt()) set(x, y, c)
                    i += 2
                }
            }
        }
    }
}
