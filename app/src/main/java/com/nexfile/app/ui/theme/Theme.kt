package com.nexfile.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object NexColors {
    val Bg = Color(0xFF080C17)
    val BgGlow = Color(0xFF13223D)
    val Surface = Color(0xFF111726)
    val Surface2 = Color(0xFF1A2236)
    val Surface3 = Color(0xFF243049)
    val Outline = Color(0xFF2B3652)
    val TextPrimary = Color(0xFFF1F5FF)
    val TextSecondary = Color(0xFF8E9BB8)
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

    val accentGradient: Brush = Brush.linearGradient(listOf(Mint, Indigo))
    val accentGradientSoft: Brush = Brush.linearGradient(listOf(Mint.copy(alpha = 0.22f), Indigo.copy(alpha = 0.22f)))
    val textGradient: Brush = Brush.linearGradient(listOf(Color(0xFF8FF7E5), Color(0xFF9AA6FF)))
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
