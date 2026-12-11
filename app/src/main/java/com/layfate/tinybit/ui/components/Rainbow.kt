package com.layfate.tinybit.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.layfate.tinybit.engine.CardArt
import com.layfate.tinybit.engine.Rarity

/** The UR rainbow: the same hues as the UR card background. */
private val rainbowColors: List<Color> by lazy { CardArt.rainbowPalette().map { Color(it) } }

/** One full turn of the rainbow every [durationMs]; read the value only while drawing. */
@Composable
fun rememberRainbowTurn(durationMs: Int = 4800): State<Float> =
    rememberInfiniteTransition(label = "rainbow").animateFloat(
        0f, 1f, infiniteRepeatable(tween(durationMs, easing = LinearEasing)), label = "turn",
    )

/** Hard-edged rainbow wedges around the centre, turned by [turn] (0..1 is one revolution). */
fun rainbowSweep(turn: Float): Brush {
    val n = rainbowColors.size
    // Each wedge starts at k/n + turn; a wedge that crosses 1.0 is split so the stops stay ascending.
    val wedges = (0 until n).flatMap { k ->
        val start = (k.toFloat() / n + turn) % 1f
        val end = start + 1f / n
        if (end <= 1f) listOf(Triple(start, end, k)) else listOf(Triple(start, 1f, k), Triple(0f, end - 1f, k))
    }.sortedBy { it.first }
    val stops = wedges.flatMap { (a, b, k) -> listOf(a to rainbowColors[k], b to rainbowColors[k]) }
    return Brush.sweepGradient(*stops.toTypedArray())
}

/**
 * Fills the background with the circling rainbow. The animation is read in the draw phase only, so
 * it runs at the display's full refresh rate without recomposing anything.
 */
fun Modifier.rainbowBackground(): Modifier = composed {
    val turn = rememberRainbowTurn()
    drawBehind { drawRect(rainbowSweep(turn.value)) }
}

/** Paints the content (text, icons) with the circling rainbow, also draw-phase only. */
fun Modifier.rainbowContent(): Modifier = composed {
    val turn = rememberRainbowTurn()
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(rainbowSweep(turn.value), blendMode = BlendMode.SrcIn)
        }
}

/** Rainbow text for UR, unchanged for every other tier. */
fun Modifier.rarityContent(rarity: Rarity): Modifier = if (rarity == Rarity.UR) rainbowContent() else this
