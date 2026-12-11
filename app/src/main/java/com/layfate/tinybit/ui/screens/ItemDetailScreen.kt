package com.layfate.tinybit.ui.screens

import com.layfate.tinybit.ui.components.PixelTextDialog
import com.layfate.tinybit.data.ITEM_NAME_MAX
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.layfate.tinybit.ui.components.rarityContent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.data.ItemEntity
import com.layfate.tinybit.ui.GameViewModel
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.ShareCard
import com.layfate.tinybit.ui.components.ItemCard
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelConfirmDialog
import com.layfate.tinybit.ui.components.PixelPanel
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.components.rememberSprite
import com.layfate.tinybit.ui.theme.Tiny
import com.layfate.tinybit.ui.theme.color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun ItemDetailScreen(game: GameViewModel, id: String, onBack: () -> Unit) {
    val flow = remember(id) { game.item(id) }
    val item by flow.collectAsStateWithLifecycle(initialValue = null)
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(item) { if (item != null) loaded = true }
    // Sold or missing: leave once we know it is gone.
    LaunchedEffect(item, loaded) { if (loaded && item == null) onBack() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(PixelShapeSmall).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                PxIcon(R.drawable.ic_px_chevron_left, Tiny.Text, 28.dp)
            }
            Text("Item", style = MaterialTheme.typography.titleLarge, color = Tiny.Text, modifier = Modifier.weight(1f))
        }
        item?.let { Detail(game, it) }
    }
}

@Composable
private fun Detail(game: GameViewModel, item: ItemEntity) {
    val sprite = rememberSprite(item.spritePath)
    val context = LocalContext.current
    val feedback = LocalFeedback.current
    var confirmSell by rememberSaveable { mutableStateOf(false) }
    var rename by rememberSaveable { mutableStateOf(false) }
    val rarity = item.rarityEnum
    val photo: ImageBitmap? by produceState<ImageBitmap?>(null, item.photoPath) {
        value = item.photoPath?.let { p -> withContext(Dispatchers.IO) { BitmapFactory.decodeFile(p)?.asImageBitmap() } }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ItemCard(sprite, rarity, Modifier.fillMaxWidth(0.78f))
        Spacer(Modifier.height(16.dp))
        // Tap the name (or the pencil) to rename: the scanner only knows ~400 words.
        Row(
            Modifier.clip(PixelShapeSmall).clickable(onClickLabel = "Rename item") { feedback.tap(); rename = true }
                .semantics(mergeDescendants = true) { contentDescription = "Rename ${item.name}" }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                item.name, style = MaterialTheme.typography.headlineSmall, color = Tiny.Text,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            PxIcon(R.drawable.ic_px_edit, Tiny.Muted, 18.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${rarity.title} (${rarity.code})", style = MaterialTheme.typography.titleMedium, color = rarity.color,
            modifier = Modifier.rarityContent(rarity),
        )
        Spacer(Modifier.height(16.dp))
        PixelPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Size", "${item.size} × ${item.size}")
                    Stat("Category", item.categoryEnum.title)
                    Stat("Value", "%,d coins".format(item.value))
                    Stat("Found", DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.foundAt)))
                    if (item.source == "shop") Stat("From", "Shop")
                    if (item.source == "trade") Stat("From", "Trade")
                }
                photo?.let {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            it, "Original photo", Modifier.size(96.dp).clip(PixelShapeSmall).background(Tiny.BgDeep),
                            contentScale = ContentScale.Crop,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("Original", style = MaterialTheme.typography.labelSmall, color = Tiny.Muted)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton(
                if (item.favorite) "Favourited" else "Favourite", {
                    feedback.tap()
                    game.toggleFavorite(item.id)
                },
                Modifier.weight(1f),
                color = if (item.favorite) Tiny.Danger else Tiny.Surface2,
                contentColor = if (item.favorite) Tiny.Ink else Tiny.Text,
                shadow = if (item.favorite) Tiny.Ink else Tiny.LineDark,
                icon = R.drawable.ic_px_heart,
            )
            PixelButton(
                "Share", {
                    feedback.tap()
                    ShareCard.share(context, item)
                },
                Modifier.weight(1f), color = Tiny.Blue, shadow = Tiny.Ink, icon = R.drawable.ic_px_share,
            )
        }
        Spacer(Modifier.height(10.dp))
        if (item.lockedBy != null) {
            PixelButton(
                "On offer to a trader", {}, Modifier.fillMaxWidth(), icon = R.drawable.ic_px_lock, enabled = false,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "It comes back if the trader says no or you take the offer back.",
                style = MaterialTheme.typography.bodySmall, color = Tiny.Muted, textAlign = TextAlign.Center,
            )
        } else {
            PixelButton(
                "Sell for %,d coins".format(item.value), { confirmSell = true }, Modifier.fillMaxWidth(),
                color = Tiny.Gold, shadow = Tiny.GoldDark, icon = R.drawable.ic_px_coin,
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (rename) {
        PixelTextDialog(
            "Rename item", item.name, ITEM_NAME_MAX, placeholder = item.label.replaceFirstChar { it.uppercaseChar() },
            onSave = { feedback.tap(); game.rename(item.id, it); rename = false }, onDismiss = { rename = false },
        )
    }

    if (confirmSell) {
        PixelConfirmDialog(
            title = "Sell ${item.name}?",
            text = "You get %,d coins. The item leaves your inventory for good.".format(item.value),
            confirm = "Sell",
            onConfirm = {
                confirmSell = false
                feedback.buzz()
                game.sell(listOf(item.id))
            },
            onDismiss = { confirmSell = false },
        )
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted, modifier = Modifier.width(84.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = Tiny.Text)
    }
}
