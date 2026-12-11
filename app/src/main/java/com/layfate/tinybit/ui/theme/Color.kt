package com.layfate.tinybit.ui.theme

import androidx.compose.ui.graphics.Color
import com.layfate.tinybit.engine.Rarity

object Tiny {
    val Bg = Color(0xFF14161A)
    val BgDeep = Color(0xFF0E1014)
    val Surface = Color(0xFF1C1F25)
    val Surface2 = Color(0xFF252932)
    val Line = Color(0xFF323845)
    val LineDark = Color(0xFF0A0B0E)
    val Text = Color(0xFFE8EAED)
    val Muted = Color(0xFF9AA0AA)
    val Idle = Color(0xFF6B7280)

    val Lime = Color(0xFFB5E853)
    val LimeDark = Color(0xFF5E8A1E)
    val Blue = Color(0xFF5B9BFF)
    val Gold = Color(0xFFF5B82E)
    val GoldDark = Color(0xFF8A4B0F)
    val Purple = Color(0xFFB57BFF)
    val Danger = Color(0xFFF0506E)
    val Ink = Color(0xFF1B1B2A)
}

val Rarity.color: Color get() = Color(accent)
val Rarity.lightColor: Color get() = Color(light)
val Rarity.darkColor: Color get() = Color(dark)
