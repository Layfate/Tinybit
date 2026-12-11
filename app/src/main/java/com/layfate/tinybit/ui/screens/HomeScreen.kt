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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.data.ItemEntity
import com.layfate.tinybit.data.MarketListing
import com.layfate.tinybit.data.TradeOfferEntity
import com.layfate.tinybit.engine.Market
import com.layfate.tinybit.engine.RarityEngine
import com.layfate.tinybit.game.Levels
import com.layfate.tinybit.game.QuestState
import com.layfate.tinybit.game.Quests
import com.layfate.tinybit.ui.GameViewModel
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.components.AvatarImage
import com.layfate.tinybit.ui.components.CoinBadge
import com.layfate.tinybit.ui.components.ItemCard
import com.layfate.tinybit.ui.components.LevelBadge
import com.layfate.tinybit.ui.components.PixelBar
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelPanel
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.components.SectionTitle
import com.layfate.tinybit.ui.components.countdown
import com.layfate.tinybit.ui.components.rememberClock
import com.layfate.tinybit.ui.components.rememberSprite
import com.layfate.tinybit.ui.components.startOfDay
import com.layfate.tinybit.ui.components.tierContent
import com.layfate.tinybit.ui.components.uiColor
import com.layfate.tinybit.ui.theme.Tiny
import com.layfate.tinybit.ui.theme.color

@Composable
fun HomeScreen(game: GameViewModel, onOpenItem: (String) -> Unit, onScan: () -> Unit, onMarket: () -> Unit) {
    val player by game.player.collectAsStateWithLifecycle()
    val items by game.items.collectAsStateWithLifecycle()
    val market by game.market.collectAsStateWithLifecycle()
    val offers by game.offers.collectAsStateWithLifecycle()
    val now by rememberClock()
    val recent = items.orEmpty().take(6)
    val level = player.level
    val tier = Levels.tier(level.level)
    val next = Levels.nextTier(level.level)
    val feedback = LocalFeedback.current
    var questTab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Market.period(now)) { game.refreshMarket() }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("tinybit", style = MaterialTheme.typography.displaySmall, color = Tiny.Lime)
                    Text("Turn your world into loot.", style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted)
                }
                CoinBadge(player.coins)
            }
        }
        item {
            PixelPanel(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelBadge(level.level, tier)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                tier.title, style = MaterialTheme.typography.titleMedium, color = tier.uiColor,
                                modifier = Modifier.tierContent(tier),
                            )
                            Text(
                                "Level ${level.level} · ${level.into} / ${level.needed} XP",
                                style = MaterialTheme.typography.bodySmall, color = Tiny.Muted,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PixelBar(level.progress, color = tier.uiColor)
                    if (next != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Next rank: ", style = MaterialTheme.typography.labelMedium, color = Tiny.Muted)
                            Text(
                                next.title, style = MaterialTheme.typography.labelMedium, color = next.uiColor,
                                modifier = Modifier.tierContent(next),
                            )
                            Text(" at level ${next.from}", style = MaterialTheme.typography.labelMedium, color = Tiny.Muted)
                        }
                    }
                }
            }
        }
        item {
            MarketCard(market, offers, now) { feedback.tap(); onMarket() }
        }
        item {
            val today = RarityEngine.today()
            val resetAt = if (questTab == 0) startOfDay(today + 1) else startOfDay(Quests.nextWeekStart(Quests.weekOf(today)))
            SectionTitle("Quests", Modifier.padding(top = 4.dp)) {
                PxIcon(R.drawable.ic_px_reload, Tiny.Muted, 14.dp)
                Spacer(Modifier.width(4.dp))
                Text("Resets in ${countdown(resetAt - now)}", style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
            }
            QuestTabs(questTab, player.quests.count { it.claimable }, player.weekly.count { it.claimable }) {
                feedback.tap()
                questTab = it
            }
        }
        val shown = if (questTab == 0) player.quests else player.weekly
        items(shown.size, key = { "q$questTab-$it" }) { i ->
            QuestRow(shown[i], weekly = questTab == 1) {
                feedback.buzz()
                game.claimQuest(i, weekly = questTab == 1)
            }
        }
        item {
            SectionTitle("Recent discoveries", Modifier.padding(top = 8.dp)) {
                if (recent.isNotEmpty()) Text("${items.orEmpty().size} total", style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
            }
        }
        if (items != null && recent.isEmpty()) {
            item { EmptyDiscoveries(onScan) }
        }
        items(recent.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (it in row) RecentCard(it, Modifier.weight(1f)) { onOpenItem(it.id) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

/** The way into the marketplace: who is trading, and how the player's offers are doing. */
@Composable
private fun MarketCard(market: List<MarketListing>, offers: List<TradeOfferEntity>, now: Long, onClick: () -> Unit) {
    val pending = offers.filter { it.status == TradeOfferEntity.PENDING }
    val answered = pending.count { it.decided(now) }
    val waiting = pending.filter { !it.decided(now) }
    PixelPanel(
        Modifier.fillMaxWidth().clip(PixelShapeSmall).clickable(onClickLabel = "Open marketplace", onClick = onClick),
        border = if (answered > 0) Tiny.Lime else Tiny.Line,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(PixelShapeSmall).background(Tiny.Gold),
                    contentAlignment = Alignment.Center,
                ) { PxIcon(R.drawable.ic_px_swap, Tiny.Ink, 24.dp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Marketplace", style = MaterialTheme.typography.titleMedium, color = Tiny.Text)
                    Text(
                        "Trade your loot with ${Market.LISTINGS} traders · new in ${countdown(Market.nextRotation(Market.period(now)) - now)}",
                        style = MaterialTheme.typography.bodySmall, color = Tiny.Muted,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Trader faces, overlapping a little like a crowd at a stall.
                Row(Modifier.weight(1f)) {
                    market.forEachIndexed { i, m ->
                        Box(
                            Modifier.offset(x = (-6 * i).dp).size(38.dp).clip(PixelShapeSmall).background(Tiny.Ink)
                                .padding(2.dp).clip(PixelShapeSmall).background(m.listing.rarity.color),
                            contentAlignment = Alignment.BottomCenter,
                        ) { AvatarImage(m.listing.trader.avatar, 32.dp, Tiny.Ink) }
                    }
                }
                val (label, color) = when {
                    answered > 0 -> (if (answered == 1) "1 answer is in!" else "$answered answers are in!") to Tiny.Lime
                    waiting.isNotEmpty() -> "${waiting.size} waiting · ${countdown(waiting.minOf { it.decideAt } - now)}" to Tiny.Gold
                    else -> "Make an offer" to Tiny.Muted
                }
                Text(label, style = MaterialTheme.typography.labelMedium, color = color)
                Spacer(Modifier.width(4.dp))
                PxIcon(R.drawable.ic_px_chevron_left, color, 16.dp, Modifier.scale(-1f, 1f))
            }
        }
    }
}

@Composable
private fun QuestTabs(selected: Int, dailyReady: Int, weeklyReady: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(PixelShapeSmall).background(Tiny.Surface2).padding(4.dp)) {
        for ((i, label) in listOf("Daily", "Weekly").withIndex()) {
            val on = selected == i
            val ready = if (i == 0) dailyReady else weeklyReady
            Row(
                Modifier.weight(1f).clip(PixelShapeSmall).background(if (!on) Tiny.Surface2 else if (i == 0) Tiny.Lime else Tiny.Blue)
                    .clickable { onSelect(i) }.padding(vertical = 9.dp)
                    .semantics { contentDescription = "$label quests" + if (ready > 0) ", $ready ready" else "" },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Tiny.Ink else Tiny.Muted)
                if (ready > 0) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.clip(PixelShapeSmall).background(if (on) Tiny.Ink else Tiny.Gold).padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text("$ready", style = MaterialTheme.typography.labelSmall, color = if (on) Tiny.Text else Tiny.Ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentCard(item: ItemEntity, modifier: Modifier, onClick: () -> Unit) {
    val sprite = rememberSprite(item.spritePath)
    ItemCard(sprite, item.rarityEnum, modifier.clickable(onClick = onClick), name = item.name)
}

@Composable
private fun QuestRow(q: QuestState, weekly: Boolean, onClaim: () -> Unit) {
    val accent = if (weekly) Tiny.Blue else Tiny.Lime
    PixelPanel(Modifier.fillMaxWidth(), padding = 12.dp, border = if (q.claimable) Tiny.Gold else Tiny.Line) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PxIcon(
                if (q.claimed) R.drawable.ic_px_check else if (weekly) R.drawable.ic_px_trophy else R.drawable.ic_px_flag,
                if (q.claimed) accent else if (q.done) Tiny.Gold else Tiny.Idle,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    q.def.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                    color = if (q.claimed) Tiny.Muted else Tiny.Text,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelBar(
                        q.progress.toFloat() / q.def.target, Modifier.weight(1f),
                        color = if (q.claimed) Tiny.Idle else accent, segments = 10, height = 10.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("%,d/%,d".format(q.progress, q.def.target), style = MaterialTheme.typography.labelMedium, color = Tiny.Muted)
                }
            }
            Spacer(Modifier.width(12.dp))
            if (q.claimable) {
                PixelButton(
                    "+${q.def.coins}", onClaim, Modifier.width(92.dp), color = Tiny.Gold, shadow = Tiny.GoldDark,
                    icon = R.drawable.ic_px_coin, height = 38.dp,
                )
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PxIcon(R.drawable.ic_px_coin, if (q.claimed) Tiny.Idle else Tiny.Gold, 16.dp)
                        Spacer(Modifier.width(4.dp))
                        Text("${q.def.coins}", style = MaterialTheme.typography.titleSmall, color = if (q.claimed) Tiny.Idle else Tiny.Gold)
                    }
                    Text("+${q.def.xp} XP", style = MaterialTheme.typography.labelSmall, color = Tiny.Idle)
                }
            }
        }
    }
}

@Composable
private fun EmptyDiscoveries(onScan: () -> Unit) {
    PixelPanel(Modifier.fillMaxWidth(), padding = 20.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PxIcon(R.drawable.ic_px_image, Tiny.Idle, 40.dp)
            Spacer(Modifier.height(10.dp))
            Text("Nothing found yet", style = MaterialTheme.typography.titleMedium, color = Tiny.Text)
            Spacer(Modifier.height(4.dp))
            Text(
                "Point your camera at anything real — a mug, a plant, your cat — and it becomes pixel loot.",
                style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            PixelButton("Scan something", onScan, Modifier.fillMaxWidth(), icon = R.drawable.ic_px_camera)
        }
    }
}
