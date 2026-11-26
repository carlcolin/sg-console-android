package com.carlcolin.sgconsole.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0B0F14)
val Panel = Color(0xFF111827)
val SurfaceVariant = Color(0xFF1A2230)
val Cyan = Color(0xFF22D3EE)
val Green = Color(0xFF34D399)
val Amber = Color(0xFFFBBF24)
val Red = Color(0xFFF87171)
val TextMain = Color(0xFFE5E7EB)
val TextMuted = Color(0xFF94A3B8)

private val Colors = darkColorScheme(
    primary = Cyan,
    onPrimary = Color(0xFF042F2E),
    secondary = Green,
    tertiary = Amber,
    background = Bg,
    onBackground = TextMain,
    surface = Panel,
    onSurface = TextMain,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextMuted,
    error = Red,
    outline = Color(0xFF273244)
)

@Composable
fun SgTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Typography(), content = content)
}
