package com.layfate.tinybit.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.layfate.tinybit.R
import com.layfate.tinybit.engine.SeededRandom
import com.layfate.tinybit.ui.theme.Tiny
import kotlin.math.max
import kotlin.math.roundToInt

/** A rectangle with stepped "pixel" corners: each corner loses two [step]-sized stairs. */
class PixelCornerShape(private val step: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { step.toPx() }.roundToInt().toFloat()
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(s * 2, 0f)
            lineTo(w - s * 2, 0f); lineTo(w - s * 2, s); lineTo(w - s, s); lineTo(w - s, s * 2); lineTo(w, s * 2)
            lineTo(w, h - s * 2); lineTo(w - s, h - s * 2); lineTo(w - s, h - s); lineTo(w - s * 2, h - s); lineTo(w - s * 2, h)
            lineTo(s * 2, h); lineTo(s * 2, h - s); lineTo(s, h - s); lineTo(s, h - s * 2); lineTo(0f, h - s * 2)
            lineTo(0f, s * 2); lineTo(s, s * 2); lineTo(s, s); lineTo(s * 2, s); close()
        }
        return Outline.Generic(p)
    }
}

fun pixelShape(step: Dp = 3.dp): Shape = PixelCornerShape(step)

val PixelShapeSmall = pixelShape(2.dp)
val PixelShapeMedium = pixelShape(3.dp)

/** The charcoal app background with a faint pixel texture. */
fun Modifier.pixelTexture(): Modifier = this.drawBehind {
    drawRect(Tiny.Bg)
    val cell = max(2f, (3.dp.toPx()).roundToInt().toFloat())
    val tile = TextureTile.bitmap
    val tilePx = TextureTile.SIZE * cell
    var y = 0f
    while (y < size.height) {
        var x = 0f
        while (x < size.width) {
            drawImage(
                tile, dstOffset = IntOffset(x.toInt(), y.toInt()),
                dstSize = IntSize(tilePx.toInt(), tilePx.toInt()), filterQuality = FilterQuality.None,
            )
            x += tilePx
        }
        y += tilePx
    }
}

private object TextureTile {
    const val SIZE = 48
    val bitmap: ImageBitmap by lazy {
        val rng = SeededRandom(42)
        val px = IntArray(SIZE * SIZE) { 0 }
        repeat(150) {
            val i = rng.nextInt(SIZE * SIZE)
            px[i] = if (rng.nextFloat() < 0.7f) 0x0DFFFFFF else 0x14000000
        }
        android.graphics.Bitmap.createBitmap(px, SIZE, SIZE, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/** A bordered panel with pixel corners. */
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    color: Color = Tiny.Surface,
    border: Color = Tiny.Line,
    padding: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .clip(PixelShapeMedium)
            .background(border)
            .padding(2.dp)
            .clip(PixelShapeSmall)
            .background(color)
            .padding(padding),
        content = content,
    )
}

/** A chunky button that sinks into its drop shadow when pressed. */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Tiny.Lime,
    contentColor: Color = Tiny.Ink,
    shadow: Color = Tiny.LimeDark,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    height: Dp = 48.dp,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth = if (pressed || !enabled) 0.dp else 4.dp
    val face = if (enabled) color else Tiny.Surface2
    val ink = if (enabled) contentColor else Tiny.Muted
    Box(
        modifier
            .height(height + 4.dp)
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = 4.dp)
                .clip(PixelShapeSmall)
                .background(if (enabled) shadow else Tiny.LineDark),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = 4.dp - depth)
                .clip(PixelShapeSmall)
                .background(face)
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                PxIcon(icon, ink, 20.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun PxIcon(@DrawableRes res: Int, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Icon(painterResource(res), contentDescription = null, tint = tint, modifier = modifier.size(size))
}

@Composable
fun CoinBadge(coins: Long, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(PixelShapeSmall)
            .background(Tiny.Surface2)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PxIcon(R.drawable.ic_px_coin, Tiny.Gold, 18.dp)
        Spacer(Modifier.width(6.dp))
        Text("%,d".format(coins), color = Tiny.Gold, style = MaterialTheme.typography.titleMedium)
    }
}

/** A segmented pixel progress bar. */
@Composable
fun PixelBar(progress: Float, modifier: Modifier = Modifier, color: Color = Tiny.Lime, segments: Int = 20, height: Dp = 12.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = 2.dp.toPx()
        drawRect(Tiny.LineDark)
        val inner = size.width - gap * 2
        val segW = (inner - gap * (segments - 1)) / segments
        val filled = (progress.coerceIn(0f, 1f) * segments).roundToInt()
        for (i in 0 until segments) {
            val x = gap + i * (segW + gap)
            val c = if (i < filled) color else Tiny.Surface2
            drawRect(c, Offset(x, gap), Size(segW, size.height - gap * 2))
            if (i < filled) drawRect(Color.White.copy(alpha = 0.25f), Offset(x, gap), Size(segW, 2.dp.toPx()))
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = Tiny.Text, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** A selectable filter chip with pixel corners. */
@Composable
fun PixelChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    color: Color = Tiny.Lime,
    @DrawableRes icon: Int? = null,
    rainbow: Boolean = false,
) {
    Row(
        Modifier
            .clip(PixelShapeSmall)
            .then(
                if (selected && rainbow) Modifier.rainbowBackground()
                else Modifier.background(if (selected) color else Tiny.Surface2),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            PxIcon(icon, if (selected) Tiny.Ink else Tiny.Muted, 16.dp)
            if (text.isNotEmpty()) Spacer(Modifier.width(5.dp))
        }
        if (text.isNotEmpty()) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) Tiny.Ink else Tiny.Muted)
        }
    }
}

/** A confirm dialog in the pixel style. */
@Composable
fun PixelConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmColor: Color = Tiny.Gold,
    confirmShadow: Color = Tiny.GoldDark,
    /** Label of the cancel button; null shows the confirm button alone. */
    dismiss: String? = "Cancel",
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        PixelPanel(Modifier.fillMaxWidth(), color = Tiny.Surface, border = Tiny.Line, padding = 18.dp) {
            androidx.compose.foundation.layout.Column {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Tiny.Text)
                Spacer(Modifier.height(8.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (dismiss != null) {
                        PixelButton(
                            dismiss, onDismiss, Modifier.weight(1f),
                            color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark,
                        )
                    }
                    PixelButton(confirm, onConfirm, Modifier.weight(1f), color = confirmColor, shadow = confirmShadow)
                }
            }
        }
    }
}
