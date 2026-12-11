package com.layfate.tinybit.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.layfate.tinybit.engine.Rarity
import com.layfate.tinybit.engine.RarityEngine
import com.layfate.tinybit.game.GameEvent
import com.layfate.tinybit.game.LevelInfo
import com.layfate.tinybit.game.Levels
import com.layfate.tinybit.game.QuestDef
import com.layfate.tinybit.game.QuestState
import com.layfate.tinybit.game.Quests
import com.layfate.tinybit.game.Stats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "player")

data class PlayerState(
    val coins: Long = STARTING_COINS,
    val xp: Long = 0,
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val totalFound: Int = 0,
    val totalSold: Int = 0,
    val coinsEarned: Long = 0,
    val found: Map<Rarity, Int> = emptyMap(),
    val seenLabels: Set<String> = emptySet(),
    val quests: List<QuestState> = emptyList(),
    val weekly: List<QuestState> = emptyList(),
    val name: String = "",
    val avatar: String = "",
    val totalBought: Int = 0,
    val questsDone: Int = 0,
    val weeklyDone: Int = 0,
    val totalTrades: Int = 0,
    /** Shop slots bought during [shopPeriod]; use [boughtIn] so an old period reads as empty. */
    val shopPeriod: Long = -1,
    val shopBought: Set<Int> = emptySet(),
) {
    fun boughtIn(period: Long): Set<Int> = if (period == shopPeriod) shopBought else emptySet()

    val level: LevelInfo get() = Levels.of(xp)
    val stats: Stats get() = Stats(totalFound, totalSold, coinsEarned, level.level, found, seenLabels.size, totalBought, questsDone, totalTrades, weeklyDone)

    companion object {
        const val STARTING_COINS = 150L
        const val NAME_MAX = 16
    }
}

/** Coins, XP, settings and daily progress (DataStore). Items live in Room. */
class PlayerStore(private val context: Context) {
    private object K {
        val coins = longPreferencesKey("coins")
        val xp = longPreferencesKey("xp")
        val sound = booleanPreferencesKey("sound")
        val haptics = booleanPreferencesKey("haptics")
        val totalFound = intPreferencesKey("total_found")
        val totalSold = intPreferencesKey("total_sold")
        val coinsEarned = longPreferencesKey("coins_earned")
        val seenLabels = stringSetPreferencesKey("seen_labels")
        // v2 keys: four daily quests from a bigger pool (the old three-quest keys are ignored).
        val questDay = longPreferencesKey("daily_day")
        val questProgress = stringPreferencesKey("daily_progress")
        val questClaimed = stringPreferencesKey("daily_claimed")
        val week = longPreferencesKey("week_index")
        val weekProgress = stringPreferencesKey("week_progress")
        val weekClaimed = stringPreferencesKey("week_claimed")
        val weeklyDone = intPreferencesKey("weekly_done")
        val totalTrades = intPreferencesKey("total_trades")
        val shopPeriod = longPreferencesKey("shop_period")
        val name = stringPreferencesKey("name")
        val avatar = stringPreferencesKey("avatar")
        val totalBought = intPreferencesKey("total_bought")
        val questsDone = intPreferencesKey("quests_done")
        val shopBought = stringSetPreferencesKey("shop_bought")
        fun found(r: Rarity) = intPreferencesKey("found_${r.name}")
    }

    val state: Flow<PlayerState> = context.dataStore.data.map { read(it, RarityEngine.today()) }

    suspend fun current(): PlayerState = state.first()

    private fun states(defs: List<QuestDef>, current: Boolean, progress: String?, claimed: String?): List<QuestState> {
        val prog = if (current) ints(progress) else emptyList()
        val done = if (current) ints(claimed) else emptyList()
        return defs.mapIndexed { i, def ->
            QuestState(def, prog.getOrElse(i) { 0 }.coerceAtMost(def.target), done.getOrElse(i) { 0 } == 1)
        }
    }

    private fun read(p: Preferences, today: Long): PlayerState {
        val week = Quests.weekOf(today)
        val quests = states(Quests.forDay(today), p[K.questDay] == today, p[K.questProgress], p[K.questClaimed])
        val weekly = states(Quests.forWeek(week), p[K.week] == week, p[K.weekProgress], p[K.weekClaimed])
        return PlayerState(
            coins = p[K.coins] ?: PlayerState.STARTING_COINS,
            xp = p[K.xp] ?: 0,
            sound = p[K.sound] ?: true,
            haptics = p[K.haptics] ?: true,
            totalFound = p[K.totalFound] ?: 0,
            totalSold = p[K.totalSold] ?: 0,
            coinsEarned = p[K.coinsEarned] ?: 0,
            found = Rarity.entries.associateWith { p[K.found(it)] ?: 0 },
            seenLabels = p[K.seenLabels] ?: emptySet(),
            quests = quests,
            weekly = weekly,
            name = p[K.name] ?: "",
            avatar = p[K.avatar] ?: "",
            totalBought = p[K.totalBought] ?: 0,
            questsDone = p[K.questsDone] ?: 0,
            weeklyDone = p[K.weeklyDone] ?: 0,
            totalTrades = p[K.totalTrades] ?: 0,
            shopPeriod = p[K.shopPeriod] ?: -1,
            shopBought = (p[K.shopBought] ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet(),
        )
    }

    private fun ints(s: String?): List<Int> = s?.split(',')?.mapNotNull { it.toIntOrNull() } ?: emptyList()

    private fun padded(s: String?, n: Int): MutableList<Int> = ints(s).toMutableList().also { while (it.size < n) it.add(0) }

    /** The daily or weekly quest slots: which period is stored, and where. */
    private class Board(
        val period: Preferences.Key<Long>,
        val progress: Preferences.Key<String>,
        val claimed: Preferences.Key<String>,
        val now: () -> Long,
        val defs: (Long) -> List<QuestDef>,
    )

    private val dailyBoard = Board(K.questDay, K.questProgress, K.questClaimed, { RarityEngine.today() }, Quests::forDay)
    private val weeklyBoard = Board(K.week, K.weekProgress, K.weekClaimed, { Quests.weekOf(RarityEngine.today()) }, Quests::forWeek)

    /** Starts a fresh board when its day or week has rolled over. */
    private fun MutablePreferences.rollOver(b: Board): Long {
        val now = b.now()
        if (this[b.period] != now) {
            this[b.period] = now
            remove(b.progress)
            remove(b.claimed)
        }
        return now
    }

    /** Applies quest progress for [events] to the daily and weekly boards, inside an edit. */
    private fun MutablePreferences.progress(events: List<GameEvent>) {
        for (b in listOf(dailyBoard, weeklyBoard)) {
            val defs = b.defs(rollOver(b))
            val progress = padded(this[b.progress], defs.size)
            for (e in events) defs.forEachIndexed { i, d ->
                progress[i] = minOf(d.target.toLong(), progress[i].toLong() + Quests.progressFor(d.kind, e)).toInt()
            }
            this[b.progress] = progress.joinToString(",")
        }
    }

    suspend fun recordFind(rarity: Rarity, label: String, xp: Int, events: List<GameEvent>, coins: Long = 0, sold: Int = 0) {
        context.dataStore.edit { p ->
            p[K.totalFound] = (p[K.totalFound] ?: 0) + 1
            p[K.found(rarity)] = (p[K.found(rarity)] ?: 0) + 1
            p[K.seenLabels] = (p[K.seenLabels] ?: emptySet()) + label.lowercase()
            p[K.xp] = (p[K.xp] ?: 0) + xp
            if (coins > 0) {
                p[K.coins] = (p[K.coins] ?: PlayerState.STARTING_COINS) + coins
                p[K.coinsEarned] = (p[K.coinsEarned] ?: 0) + coins
            }
            if (sold > 0) p[K.totalSold] = (p[K.totalSold] ?: 0) + sold
            p.progress(events)
        }
    }

    suspend fun addSale(coins: Long, count: Int) {
        context.dataStore.edit { p ->
            p[K.coins] = (p[K.coins] ?: PlayerState.STARTING_COINS) + coins
            p[K.coinsEarned] = (p[K.coinsEarned] ?: 0) + coins
            p[K.totalSold] = (p[K.totalSold] ?: 0) + count
            p.progress(listOf(GameEvent.Sold(count, coins)))
        }
    }

    /** Spends [price] for shop slot [slot]; false when there are not enough coins or it is sold out. */
    suspend fun buy(slot: Int, price: Long, period: Long): Boolean {
        var ok = false
        context.dataStore.edit { p ->
            val bought = if (p[K.shopPeriod] == period) p[K.shopBought] ?: emptySet() else emptySet()
            val coins = p[K.coins] ?: PlayerState.STARTING_COINS
            if (slot.toString() in bought || coins < price) return@edit
            p[K.coins] = coins - price
            p[K.shopPeriod] = period
            p[K.totalBought] = (p[K.totalBought] ?: 0) + 1
            p[K.shopBought] = bought + slot.toString()
            p[K.xp] = (p[K.xp] ?: 0) + 5
            p.progress(listOf(GameEvent.Bought))
            ok = true
        }
        return ok
    }

    /** Claims daily (or [weekly]) quest [index] if it is complete; returns the coins granted (0 if not claimable). */
    suspend fun claimQuest(index: Int, weekly: Boolean = false): Int {
        var granted = 0
        context.dataStore.edit { p ->
            val board = if (weekly) weeklyBoard else dailyBoard
            if (p[board.period] != board.now()) return@edit
            val def = board.defs(board.now()).getOrNull(index) ?: return@edit
            val progress = padded(p[board.progress], index + 1)
            val claimed = padded(p[board.claimed], index + 1)
            if (progress[index] < def.target || claimed[index] == 1) return@edit
            claimed[index] = 1
            p[board.claimed] = claimed.joinToString(",")
            if (weekly) {
                p[K.weeklyDone] = (p[K.weeklyDone] ?: 0) + 1
            } else {
                p[K.questsDone] = (p[K.questsDone] ?: 0) + 1
            }
            p[K.coins] = (p[K.coins] ?: PlayerState.STARTING_COINS) + def.coins
            p[K.coinsEarned] = (p[K.coinsEarned] ?: 0) + def.coins
            p[K.xp] = (p[K.xp] ?: 0) + def.xp
            if (!weekly) p.progress(listOf(GameEvent.ClaimedDaily))
            granted = def.coins
        }
        return granted
    }

    /** A trade offer was sent to a marketplace trader. */
    suspend fun recordOffer() = context.dataStore.edit { p -> p.progress(listOf(GameEvent.Offered)) }

    /** A trader accepted: counts the trade and gives [xp]. */
    suspend fun recordTrade(xp: Int) = context.dataStore.edit { p ->
        p[K.totalTrades] = (p[K.totalTrades] ?: 0) + 1
        p[K.xp] = (p[K.xp] ?: 0) + xp
        p.progress(listOf(GameEvent.Traded))
    }

    suspend fun setName(name: String) = context.dataStore.edit { p ->
        val clean = name.trim().replace(Regex("\\s+"), " ").take(PlayerState.NAME_MAX)
        if (clean.isEmpty()) p.remove(K.name) else p[K.name] = clean
    }

    suspend fun setAvatar(id: String) = context.dataStore.edit { it[K.avatar] = id }

    suspend fun setSound(on: Boolean) = context.dataStore.edit { it[K.sound] = on }

    suspend fun setHaptics(on: Boolean) = context.dataStore.edit { it[K.haptics] = on }

    /** Clears progress but keeps the sound and haptics settings. */
    suspend fun reset() = context.dataStore.edit { p ->
        val sound = p[K.sound]
        val haptics = p[K.haptics]
        val name = p[K.name]
        val avatar = p[K.avatar]
        p.clear()
        name?.let { p[K.name] = it }
        avatar?.let { p[K.avatar] = it }
        sound?.let { p[K.sound] = it }
        haptics?.let { p[K.haptics] = it }
    }
}
