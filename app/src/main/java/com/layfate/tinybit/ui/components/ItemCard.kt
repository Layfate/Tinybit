package com.layfate.tinybit.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.layfate.tinybit.engine.CardArt
import com.layfate.tinybit.engine.Rarity
import com.layfate.tinybit.scan.Images
import com.layfate.tinybit.ui.theme.Pixelify
import com.layfate.tinybit.ui.theme.Tiny
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Low-resolution card layers, rendered once per tier (UR: one per hue frame). */
object CardBitmaps {
    private val backgrounds = HashMap<Rarity, ImageBitmap>()
    private val frames = HashMap<Rarity, ImageBitmap>()
    private val sparkles = HashMap<Rarity, List<CardArt.Sparkle>>()
    private val urFrames by lazy {
        List(CardArt.UR_FRAMES) { i -> image(CardArt.background(Rarity.UR, i * 360f / CardArt.UR_FRAMES)) }
    }
    val back: ImageBitmap by lazy { image(CardArt.back()) }

    /** Renders every tier's layers now (call off the main thread). */
    fun warm() {
        for (r in Rarity.entries) {
            background(r)
            frame(r)
            sparkles(r)
        }
        back
    }

    /** [t] is the 0..1 animation phase (only UR uses it here). */
    @Synchronized
    fun background(r: Rarity, t: Float = 0f): ImageBitmap =
        if (r == Rarity.UR) urFrames[(t * CardArt.UR_FRAMES).toInt().coerceIn(0, CardArt.UR_FRAMES - 1)]
        else backgrounds.getOrPut(r) { image(CardArt.background(r)) }

    @Synchronized
    fun frame(r: Rarity): ImageBitmap = frames.getOrPut(r) { image(CardArt.frame(r)) }

    @Synchronized
    fun sparkles(r: Rarity): List<CardArt.Sparkle> = sparkles.getOrPut(r) { CardArt.sparkles(r) }

    private fun image(px: IntArray) = Images.toBitmap(px, CardArt.W, CardArt.H).asImageBitmap()
}

object SpriteCache {
    private val cache = LruCache<String, ImageBitmap>(256)

    fun peek(path: String): ImageBitmap? = cache.get(path)

    fun load(path: String): ImageBitmap? =
        cache.get(path) ?: BitmapFactory.decodeFile(path)?.asImageBitmap()?.also { cache.put(path, it) }
}

@Composable
fun rememberSprite(path: String?): ImageBitmap? =
    produceState(path?.let { SpriteCache.peek(it) }, path) {
        if (path != null && value == null) value = withContext(Dispatchers.IO) { SpriteCache.load(path) }
    }.value

/**
 * Size of one card pixel. The card fills its slot exactly, so every card in a grid is the same size
 * (an integer cell made neighbouring columns differ when one was a pixel narrower).
 */
fun cardCell(maxWidth: Int, maxHeight: Int): Float =
    max(1f, minOf(maxWidth.toFloat() / CardArt.W, maxHeight.toFloat() / CardArt.H))

/**
 * The item card: background → glow → item sprite → sparkles → frame → name. Same size for 32 and
 * 64 sprites; SSR and up twinkle, UR shifts hue and its sparkles drift.
 */
@Composable
fun ItemCard(
    sprite: ImageBitmap?,
    rarity: Rarity,
    modifier: Modifier = Modifier,
    name: String? = null,
    selected: Boolean = false,
    dimmed: Boolean = false,
    showBack: Boolean = false,
    animate: Boolean = true,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
        val cell = cardCell(constraints.maxWidth, maxH)
        val density = LocalDensity.current
        val phase: State<Float>? = if (animate && rarity.animated && !showBack) {
            rememberInfiniteTransition(label = "card").animateFloat(
                0f, 1f, infiniteRepeatable(tween(4800, easing = LinearEasing)), label = "phase",
            )
        } else {
            null
        }
        with(density) {
            Box(Modifier.size(px(CardArt.W, cell).toDp(), px(CardArt.H, cell).toDp())) {
                Canvas(Modifier.matchParentSize()) {
                    if (showBack) {
                        drawCells(CardBitmaps.back, cell)
                        return@Canvas
                    }
                    val t = phase?.value ?: 0f
                    drawCells(CardBitmaps.background(rarity, t), cell)
                    if (sprite != null) {
                        // 32×32 and 64×64 sprites fill the same square; a 64 just has finer pixels.
                        val x0 = px(CardArt.SPRITE_X, cell)
                        val y0 = px(CardArt.SPRITE_Y, cell)
                        val span = px(CardArt.SPRITE_X + CardArt.SPRITE_SPAN, cell) - x0
                        drawImage(
                            sprite,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(sprite.width, sprite.height),
                            dstOffset = IntOffset(x0, y0),
                            dstSize = IntSize(span, span),
                            filterQuality = FilterQuality.None,
                        )
                    }
                    drawSparkles(rarity, t, cell)
                    drawCells(CardBitmaps.frame(rarity), cell)
                    if (selected) drawSelection(cell)
                    if (dimmed) drawRect(Color.Black.copy(alpha = 0.55f))
                }
                if (name != null && !showBack) {
                    val plateTop = px(CardArt.PLATE_TOP + 1, cell)
                    val plateH = px(CardArt.H - 2, cell) - plateTop
                    Box(
                        Modifier
                            .offset(y = plateTop.toDp())
                            .fillMaxWidth()
                            .height(plateH.toDp())
                            .padding(horizontal = (3 * cell).toDp()),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Long names shrink to fit the plate before they get cut off.
                        BasicText(
                            name,
                            style = TextStyle(
                                fontFamily = Pixelify, fontWeight = FontWeight.Medium,
                                color = if (dimmed) Tiny.Muted else Tiny.Text, textAlign = TextAlign.Center,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = (cell * 3.2f).toSp(),
                                maxFontSize = (cell * 5f).toSp(),
                                stepSize = (cell * 0.2f).coerceAtLeast(1f).toSp(),
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** Device pixel where card pixel [n] starts. */
private fun px(n: Int, cell: Float): Int = (n * cell).roundToInt()

private fun DrawScope.drawCells(image: ImageBitmap, cell: Float) {
    drawImage(
        image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(px(image.width, cell), px(image.height, cell)),
        filterQuality = FilterQuality.None,
    )
}

private fun DrawScope.drawSparkles(rarity: Rarity, t: Float, cell: Float) {
    val c = cell
    val span = CardArt.PLATE_TOP - 8
    for (s in CardBitmaps.sparkles(rarity)) {
        val alpha = when {
            rarity == Rarity.UR -> 0.55f + 0.45f * sin(2 * PI * (t * 4 + s.phase)).toFloat()
            rarity.animated -> max(0f, sin(2 * PI * (t * 3 + s.phase)).toFloat())
            else -> 0.45f
        }
        if (alpha <= 0.02f) continue
        var y = s.y
        if (rarity == Rarity.UR) {
            val drift = floor(t * span * 2).toInt()
            y = 4 + Math.floorMod(s.y - 4 - drift, span)
        }
        val color = Color.White.copy(alpha = alpha)
        drawRect(color, Offset(s.x * c, y * c), Size(c, c))
        if (s.big) {
            val arm = Color.White.copy(alpha = alpha * 0.5f)
            for ((dx, dy) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
                drawRect(arm, Offset((s.x + dx) * c, (y + dy) * c), Size(c, c))
            }
        }
    }
}

private fun DrawScope.drawSelection(cell: Float) {
    val c = cell
    val w = CardArt.W * c
    val h = CardArt.H * c
    val lime = Tiny.Lime
    drawRect(lime, Offset(0f, c), Size(w, 2 * c))
    drawRect(lime, Offset(0f, h - 3 * c), Size(w, 2 * c))
    drawRect(lime, Offset(0f, c), Size(2 * c, h - 2 * c))
    drawRect(lime, Offset(w - 2 * c, c), Size(2 * c, h - 2 * c))
    // A pixel check mark in the top-right corner.
    val ox = CardArt.W - 12
    val oy = 3
    drawRect(Tiny.Ink, Offset(ox * c, oy * c), Size(9 * c, 9 * c))
    drawRect(lime, Offset((ox + 1) * c, (oy + 1) * c), Size(7 * c, 7 * c))
    for ((x, y) in listOf(2 to 4, 3 to 5, 4 to 4, 5 to 3, 6 to 2)) {
        drawRect(Tiny.Ink, Offset((ox + x) * c, (oy + y) * c), Size(c, c))
    }
}
