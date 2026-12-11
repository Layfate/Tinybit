package com.layfate.tinybit.engine

import com.layfate.tinybit.engine.Avatars.Accessory
import com.layfate.tinybit.engine.Avatars.Extras

/**
 * The NPC marketplace. Every two hours a new set of traders lists one item each; the player offers
 * up to four of their own items for it and waits for the trader to answer. The answer is rolled
 * when the offer is sent (from how much the offer is worth to that trader) and shown once the
 * trader has "thought about it".
 */
object Market {
    /** A trader: name, picture, what they like, and how hard they bargain. */
    data class Trader(
        val id: String,
        val name: String,
        val title: String,
        val avatar: Avatars.Avatar,
        /** Items of this category count extra; null likes everything the same. */
        val wants: Category?,
        /** How much value they need, relative to their item's worth: 0.85 is easygoing, 1.3 is tough. */
        val fussiness: Float,
        val greeting: String,
        val yes: String,
        val no: String,
    )

    data class Listing(
        val period: Long,
        val slot: Int,
        val trader: Trader,
        val noun: String,
        val category: Category,
        val rarity: Rarity,
        val value: Int,
        val seed: Long,
    ) {
        /** The same premade drawing the shop uses, so listed loot looks like any other loot. */
        val premade: Premades.Offer get() = Premades.Offer(slot, noun, category, rarity, value, seed)
    }

    /** Most items a single offer can hold. */
    const val MAX_OFFER = 4

    /** Listings change every two hours. */
    const val ROTATION_MS = 2 * 60 * 60 * 1000L

    const val LISTINGS = 5

    /** Items of the category a trader wants are worth this much more to them. */
    const val WANTED_BONUS = 1.3f

    fun period(now: Long = System.currentTimeMillis()): Long = now / ROTATION_MS

    fun nextRotation(period: Long): Long = (period + 1) * ROTATION_MS

    private fun npc(
        id: String, label: String, female: Boolean,
        skin: Long, skinShade: Long, hair: Long, hairShade: Long, hairShine: Long,
        outfit: Long, outfitShade: Long, detail: Long,
        vararg extras: Accessory, colors: Extras = Extras(),
    ) = Avatars.Avatar(
        "npc_$id", label, female,
        Avatars.palette(skin, skinShade, hair, hairShade, hairShine, outfit, outfitShade, detail, colors),
        extras.toList(),
    )

    val traders: List<Trader> = listOf(
        Trader(
            "moss", "Grandpa Moss", "Antique dealer",
            npc("moss", "Grandpa Moss", false, 0xFFF0C09A, 0xFFCC9472, 0xFFD5D9DF, 0xFF9198A3, 0xFFF4F6F8, 0xFF8A5530, 0xFF5C3519, 0xFFF2C14E, Accessory.BEARD, Accessory.GLASSES, colors = Extras(glasses = 0xFF9A5A2A)),
            Category.OBJECT, 1.15f,
            "Old things have the best stories. Show me yours.", "A fine addition to the shop. Deal!", "Hmm. Not old enough, not shiny enough.",
        ),
        Trader(
            "pip", "Pip", "Snack collector",
            npc("pip", "Pip", false, 0xFFFFD9BD, 0xFFE5AD8F, 0xFFE0702E, 0xFFA8481A, 0xFFFFA866, 0xFF4D8BF0, 0xFF2F5AB8, 0xFFFFFFFF, Accessory.CAP, colors = Extras(cap = 0xFFF0506E, capShade = 0xFFA82C45)),
            Category.FOOD, 0.95f,
            "Got anything tasty? I'm always hungry for a trade.", "Yum! You've got yourself a deal.", "That won't fill me up. Pass!",
        ),
        Trader(
            "juno", "Juno", "Plant whisperer",
            npc("juno", "Juno", true, 0xFFA8704C, 0xFF83523A, 0xFF2E5E3A, 0xFF1A3A22, 0xFF4F8F5E, 0xFF53D0A0, 0xFF2A8A66, 0xFFFFFFFF),
            Category.PLANT, 1.0f,
            "Leaves, flowers, cactus... I trade for anything green.", "Lovely! It'll be happy with me.", "Sorry, my plants said no.",
        ),
        Trader(
            "barnaby", "Barnaby", "Mechanic",
            npc("barnaby", "Barnaby", false, 0xFFE8B48A, 0xFFC08260, 0xFF2A2A35, 0xFF17171F, 0xFF4A4A5C, 0xFF5B6B7F, 0xFF3A4555, 0xFFF5B82E, Accessory.CAP, Accessory.BEARD, colors = Extras(cap = 0xFF5B9BFF, capShade = 0xFF2F5AB8, badge = 0xFFF5B82E)),
            Category.VEHICLE, 1.1f,
            "Wheels, engines, anything that goes vroom.", "She runs! Deal.", "Nope. That one's not road-worthy.",
        ),
        Trader(
            "kiko", "Kiko", "Pet sitter",
            npc("kiko", "Kiko", true, 0xFFFFD9BD, 0xFFE5AD8F, 0xFF1D1A1A, 0xFF0E0C0C, 0xFF4A3A3A, 0xFFF07AB0, 0xFFB04880, 0xFFFFFFFF, Accessory.BOW, colors = Extras(bow = 0xFFF5B82E, bowKnot = 0xFFB77A12)),
            Category.ANIMAL, 0.9f,
            "Fluffy, scaly, feathery: I love them all!", "Aww, so cute! It's a deal.", "Hmm, I'll pass this time. Sorry!",
        ),
        Trader(
            "marisol", "Marisol", "Postcard painter",
            npc("marisol", "Marisol", true, 0xFFE8B48A, 0xFFC08260, 0xFF7A3B1F, 0xFF4E2210, 0xFFB0623A, 0xFF5B9BFF, 0xFF2F5AB8, 0xFFF2E6C9, Accessory.GLASSES, colors = Extras(glasses = 0xFFA82C45)),
            Category.SCENE, 1.05f,
            "I paint the world. Bring me a pretty view.", "Beautiful. Let's trade!", "Not quite my palette. No thanks.",
        ),
        Trader(
            "theo", "Theo", "Architect",
            npc("theo", "Theo", false, 0xFFA8704C, 0xFF83523A, 0xFF1D1A1A, 0xFF0E0C0C, 0xFF3A3333, 0xFFE8EAED, 0xFFAEB4BE, 0xFF3B82F6, Accessory.GLASSES, colors = Extras(glasses = 0xFF3B82F6)),
            Category.BUILDING, 1.2f,
            "Towers, houses, bridges. Build me a good offer.", "Solid foundations. Deal!", "Structurally unsound. Declined.",
        ),
        Trader(
            "nell", "Nell", "Coin hoarder",
            npc("nell", "Nell", true, 0xFFF6C7A0, 0xFFD99A78, 0xFFD5D9DF, 0xFF9198A3, 0xFFF4F6F8, 0xFFB57BFF, 0xFF7A49C6, 0xFFF2C14E, Accessory.GLASSES, colors = Extras(glasses = 0xFFC68A2E)),
            null, 1.3f,
            "I only take the good stuff. Impress me.", "...Fine. You drive a hard bargain.", "Ha! You'll have to do better than that.",
        ),
        Trader(
            "rocco", "Rocco", "Bargain hunter",
            npc("rocco", "Rocco", false, 0xFFF6C7A0, 0xFFD99A78, 0xFFA0522D, 0xFF6E3518, 0xFFD07A48, 0xFF4CC26A, 0xFF2A7A40, 0xFFFFFFFF, Accessory.BEARD),
            null, 0.85f,
            "Everything's for trade, friend. Make me an offer!", "Ha, a steal! Deal.", "Even I can't take that one.",
        ),
        Trader(
            "sunny", "Sunny", "Treasure fan",
            npc("sunny", "Sunny", true, 0xFFFFD9BD, 0xFFE5AD8F, 0xFFF2C35C, 0xFFC08A2C, 0xFFFFF0A0, 0xFFF0506E, 0xFFA82C45, 0xFFFFFFFF, Accessory.BOW, colors = Extras(bow = 0xFF5B9BFF, bowKnot = 0xFF2F5AB8)),
            Category.OBJECT, 1.0f,
            "Sparkly things make my day. Got any?", "Ooh, shiny! Deal!", "Not sparkly enough, sorry.",
        ),
    )

    fun trader(id: String): Trader? = traders.firstOrNull { it.id == id }

    /** The listings of one two-hour [period]: different traders, the same on every phone. */
    fun listings(period: Long): List<Listing> {
        val rng = SeededRandom(period * 6151L + 101)
        val pool = traders.toMutableList()
        val nouns = Premades.nouns
        return (0 until LISTINGS).map { slot ->
            val trader = pool.removeAt(rng.nextInt(pool.size))
            val noun = nouns[rng.nextInt(nouns.size)]
            val u = rng.nextFloat()
            // Traders hold better loot than the shop: trading is the way up.
            val rarity = when {
                u < 0.12f -> Rarity.C
                u < 0.34f -> Rarity.UC
                u < 0.62f -> Rarity.R
                u < 0.82f -> Rarity.SR
                u < 0.94f -> Rarity.SSR
                u < 0.99f -> Rarity.LR
                else -> Rarity.UR
            }
            Listing(
                period, slot, trader, noun, Premades.category(noun), rarity,
                RarityEngine.value(rarity, rng), period * 53 + slot * 977L + rng.nextInt(100_000),
            )
        }
    }

    /** What the offered items are worth to [trader] (wanted categories count extra). */
    fun offerScore(trader: Trader, offered: List<Pair<Category, Int>>): Float =
        offered.sumOf { (c, v) -> (if (c == trader.wants) v * WANTED_BONUS else v.toFloat()).toDouble() }.toFloat()

    private val curve = listOf(0f to 0f, 0.4f to 0.03f, 0.8f to 0.35f, 1f to 0.65f, 1.3f to 0.9f, 1.8f to 0.98f)

    /** Chance the trader says yes, 0..0.98. */
    fun acceptChance(trader: Trader, listingValue: Int, offered: List<Pair<Category, Int>>): Float {
        if (offered.isEmpty()) return 0f
        val ratio = offerScore(trader, offered) / (listingValue * trader.fussiness)
        if (ratio >= curve.last().first) return curve.last().second
        for (i in 1 until curve.size) {
            val (x1, y1) = curve[i]
            if (ratio <= x1) {
                val (x0, y0) = curve[i - 1]
                return y0 + (ratio - x0) / (x1 - x0) * (y1 - y0)
            }
        }
        return curve.last().second
    }

    /** A word for the chance, shown while the player builds an offer. */
    fun mood(chance: Float): String = when {
        chance <= 0f -> "Waiting for your offer"
        chance < 0.15f -> "Not interested"
        chance < 0.45f -> "Unlikely"
        chance < 0.75f -> "Maybe"
        chance < 0.92f -> "Likely"
        else -> "Great deal!"
    }

    /** How long the trader thinks about an offer: better loot takes longer. */
    fun thinkingMs(rarity: Rarity, seed: Long): Long {
        val minutes = when (rarity) {
            Rarity.C, Rarity.UC -> 1
            Rarity.R -> 2
            Rarity.SR -> 3
            Rarity.SSR -> 4
            Rarity.LR -> 6
            Rarity.UR -> 8
        }
        return minutes * 60_000L + SeededRandom(seed).nextInt(60) * 1_000L
    }

    /** Rolls the answer for an offer; the same [seed] always gives the same answer. */
    fun decide(chance: Float, seed: Long): Boolean = SeededRandom(seed xor 0x5DEECE66DL).nextFloat() < chance
}
