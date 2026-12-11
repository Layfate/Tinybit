package com.layfate.tinybit.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.data.ItemEntity
import com.layfate.tinybit.engine.Rarity
import com.layfate.tinybit.ui.GameViewModel
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.components.ItemCard
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelChip
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.components.rememberSprite
import com.layfate.tinybit.ui.theme.Tiny
import com.layfate.tinybit.ui.theme.color

enum class SortMode(val label: String) { NEWEST("Newest"), RARITY("Rarity"), VALUE("Value") }

fun List<ItemEntity>.sortedByMode(mode: SortMode): List<ItemEntity> = when (mode) {
    SortMode.NEWEST -> sortedByDescending { it.foundAt }
    SortMode.RARITY -> sortedWith(compareByDescending<ItemEntity> { it.rarityEnum.ordinal }.thenByDescending { it.value })
    SortMode.VALUE -> sortedByDescending { it.value }
}

@Composable
fun InventoryScreen(game: GameViewModel, onOpenItem: (String) -> Unit, onScan: () -> Unit) {
    val items by game.items.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<String?>(null) } // rarity name, "FAV" or null
    var sort by rememberSaveable { mutableStateOf(SortMode.NEWEST) }
    val feedback = LocalFeedback.current

    val all = items.orEmpty()
    val shown = all.filter {
        when (filter) {
            null -> true
            "FAV" -> it.favorite
            else -> it.rarity == filter
        }
    }.sortedByMode(sort)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Inventory", style = MaterialTheme.typography.headlineSmall, color = Tiny.Text)
                Text(
                    "${all.size} items · worth ${"%,d".format(all.sumOf { it.value.toLong() })} coins",
                    style = MaterialTheme.typography.bodySmall, color = Tiny.Muted,
                )
            }
            PixelChip(sort.label, true, {
                feedback.tap()
                sort = SortMode.entries[(sort.ordinal + 1) % SortMode.entries.size]
            }, color = Tiny.Blue, icon = R.drawable.ic_px_sort)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { PixelChip("All", filter == null, { filter = null; feedback.tap() }, color = Tiny.Blue) }
            item { PixelChip("", filter == "FAV", { filter = if (filter == "FAV") null else "FAV"; feedback.tap() }, color = Tiny.Danger, icon = R.drawable.ic_px_heart) }
            items(Rarity.entries) { r ->
                PixelChip(
                    r.code, filter == r.name, { filter = if (filter == r.name) null else r.name; feedback.tap() },
                    color = r.color, rainbow = r == Rarity.UR,
                )
            }
        }
        if (items != null && shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PxIcon(R.drawable.ic_px_briefcase, Tiny.Idle, 44.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (all.isEmpty()) "Your bag is empty" else "Nothing matches this filter",
                        style = MaterialTheme.typography.titleMedium, color = Tiny.Text,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (all.isEmpty()) "Scan things around you and keep the ones you like." else "Try another tier.",
                        style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted, textAlign = TextAlign.Center,
                    )
                    if (all.isEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        PixelButton("Scan", onScan, Modifier.fillMaxWidth(0.6f), icon = R.drawable.ic_px_camera)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.id }) { item ->
                    InventoryCell(item) { feedback.tap(); onOpenItem(item.id) }
                }
            }
        }
    }
}

@Composable
private fun InventoryCell(item: ItemEntity, onClick: () -> Unit) {
    val sprite = rememberSprite(item.spritePath)
    Box {
        ItemCard(
            sprite, item.rarityEnum, Modifier.fillMaxWidth().clickable(onClick = onClick), name = item.name,
            dimmed = item.lockedBy != null,
        )
        Row(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            // Locked: on offer to a marketplace trader.
            if (item.lockedBy != null) PxIcon(R.drawable.ic_px_lock, Tiny.Gold, 14.dp)
            if (item.favorite) PxIcon(R.drawable.ic_px_heart, Tiny.Danger, 14.dp)
        }
    }
}
