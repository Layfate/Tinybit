package com.layfate.tinybit.engine

import com.layfate.tinybit.game.Levels
import com.layfate.tinybit.game.Quests
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class MarketTest {
    private val outDir = File(System.getProperty("tinybit.out") ?: "build/pixel-out").apply { mkdirs() }

    @Test
    fun trader_portraits_render() {
        val all = Avatars.all + Market.traders.map { it.avatar }
        val scale = 8
        val cols = 6
        val rows = (all.size + cols - 1) / cols
        val tile = Avatars.SIZE * scale + 8
        val sheet = BufferedImage(cols * tile, rows * tile, BufferedImage.TYPE_INT_ARGB)
        for (i in 0 until sheet.width) for (j in 0 until sheet.height) sheet.setRGB(i, j, 0xFF8E6FD0.toInt())
        all.forEachIndexed { n, a ->
            val px = Avatars.render(a)
            val ox = (n % cols) * tile + 4
            val oy = (n / cols) * tile + 4
            for (y in 0 until Avatars.SIZE) for (x in 0 until Avatars.SIZE) {
                val c = px[y * Avatars.SIZE + x]
                if (c == 0) continue
                for (dy in 0 until scale) for (dx in 0 until scale) sheet.setRGB(ox + x * scale + dx, oy + y * scale + dy, c)
            }
        }
        ImageIO.write(sheet, "png", File(outDir, "avatars.png"))
        assertEquals(10, Market.traders.map { it.id }.toSet().size)
    }

    @Test
    fun listings_are_stable_and_use_different_traders() {
        val a = Market.listings(12345)
        val b = Market.listings(12345)
        assertEquals(a, b)
        assertEquals(Market.LISTINGS, a.size)
        assertEquals(a.size, a.map { it.trader.id }.toSet().size)
    }

    @Test
    fun better_offers_are_more_likely_and_wanted_items_count_extra() {
        val pip = Market.trader("pip")!!
        val low = Market.acceptChance(pip, 1000, listOf(Category.OBJECT to 300))
        val fair = Market.acceptChance(pip, 1000, listOf(Category.OBJECT to 1000))
        val wanted = Market.acceptChance(pip, 1000, listOf(Category.FOOD to 1000))
        val huge = Market.acceptChance(pip, 1000, listOf(Category.OBJECT to 5000))
        assertTrue(low < fair && fair < wanted && wanted <= huge)
        assertTrue(huge <= 0.98f)
        assertEquals(0f, Market.acceptChance(pip, 1000, emptyList()))
    }

    @Test
    fun quests_are_distinct_kinds() {
        for (day in 20000L until 20060L) {
            val d = Quests.forDay(day)
            assertEquals(Quests.DAILY_COUNT, d.size)
            assertEquals(d.size, d.map { it.kind }.toSet().size)
        }
        for (week in 2800L until 2830L) {
            val w = Quests.forWeek(week)
            assertEquals(Quests.WEEKLY_COUNT, w.size)
            assertEquals(w.size, w.map { it.kind }.toSet().size)
        }
    }

    @Test
    fun level_tiers_climb() {
        assertEquals("Rookie", Levels.tier(1).title)
        assertEquals("Collector", Levels.tier(3).title)
        assertTrue(Levels.tier(99).rainbow)
        assertEquals(Levels.tiers.size, Levels.tiers.map { it.color }.toSet().size)
    }
}
