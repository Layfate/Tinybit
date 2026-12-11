package com.layfate.tinybit.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Pixel-engine checks that run on the desktop JVM. Synthetic shapes always run; real photos run when
 * `-Dtinybit.samples` points at a folder of JPG/PNG files (set in app/build.gradle.kts). Previews go
 * to build/pixel-out so the look can be tuned without a phone.
 */
class PixelEngineTest {

    private val outDir = File(System.getProperty("tinybit.out") ?: "build/pixel-out").apply { mkdirs() }

    @Test
    fun synthetic_ball_becomes_outlined_shaded_32px_item() {
        val img = PixelImage(400, 400)
        val mask = FloatArray(400 * 400)
        for (y in 0 until 400) for (x in 0 until 400) {
            val inside = (x - 200) * (x - 200) + (y - 210) * (y - 210) < 120 * 120
            img[x, y] = if (inside) 0xFFD23C3C.toInt() else 0xFFFFFFFF.toInt()
            mask[y * 400 + x] = if (inside) 1f else 0f
        }
        val result = PixelEngine.convert(img, mask, EngineOptions(glint = true))
        assertEquals(32, result.size)
        val s = result.sprite
        // Corners stay transparent (margin), and there is an outline: some near-black pixels.
        write(s, "synthetic-ball")
        assertEquals("corner", 0, ColorMath.alpha(s[0, 0]))
        assertEquals("corner", 0, ColorMath.alpha(s[31, 31]))
        assertTrue("ground outline", s.pixels.any { it == 0xFF1B1B2A.toInt() })
        // Flat red becomes a shaded ramp: several distinct colours, but still a small palette.
        val colors = s.pixels.filter { ColorMath.alpha(it) != 0 }.toSet().size
        assertTrue("colors=$colors", colors in 4..24)
        // Light from the top-left: the upper-left of the ball is lighter than the lower-right.
        assertTrue("lit top-left", ColorMath.luma(s[9, 10]) > ColorMath.luma(s[22, 24]))
    }

    @Test
    fun fixed_size_signature_from_the_plan() {
        val img = PixelImage(200, 200, IntArray(200 * 200) { 0xFF3366CC.toInt() })
        val mask = FloatArray(200 * 200) { i -> if ((i % 200) in 50..150 && (i / 200) in 30..170) 1f else 0f }
        assertEquals(64, PixelEngine.convert(img, mask, 64).width)
        assertEquals(32, PixelEngine.convert(img, mask, 32).width)
    }

    @Test
    fun no_mask_is_a_framed_64px_scene() {
        val img = PixelImage(300, 200)
        for (y in 0 until 200) for (x in 0 until 300) {
            img[x, y] = ColorMath.argb(255, 255 - y, 120 + y / 4, 80 + y / 2)
        }
        val result = PixelEngine.convert(img, null)
        assertTrue(result.scene)
        assertEquals(64, result.size)
        assertEquals(0xFF1B1B2A.toInt(), result.sprite[10, 0])
        write(result.sprite, "synthetic-scene")
    }

    @Test
    fun same_photo_same_hash_and_roll() {
        val img = PixelImage(120, 90)
        val rng = SeededRandom(5)
        val blocks = IntArray(12 * 9) { ColorMath.argb(255, rng.nextInt(40, 215), rng.nextInt(40, 215), rng.nextInt(40, 215)) }
        for (y in 0 until 90) for (x in 0 until 120) img[x, y] = blocks[(y / 10) * 12 + x / 10]
        val h1 = PHash.of(img)
        val brighter = PixelImage(120, 90, img.pixels.map { c ->
            ColorMath.argb(255, ColorMath.red(c) + 6, ColorMath.green(c) + 6, ColorMath.blue(c) + 6)
        }.toIntArray())
        val d = PHash.distance(h1, PHash.of(brighter))
        assertTrue("hash distance $d", d <= PHash.SAME_PHOTO)
        val a = RarityEngine.roll(h1, 20000, 0.5f, 0.5f, false)
        val b = RarityEngine.roll(h1, 20000, 0.5f, 0.5f, false)
        assertEquals(a, b)
    }

    @Test
    fun rarity_distribution_matches_the_table() {
        val counts = IntArray(Rarity.entries.size)
        val rng = SeededRandom(99)
        repeat(200_000) { counts[RarityEngine.roll(rng.nextLong(), 1, 0f, 0f, false).rarity.ordinal]++ }
        Rarity.entries.forEach { r ->
            val share = counts[r.ordinal] / 200_000f
            assertTrue("${r.code} share $share vs ${r.chance}", kotlin.math.abs(share - r.chance) < 0.01f + r.chance * 0.15f)
        }
    }

    @Test
    fun labels_map_to_categories() {
        assertEquals(Category.FOOD, Catalog.categorize("Hot dog"))
        assertEquals(Category.ANIMAL, Catalog.categorize("Cat"))
        assertEquals(Category.SCENE, Catalog.categorize("Sunset"))
        assertEquals(Category.OBJECT, Catalog.categorize("Bottle"))
        assertEquals(Category.PLANT, Catalog.categorize("Flowerpot"))
        assertEquals(Category.ANIMAL, Catalog.categorize("Ragdoll"))
    }

    @Test
    fun names_prefer_specific_labels_and_the_cut_out() {
        // A specific label beats its umbrella label.
        assertEquals("Cup", Catalog.bestLabel(listOf(Label("Tableware", 0.92f), Label("Cup", 0.71f)))?.text)
        // Among umbrella labels the narrower one wins (ML Kit has no "Apple": "Fruit" beats "Food").
        assertEquals("Fruit", Catalog.bestLabel(listOf(Label("Food", 0.93f), Label("Fruit", 0.8f)))?.text)
        // A hand holding the thing never names it.
        assertEquals(null, Catalog.bestLabel(listOf(Label("Hand", 0.95f), Label("Fun", 0.8f))))
        // The cut-out's own label outweighs a slightly surer whole-photo label.
        assertEquals("Handbag", Catalog.bestLabel(listOf(Label("Jacket", 0.7f)), listOf(Label("Handbag", 0.62f)))?.text)
        // Odd raw labels read as proper nouns.
        assertEquals("Phone", Catalog.displayNoun("Mobile phone"))
        assertEquals("Ragdoll Cat", Catalog.displayNoun("Ragdoll"))
        assertEquals("Plushie", Catalog.displayNoun("Stuffed toy"))
    }

    @Test
    fun real_photos_on_cards() {
        val dir = System.getProperty("tinybit.samples")?.let(::File)
        val files = dir?.listFiles { f -> f.extension.lowercase() in setOf("jpg", "jpeg", "png") }?.sortedBy { it.name }
        if (files.isNullOrEmpty()) return
        val cards = ArrayList<BufferedImage>()
        for ((n, f) in files.withIndex()) {
            val img = load(f, 1024)
            val t0 = System.nanoTime()
            val mask = if (f.nameWithoutExtension.startsWith("scene")) null else FallbackSegmenter.segment(img)
            val large = f.nameWithoutExtension in setOf("cat", "plant")
            val result = PixelEngine.convert(img, mask, EngineOptions(preferLarge = large, glint = !large))
            val ms = (System.nanoTime() - t0) / 1_000_000
            println("${f.name}: ${result.size}px scene=${result.scene} complexity=${"%.2f".format(result.complexity)} " +
                "variety=${"%.2f".format(result.colorVariety)} colors=${result.colors} ${ms}ms mask=${mask != null}")
            write(result.sprite, "sprite-${f.nameWithoutExtension}")
            val rarity = Rarity.entries[n % Rarity.entries.size]
            cards.add(card(result.sprite, rarity, 6))
        }
        val sheet = BufferedImage(cards.sumOf { it.width + 8 }, cards.maxOf { it.height }, BufferedImage.TYPE_INT_ARGB)
        val g = sheet.createGraphics()
        g.color = java.awt.Color(0x14, 0x16, 0x1A)
        g.fillRect(0, 0, sheet.width, sheet.height)
        var x = 0
        for (c in cards) { g.drawImage(c, x, 0, null); x += c.width + 8 }
        g.dispose()
        ImageIO.write(sheet, "png", File(outDir, "cards.png"))
    }

    @Test
    fun shop_premades_render_and_stock_is_stable() {
        assertEquals(Premades.stock(20_000), Premades.stock(20_000))
        assertEquals(6, Premades.stock(20_000).map { it.noun }.toSet().size)
        val sprites = Premades.nouns.mapIndexed { i, noun ->
            Premades.sprite(Premades.Offer(i, noun, Category.OBJECT, Rarity.C, 10, i * 13L))
        }
        sprites.forEach { assertEquals(32, it.width) }
        val sheet = PixelImage(32 * sprites.size, 32)
        sprites.forEachIndexed { n, s -> for (y in 0 until 32) for (x in 0 until 32) sheet[n * 32 + x, y] = s[x, y] }
        write(sheet, "premades", 6)
    }

    @Test
    fun ur_rainbow_scrolls_and_loops() {
        val step = 360f / CardArt.UR_FRAMES
        val first = CardArt.background(Rarity.UR, 0f)
        // The frame after the last one is the first again, so the loop has no jump.
        assertEquals(first.toList(), CardArt.background(Rarity.UR, 360f).toList())
        assertTrue(!first.contentEquals(CardArt.background(Rarity.UR, step)))
        // Vivid: at least 10 distinct hues show at once.
        assertTrue(first.toSet().size >= 10)
        val sprite = Premades.sprite(Premades.Offer(0, Premades.nouns[1], Category.OBJECT, Rarity.UR, 10, 7L))
        val frames = listOf(0, 4, 8, 12, 16, 20).map { card(sprite, Rarity.UR, 6, it * step) }
        val sheet = BufferedImage(frames.sumOf { it.width + 12 }, frames[0].height, BufferedImage.TYPE_INT_ARGB)
        val g = sheet.createGraphics()
        frames.forEachIndexed { i, f -> g.drawImage(f, i * (f.width + 12), 0, null) }
        g.dispose()
        ImageIO.write(sheet, "png", File(outDir, "ur-frames.png"))
    }

    // ------------------------------------------------------------------ helpers

    private fun load(f: File, max: Int): PixelImage {
        val src = ImageIO.read(f)
        val scale = minOf(1.0, max.toDouble() / maxOf(src.width, src.height))
        val w = (src.width * scale).toInt()
        val h = (src.height * scale).toInt()
        val dst = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = dst.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.color = java.awt.Color.WHITE
        g.fillRect(0, 0, w, h)
        g.drawImage(src, 0, 0, w, h, null)
        g.dispose()
        val px = IntArray(w * h)
        dst.getRGB(0, 0, w, h, px, 0, w)
        return PixelImage(w, h, px)
    }

    private fun write(img: PixelImage, name: String, scale: Int = 8) {
        val out = BufferedImage(img.width * scale, img.height * scale, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until out.height) for (x in 0 until out.width) {
            val c = img[x / scale, y / scale]
            val checker = if (((x / 16) + (y / 16)) % 2 == 0) 0xFFE6E6E6.toInt() else 0xFFFFFFFF.toInt()
            out.setRGB(x, y, if (ColorMath.alpha(c) == 0) checker else c)
        }
        ImageIO.write(out, "png", File(outDir, "$name.png"))
    }

    /** Background → sprite → frame, the same layer order the app uses. */
    private fun card(sprite: PixelImage, rarity: Rarity, cell: Int, hueShift: Float = 0f): BufferedImage {
        val bg = CardArt.background(rarity, hueShift)
        val frame = CardArt.frame(rarity)
        val out = BufferedImage(CardArt.W * cell, CardArt.H * cell, BufferedImage.TYPE_INT_ARGB)
        val spritePx = CardArt.SPRITE_SPAN * cell / sprite.width
        for (y in 0 until out.height) for (x in 0 until out.width) {
            val cx = x / cell
            val cy = y / cell
            var c = bg[cy * CardArt.W + cx]
            val sx = (x - CardArt.SPRITE_X * cell)
            val sy = (y - CardArt.SPRITE_Y * cell)
            if (sx >= 0 && sy >= 0 && sx < sprite.width * spritePx && sy < sprite.height * spritePx) {
                val s = sprite[sx / spritePx, sy / spritePx]
                if (ColorMath.alpha(s) != 0) c = s
            }
            val f = frame[cy * CardArt.W + cx]
            if (ColorMath.alpha(f) != 0) c = f
            out.setRGB(x, y, c)
        }
        return out
    }
}
