package com.nexfile.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object NexColors {
    // Deep ocean-night base that makes frosted glass pop
    val Bg = Color(0xFF04060E)
    val BgGlow = Color(0xFF0C1930)
    val BgGlow2 = Color(0xFF1A1240)
    val Surface = Color(0xFF0B1120)
    val Surface2 = Color(0xFF141C30)
    val Surface3 = Color(0xFF1E2A45)
    val Outline = Color(0xFF2C3855)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFF9AA7C7)

    // Liquid glass accent family: aqua -> sky -> indigo -> violet -> rose -> amber
    val Mint = Color(0xFF5EEAD4)
    val Teal = Color(0xFF2DD4BF)
    val Sky = Color(0xFF7DD3FC)
    val Blue = Color(0xFF60A5FA)
    val Indigo = Color(0xFF818CF8)
    val Violet = Color(0xFFA78BFA)
    val Lavender = Color(0xFFC4B5FD)
    val Pink = Color(0xFFF472B6)
    val Rose = Color(0xFFFB7185)
    val Red = Color(0xFFFB7185)
    val Orange = Color(0xFFFB923C)
    val Amber = Color(0xFFFBBF24)
    val Green = Color(0xFF4ADE80)
    val Cyan = Color(0xFF22D3EE)
    val OnMint = Color(0xFF06231E)

    // Liquid glass palette
    val GlassWhite = Color(0xFFFFFFFF)
    val GlassTint = Color(0xFFBFD3FF)

    val accentGradient: Brush = Brush.linearGradient(listOf(Color(0xFF5EEAD4), Color(0xFF60A5FA), Color(0xFF818CF8)))
    val accentGradientSoft: Brush = Brush.linearGradient(listOf(Mint.copy(alpha = 0.24f), Indigo.copy(alpha = 0.24f)))
    val textGradient: Brush = Brush.linearGradient(listOf(Color(0xFFA7F3E9), Color(0xFF93C5FD), Color(0xFFC4B5FD)))
    val iridescent: Brush = Brush.linearGradient(listOf(Mint, Sky, Indigo, Violet, Pink))
    val glassEdge: Brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.04f))
    )
}

private val ObsidianColors = darkColorScheme(
    primary = NexColors.Mint,
    onPrimary = NexColors.OnMint,
    primaryContainer = Color(0xFF0E3B36),
    onPrimaryContainer = NexColors.Mint,
    secondary = NexColors.Violet,
    onSecondary = Color(0xFF1B1236),
    tertiary = NexColors.Pink,
    background = NexColors.Bg,
    onBackground = NexColors.TextPrimary,
    surface = NexColors.Surface,
    onSurface = NexColors.TextPrimary,
    surfaceVariant = NexColors.Surface2,
    onSurfaceVariant = NexColors.TextSecondary,
    outline = NexColors.Outline,
    error = NexColors.Red,
    onError = Color(0xFF2A0710)
)

@Composable
fun NexFileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ObsidianColors,
        typography = Typography(),
        content = content
    )
}
