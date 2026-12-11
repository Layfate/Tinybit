package com.layfate.tinybit.data

import android.content.Context
import com.layfate.tinybit.engine.Catalog
import androidx.room.withTransaction
import com.layfate.tinybit.engine.Category
import com.layfate.tinybit.engine.Market
import com.layfate.tinybit.engine.PHash
import com.layfate.tinybit.engine.Premades
import com.layfate.tinybit.engine.Rarity
import com.layfate.tinybit.engine.RarityEngine
import com.layfate.tinybit.game.GameEvent
import com.layfate.tinybit.scan.Images
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** A freshly scanned item waiting on the Reveal screen for Keep or Sell. */
data class PendingItem(
    val id: String,
    val name: String,
    val label: String,
    val category: Category,
    val rarity: Rarity,
    val size: Int,
    val value: Int,
    val pHash: Long,
    val dayIndex: Long,
    val spriteFile: File,
    val photoFile: File,
    /** Already kept or sold today: no reward. */
    val duplicate: Boolean,
    /** The complexity / variety / first-label bonus pushed it up a tier. */
    val upgraded: Boolean,
    val firstOfLabel: Boolean,
)

/** Longest item name a player can type. */
const val ITEM_NAME_MAX = 24

data class ShopOffer(val offer: Premades.Offer, val name: String, val spriteFile: File, val period: Long)

/** A marketplace listing with its drawn sprite and display name. */
data class MarketListing(val listing: Market.Listing, val name: String, val spriteFile: File)

/** Why an offer could not be sent; null when it went through. */
enum class OfferProblem { EMPTY, TOO_MANY, EXPIRED, TAKEN, LOCKED }

/** What collecting an answered offer did. */
enum class TradeResult { TRADED, DECLINED, NOT_YET, GONE }

/** Everything the screens read and do, over Room (items) and DataStore (player). */
class GameRepository(private val context: Context, private val db: TinybitDatabase, val player: PlayerStore) {
    private val dao = db.items()
    private val tradeDao = db.trades()
    private val itemsDir = File(context.filesDir, "items")
    private val photosDir = File(context.filesDir, "photos")
    private val shopDir = File(context.filesDir, "shop")
    private val marketDir = File(context.filesDir, "market")
    private val offersDir = File(context.filesDir, "offers")

    val items: Flow<List<ItemEntity>> = dao.observeAll()
    val playerState: Flow<PlayerState> = player.state
    val offers: Flow<List<TradeOfferEntity>> = tradeDao.observeAll()

    fun item(id: String): Flow<ItemEntity?> = dao.observe(id)

    fun newItemFiles(): Triple<String, File, File> {
        val id = UUID.randomUUID().toString()
        return Triple(id, File(itemsDir, "$id.png"), File(photosDir, "$id.jpg"))
    }

    suspend fun isDuplicateToday(hash: Long, day: Long): Boolean =
        dao.hashesOn(day).any { PHash.distance(it, hash) <= PHash.SAME_PHOTO }

    suspend fun keep(p: PendingItem) {
        dao.insert(
            ItemEntity(
                id = p.id, name = p.name, label = p.label, category = p.category.name, rarity = p.rarity.name,
                size = p.size, value = p.value, foundAt = System.currentTimeMillis(), dayIndex = p.dayIndex,
                spritePath = p.spriteFile.absolutePath, photoPath = p.photoFile.absolutePath.takeIf { p.photoFile.exists() },
                pHash = p.pHash,
            ),
        )
        dao.log(ScanLogEntity(pHash = p.pHash, dayIndex = p.dayIndex, at = System.currentTimeMillis()))
        player.recordFind(p.rarity, p.label, p.rarity.xp, listOf(GameEvent.Scanned(p.category, p.rarity, p.firstOfLabel), GameEvent.Kept))
    }

    suspend fun sellPending(p: PendingItem) {
        dao.log(ScanLogEntity(pHash = p.pHash, dayIndex = p.dayIndex, at = System.currentTimeMillis()))
        player.recordFind(
            p.rarity, p.label, p.rarity.xp,
            listOf(GameEvent.Scanned(p.category, p.rarity, p.firstOfLabel), GameEvent.Sold(1, p.value.toLong())),
            coins = p.value.toLong(), sold = 1,
        )
        discard(p)
    }

    /** Deletes the files of a pending item that was not kept. */
    fun discard(p: PendingItem) {
        p.spriteFile.delete()
        p.photoFile.delete()
    }

    suspend fun sell(ids: Collection<String>): Long {
        if (ids.isEmpty()) return 0
        // Items on offer to a trader stay put until the trader answers.
        val items = dao.byIds(ids.toList()).filter { it.lockedBy == null }
        if (items.isEmpty()) return 0
        val total = items.sumOf { it.value.toLong() }
        dao.delete(items.map { it.id })
        items.forEach { deleteFiles(it) }
        player.addSale(total, items.size)
        return total
    }

    suspend fun toggleFavorite(id: String) = dao.toggleFavorite(id)

    /** Renames an item; blank names are ignored. */
    suspend fun rename(id: String, name: String) {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(ITEM_NAME_MAX)
        if (clean.isNotEmpty()) dao.rename(id, clean)
    }

    // ------------------------------------------------------------------ shop

    /** The six offers of a 30-minute [period]; sprites are drawn once per period and cached on disk. */
    suspend fun shopStock(period: Long = Premades.period()): List<ShopOffer> = withContext(Dispatchers.Default) {
        shopDir.listFiles()?.filter { !it.name.startsWith("${period}_") }?.forEach { it.delete() }
        Premades.stock(period).map { offer ->
            val file = File(shopDir, "${period}_${offer.slot}.png")
            if (!file.exists()) Images.savePng(Images.toBitmap(Premades.sprite(offer)), file)
            ShopOffer(offer, Catalog.itemName(offer.noun, offer.rarity, offer.seed), file, period)
        }
    }

    /** False when coins are short, the slot is sold out, or the stock has already rotated. */
    suspend fun buy(o: ShopOffer): Boolean {
        if (o.period != Premades.period()) return false
        if (!player.buy(o.offer.slot, o.offer.price.toLong(), o.period)) return false
        val (id, sprite, _) = newItemFiles()
        withContext(Dispatchers.IO) { o.spriteFile.copyTo(sprite, overwrite = true) }
        val rng = com.layfate.tinybit.engine.SeededRandom(o.offer.seed)
        dao.insert(
            ItemEntity(
                id = id, name = o.name, label = o.offer.noun, category = o.offer.category.name,
                rarity = o.offer.rarity.name, size = 32, value = RarityEngine.value(o.offer.rarity, rng),
                foundAt = System.currentTimeMillis(), dayIndex = RarityEngine.today(),
                spritePath = sprite.absolutePath, photoPath = null, pHash = o.offer.seed, source = "shop",
            ),
        )
        return true
    }

    // ------------------------------------------------------------------ marketplace

    /** The listings of a two-hour [period]; sprites are drawn once per period and cached on disk. */
    suspend fun marketStock(period: Long = Market.period()): List<MarketListing> = withContext(Dispatchers.Default) {
        marketDir.listFiles()?.filter { !it.name.startsWith("${period}_") }?.forEach { it.delete() }
        // Answered offers from older periods are only history now.
        tradeDao.finishedBefore(period).let { old ->
            old.forEach { File(it.spritePath).delete() }
            if (old.isNotEmpty()) tradeDao.delete(old.map { it.id })
        }
        Market.listings(period).map { l ->
            val file = File(marketDir, "${period}_${l.slot}.png")
            if (!file.exists()) Images.savePng(Images.toBitmap(Premades.sprite(l.premade)), file)
            MarketListing(l, Catalog.itemName(l.noun, l.rarity, l.seed), file)
        }
    }

    /** Sends an offer of [itemIds] (1..4 of the player's items) for [m]; returns null on success. */
    suspend fun makeOffer(m: MarketListing, itemIds: List<String>): OfferProblem? {
        val l = m.listing
        if (itemIds.isEmpty()) return OfferProblem.EMPTY
        if (itemIds.size > Market.MAX_OFFER) return OfferProblem.TOO_MANY
        if (l.period != Market.period()) return OfferProblem.EXPIRED
        val problem = db.withTransaction {
            if (tradeDao.activeFor(l.period, l.slot).isNotEmpty()) return@withTransaction OfferProblem.TAKEN
            val items = dao.byIds(itemIds)
            if (items.size != itemIds.size || items.any { it.lockedBy != null }) return@withTransaction OfferProblem.LOCKED
            val id = UUID.randomUUID().toString()
            val sprite = File(offersDir, "$id.png")
            withContext(Dispatchers.IO) { m.spriteFile.copyTo(sprite, overwrite = true) }
            val chance = Market.acceptChance(l.trader, l.value, items.map { it.categoryEnum to it.value })
            val now = System.currentTimeMillis()
            val seed = now xor l.seed
            tradeDao.insert(
                TradeOfferEntity(
                    id = id, period = l.period, slot = l.slot, traderId = l.trader.id, itemName = m.name,
                    noun = l.noun, category = l.category.name, rarity = l.rarity.name, value = l.value, seed = l.seed,
                    spritePath = sprite.absolutePath, offeredIds = items.joinToString(",") { it.id },
                    offeredNames = items.joinToString(", ") { it.name }, offeredValue = items.sumOf { it.value },
                    chance = chance, createdAt = now, decideAt = now + Market.thinkingMs(l.rarity, seed),
                    accepted = Market.decide(chance, seed),
                ),
            )
            tradeDao.lock(items.map { it.id }, id)
            null
        }
        if (problem == null) player.recordOffer()
        return problem
    }

    /** Applies a trader's answer once it is in: swaps the items, or hands the offered items back. */
    suspend fun collect(offerId: String): TradeResult {
        val result = db.withTransaction {
            val o = tradeDao.get(offerId)
            if (o == null || o.status != TradeOfferEntity.PENDING) return@withTransaction TradeResult.GONE
            if (!o.decided(System.currentTimeMillis())) return@withTransaction TradeResult.NOT_YET
            if (!o.accepted) {
                tradeDao.unlock(o.id)
                tradeDao.setStatus(o.id, TradeOfferEntity.DECLINED)
                return@withTransaction TradeResult.DECLINED
            }
            val given = dao.byIds(o.offered).filter { it.lockedBy == o.id }
            dao.delete(given.map { it.id })
            given.forEach { deleteFiles(it) }
            val (id, sprite, _) = newItemFiles()
            withContext(Dispatchers.IO) { File(o.spritePath).copyTo(sprite, overwrite = true) }
            dao.insert(
                ItemEntity(
                    id = id, name = o.itemName, label = o.noun, category = o.category, rarity = o.rarity,
                    size = 32, value = o.value, foundAt = System.currentTimeMillis(), dayIndex = RarityEngine.today(),
                    spritePath = sprite.absolutePath, photoPath = null, pHash = o.seed, source = "trade",
                ),
            )
            tradeDao.setStatus(o.id, TradeOfferEntity.TRADED)
            TradeResult.TRADED
        }
        if (result == TradeResult.TRADED) player.recordTrade(xp = 20)
        return result
    }

    /** Takes back a pending offer before the trader answers. */
    suspend fun cancelOffer(offerId: String) = db.withTransaction {
        val o = tradeDao.get(offerId) ?: return@withTransaction
        if (o.status != TradeOfferEntity.PENDING) return@withTransaction
        tradeDao.unlock(o.id)
        tradeDao.setStatus(o.id, TradeOfferEntity.CANCELLED)
    }

    // ------------------------------------------------------------------ reset

    suspend fun resetAll() = withContext(Dispatchers.IO) {
        dao.clearItems()
        dao.clearLog()
        tradeDao.clear()
        player.reset()
        listOf(itemsDir, photosDir, shopDir, marketDir, offersDir).forEach { it.deleteRecursively() }
    }

    private fun deleteFiles(item: ItemEntity) {
        File(item.spritePath).delete()
        item.photoPath?.let { File(it).delete() }
    }
}
