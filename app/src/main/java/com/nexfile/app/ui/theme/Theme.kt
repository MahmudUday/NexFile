package com.nexfile.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Obsidian AMOLED palette: true black (#000000), graphite glass and one deep sapphire
 * accent with an ice-silver highlight. Champagne is kept only for warnings and red only
 * for destructive actions. Older token names (Mint, Violet, Pink, ...) are aliases inside
 * the sapphire family so every screen picks up the new look without per-screen edits.
 */
object NexColors {
    // True AMOLED black base (pixels stay off)
    val Bg = Color(0xFF000000)
    val BgGlow = Color(0xFF03060E)
    val BgGlow2 = Color(0xFF07102A)
    val Surface = Color(0xFF05070B)
    val Surface2 = Color(0xFF0A0D13)
    val Surface3 = Color(0xFF12161F)
    val Outline = Color(0xFF1A202C)
    val TextPrimary = Color(0xFFF3F6FB)
    val TextSecondary = Color(0xFF8A93A6)

    // Deep sapphire accent family, deep to ice
    val Mint = Color(0xFF6E8BFF)
    val Teal = Color(0xFF4A5FE0)
    val Sky = Color(0xFF9FB4FF)
    val Blue = Color(0xFF6E8BFF)
    val Indigo = Color(0xFF3648B8)
    val Violet = Color(0xFF8A9CFF)
    val Lavender = Color(0xFFC2CEFF)
    val Pink = Color(0xFFA3B3FF)
    val Rose = Color(0xFF7C93FF)
    val Red = Color(0xFFFF5C6E)
    val Orange = Color(0xFFD8B678)
    val Amber = Color(0xFFD8B678)
    val Green = Color(0xFF7F93FF)
    val Cyan = Color(0xFF9FB4FF)
    val OnMint = Color(0xFFFFFFFF)

    // Glass helpers
    val GlassWhite = Color(0xFFFFFFFF)
    val GlassTint = Color(0xFFC6D3FF)

    // Deep sapphire button gradient
    val accentGradient: Brush = Brush.linearGradient(
        listOf(Color(0xFF263A9E), Color(0xFF4A63E8), Color(0xFF8BA2FF))
    )
    val accentGradientSoft: Brush = Brush.linearGradient(
        listOf(Mint.copy(alpha = 0.20f), Indigo.copy(alpha = 0.14f))
    )
    // Ice-silver text shine
    val textGradient: Brush = Brush.linearGradient(
        listOf(Color(0xFFFFFFFF), Color(0xFFD7E0FF), Color(0xFF9FB4FF), Color(0xFFFFFFFF))
    )
    val iridescent: Brush = Brush.linearGradient(
        listOf(Color(0xFF3248C4), Color(0xFF6E8BFF), Color(0xFFD3DDFF))
    )
    val glassEdge: Brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.02f))
    )
}

private val ObsidianColors = darkColorScheme(
    primary = NexColors.Mint,
    onPrimary = NexColors.OnMint,
    primaryContainer = Color(0xFF101B47),
    onPrimaryContainer = NexColors.Sky,
    secondary = NexColors.Sky,
    onSecondary = Color(0xFF060B1C),
    tertiary = NexColors.Indigo,
    onTertiary = Color(0xFFF3F6FB),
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
        colorScheme = ObsidianColors,
        typography = Typography(),
        content = content
    )
}
