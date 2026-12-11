package com.layfate.tinybit.game

import com.layfate.tinybit.engine.Category
import com.layfate.tinybit.engine.Rarity
import com.layfate.tinybit.engine.SeededRandom

data class LevelInfo(val level: Int, val into: Long, val needed: Long) {
    val progress: Float get() = (into.toFloat() / needed).coerceIn(0f, 1f)
}

object Levels {
    fun xpToNext(level: Int): Long = 80L + level * 40L

    fun of(xp: Long): LevelInfo {
        var level = 1
        var rest = xp
        while (rest >= xpToNext(level)) {
            rest -= xpToNext(level)
            level++
        }
        return LevelInfo(level, rest, xpToNext(level))
    }

    /** Ranks, each with its own colour, climbing like the card rarities: grey, green, blue, purple, gold, red, rainbow. */
    val tiers: List<LevelTier> = listOf(
        LevelTier("Rookie", 1, 0xFFAEB4BE.toInt(), 0xFF4B5160.toInt()),
        LevelTier("Collector", 3, 0xFF3FBF6B.toInt(), 0xFF1C5E35.toInt()),
        LevelTier("Treasure Hunter", 7, 0xFF5B9BFF.toInt(), 0xFF1E3A8A.toInt()),
        LevelTier("Master Collector", 12, 0xFFB57BFF.toInt(), 0xFF4C1D95.toInt()),
        LevelTier("Grand Curator", 20, 0xFFF5B82E.toInt(), 0xFF8A4B0F.toInt()),
        LevelTier("Living Legend", 30, 0xFFF0506E.toInt(), 0xFF7A1230.toInt()),
        LevelTier("Mythic", 45, 0xFFB6F0FF.toInt(), 0xFF5B4BB5.toInt(), rainbow = true),
    )

    fun tier(level: Int): LevelTier = tiers.last { level >= it.from }

    /** The rank after [level]'s, or null at the top. */
    fun nextTier(level: Int): LevelTier? = tiers.firstOrNull { it.from > level }

    fun title(level: Int): String = tier(level).title
}

/** A rank: its name, the level it starts at, and its colours (ARGB). The top rank is drawn as a rainbow. */
data class LevelTier(val title: String, val from: Int, val color: Int, val dark: Int, val rainbow: Boolean = false)

enum class QuestKind {
    SCAN, KEEP, SELL, FIND_UNCOMMON, FIND_RARE, FIND_SR, FIND_NEW,
    SCAN_FOOD, SCAN_PLANT, SCAN_ANIMAL, SCAN_SCENE, SCAN_BUILDING, SCAN_VEHICLE, SCAN_OBJECT,
    BUY, EARN, OFFER, TRADE, CLAIM_DAILY,
}

data class QuestDef(val kind: QuestKind, val title: String, val target: Int, val coins: Int, val xp: Int)

data class QuestState(val def: QuestDef, val progress: Int, val claimed: Boolean) {
    val done: Boolean get() = progress >= def.target
    val claimable: Boolean get() = done && !claimed
}

sealed interface GameEvent {
    /** [fresh]: the first time this kind of thing was found. */
    data class Scanned(val category: Category, val rarity: Rarity, val fresh: Boolean = false) : GameEvent
    data object Kept : GameEvent
    data class Sold(val count: Int, val coins: Long = 0) : GameEvent
    data object Bought : GameEvent
    data object Offered : GameEvent
    data object Traded : GameEvent
    data object ClaimedDaily : GameEvent
}

object Quests {
    const val DAILY_COUNT = 4
    const val WEEKLY_COUNT = 3

    private val daily = listOf(
        QuestDef(QuestKind.SCAN, "Scan 3 things", 3, 40, 30),
        QuestDef(QuestKind.KEEP, "Keep 2 items", 2, 30, 25),
        QuestDef(QuestKind.SELL, "Sell 2 items", 2, 30, 20),
        QuestDef(QuestKind.FIND_UNCOMMON, "Find 2 Uncommons or better", 2, 45, 30),
        QuestDef(QuestKind.FIND_RARE, "Find a Rare or better", 1, 80, 50),
        QuestDef(QuestKind.FIND_NEW, "Discover something new", 1, 40, 30),
        QuestDef(QuestKind.SCAN_FOOD, "Scan something tasty", 1, 35, 25),
        QuestDef(QuestKind.SCAN_PLANT, "Scan a plant", 1, 35, 25),
        QuestDef(QuestKind.SCAN_ANIMAL, "Scan an animal", 1, 50, 30),
        QuestDef(QuestKind.SCAN_SCENE, "Capture a scene", 1, 40, 25),
        QuestDef(QuestKind.SCAN_BUILDING, "Scan a building", 1, 45, 30),
        QuestDef(QuestKind.SCAN_VEHICLE, "Scan a vehicle", 1, 45, 30),
        QuestDef(QuestKind.SCAN_OBJECT, "Scan 2 everyday objects", 2, 35, 25),
        QuestDef(QuestKind.BUY, "Buy from the shop", 1, 25, 20),
        QuestDef(QuestKind.EARN, "Earn 100 coins selling", 100, 40, 25),
        QuestDef(QuestKind.OFFER, "Send a trade offer", 1, 30, 25),
        QuestDef(QuestKind.TRADE, "Complete a trade", 1, 60, 40),
    )

    private val weekly = listOf(
        QuestDef(QuestKind.SCAN, "Scan 20 things", 20, 250, 150),
        QuestDef(QuestKind.KEEP, "Keep 12 items", 12, 200, 120),
        QuestDef(QuestKind.SELL, "Sell 10 items", 10, 180, 100),
        QuestDef(QuestKind.FIND_RARE, "Find 3 Rares or better", 3, 300, 180),
        QuestDef(QuestKind.FIND_SR, "Find a Super Rare or better", 1, 400, 220),
        QuestDef(QuestKind.FIND_NEW, "Discover 8 new things", 8, 260, 160),
        QuestDef(QuestKind.SCAN_ANIMAL, "Scan 4 animals", 4, 240, 140),
        QuestDef(QuestKind.SCAN_FOOD, "Scan 6 tasty things", 6, 220, 130),
        QuestDef(QuestKind.SCAN_PLANT, "Scan 5 plants", 5, 220, 130),
        QuestDef(QuestKind.BUY, "Buy 3 from the shop", 3, 150, 90),
        QuestDef(QuestKind.EARN, "Earn 1,000 coins selling", 1000, 250, 140),
        QuestDef(QuestKind.TRADE, "Complete 3 trades", 3, 350, 200),
        QuestDef(QuestKind.CLAIM_DAILY, "Claim 10 daily quests", 10, 300, 180),
    )

    /** [DAILY_COUNT] quests of different kinds per day, the same for everyone on that day. */
    fun forDay(day: Long): List<QuestDef> {
        val rng = SeededRandom(day * 7919L + 17)
        // Always one plain scan quest first, so every day starts with something easy.
        return listOf(daily[0]) + pick(daily.drop(1), DAILY_COUNT - 1, rng)
    }

    /** [WEEKLY_COUNT] bigger quests per week (weeks start on Monday). */
    fun forWeek(week: Long): List<QuestDef> = pick(weekly, WEEKLY_COUNT, SeededRandom(week * 4111L + 29))

    private fun pick(pool: List<QuestDef>, n: Int, rng: SeededRandom): List<QuestDef> {
        val left = pool.toMutableList()
        val out = ArrayList<QuestDef>()
        while (out.size < n && left.isNotEmpty()) {
            val q = left.removeAt(rng.nextInt(left.size))
            if (out.none { it.kind == q.kind }) out.add(q)
        }
        return out
    }

    /** Week number of a local [day] (days since 1970-01-01, a Thursday): weeks run Monday to Sunday. */
    fun weekOf(day: Long): Long = Math.floorDiv(day + 3, 7L)

    /** First day of the week after [week]. */
    fun nextWeekStart(week: Long): Long = (week + 1) * 7 - 3

    fun progressFor(kind: QuestKind, event: GameEvent): Int = when (event) {
        is GameEvent.Scanned -> when (kind) {
            QuestKind.SCAN -> 1
            QuestKind.FIND_UNCOMMON -> if (event.rarity >= Rarity.UC) 1 else 0
            QuestKind.FIND_RARE -> if (event.rarity >= Rarity.R) 1 else 0
            QuestKind.FIND_SR -> if (event.rarity >= Rarity.SR) 1 else 0
            QuestKind.FIND_NEW -> if (event.fresh) 1 else 0
            QuestKind.SCAN_FOOD -> if (event.category == Category.FOOD) 1 else 0
            QuestKind.SCAN_PLANT -> if (event.category == Category.PLANT) 1 else 0
            QuestKind.SCAN_ANIMAL -> if (event.category == Category.ANIMAL) 1 else 0
            QuestKind.SCAN_SCENE -> if (event.category == Category.SCENE) 1 else 0
            QuestKind.SCAN_BUILDING -> if (event.category == Category.BUILDING) 1 else 0
            QuestKind.SCAN_VEHICLE -> if (event.category == Category.VEHICLE) 1 else 0
            QuestKind.SCAN_OBJECT -> if (event.category == Category.OBJECT) 1 else 0
            else -> 0
        }
        GameEvent.Kept -> if (kind == QuestKind.KEEP) 1 else 0
        is GameEvent.Sold -> when (kind) {
            QuestKind.SELL -> event.count
            QuestKind.EARN -> event.coins.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            else -> 0
        }
        GameEvent.Bought -> if (kind == QuestKind.BUY) 1 else 0
        GameEvent.Offered -> if (kind == QuestKind.OFFER) 1 else 0
        GameEvent.Traded -> if (kind == QuestKind.TRADE) 1 else 0
        GameEvent.ClaimedDaily -> if (kind == QuestKind.CLAIM_DAILY) 1 else 0
    }
}

/** Lifetime numbers the achievements read. */
data class Stats(
    val totalFound: Int,
    val totalSold: Int,
    val coinsEarned: Long,
    val level: Int,
    val found: Map<Rarity, Int>,
    val kinds: Int = 0,
    val bought: Int = 0,
    val questsDone: Int = 0,
    val trades: Int = 0,
    val weeklyDone: Int = 0,
)

/** What an achievement is about; the UI picks its icon and section from this. */
enum class AchievementKind(val title: String) {
    FIND("Finding"), RARITY("Rarity"), DISCOVER("Discovery"), SELL("Selling"),
    COINS("Coins"), SHOP("Shopping"), TRADE("Trading"), QUEST("Quests"), LEVEL("Levels"),
}

data class Achievement(
    val title: String,
    val description: String,
    val target: Long,
    val kind: AchievementKind,
    val current: (Stats) -> Long,
) {
    fun progress(s: Stats): Long = current(s).coerceAtMost(target)
    fun fraction(s: Stats): Float = progress(s).toFloat() / target
    fun unlocked(s: Stats): Boolean = current(s) >= target
}

object Achievements {
    private fun atLeast(s: Stats, r: Rarity) = Rarity.entries.filter { it >= r }.sumOf { s.found[it] ?: 0 }.toLong()

    private fun find(title: String, n: Long) =
        Achievement(title, if (n == 1L) "Find your first item" else "Find %,d items".format(n), n, AchievementKind.FIND) { it.totalFound.toLong() }

    private fun rarity(title: String, description: String, r: Rarity, n: Long = 1) =
        Achievement(title, description, n, AchievementKind.RARITY) { atLeast(it, r) }

    private fun level(title: String, n: Long) =
        Achievement(title, "Reach level $n", n, AchievementKind.LEVEL) { it.level.toLong() }

    val all: List<Achievement> = listOf(
        find("First Loot", 1),
        find("Pocketful", 5),
        find("Collector", 10),
        find("Treasure Hunter", 25),
        find("Hoarder", 50),
        find("Curator", 100),
        find("Archivist", 250),
        find("Museum", 500),

        rarity("Not So Common", "Find an Uncommon or better", Rarity.UC),
        rarity("Lucky Find", "Find a Rare or better", Rarity.R),
        rarity("Super Find", "Find a Super Rare or better", Rarity.SR),
        rarity("Gold Rush", "Find an SSR or better", Rarity.SSR),
        rarity("Living Legend", "Find a Legendary Rare or better", Rarity.LR),
        rarity("Prism", "Find an Ultra Rare", Rarity.UR),
        rarity("Rare Streak", "Find 10 Rares or better", Rarity.R, 10),
        rarity("Sparkle Hoard", "Find 5 Super Rares or better", Rarity.SR, 5),

        Achievement("Curious Mind", "Find 5 different kinds of things", 5, AchievementKind.DISCOVER) { it.kinds.toLong() },
        Achievement("Explorer", "Find 20 different kinds of things", 20, AchievementKind.DISCOVER) { it.kinds.toLong() },
        Achievement("Encyclopedia", "Find 50 different kinds of things", 50, AchievementKind.DISCOVER) { it.kinds.toLong() },

        Achievement("First Sale", "Sell an item", 1, AchievementKind.SELL) { it.totalSold.toLong() },
        Achievement("Merchant", "Sell 10 items", 10, AchievementKind.SELL) { it.totalSold.toLong() },
        Achievement("Wholesaler", "Sell 50 items", 50, AchievementKind.SELL) { it.totalSold.toLong() },
        Achievement("Liquidator", "Sell 200 items", 200, AchievementKind.SELL) { it.totalSold.toLong() },

        Achievement("Pocket Money", "Earn 500 coins", 500, AchievementKind.COINS) { it.coinsEarned },
        Achievement("Tycoon", "Earn 10,000 coins", 10_000, AchievementKind.COINS) { it.coinsEarned },
        Achievement("Magnate", "Earn 100,000 coins", 100_000, AchievementKind.COINS) { it.coinsEarned },

        Achievement("Window Shopper", "Buy an item from the shop", 1, AchievementKind.SHOP) { it.bought.toLong() },
        Achievement("Regular", "Buy 10 items from the shop", 10, AchievementKind.SHOP) { it.bought.toLong() },
        Achievement("Big Spender", "Buy 50 items from the shop", 50, AchievementKind.SHOP) { it.bought.toLong() },

        Achievement("First Trade", "Complete a trade in the marketplace", 1, AchievementKind.TRADE) { it.trades.toLong() },
        Achievement("Dealmaker", "Complete 10 trades", 10, AchievementKind.TRADE) { it.trades.toLong() },
        Achievement("Market Mogul", "Complete 50 trades", 50, AchievementKind.TRADE) { it.trades.toLong() },

        Achievement("Errand Runner", "Claim a daily quest", 1, AchievementKind.QUEST) { it.questsDone.toLong() },
        Achievement("Taskmaster", "Claim 10 daily quests", 10, AchievementKind.QUEST) { it.questsDone.toLong() },
        Achievement("Quest Legend", "Claim 50 daily quests", 50, AchievementKind.QUEST) { it.questsDone.toLong() },
        Achievement("Week Warrior", "Claim a weekly quest", 1, AchievementKind.QUEST) { it.weeklyDone.toLong() },
        Achievement("Marathoner", "Claim 15 weekly quests", 15, AchievementKind.QUEST) { it.weeklyDone.toLong() },

        level("Seasoned", 5),
        level("Veteran", 10),
        level("Master", 20),
        level("Grandmaster", 30),
    )

    /** The locked achievements closest to unlocking, for the profile preview. */
    fun nextUp(s: Stats, count: Int): List<Achievement> =
        all.filter { !it.unlocked(s) }.sortedByDescending { it.fraction(s) }.take(count)
}

data class CollectionSet(val title: String, val description: String, val target: Int, val count: (List<OwnedItem>) -> Int)

/** The bits of an inventory item a set needs. */
data class OwnedItem(val category: Category, val rarity: Rarity)

object CollectionSets {
    private fun cat(c: Category) = { items: List<OwnedItem> -> items.count { it.category == c } }

    val all = listOf(
        CollectionSet("Pantry", "Keep 5 food items", 5, cat(Category.FOOD)),
        CollectionSet("Greenhouse", "Keep 5 plants", 5, cat(Category.PLANT)),
        CollectionSet("Menagerie", "Keep 3 animals", 3, cat(Category.ANIMAL)),
        CollectionSet("Skyline", "Keep 3 buildings", 3, cat(Category.BUILDING)),
        CollectionSet("Garage", "Keep 3 vehicles", 3, cat(Category.VEHICLE)),
        CollectionSet("Postcards", "Keep 5 scenes", 5, cat(Category.SCENE)),
        CollectionSet("Curio Cabinet", "Keep 10 objects", 10, cat(Category.OBJECT)),
        CollectionSet("Rainbow", "Own one of each tier from C to LR", 6) { items ->
            Rarity.entries.filter { it != Rarity.UR }.count { r -> items.any { it.rarity == r } }
        },
    )
}
