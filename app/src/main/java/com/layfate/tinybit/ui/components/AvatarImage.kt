package com.layfate.tinybit.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.layfate.tinybit.R
import com.layfate.tinybit.engine.Avatars
import com.layfate.tinybit.scan.Images
import kotlin.math.roundToInt

private object AvatarBitmaps {
    private val cache = HashMap<String, ImageBitmap>()

    @Synchronized
    fun get(a: Avatars.Avatar): ImageBitmap =
        cache.getOrPut(a.id) { Images.toBitmap(Avatars.render(a), Avatars.SIZE, Avatars.SIZE).asImageBitmap() }
}

/** The player's picture, drawn crisp at [size]; falls back to the plain user icon when none is set. */
@Composable
fun AvatarImage(id: String?, size: Dp, fallbackTint: Color, modifier: Modifier = Modifier) =
    AvatarImage(Avatars.byId(id), size, fallbackTint, modifier)

/** Any avatar, the player's or a marketplace trader's. */
@Composable
fun AvatarImage(avatar: Avatars.Avatar?, size: Dp, fallbackTint: Color, modifier: Modifier = Modifier) {
    if (avatar == null) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) { PxIcon(R.drawable.ic_px_user, fallbackTint, size * 0.62f) }
        return
    }
    val bitmap = AvatarBitmaps.get(avatar)
    Canvas(modifier.size(size)) {
        // Whole device pixels per avatar pixel, centred, so every pixel is the same width.
        val cell = maxOf(1, (minOf(this.size.width, this.size.height) / Avatars.SIZE).toInt())
        val span = cell * Avatars.SIZE
        val x = ((this.size.width - span) / 2).roundToInt()
        val y = (this.size.height - span).roundToInt()
        drawImage(
            bitmap, IntOffset.Zero, IntSize(Avatars.SIZE, Avatars.SIZE),
            IntOffset(x, y), IntSize(span, span), filterQuality = FilterQuality.None,
        )
    }
}
