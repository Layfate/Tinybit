package com.layfate.tinybit.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.game.Achievement
import com.layfate.tinybit.game.AchievementKind
import com.layfate.tinybit.game.Achievements
import com.layfate.tinybit.game.Stats
import com.layfate.tinybit.ui.GameViewModel
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.components.PixelBar
import com.layfate.tinybit.ui.components.PixelChip
import com.layfate.tinybit.ui.components.PixelPanel
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.theme.Tiny

@get:DrawableRes
val AchievementKind.icon: Int
    get() = when (this) {
        AchievementKind.FIND -> R.drawable.ic_px_camera
        AchievementKind.RARITY -> R.drawable.ic_px_gift
        AchievementKind.DISCOVER -> R.drawable.ic_px_human_run
        AchievementKind.SELL -> R.drawable.ic_px_briefcase
        AchievementKind.COINS -> R.drawable.ic_px_coin
        AchievementKind.SHOP -> R.drawable.ic_px_store
        AchievementKind.TRADE -> R.drawable.ic_px_swap
        AchievementKind.QUEST -> R.drawable.ic_px_flag
        AchievementKind.LEVEL -> R.drawable.ic_px_trophy
    }

/** One achievement: gold border and icon when unlocked, a progress bar while locked. */
@Composable
fun AchievementTile(a: Achievement, stats: Stats, modifier: Modifier = Modifier) {
    val unlocked = a.unlocked(stats)
    PixelPanel(modifier, padding = 10.dp, border = if (unlocked) Tiny.Gold else Tiny.Line) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PxIcon(if (unlocked) R.drawable.ic_px_trophy else a.kind.icon, if (unlocked) Tiny.Gold else Tiny.Idle, 24.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        a.title, style = MaterialTheme.typography.titleSmall,
                        color = if (unlocked) Tiny.Text else Tiny.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(a.description, style = MaterialTheme.typography.labelSmall, color = Tiny.Muted, maxLines = 2)
                }
            }
            if (!unlocked) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelBar(a.fraction(stats), Modifier.weight(1f), color = Tiny.Gold, segments = 10, height = 8.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "%,d/%,d".format(a.progress(stats), a.target),
                        style = MaterialTheme.typography.labelSmall, color = Tiny.Muted,
                    )
                }
            }
        }
    }
}

/** Every achievement, grouped by kind, with an All / Unlocked / Locked filter. */
@Composable
fun AchievementsScreen(game: GameViewModel, onBack: () -> Unit) {
    val player by game.player.collectAsStateWithLifecycle()
    val feedback = LocalFeedback.current
    val stats = player.stats
    val unlockedCount = Achievements.all.count { it.unlocked(stats) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val shown = Achievements.all.filter {
        when (filter) {
            1 -> it.unlocked(stats)
            2 -> !it.unlocked(stats)
            else -> true
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(PixelShapeSmall).clickable(onClick = onBack).semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { PxIcon(R.drawable.ic_px_chevron_left, Tiny.Text, 28.dp) }
            Text("Achievements", style = MaterialTheme.typography.titleLarge, color = Tiny.Text, modifier = Modifier.weight(1f))
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                PixelPanel(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PxIcon(R.drawable.ic_px_trophy, Tiny.Gold, 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("$unlockedCount of ${Achievements.all.size} unlocked", style = MaterialTheme.typography.titleMedium, color = Tiny.Text)
                                Text("Scan, sell, shop and level up to earn more.", style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        PixelBar(unlockedCount.toFloat() / Achievements.all.size, color = Tiny.Gold)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Unlocked", "Locked").forEachIndexed { i, label ->
                        PixelChip(label, filter == i, { feedback.tap(); filter = i }, color = Tiny.Gold)
                    }
                }
            }
            for (kind in AchievementKind.entries) {
                val group = shown.filter { it.kind == kind }
                if (group.isEmpty()) continue
                item(key = "h_${kind.name}") {
                    val done = Achievements.all.count { it.kind == kind && it.unlocked(stats) }
                    val total = Achievements.all.count { it.kind == kind }
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PxIcon(kind.icon, Tiny.Muted, 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(kind.title, style = MaterialTheme.typography.titleMedium, color = Tiny.Text, modifier = Modifier.weight(1f))
                        Text("$done/$total", style = MaterialTheme.typography.titleSmall, color = Tiny.Muted)
                    }
                }
                items(group.chunked(2), key = { row -> "r_" + row.first().title }) { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { AchievementTile(it, stats, Modifier.weight(1f).fillMaxHeight()) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
