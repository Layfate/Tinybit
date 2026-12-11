package com.layfate.tinybit.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.layfate.tinybit.TinybitApplication
import com.layfate.tinybit.audio.Sfx
import com.layfate.tinybit.data.ItemEntity
import com.layfate.tinybit.data.MarketListing
import com.layfate.tinybit.data.OfferProblem
import com.layfate.tinybit.data.TradeOfferEntity
import com.layfate.tinybit.data.TradeResult
import com.layfate.tinybit.engine.Market
import com.layfate.tinybit.data.PendingItem
import com.layfate.tinybit.data.PlayerState
import com.layfate.tinybit.data.ShopOffer
import com.layfate.tinybit.engine.RarityEngine
import com.layfate.tinybit.scan.Images
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Inventory, player, shop and settings: everything outside the scan flow. */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val tiny = app as TinybitApplication
    private val repo = tiny.repository
    val sfx = tiny.sfx

    val items: StateFlow<List<ItemEntity>?> = repo.items.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val player: StateFlow<PlayerState> = repo.playerState.stateIn(viewModelScope, SharingStarted.Eagerly, PlayerState())

    private val _shop = MutableStateFlow<List<ShopOffer>>(emptyList())
    val shop: StateFlow<List<ShopOffer>> = _shop.asStateFlow()
    private var shopPeriod = -1L

    val offers: StateFlow<List<TradeOfferEntity>> = repo.offers.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _market = MutableStateFlow<List<MarketListing>>(emptyList())
    val market: StateFlow<List<MarketListing>> = _market.asStateFlow()
    private var marketPeriod = -1L

    fun item(id: String) = repo.item(id)

    fun refreshMarket() {
        val period = Market.period()
        if (period == marketPeriod && _market.value.isNotEmpty()) return
        marketPeriod = period
        viewModelScope.launch { _market.value = repo.marketStock(period) }
    }

    fun makeOffer(listing: MarketListing, itemIds: List<String>, done: (OfferProblem?) -> Unit) = viewModelScope.launch {
        val problem = repo.makeOffer(listing, itemIds)
        sfx.play(if (problem == null) Sfx.Sound.KEEP else Sfx.Sound.ERROR)
        done(problem)
    }

    fun collect(offerId: String, done: (TradeResult) -> Unit = {}) = viewModelScope.launch {
        val result = repo.collect(offerId)
        when (result) {
            TradeResult.TRADED -> sfx.play(Sfx.Sound.COIN)
            TradeResult.DECLINED -> sfx.play(Sfx.Sound.TAP)
            else -> Unit
        }
        done(result)
    }

    fun cancelOffer(offerId: String) = viewModelScope.launch { repo.cancelOffer(offerId) }

    fun refreshShop() {
        val period = com.layfate.tinybit.engine.Premades.period()
        if (period == shopPeriod && _shop.value.isNotEmpty()) return
        shopPeriod = period
        viewModelScope.launch { _shop.value = repo.shopStock(period) }
    }

    fun setName(name: String) = viewModelScope.launch { repo.player.setName(name) }

    fun setAvatar(id: String) = viewModelScope.launch { repo.player.setAvatar(id) }

    fun sell(ids: Collection<String>, done: (Long) -> Unit = {}) = viewModelScope.launch {
        val coins = repo.sell(ids)
        if (coins > 0) sfx.play(com.layfate.tinybit.audio.Sfx.Sound.COIN)
        done(coins)
    }

    fun toggleFavorite(id: String) = viewModelScope.launch { repo.toggleFavorite(id) }

    fun rename(id: String, name: String) = viewModelScope.launch { repo.rename(id, name) }

    fun buy(offer: ShopOffer) = viewModelScope.launch {
        if (repo.buy(offer)) sfx.play(com.layfate.tinybit.audio.Sfx.Sound.KEEP)
        else sfx.play(com.layfate.tinybit.audio.Sfx.Sound.ERROR)
    }

    fun claimQuest(index: Int, weekly: Boolean = false) = viewModelScope.launch {
        if (repo.player.claimQuest(index, weekly) > 0) sfx.play(com.layfate.tinybit.audio.Sfx.Sound.COIN)
    }

    fun setSound(on: Boolean) = viewModelScope.launch { repo.player.setSound(on) }

    fun setHaptics(on: Boolean) = viewModelScope.launch { repo.player.setHaptics(on) }

    fun resetAll() = viewModelScope.launch {
        repo.resetAll()
        shopPeriod = -1
        marketPeriod = -1
        refreshShop()
        refreshMarket()
    }
}

sealed interface ScanState {
    data object Idle : ScanState
    /** Photo taken, still decoding it. */
    data object Loading : ScanState
    data class Processing(val photo: Bitmap) : ScanState
    data class Ready(val photo: Bitmap, val item: PendingItem, val sprite: Bitmap) : ScanState
    data class Failed(val message: String) : ScanState
}

/** The capture → pipeline → reveal → keep/sell flow. */
class ScanViewModel(app: Application) : AndroidViewModel(app) {
    private val tiny = app as TinybitApplication
    private val repo = tiny.repository
    private val pipeline = tiny.pipeline
    val sfx = tiny.sfx

    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state: StateFlow<ScanState> = _state.asStateFlow()
    private var job: Job? = null

    fun processFile(file: File) = start { Images.load(file).also { file.delete() } }

    fun processUri(uri: Uri) = start { Images.load(getApplication(), uri) }

    private fun start(load: suspend () -> Bitmap?) {
        discardPending()
        _state.value = ScanState.Loading
        job = viewModelScope.launch {
            val photo = withContext(Dispatchers.IO) { runCatching { load() }.getOrNull() }
            if (photo == null) {
                _state.value = ScanState.Failed("That photo could not be opened.")
                return@launch
            }
            _state.value = ScanState.Processing(photo)
            _state.value = try {
                val item = pipeline.process(photo)
                val sprite = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(item.spriteFile.absolutePath) }
                ScanState.Ready(photo, item, sprite)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("TinybitScan", "Scan failed", e)
                ScanState.Failed("Something went wrong turning that into loot. Try another photo.")
            }
        }
    }

    fun keep(done: () -> Unit) {
        val ready = _state.value as? ScanState.Ready ?: return
        viewModelScope.launch {
            repo.keep(ready.item)
            sfx.play(com.layfate.tinybit.audio.Sfx.Sound.KEEP)
            _state.value = ScanState.Idle
            done()
        }
    }

    fun sell(done: () -> Unit) {
        val ready = _state.value as? ScanState.Ready ?: return
        viewModelScope.launch {
            repo.sellPending(ready.item)
            sfx.play(com.layfate.tinybit.audio.Sfx.Sound.COIN)
            _state.value = ScanState.Idle
            done()
        }
    }

    /** Leaves the reveal without keeping or selling: the item is discarded. */
    fun discardPending() {
        val ready = _state.value as? ScanState.Ready
        if (ready != null) repo.discard(ready.item)
        job?.cancel()
        _state.value = ScanState.Idle
    }

    override fun onCleared() {
        (_state.value as? ScanState.Ready)?.let { repo.discard(it.item) }
    }
}
