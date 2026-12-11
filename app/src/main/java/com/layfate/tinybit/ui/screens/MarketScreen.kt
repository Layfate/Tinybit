package com.layfate.tinybit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.data.ItemEntity
import com.layfate.tinybit.data.MarketListing
import com.layfate.tinybit.data.OfferProblem
import com.layfate.tinybit.data.TradeOfferEntity
import com.layfate.tinybit.data.TradeResult
import com.layfate.tinybit.engine.Market
import com.layfate.tinybit.ui.GameViewModel
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.components.AvatarImage
import com.layfate.tinybit.ui.components.ItemCard
import com.layfate.tinybit.ui.components.PixelBar
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelConfirmDialog
import com.layfate.tinybit.ui.components.PixelPanel
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.components.SectionTitle
import com.layfate.tinybit.ui.components.countdown
import com.layfate.tinybit.ui.components.rarityContent
import com.layfate.tinybit.ui.components.rememberClock
import com.layfate.tinybit.ui.components.rememberSprite
import com.layfate.tinybit.ui.theme.Tiny
import com.layfate.tinybit.ui.theme.color
import kotlin.math.roundToInt

/** NPC traders and their listings, plus the player's offers waiting for an answer. */
@Composable
fun MarketScreen(game: GameViewModel, onBack: () -> Unit, onOffer: (Int) -> Unit) {
    val market by game.market.collectAsStateWithLifecycle()
    val offers by game.offers.collectAsStateWithLifecycle()
    val now by rememberClock()
    val period = Market.period(now)
    val feedback = LocalFeedback.current
    LaunchedEffect(period) { game.refreshMarket() }
    val pending = offers.filter { it.status == TradeOfferEntity.PENDING }
    var result by remember { mutableStateOf<Pair<TradeOfferEntity, TradeResult>?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Header("Marketplace", onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Offer up to ${Market.MAX_OFFER} of your items for a trader's loot, then wait for their answer. " +
                        "Things they like count extra.",
                    style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted,
                )
            }
            if (pending.isNotEmpty()) {
                item { SectionTitle("Your offers") }
                items(pending, key = { it.id }) { o ->
                    PendingOffer(
                        o, now,
                        onCollect = {
                            feedback.buzz()
                            game.collect(o.id) { r -> if (r == TradeResult.TRADED || r == TradeResult.DECLINED) result = o to r }
                        },
                        onCancel = { feedback.tap(); game.cancelOffer(o.id) },
                    )
                }
            }
            item {
                SectionTitle("Traders", Modifier.padding(top = 4.dp)) {
                    PxIcon(R.drawable.ic_px_reload, Tiny.Muted, 14.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("New in ${countdown(Market.nextRotation(period) - now)}", style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
                }
            }
            items(market, key = { "${it.listing.period}_${it.listing.slot}" }) { m ->
                val state = offers.firstOrNull {
                    it.period == m.listing.period && it.slot == m.listing.slot &&
                        (it.status == TradeOfferEntity.PENDING || it.status == TradeOfferEntity.TRADED)
                }?.status
                ListingCard(m, state) { feedback.tap(); onOffer(m.listing.slot) }
            }
        }
    }

    result?.let { (o, r) ->
        val trader = Market.trader(o.traderId)
        val traded = r == TradeResult.TRADED
        PixelConfirmDialog(
            title = if (traded) "Trade done!" else "${trader?.name ?: "The trader"} said no",
            text = (trader?.let { "“${if (traded) it.yes else it.no}”\n\n" } ?: "") +
                if (traded) "${o.itemName} is in your inventory." else "Your items are back in your inventory.",
            confirm = if (traded) "Nice!" else "OK",
            onConfirm = { result = null },
            onDismiss = { result = null },
            confirmColor = if (traded) Tiny.Lime else Tiny.Gold,
            confirmShadow = if (traded) Tiny.LimeDark else Tiny.GoldDark,
            dismiss = null,
        )
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(PixelShapeSmall).clickable(onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { PxIcon(R.drawable.ic_px_chevron_left, Tiny.Text, 28.dp) }
        Text(
            title, style = MaterialTheme.typography.titleLarge, color = Tiny.Text, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A trader's face on a coloured tile. */
@Composable
private fun TraderFace(trader: Market.Trader, size: Dp, background: Color = Tiny.Surface2) {
    Box(
        Modifier.size(size).clip(PixelShapeSmall).background(Tiny.Line).padding(2.dp).clip(PixelShapeSmall).background(background),
        contentAlignment = Alignment.BottomCenter,
    ) { AvatarImage(trader.avatar, size - 6.dp, Tiny.Ink) }
}

@Composable
private fun TraderHeader(trader: Market.Trader, quote: String?, faceSize: Dp = 56.dp) {
    Row(verticalAlignment = Alignment.Top) {
        TraderFace(trader, faceSize, Color(trader.avatar.palette.getValue('C')).copy(alpha = 0.35f))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(trader.name, style = MaterialTheme.typography.titleMedium, color = Tiny.Text)
                Spacer(Modifier.width(6.dp))
                Text(trader.title, style = MaterialTheme.typography.bodySmall, color = Tiny.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                trader.wants?.let { "Likes: ${it.title}" } ?: "Likes: anything good",
                style = MaterialTheme.typography.labelMedium, color = Tiny.Lime,
            )
            if (quote != null) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.clip(PixelShapeSmall).background(Tiny.Surface2).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("“$quote”", style = MaterialTheme.typography.bodySmall, color = Tiny.Text, fontStyle = FontStyle.Italic)
                }
            }
        }
    }
}

@Composable
private fun ListingCard(m: MarketListing, state: String?, onOffer: () -> Unit) {
    val l = m.listing
    val sprite = rememberSprite(m.spriteFile.absolutePath)
    PixelPanel(Modifier.fillMaxWidth()) {
        Column {
            TraderHeader(l.trader, l.trader.greeting)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemCard(sprite, l.rarity, Modifier.width(110.dp), name = m.name, dimmed = state == TradeOfferEntity.TRADED)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = MaterialTheme.typography.titleSmall, color = Tiny.Text, maxLines = 2)
                    Text(
                        "${l.rarity.title} (${l.rarity.code})", style = MaterialTheme.typography.labelMedium,
                        color = l.rarity.color, modifier = Modifier.rarityContent(l.rarity),
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Worth ", style = MaterialTheme.typography.labelMedium, color = Tiny.Muted)
                        PxIcon(R.drawable.ic_px_coin, Tiny.Gold, 12.dp)
                        Text(" %,d".format(l.value), style = MaterialTheme.typography.labelMedium, color = Tiny.Gold)
                    }
                    Spacer(Modifier.height(10.dp))
                    when (state) {
                        TradeOfferEntity.PENDING -> PixelButton(
                            "Offer sent", {}, Modifier.fillMaxWidth(), enabled = false, height = 40.dp,
                        )
                        TradeOfferEntity.TRADED -> PixelButton(
                            "Traded", {}, Modifier.fillMaxWidth(), enabled = false, height = 40.dp, icon = R.drawable.ic_px_check,
                        )
                        else -> PixelButton(
                            "Make offer", onOffer, Modifier.fillMaxWidth(), color = Tiny.Gold, shadow = Tiny.GoldDark,
                            icon = R.drawable.ic_px_swap, height = 40.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingOffer(o: TradeOfferEntity, now: Long, onCollect: () -> Unit, onCancel: () -> Unit) {
    val trader = Market.trader(o.traderId) ?: return
    val sprite = rememberSprite(o.spritePath)
    val decided = o.decided(now)
    PixelPanel(Modifier.fillMaxWidth(), border = if (decided) Tiny.Lime else Tiny.Gold) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TraderFace(trader, 48.dp, Color(trader.avatar.palette.getValue('C')).copy(alpha = 0.35f))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${trader.name}'s ${o.itemName}", style = MaterialTheme.typography.titleSmall, color = Tiny.Text,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "You offered: ${o.offeredNames}", style = MaterialTheme.typography.labelSmall, color = Tiny.Muted,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                ItemCard(sprite, o.rarityEnum, Modifier.width(52.dp))
            }
            Spacer(Modifier.height(10.dp))
            if (!decided) {
                val span = (o.decideAt - o.createdAt).coerceAtLeast(1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Thinking it over...", style = MaterialTheme.typography.labelMedium, color = Tiny.Gold, modifier = Modifier.weight(1f))
                    Text(countdown(o.decideAt - now), style = MaterialTheme.typography.labelMedium, color = Tiny.Gold)
                }
                Spacer(Modifier.height(6.dp))
                PixelBar((now - o.createdAt).toFloat() / span, color = Tiny.Gold, segments = 16, height = 10.dp)
                Spacer(Modifier.height(10.dp))
                PixelButton(
                    "Take offer back", onCancel, Modifier.fillMaxWidth(),
                    color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark, height = 38.dp,
                )
            } else {
                Text("${trader.name} has an answer!", style = MaterialTheme.typography.labelLarge, color = Tiny.Lime)
                Spacer(Modifier.height(8.dp))
                PixelButton("See answer", onCollect, Modifier.fillMaxWidth(), icon = R.drawable.ic_px_gift, height = 40.dp)
            }
        }
    }
}

/** Pick up to four items to offer for one listing, with a live read of how the trader feels. */
@Composable
fun OfferScreen(game: GameViewModel, slot: Int, onBack: () -> Unit) {
    val market by game.market.collectAsStateWithLifecycle()
    val items by game.items.collectAsStateWithLifecycle()
    val feedback = LocalFeedback.current
    LaunchedEffect(Unit) { game.refreshMarket() }
    val m = market.firstOrNull { it.listing.slot == slot }
    var chosen by rememberSaveable { mutableStateOf(listOf<String>()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Header(m?.let { "Offer to ${it.listing.trader.name}" } ?: "Make an offer", onBack)
        if (m == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading traders...", style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted)
            }
            return@Column
        }
        val l = m.listing
        val available = items.orEmpty().filter { it.lockedBy == null }.sortedByDescending { it.value }
        val picked = chosen.mapNotNull { id -> available.firstOrNull { it.id == id } }
        val chance = Market.acceptChance(l.trader, l.value, picked.map { it.categoryEnum to it.value })
        val sprite = rememberSprite(m.spriteFile.absolutePath)

        LazyVerticalGrid(
            GridCells.Fixed(4),
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(4) }) {
                PixelPanel(Modifier.fillMaxWidth()) {
                    Column {
                        TraderHeader(l.trader, l.trader.greeting, 48.dp)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ItemCard(sprite, l.rarity, Modifier.width(100.dp), name = m.name)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("For trade", style = MaterialTheme.typography.labelSmall, color = Tiny.Muted)
                                Text(m.name, style = MaterialTheme.typography.titleSmall, color = Tiny.Text)
                                Text(
                                    l.rarity.title, style = MaterialTheme.typography.labelMedium, color = l.rarity.color,
                                    modifier = Modifier.rarityContent(l.rarity),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Worth ", style = MaterialTheme.typography.labelMedium, color = Tiny.Muted)
                                    PxIcon(R.drawable.ic_px_coin, Tiny.Gold, 12.dp)
                                    Text(" %,d".format(l.value), style = MaterialTheme.typography.labelMedium, color = Tiny.Gold)
                                }
                            }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(4) }) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Your offer", style = MaterialTheme.typography.titleMedium, color = Tiny.Text, modifier = Modifier.weight(1f))
                    Text("${picked.size} / ${Market.MAX_OFFER}", style = MaterialTheme.typography.labelLarge, color = Tiny.Muted)
                }
            }
            // The four offer slots: tap a filled one to take it out.
            items(Market.MAX_OFFER) { i ->
                val it = picked.getOrNull(i)
                if (it != null) {
                    OfferItem(it, l.trader.wants == it.categoryEnum, selected = true) {
                        feedback.tap()
                        chosen = chosen - it.id
                    }
                } else {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(48f / 60f).clip(PixelShapeSmall).background(Tiny.Line)
                            .padding(2.dp).clip(PixelShapeSmall).background(Tiny.BgDeep),
                        contentAlignment = Alignment.Center,
                    ) { Text("+", style = MaterialTheme.typography.headlineSmall, color = Tiny.Idle) }
                }
            }
            item(span = { GridItemSpan(4) }) {
                DealMeter(l.trader, chance, picked.sumOf { it.value })
            }
            item(span = { GridItemSpan(4) }) {
                Text(
                    if (available.isEmpty()) "You have no items to offer yet. Scan something first!"
                    else "Tap your items to add them",
                    style = MaterialTheme.typography.bodySmall, color = Tiny.Muted, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            items(available, key = { it.id }) { item ->
                val on = item.id in chosen
                OfferItem(item, l.trader.wants == item.categoryEnum, selected = on) {
                    if (on) {
                        feedback.tap()
                        chosen = chosen - item.id
                    } else if (chosen.size < Market.MAX_OFFER) {
                        feedback.tap()
                        chosen = chosen + item.id
                    } else {
                        feedback.sound(com.layfate.tinybit.audio.Sfx.Sound.ERROR)
                    }
                }
            }
        }
        // Kept below the list so it stays in reach however many items there are.
        Column(Modifier.fillMaxWidth().background(Tiny.BgDeep).navigationBarsPadding().padding(16.dp)) {
            problem?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Tiny.Danger, modifier = Modifier.padding(bottom = 8.dp))
            }
            PixelButton(
                if (picked.isEmpty()) "Pick items to offer" else "Send offer (${picked.size})",
                {
                    sending = true
                    feedback.buzz()
                    game.makeOffer(m, picked.map { it.id }) { p ->
                        sending = false
                        if (p == null) onBack() else problem = p.message(l.trader.name)
                    }
                },
                Modifier.fillMaxWidth(), icon = R.drawable.ic_px_swap,
                enabled = picked.isNotEmpty() && !sending,
            )
        }
    }
}

private fun OfferProblem.message(trader: String): String = when (this) {
    OfferProblem.EMPTY -> "Pick at least one item."
    OfferProblem.TOO_MANY -> "Four items at most."
    OfferProblem.EXPIRED -> "$trader has packed up and left. Check the new traders."
    OfferProblem.TAKEN -> "You already have an offer out with $trader."
    OfferProblem.LOCKED -> "One of those items is already on offer somewhere else."
}

@Composable
private fun OfferItem(item: ItemEntity, wanted: Boolean, selected: Boolean, onClick: () -> Unit) {
    val sprite = rememberSprite(item.spritePath)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        ItemCard(sprite, item.rarityEnum, Modifier.fillMaxWidth(), selected = selected)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
            PxIcon(R.drawable.ic_px_coin, Tiny.Gold, 10.dp)
            Spacer(Modifier.width(2.dp))
            Text("%,d".format(item.value), style = MaterialTheme.typography.labelSmall, color = Tiny.Gold, maxLines = 1)
            if (wanted) {
                Spacer(Modifier.width(3.dp))
                PxIcon(R.drawable.ic_px_heart, Tiny.Lime, 10.dp)
            }
        }
    }
}

@Composable
private fun DealMeter(trader: Market.Trader, chance: Float, offered: Int) {
    val color = when {
        chance < 0.45f -> Tiny.Danger
        chance < 0.75f -> Tiny.Gold
        else -> Tiny.Lime
    }
    PixelPanel(Modifier.fillMaxWidth(), padding = 12.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${trader.name}'s mood", style = MaterialTheme.typography.labelLarge, color = Tiny.Muted, modifier = Modifier.weight(1f))
                Text(Market.mood(chance), style = MaterialTheme.typography.labelLarge, color = if (offered == 0) Tiny.Muted else color)
            }
            Spacer(Modifier.height(8.dp))
            PixelBar(chance, color = color, segments = 20, height = 12.dp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Offer worth ", style = MaterialTheme.typography.labelSmall, color = Tiny.Muted)
                PxIcon(R.drawable.ic_px_coin, Tiny.Gold, 10.dp)
                Text(" %,d".format(offered), style = MaterialTheme.typography.labelSmall, color = Tiny.Gold, modifier = Modifier.weight(1f))
                if (trader.wants != null) {
                    PxIcon(R.drawable.ic_px_heart, Tiny.Lime, 10.dp)
                    Text(
                        " ${trader.wants.title} counts +${((Market.WANTED_BONUS - 1) * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall, color = Tiny.Lime,
                    )
                }
            }
        }
    }
}
