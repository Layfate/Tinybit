package com.layfate.tinybit.ui.screens

import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextStyle
import com.layfate.tinybit.ui.components.rarityContent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.layfate.tinybit.R
import com.layfate.tinybit.audio.Sfx
import com.layfate.tinybit.data.PendingItem
import com.layfate.tinybit.engine.Rarity
import com.layfate.tinybit.engine.SeededRandom
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.ScanState
import com.layfate.tinybit.ui.ScanViewModel
import com.layfate.tinybit.ui.components.ItemCard
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelPanel
import com.layfate.tinybit.ui.components.PixelShapeMedium
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.theme.Pixelify
import com.layfate.tinybit.ui.theme.Tiny
import com.layfate.tinybit.ui.theme.color
import com.layfate.tinybit.ui.theme.lightColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun RevealScreen(scan: ScanViewModel, onDone: () -> Unit, onScanAgain: () -> Unit) {
    val state by scan.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (scan.state.value is ScanState.Idle) onDone() }
    BackHandler {
        scan.discardPending()
        onDone()
    }
    Box(Modifier.fillMaxSize().background(Tiny.BgDeep)) {
        when (val s = state) {
            ScanState.Idle -> Unit
            ScanState.Loading -> Processing(null)
            is ScanState.Processing -> Processing(s.photo)
            is ScanState.Ready -> Reveal(s, scan, onDone, onScanAgain)
            is ScanState.Failed -> Failed(s.message, onScanAgain) { scan.discardPending(); onDone() }
        }
    }
}

@Composable
private fun Processing(photo: Bitmap?) {
    val sweep by rememberInfiniteTransition(label = "scan").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "sweep",
    )
    val image = remember(photo) { photo?.asImageBitmap() }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.fillMaxWidth(0.8f).aspectRatio(1f).clip(PixelShapeMedium).background(Tiny.Surface)) {
            if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.85f)
            Canvas(Modifier.fillMaxSize()) {
                // Pixel grid fading in, plus a lime scan line.
                val cells = 24
                val c = size.width / cells
                for (i in 1 until cells) {
                    drawRect(Color.Black.copy(alpha = 0.18f), Offset(i * c, 0f), Size(1.dp.toPx(), size.height))
                    drawRect(Color.Black.copy(alpha = 0.18f), Offset(0f, i * c), Size(size.width, 1.dp.toPx()))
                }
                val y = sweep * size.height
                drawRect(Tiny.Lime.copy(alpha = 0.25f), Offset(0f, y - 24.dp.toPx()), Size(size.width, 24.dp.toPx()))
                drawRect(Tiny.Lime, Offset(0f, y), Size(size.width, 4.dp.toPx()))
            }
        }
        Spacer(Modifier.height(24.dp))
        val dots = ".".repeat(1 + (sweep * 3).toInt().coerceAtMost(2))
        Text("Pixelizing$dots", style = MaterialTheme.typography.headlineSmall, color = Tiny.Lime)
        Spacer(Modifier.height(6.dp))
        Text("Finding the subject, reading what it is, rolling rarity", style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted, textAlign = TextAlign.Center)
    }
}

private enum class Phase { BUILD, FLIP, BURST, DONE }

/** Ticks during the 1.3 s pixel build-up (about one every 80 ms). */
private const val BUILD_TICKS = 16

private class Particle(val angle: Float, val speed: Float, val size: Float, val color: Int, val delay: Float)

@Composable
private fun Reveal(s: ScanState.Ready, scan: ScanViewModel, onDone: () -> Unit, onScanAgain: () -> Unit) {
    val item = s.item
    val rarity = item.rarity
    val feedback = LocalFeedback.current
    var phase by remember(item.id) { mutableStateOf(Phase.BUILD) }
    var skip by remember(item.id) { mutableStateOf(false) }
    val build = remember(item.id) { Animatable(0f) }
    val flip = remember(item.id) { Animatable(0f) }
    val burst = remember(item.id) { Animatable(0f) }
    val sprite = remember(s.sprite) { s.sprite.asImageBitmap() }
    val photo = remember(s.photo) { s.photo.asImageBitmap() }

    // Sprite pixels in a shuffled order, for the "build up" from the photo.
    val order = remember(s.sprite) {
        val w = s.sprite.width
        val px = IntArray(w * w).also { s.sprite.getPixels(it, 0, w, 0, 0, w, w) }
        val idx = px.indices.filter { (px[it] ushr 24) != 0 }.toMutableList()
        val rng = SeededRandom(item.pHash)
        for (i in idx.size - 1 downTo 1) { val j = rng.nextInt(i + 1); val t = idx[i]; idx[i] = idx[j]; idx[j] = t }
        idx.toIntArray() to px
    }
    val particles = remember(item.id) {
        val rng = SeededRandom(item.pHash + 1)
        val palette = listOf(rarity.light, rarity.dark, 0xFFFFFFFF.toInt(), rarity.accent)
        List(if (rarity >= Rarity.SSR) 64 else 36) {
            Particle(
                rng.nextFloat() * 2f * PI.toFloat(), 0.35f + rng.nextFloat() * 0.65f, 0.6f + rng.nextFloat(),
                palette[rng.nextInt(palette.size)], rng.nextFloat() * 0.25f,
            )
        }
    }

    LaunchedEffect(item.id, skip) {
        if (skip) {
            build.snapTo(1f); flip.snapTo(1f); burst.snapTo(1f)
            if (phase != Phase.DONE) {
                feedback.reveal(rarity)
                phase = Phase.DONE
            }
            return@LaunchedEffect
        }
        // One tick per step of the pixel build-up, read from the animation itself so each tick
        // lands on the frame where that batch of pixels appears; the pitch climbs toward the flip.
        launch {
            snapshotFlow { (build.value * BUILD_TICKS).toInt() }
                .distinctUntilChanged()
                .collect { step -> if (step < BUILD_TICKS) feedback.sound(Sfx.Sound.TICK, pitch = 1f + step / BUILD_TICKS.toFloat()) }
        }
        build.animateTo(1f, tween(1300, easing = LinearEasing))
        delay(250)
        phase = Phase.FLIP
        feedback.sound(Sfx.Sound.FLIP)
        flip.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        phase = Phase.BURST
        feedback.reveal(rarity)
        feedback.buzz()
        burst.animateTo(1f, tween(if (rarity >= Rarity.SSR) 1500 else 900, easing = LinearEasing))
        phase = Phase.DONE
    }

    val rays by rememberInfiniteTransition(label = "rays").animateFloat(
        0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "spin",
    )

    Column(
        Modifier
            .fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, null, enabled = phase != Phase.DONE) { skip = true }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Tier banner.
        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
            if (phase >= Phase.BURST) {
                val pop = remember(item.id) { Animatable(0.4f) }
                LaunchedEffect(item.id) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
                Text(
                    rarity.title.uppercase() + "!",
                    style = TextStyle(
                        color = rarity.color,
                        fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = if (rarity.title.length > 12) 28.sp else 34.sp,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }.rarityContent(rarity),
                )
            } else {
                Text("Pixelizing…", style = MaterialTheme.typography.titleLarge, color = Tiny.Muted)
            }
        }

        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val stage = minOf(maxWidth, maxHeight * 0.8f)
            // Light rays and glow behind the card.
            if (phase >= Phase.BURST) {
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val glow = if (rarity == Rarity.UR) Color(0xFFB6F0FF) else rarity.lightColor
                    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.45f), Color.Transparent), center, size.minDimension * 0.6f), size.minDimension * 0.6f, center)
                    if (rarity >= Rarity.R) {
                        val count = if (rarity >= Rarity.SSR) 14 else 8
                        val r = size.maxDimension
                        for (i in 0 until count) {
                            val a0 = Math.toRadians((rays + i * 360f / count).toDouble())
                            val a1 = a0 + Math.toRadians(360.0 / count / 2.6)
                            val ray = Path().apply {
                                moveTo(center.x, center.y)
                                lineTo(center.x + (r * cos(a0)).toFloat(), center.y + (r * sin(a0)).toFloat())
                                lineTo(center.x + (r * cos(a1)).toFloat(), center.y + (r * sin(a1)).toFloat())
                                close()
                            }
                            val rc = if (rarity == Rarity.UR) Color.hsv((i * 360f / count + rays) % 360f, 0.5f, 1f) else glow
                            drawPath(ray, rc.copy(alpha = 0.12f))
                        }
                    }
                }
            }

            if (phase == Phase.BUILD) {
                Canvas(Modifier.width(stage).aspectRatio(1f)) {
                    val (idx, px) = order
                    val n = s.sprite.width
                    val cell = max(1, (size.width / n).toInt()).toFloat()
                    val ox = (size.width - cell * n) / 2
                    val side = minOf(photo.width, photo.height)
                    drawImage(
                        photo,
                        srcOffset = IntOffset((photo.width - side) / 2, (photo.height - side) / 2),
                        srcSize = IntSize(side, side),
                        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                        alpha = (1f - build.value * 0.85f).coerceIn(0f, 1f),
                    )
                    val shown = (build.value * idx.size).toInt()
                    for (k in 0 until shown) {
                        val i = idx[k]
                        drawRect(Color(px[i]), Offset(ox + (i % n) * cell, ox + (i / n) * cell), Size(cell, cell))
                    }
                }
            } else {
                // Card flip: back until half way, then the front.
                val angle = flip.value * 180f
                Box(
                    Modifier
                        .width(stage * 0.92f)
                        .graphicsLayer {
                            rotationY = if (angle <= 90f) angle else angle - 180f
                            cameraDistance = 14f * density
                            val bounce = if (phase >= Phase.BURST) 1f + 0.06f * sin(burst.value * PI.toFloat()) else 1f
                            scaleX = bounce; scaleY = bounce
                        },
                ) {
                    ItemCard(sprite, rarity, Modifier.fillMaxWidth(), name = item.name, showBack = angle <= 90f)
                }
            }

            // Burst: particles and a flash.
            if (phase == Phase.BURST) {
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val unit = 6.dp.toPx()
                    for (p in particles) {
                        val t = ((burst.value - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
                        if (t <= 0f || t >= 1f) continue
                        val d = p.speed * t * size.minDimension * 0.75f
                        val x = center.x + cos(p.angle) * d
                        val y = center.y + sin(p.angle) * d + t * t * 60.dp.toPx()
                        val sz = unit * p.size
                        drawRect(Color(p.color).copy(alpha = 1f - t), Offset(x - sz / 2, y - sz / 2), Size(sz, sz))
                    }
                    val flash = ((0.25f - burst.value) / 0.25f).coerceIn(0f, 1f) * if (rarity >= Rarity.SSR) 0.85f else 0.35f
                    if (flash > 0f) drawRect(Color.White.copy(alpha = flash))
                }
            }
        }

        AnimatedVisibility(phase == Phase.DONE, enter = fadeIn() + slideInVertically { it / 3 }) {
            Outcome(item, onKeep = { feedback.buzz(); scan.keep(onDone) }, onSell = { feedback.buzz(); scan.sell(onDone) }, onScanAgain = { scan.discardPending(); onScanAgain() }, onClose = {
                scan.discardPending()
                onDone()
            })
        }
        if (phase != Phase.DONE) {
            Text("Tap to skip", style = MaterialTheme.typography.bodySmall, color = Tiny.Idle, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
private fun Outcome(item: PendingItem, onKeep: () -> Unit, onSell: () -> Unit, onScanAgain: () -> Unit, onClose: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(item.name, style = MaterialTheme.typography.headlineSmall, color = Tiny.Text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            "${item.rarity.code} · ${item.size}×${item.size} · ${item.category.title}",
            style = MaterialTheme.typography.titleSmall, color = item.rarity.color,
            modifier = Modifier.rarityContent(item.rarity),
        )
        val tags = buildList {
            if (item.upgraded) add("Lucky bonus: tier up!")
            if (item.firstOfLabel && !item.duplicate) add("New discovery")
        }
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach {
                    Text(
                        it, style = MaterialTheme.typography.labelMedium, color = Tiny.Ink,
                        modifier = Modifier.clip(PixelShapeSmall).background(Tiny.Lime).padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (item.duplicate) {
            PixelPanel(Modifier.fillMaxWidth(), border = Tiny.Gold) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PxIcon(R.drawable.ic_px_reload, Tiny.Gold)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "You already found this today. Try something new, or come back tomorrow for a fresh roll.",
                        style = MaterialTheme.typography.bodyMedium, color = Tiny.Text,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            PixelButton("Scan something else", onScanAgain, Modifier.fillMaxWidth(), icon = R.drawable.ic_px_camera)
            Spacer(Modifier.height(8.dp))
            PixelButton("Close", onClose, Modifier.fillMaxWidth(), color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark)
        } else {
            PixelButton("Keep", onKeep, Modifier.fillMaxWidth(), icon = R.drawable.ic_px_briefcase)
            Spacer(Modifier.height(8.dp))
            PixelButton(
                "Sell for %,d coins".format(item.value), onSell, Modifier.fillMaxWidth(),
                color = Tiny.Gold, shadow = Tiny.GoldDark, icon = R.drawable.ic_px_coin,
            )
        }
    }
}

@Composable
private fun Failed(message: String, onRetry: () -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        PixelPanel(Modifier.fillMaxWidth(), border = Tiny.Danger, padding = 20.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PxIcon(R.drawable.ic_px_close, Tiny.Danger, 40.dp)
                Text("No loot this time", style = MaterialTheme.typography.titleLarge, color = Tiny.Text)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted, textAlign = TextAlign.Center)
                PixelButton("Try again", onRetry, Modifier.fillMaxWidth(), icon = R.drawable.ic_px_camera)
                PixelButton("Close", onClose, Modifier.fillMaxWidth(), color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark)
            }
        }
    }
}
