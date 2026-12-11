package com.layfate.tinybit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TinyColors = darkColorScheme(
    primary = Tiny.Lime,
    onPrimary = Tiny.Ink,
    secondary = Tiny.Gold,
    onSecondary = Tiny.Ink,
    tertiary = Tiny.Purple,
    background = Tiny.Bg,
    onBackground = Tiny.Text,
    surface = Tiny.Surface,
    onSurface = Tiny.Text,
    surfaceVariant = Tiny.Surface2,
    onSurfaceVariant = Tiny.Muted,
    outline = Tiny.Line,
    error = Tiny.Danger,
)

@Composable
fun TinybitTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TinyColors, typography = Typography, content = content)
}
