package com.layfate.tinybit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.data.ItemEntity
import com.layfate.tinybit.data.PlayerState
import com.layfate.tinybit.data.ShopOffer
import com.layfate.tinybit.engine.Premades
import com.layfate.tinybit.ui.GameViewModel
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.components.CoinBadge
import com.layfate.tinybit.ui.components.ItemCard
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelConfirmDialog
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.components.rememberSprite
import com.layfate.tinybit.ui.theme.Tiny
import kotlinx.coroutines.delay

@Composable
fun ShopScreen(game: GameViewModel) {
    val player by game.player.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    val feedback = LocalFeedback.current
    LaunchedEffect(Unit) { game.refreshShop() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Shop", style = MaterialTheme.typography.headlineSmall, color = Tiny.Text, modifier = Modifier.weight(1f))
            CoinBadge(player.coins)
        }
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(PixelShapeSmall).background(Tiny.Surface2).padding(4.dp),
        ) {
            for ((i, label) in listOf("Buy", "Sell").withIndex()) {
                val on = tab == i
                Box(
                    Modifier.weight(1f).clip(PixelShapeSmall).background(if (on) Tiny.Gold else Tiny.Surface2)
                        .clickable { feedback.tap(); tab = i }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Tiny.Ink else Tiny.Muted)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tab == 0) BuyTab(game, player) else SellTab(game)
    }
}

@Composable
private fun BuyTab(game: GameViewModel, player: PlayerState) {
    val stock by game.shop.collectAsStateWithLifecycle()
    val feedback = LocalFeedback.current
    // Ticks every second; when the 30-minute period rolls over, the stock is replaced.
    val clock by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000 - value % 1_000)
        }
    }
    val period = Premades.period(clock)
    LaunchedEffect(period) { game.refreshShop() }
    val left = (Premades.nextRotation(period) - clock).coerceAtLeast(0) / 1_000
    val resetIn = "%d:%02d".format(left / 60, left % 60)
    val coins = player.coins
    val bought = player.boughtIn(period)
    var confirm by remember { mutableStateOf<ShopOffer?>(null) }

    LazyVerticalGrid(
        GridCells.Fixed(2),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("In stock", style = MaterialTheme.typography.titleLarge, color = Tiny.Text, modifier = Modifier.weight(1f))
                PxIcon(R.drawable.ic_px_reload, Tiny.Muted, 16.dp)
                Spacer(Modifier.padding(2.dp))
                Text("New in $resetIn", style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
            }
        }
        items(stock, key = { it.offer.slot }) { offer ->
            val soldOut = offer.offer.slot in bought
            val sprite = rememberSprite(offer.spriteFile.absolutePath)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ItemCard(sprite, offer.offer.rarity, Modifier.fillMaxWidth(), name = offer.name, dimmed = soldOut)
                Spacer(Modifier.height(6.dp))
                PixelButton(
                    if (soldOut) "Sold out" else "%,d".format(offer.offer.price),
                    { feedback.tap(); confirm = offer },
                    Modifier.fillMaxWidth(),
                    color = Tiny.Gold, shadow = Tiny.GoldDark,
                    icon = if (soldOut) null else R.drawable.ic_px_coin,
                    enabled = !soldOut && coins >= offer.offer.price,
                    height = 40.dp,
                )
            }
        }
    }

    confirm?.let { o ->
        PixelConfirmDialog(
            title = "Buy ${o.name}?",
            text = "%,d coins. Premade loot from today's rotation; it goes straight to your inventory.".format(o.offer.price),
            confirm = "Buy",
            onConfirm = {
                confirm = null
                feedback.buzz()
                game.buy(o)
            },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
private fun SellTab(game: GameViewModel) {
    val items by game.items.collectAsStateWithLifecycle()
    val feedback = LocalFeedback.current
    var selected by rememberSaveable { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
    // Items on offer to a trader cannot be sold until the trader answers.
    val all = items.orEmpty().filter { it.lockedBy == null }.sortedByMode(SortMode.VALUE)
    val chosen = all.filter { it.id in selected }
    val total = chosen.sumOf { it.value.toLong() }

    Column(Modifier.fillMaxSize()) {
        if (all.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Nothing to sell yet. Items you keep show up here.",
                    style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted, textAlign = TextAlign.Center,
                )
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tap items to select", style = MaterialTheme.typography.bodySmall, color = Tiny.Muted, modifier = Modifier.weight(1f))
                Text(
                    if (selected.size == all.size) "Clear" else "Select all",
                    style = MaterialTheme.typography.labelMedium, color = Tiny.Gold,
                    modifier = Modifier.clickable {
                        feedback.tap()
                        selected = if (selected.size == all.size) emptySet() else all.map { it.id }.toSet()
                    }.padding(6.dp),
                )
            }
            LazyVerticalGrid(
                GridCells.Fixed(3),
                Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(all, key = { it.id }) { item ->
                    SellCell(item, item.id in selected) {
                        feedback.tap()
                        selected = if (item.id in selected) selected - item.id else selected + item.id
                    }
                }
            }
        }
        if (chosen.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().background(Tiny.BgDeep).padding(16.dp)) {
                PixelButton(
                    "Sell ${chosen.size} for %,d".format(total), { confirm = true }, Modifier.fillMaxWidth(),
                    color = Tiny.Gold, shadow = Tiny.GoldDark, icon = R.drawable.ic_px_coin,
                )
            }
        }
    }

    if (confirm) {
        PixelConfirmDialog(
            title = "Sell ${chosen.size} item${if (chosen.size == 1) "" else "s"}?",
            text = "You get %,d coins. Sold items are gone for good.".format(total) +
                if (chosen.any { it.favorite }) " Some of them are favourites." else "",
            confirm = "Sell",
            onConfirm = {
                confirm = false
                feedback.buzz()
                game.sell(chosen.map { it.id }) { selected = emptySet() }
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun SellCell(item: ItemEntity, selected: Boolean, onClick: () -> Unit) {
    val sprite = rememberSprite(item.spritePath)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        ItemCard(sprite, item.rarityEnum, Modifier.fillMaxWidth(), name = item.name, selected = selected)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            PxIcon(R.drawable.ic_px_coin, Tiny.Gold, 12.dp)
            Spacer(Modifier.padding(2.dp))
            Text("%,d".format(item.value), style = MaterialTheme.typography.labelMedium, color = Tiny.Gold)
        }
    }
}
