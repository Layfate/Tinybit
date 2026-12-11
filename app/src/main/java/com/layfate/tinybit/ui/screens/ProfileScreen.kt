package com.layfate.tinybit.ui.screens

import com.layfate.tinybit.ui.components.AvatarImage
import com.layfate.tinybit.engine.Avatars
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelTextDialog
import com.layfate.tinybit.data.PlayerState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import com.layfate.tinybit.ui.components.rainbowBackground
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.engine.Rarity
import com.layfate.tinybit.game.Achievements
import com.layfate.tinybit.game.CollectionSets
import com.layfate.tinybit.game.LevelTier
import com.layfate.tinybit.game.Levels
import com.layfate.tinybit.game.OwnedItem
import com.layfate.tinybit.ui.GameViewModel
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.components.PixelBar
import com.layfate.tinybit.ui.components.PixelConfirmDialog
import com.layfate.tinybit.ui.components.PixelPanel
import com.layfate.tinybit.ui.components.PixelShapeMedium
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.components.SectionTitle
import com.layfate.tinybit.ui.theme.Pixelify
import com.layfate.tinybit.ui.theme.Tiny
import com.layfate.tinybit.ui.components.tierBackground
import com.layfate.tinybit.ui.components.tierContent
import com.layfate.tinybit.ui.components.uiColor
import com.layfate.tinybit.ui.components.uiDark
import com.layfate.tinybit.ui.theme.color

@Composable
fun ProfileScreen(game: GameViewModel, onOpenAchievements: () -> Unit) {
    val player by game.player.collectAsStateWithLifecycle()
    val items by game.items.collectAsStateWithLifecycle()
    val feedback = LocalFeedback.current
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var editName by rememberSaveable { mutableStateOf(false) }
    var pickAvatar by rememberSaveable { mutableStateOf(false) }
    val owned = items.orEmpty().map { OwnedItem(it.categoryEnum, it.rarityEnum) }
    val stats = player.stats
    val level = player.level
    val tier = Levels.tier(level.level)
    val next = Levels.nextTier(level.level)

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineSmall, color = Tiny.Text)
        PixelPanel(Modifier.fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(64.dp).clip(PixelShapeMedium).tierBackground(tier)
                            .clickable(onClickLabel = "Change picture") { feedback.tap(); pickAvatar = true }
                            .semantics { contentDescription = "Change picture" },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        AvatarImage(player.avatar, 56.dp, Tiny.Ink)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            player.name.ifEmpty { "Set your name" },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (player.name.isEmpty()) Tiny.Muted else Tiny.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${tier.title} · Level ${level.level}", style = MaterialTheme.typography.bodyMedium, color = tier.uiColor,
                            modifier = Modifier.tierContent(tier),
                        )
                    }
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(PixelShapeSmall)
                            .background(Tiny.Surface2)
                            .clickable(onClickLabel = "Edit name") { feedback.tap(); editName = true }
                            .semantics { contentDescription = "Edit name" },
                        contentAlignment = Alignment.Center,
                    ) { PxIcon(R.drawable.ic_px_edit, Tiny.Text, 20.dp) }
                }
                Spacer(Modifier.height(12.dp))
                PixelBar(level.progress, color = tier.uiColor)
                Spacer(Modifier.height(4.dp))
                Text("${level.into} / ${level.needed} XP to level ${level.level + 1}", style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
                Spacer(Modifier.height(10.dp))
                RankLadder(level.level)
                if (next != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Next rank: ${next.title} at level ${next.from}",
                        style = MaterialTheme.typography.labelSmall, color = Tiny.Muted,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Found", "%,d".format(player.totalFound), Modifier.weight(1f))
            StatTile("Owned", "%,d".format(owned.size), Modifier.weight(1f))
            StatTile("Sold", "%,d".format(player.totalSold), Modifier.weight(1f))
        }
        StatTile("Coins earned", "%,d".format(player.coinsEarned), Modifier.fillMaxWidth(), Tiny.Gold)

        SectionTitle("Found by rarity")
        PixelPanel(Modifier.fillMaxWidth(), padding = 10.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Rarity.entries.forEach { r ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(width = 38.dp, height = 26.dp).clip(PixelShapeSmall)
                                .then(if (r == Rarity.UR) Modifier.rainbowBackground() else Modifier.background(r.color)),
                            contentAlignment = Alignment.Center,
                        ) { Text(r.code, fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Tiny.Ink) }
                        Spacer(Modifier.height(4.dp))
                        Text("${player.found[r] ?: 0}", style = MaterialTheme.typography.titleSmall, color = Tiny.Text)
                    }
                }
            }
        }

        SectionTitle("Collection sets")
        CollectionSets.all.forEach { set ->
            val have = set.count(owned).coerceAtMost(set.target)
            val done = have >= set.target
            PixelPanel(Modifier.fillMaxWidth(), padding = 12.dp, border = if (done) Tiny.Lime else Tiny.Line) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(set.title, style = MaterialTheme.typography.titleMedium, color = if (done) Tiny.Lime else Tiny.Text, modifier = Modifier.weight(1f))
                        Text("$have/${set.target}", style = MaterialTheme.typography.titleSmall, color = Tiny.Muted)
                    }
                    Text(set.description, style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
                    Spacer(Modifier.height(8.dp))
                    PixelBar(have.toFloat() / set.target, color = if (done) Tiny.Lime else Tiny.Blue, segments = set.target.coerceAtLeast(5), height = 10.dp)
                }
            }
        }

        SectionTitle("Achievements") {
            Row(
                Modifier.clip(PixelShapeSmall).clickable(onClickLabel = "See all achievements") { feedback.tap(); onOpenAchievements() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${Achievements.all.count { it.unlocked(stats) }}/${Achievements.all.size}",
                    style = MaterialTheme.typography.titleSmall, color = Tiny.Muted,
                )
                Spacer(Modifier.width(10.dp))
                Text("See more ›", style = MaterialTheme.typography.titleSmall, color = Tiny.Gold)
            }
        }
        // A preview: the four closest to unlocking (or the last four once everything is done).
        val preview = Achievements.nextUp(stats, 4).ifEmpty { Achievements.all.takeLast(4) }
        preview.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { AchievementTile(it, stats, Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        PixelButton(
            "See all ${Achievements.all.size} achievements", { feedback.tap(); onOpenAchievements() }, Modifier.fillMaxWidth(),
            color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark, icon = R.drawable.ic_px_trophy,
        )

        SectionTitle("Settings")
        PixelPanel(Modifier.fillMaxWidth(), padding = 4.dp) {
            Column {
                ToggleRow(if (player.sound) R.drawable.ic_px_volume_3 else R.drawable.ic_px_volume_x, "Sound", player.sound) {
                    game.setSound(it)
                    if (it) feedback.tap()
                }
                ToggleRow(R.drawable.ic_px_zap, "Haptics", player.haptics) {
                    game.setHaptics(it)
                    feedback.tap()
                }
                Row(
                    Modifier.fillMaxWidth().clip(PixelShapeSmall).clickable { confirmReset = true }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PxIcon(R.drawable.ic_px_trash, Tiny.Danger)
                    Spacer(Modifier.width(12.dp))
                    Text("Reset progress", style = MaterialTheme.typography.bodyLarge, color = Tiny.Danger)
                }
            }
        }
        Text(
            "Icons: pixelarticons (MIT) via Icones · Fonts: Pixelify Sans and Inter (SIL OFL)\nEverything runs on your phone. No account, no uploads.",
            style = MaterialTheme.typography.labelSmall, color = Tiny.Idle, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
    }

    if (editName) {
        PixelTextDialog(
            "Your name", player.name, PlayerState.NAME_MAX, placeholder = "Collector",
            onSave = { feedback.tap(); game.setName(it); editName = false }, onDismiss = { editName = false },
        )
    }

    if (pickAvatar) {
        AvatarDialog(player.avatar, tier, onPick = { feedback.tap(); game.setAvatar(it); pickAvatar = false }, onDismiss = { pickAvatar = false })
    }

    if (confirmReset) {
        PixelConfirmDialog(
            title = "Reset everything?",
            text = "This deletes every item, your coins, XP, quests and stats. It cannot be undone.",
            confirm = "Reset",
            onConfirm = {
                confirmReset = false
                feedback.buzz()
                game.resetAll()
            },
            onDismiss = { confirmReset = false },
            confirmColor = Tiny.Danger,
            confirmShadow = Color(0xFF7A1230),
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier, color: Color = Tiny.Text) {
    PixelPanel(modifier, padding = 12.dp) {
        Column {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = color)
            Text(label, style = MaterialTheme.typography.bodySmall, color = Tiny.Muted)
        }
    }
}

@Composable
private fun ToggleRow(icon: Int, label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(PixelShapeSmall).clickable { onChange(!on) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PxIcon(icon, if (on) Tiny.Lime else Tiny.Idle)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Tiny.Text, modifier = Modifier.weight(1f))
        PixelSwitch(on)
    }
}

/** A two-cell pixel switch. */
@Composable
private fun PixelSwitch(on: Boolean) {
    Box(
        Modifier.size(width = 46.dp, height = 26.dp).clip(PixelShapeSmall).background(if (on) Tiny.LimeDark else Tiny.LineDark).padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.dp).clip(PixelShapeSmall).background(if (on) Tiny.Lime else Tiny.Idle))
    }
}

/** Grid of pixel-art profile pictures, male and female. */
@Composable
private fun AvatarDialog(current: String, tier: LevelTier, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        PixelPanel(Modifier.fillMaxWidth(), color = Tiny.Surface, border = Tiny.Line, padding = 18.dp) {
            Column {
                Text("Profile picture", style = MaterialTheme.typography.titleLarge, color = Tiny.Text)
                for ((title, female) in listOf("Male" to false, "Female" to true)) {
                    Spacer(Modifier.height(12.dp))
                    Text(title, style = MaterialTheme.typography.titleSmall, color = Tiny.Muted)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Avatars.all.filter { it.female == female }.forEach { a ->
                            val selected = a.id == current
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(PixelShapeSmall)
                                    .background(if (selected) Tiny.Lime else Tiny.Line)
                                    .padding(3.dp).clip(PixelShapeSmall).tierBackground(tier)
                                    .clickable { onPick(a.id) }
                                    .semantics { contentDescription = "${if (female) "Female" else "Male"}, ${a.label}" },
                                contentAlignment = Alignment.BottomCenter,
                            ) { AvatarImage(a.id, 56.dp, Tiny.Ink) }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                PixelButton(
                    "Close", onDismiss, Modifier.fillMaxWidth(),
                    color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark,
                )
            }
        }
    }
}

/** Every rank as a coloured step; ranks reached are filled, the current one is outlined. */
@Composable
private fun RankLadder(level: Int) {
    val current = Levels.tier(level)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (t in Levels.tiers) {
            val reached = level >= t.from
            Box(
                Modifier.weight(1f).height(14.dp).clip(PixelShapeSmall)
                    .background(if (t == current) Tiny.Text else Tiny.LineDark)
                    .padding(2.dp).clip(PixelShapeSmall)
                    .then(if (reached) Modifier.tierBackground(t) else Modifier.background(t.uiDark.copy(alpha = 0.45f)))
                    .semantics { contentDescription = "${t.title}, level ${t.from}" + if (reached) ", reached" else "" },
            )
        }
    }
}
