package com.nexfile.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object NexColors {
    val Bg = Color(0xFF05070F)
    val BgGlow = Color(0xFF0E1B33)
    val BgGlow2 = Color(0xFF1B1440)
    val Surface = Color(0xFF0D1322)
    val Surface2 = Color(0xFF151D31)
    val Surface3 = Color(0xFF1F2A44)
    val Outline = Color(0xFF2B3652)
    val TextPrimary = Color(0xFFF3F6FF)
    val TextSecondary = Color(0xFF93A0BE)
    val Mint = Color(0xFF5EEAD4)
    val Indigo = Color(0xFF6366F1)
    val Violet = Color(0xFFA78BFA)
    val Pink = Color(0xFFF472B6)
    val Amber = Color(0xFFFBBF24)
    val Blue = Color(0xFF60A5FA)
    val Orange = Color(0xFFFB923C)
    val Green = Color(0xFF4ADE80)
    val Cyan = Color(0xFF22D3EE)
    val Red = Color(0xFFFB7185)
    val OnMint = Color(0xFF06231E)

    // Liquid glass palette
    val GlassWhite = Color(0xFFFFFFFF)
    val GlassTint = Color(0xFFBFD3FF)

    val accentGradient: Brush = Brush.linearGradient(listOf(Color(0xFF5EEAD4), Color(0xFF60A5FA), Color(0xFF818CF8)))
    val accentGradientSoft: Brush = Brush.linearGradient(listOf(Mint.copy(alpha = 0.22f), Indigo.copy(alpha = 0.22f)))
    val textGradient: Brush = Brush.linearGradient(listOf(Color(0xFFA7F3E9), Color(0xFF93C5FD), Color(0xFFC4B5FD)))
    val iridescent: Brush = Brush.linearGradient(listOf(Mint, Blue, Violet, Pink))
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
