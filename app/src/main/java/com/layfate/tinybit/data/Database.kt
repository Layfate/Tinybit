package com.layfate.tinybit.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.layfate.tinybit.engine.Category
import com.layfate.tinybit.engine.Rarity
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val label: String,
    /** [Category] name. */
    val category: String,
    /** [Rarity] name. */
    val rarity: String,
    /** 32 or 64. */
    val size: Int,
    val value: Int,
    val foundAt: Long,
    val dayIndex: Long,
    val spritePath: String,
    val photoPath: String?,
    val favorite: Boolean = false,
    val pHash: Long,
    /** "scan", "shop" or "trade". */
    val source: String = "scan",
    /** Id of the pending trade offer holding this item; it cannot be sold or offered again meanwhile. */
    @ColumnInfo(defaultValue = "NULL") val lockedBy: String? = null,
) {
    val rarityEnum: Rarity get() = Rarity.valueOf(rarity)
    val categoryEnum: Category get() = Category.valueOf(category)
}

/** Every photo that was kept or sold, so the same photo cannot be cashed in twice a day. */
@Entity(tableName = "scan_log", indices = [Index("dayIndex")])
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pHash: Long,
    val dayIndex: Long,
    val at: Long,
)

/** An offer the player sent to a marketplace trader, with a copy of the listing it was for. */
@Entity(tableName = "trade_offers")
data class TradeOfferEntity(
    @PrimaryKey val id: String,
    val period: Long,
    val slot: Int,
    val traderId: String,
    val itemName: String,
    val noun: String,
    /** [Category] name. */
    val category: String,
    /** [Rarity] name. */
    val rarity: String,
    val value: Int,
    val seed: Long,
    val spritePath: String,
    /** Comma-separated item ids. */
    val offeredIds: String,
    /** Names of the offered items, kept for the history line after they are gone. */
    val offeredNames: String,
    val offeredValue: Int,
    val chance: Float,
    val createdAt: Long,
    val decideAt: Long,
    /** Rolled when the offer is sent; shown only once [decideAt] has passed. */
    val accepted: Boolean,
    /** PENDING, TRADED, DECLINED or CANCELLED. */
    val status: String = PENDING,
) {
    val rarityEnum: Rarity get() = Rarity.valueOf(rarity)
    val categoryEnum: Category get() = Category.valueOf(category)
    val offered: List<String> get() = offeredIds.split(',').filter { it.isNotEmpty() }
    fun decided(now: Long): Boolean = now >= decideAt

    companion object {
        const val PENDING = "PENDING"
        const val TRADED = "TRADED"
        const val DECLINED = "DECLINED"
        const val CANCELLED = "CANCELLED"
    }
}

@Dao
interface TradeDao {
    @Query("SELECT * FROM trade_offers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TradeOfferEntity>>

    @Query("SELECT * FROM trade_offers WHERE id = :id")
    suspend fun get(id: String): TradeOfferEntity?

    @Query("SELECT * FROM trade_offers WHERE period = :period AND slot = :slot AND status IN ('PENDING', 'TRADED')")
    suspend fun activeFor(period: Long, slot: Int): List<TradeOfferEntity>

    @Insert
    suspend fun insert(offer: TradeOfferEntity)

    @Query("UPDATE trade_offers SET status = :status WHERE id = :id")
    suspend fun setStatus(id: String, status: String)

    /** Finished offers from earlier periods (their listings are gone). */
    @Query("SELECT * FROM trade_offers WHERE status != 'PENDING' AND period < :period")
    suspend fun finishedBefore(period: Long): List<TradeOfferEntity>

    @Query("DELETE FROM trade_offers WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("UPDATE items SET lockedBy = :offerId WHERE id IN (:ids) AND lockedBy IS NULL")
    suspend fun lock(ids: List<String>, offerId: String): Int

    @Query("UPDATE items SET lockedBy = NULL WHERE lockedBy = :offerId")
    suspend fun unlock(offerId: String)

    @Query("DELETE FROM trade_offers")
    suspend fun clear()
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM items ORDER BY foundAt DESC")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE id = :id")
    fun observe(id: String): Flow<ItemEntity?>

    @Query("SELECT * FROM items WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<ItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ItemEntity)

    @Query("DELETE FROM items WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("UPDATE items SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE items SET favorite = NOT favorite WHERE id = :id")
    suspend fun toggleFavorite(id: String)

    @Query("SELECT pHash FROM scan_log WHERE dayIndex = :day")
    suspend fun hashesOn(day: Long): List<Long>

    @Insert
    suspend fun log(entry: ScanLogEntity)

    @Query("DELETE FROM items")
    suspend fun clearItems()

    @Query("DELETE FROM scan_log")
    suspend fun clearLog()
}

@Database(
    entities = [ItemEntity::class, ScanLogEntity::class, TradeOfferEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class TinybitDatabase : RoomDatabase() {
    abstract fun items(): ItemDao
    abstract fun trades(): TradeDao

    companion object {
        fun create(context: Context): TinybitDatabase =
            Room.databaseBuilder(context, TinybitDatabase::class.java, "tinybit.db").build()
    }
}
