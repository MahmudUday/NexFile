package com.nexfile.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Monochrome glass palette: pure black, true white and one iOS-style blue family.
 * Older token names (Mint, Violet, Pink, ...) are kept so every screen picks up the new
 * black/white/blue look without per-screen edits. Only Red stays for destructive actions.
 */
object NexColors {
    // Black base
    val Bg = Color(0xFF000000)
    val BgGlow = Color(0xFF050B16)
    val BgGlow2 = Color(0xFF0A1A30)
    val Surface = Color(0xFF080B10)
    val Surface2 = Color(0xFF0F141C)
    val Surface3 = Color(0xFF171E29)
    val Outline = Color(0xFF232C3A)
    val TextPrimary = Color(0xFFF7FAFF)
    val TextSecondary = Color(0xFF98A4B8)

    // One blue family, light to deep (token names from the old theme are aliases)
    val Mint = Color(0xFF4AA3FF)
    val Teal = Color(0xFF2F7BEA)
    val Sky = Color(0xFF8CC6FF)
    val Blue = Color(0xFF4AA3FF)
    val Indigo = Color(0xFF2A78F0)
    val Violet = Color(0xFF7DBBFF)
    val Lavender = Color(0xFFBBD9FF)
    val Pink = Color(0xFF9CCBFF)
    val Rose = Color(0xFF74B4FF)
    val Red = Color(0xFFFF5A5F)
    val Orange = Color(0xFFA9CCFF)
    val Amber = Color(0xFFD3E5FF)
    val Green = Color(0xFF6DB6FF)
    val Cyan = Color(0xFF8CCBFF)
    val OnMint = Color(0xFFFFFFFF)

    // Glass helpers
    val GlassWhite = Color(0xFFFFFFFF)
    val GlassTint = Color(0xFFD6E7FF)

    val accentGradient: Brush = Brush.linearGradient(
        listOf(Color(0xFF1E74F0), Color(0xFF3E97FF), Color(0xFF8CC6FF))
    )
    val accentGradientSoft: Brush = Brush.linearGradient(
        listOf(Mint.copy(alpha = 0.26f), Indigo.copy(alpha = 0.20f))
    )
    val textGradient: Brush = Brush.linearGradient(
        listOf(Color(0xFFFFFFFF), Color(0xFFC7DFFF), Color(0xFF86BFFF), Color(0xFFFFFFFF))
    )
    val iridescent: Brush = Brush.linearGradient(
        listOf(Color(0xFF2A7DF5), Color(0xFF5FA9FF), Color(0xFFB2D6FF), Color(0xFFEDF5FF))
    )
    val glassEdge: Brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.04f))
    )
}

private val MonoGlassColors = darkColorScheme(
    primary = NexColors.Mint,
    onPrimary = NexColors.OnMint,
    primaryContainer = Color(0xFF0B2C55),
    onPrimaryContainer = NexColors.Sky,
    secondary = NexColors.Sky,
    onSecondary = Color(0xFF06121F),
    tertiary = NexColors.Indigo,
    onTertiary = Color(0xFFF7FAFF),
    background = NexColors.Bg,
    onBackground = NexColors.TextPrimary,
    surface = NexColors.Surface,
    onSurface = NexColors.TextPrimary,
    surfaceVariant = NexColors.Surface2,
    onSurfaceVariant = NexColors.TextSecondary,
    outline = NexColors.Outline,
    error = NexColors.Red,
    onError = Color(0xFF2A0608)
)

@Composable
fun NexFileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonoGlassColors,
        typography = Typography(),
        content = content
    )
}
