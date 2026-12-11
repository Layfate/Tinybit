package com.layfate.tinybit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.layfate.tinybit.game.LevelTier
import com.layfate.tinybit.ui.theme.Pixelify
import com.layfate.tinybit.ui.theme.Tiny

val LevelTier.uiColor: Color get() = Color(color)
val LevelTier.uiDark: Color get() = Color(dark)

/** The rank's fill: its colour, or the circling rainbow for the top rank. */
fun Modifier.tierBackground(tier: LevelTier): Modifier = if (tier.rainbow) rainbowBackground() else background(tier.uiColor)

/** Text in the rank's colour (rainbow at the top rank). */
fun Modifier.tierContent(tier: LevelTier): Modifier = if (tier.rainbow) rainbowContent() else this

/** The level number on a block in the colour of its rank. */
@Composable
fun LevelBadge(level: Int, tier: LevelTier, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier.size(size).clip(PixelShapeSmall).background(tier.uiDark).padding(3.dp)
            .clip(PixelShapeSmall).tierBackground(tier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$level", fontFamily = Pixelify, fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.48f).sp, color = Tiny.Ink,
        )
    }
}
