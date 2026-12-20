package com.nexfile.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.ui.theme.NexColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Obsidian glass: graphite glass over true black, a deep sapphire under-glow,
 * a hairline ice rim on top and a soft diagonal gleam. Quiet, premium, AMOLED-first.
 */
object Glass {
    // Graphite under-glass tint (keeps text readable over bright media)
    val darkTint: Color = Color(0xFF03050A).copy(alpha = 0.58f)

    // Glass body: a faint lift at the top edge fading into pure black
    val fill: Brush = Brush.verticalGradient(
        0f to Color(0xFF9FB4FF).copy(alpha = 0.085f),
        0.22f to Color.White.copy(alpha = 0.040f),
        0.68f to Color.White.copy(alpha = 0.022f),
        1f to Color.White.copy(alpha = 0.012f)
    )

    // Hairline rim: cool silver line on top, almost invisible at the bottom
    val border: Brush = Brush.verticalGradient(
        0f to Color(0xFFDCE4FF).copy(alpha = 0.34f),
        0.16f to Color.White.copy(alpha = 0.12f),
        0.60f to Color.White.copy(alpha = 0.05f),
        1f to Color.White.copy(alpha = 0.035f)
    )

    // Moving diagonal shine
    val sheen: Brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0f))
    )

    // Inner refraction line
    val innerEdge: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
    )

    // Bottom inner bounce light
    val bottomEdge: Brush = Brush.verticalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.030f))
    )

    fun fillFor(tint: Color): Brush = Brush.verticalGradient(
        0f to tint.copy(alpha = 0.17f),
        0.30f to tint.copy(alpha = 0.065f),
        0.70f to Color.White.copy(alpha = 0.025f),
        1f to Color.White.copy(alpha = 0.012f)
    )

    fun borderFor(tint: Color): Brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.34f),
        0.20f to tint.copy(alpha = 0.40f),
        1f to tint.copy(alpha = 0.07f)
    )

    fun glow(tint: Color): Brush = Brush.radialGradient(
        listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.06f), Color.Transparent)
    )
}

/**
 * True AMOLED black canvas with two very slow, very deep sapphire glows and a vignette.
 * Most of the screen stays pure black, so the panels read as obsidian glass and the
 * display saves power on AMOLED panels.
 */
@Composable
fun NexBackground(
    modifier: Modifier = Modifier,
    glowA: Color = Color(0xFF142A78),
    glowB: Color = Color(0xFF2B3FA8),
    glowC: Color = Color(0xFF060D24),
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "nexBg")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 36000, easing = LinearEasing)),
        label = "nexBgT"
    )
    Box(modifier.fillMaxSize().background(NexColors.Bg)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val a = t * 2f * PI.toFloat()
            fun blob(cx: Float, cy: Float, color: Color, alpha: Float, radiusF: Float) {
                val radius = w * radiusF
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.32f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
            }
            // Deep sapphire glow behind the top area (where the header sits)
            blob(w * (0.12f + 0.08f * sin(a)), h * (0.06f + 0.03f * cos(a)), glowA, 0.42f, 0.80f)
            // Soft counter glow low on the right
            blob(w * (0.96f + 0.05f * cos(a * 0.8f + 1f)), h * (0.82f + 0.05f * sin(a * 0.7f)), glowB, 0.20f, 0.85f)
            // Deepest floor glow so the bottom bar floats on black
            blob(w * (0.48f + 0.10f * sin(a * 0.6f + 2f)), h * (0.98f), glowC, 0.50f, 1.05f)
            // Vignette keeps the centre pure black
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = w * 1.10f
                )
            )
        }
        content()
    }
}

/** Obsidian glass card: graphite under-tint, faint sapphire frost, hairline rim and soft shadow. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = Color.Transparent,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "glassPress"
    )
    val glassRipple = ripple(color = Color.White.copy(alpha = 0.16f))
    val clickModifier: Modifier = when {
        onClick != null && onLongClick != null -> Modifier.combinedClickable(
            interactionSource = interaction,
            indication = glassRipple,
            onClick = onClick,
            onLongClick = onLongClick
        )
        onClick != null -> Modifier.clickable(
            interactionSource = interaction,
            indication = glassRipple,
            onClick = onClick
        )
        else -> Modifier
    }
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 20.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(shape)
            .background(if (tint != Color.Transparent) Glass.darkTint.copy(alpha = 0.30f) else Glass.darkTint)
            .background(if (tint != Color.Transparent) Glass.fillFor(tint) else Glass.fill)
            .drawWithContent {
                drawContent()
                val corner = CornerRadius(26f, 26f)
                // Diagonal specular gleam across the upper-left part of the glass
                drawRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.075f),
                        0.24f to Color.White.copy(alpha = 0.020f),
                        0.46f to Color.Transparent,
                        1f to Color.Transparent,
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.85f, size.height * 0.95f)
                    )
                )
                // Top inner rim highlight
                drawRoundRect(
                    brush = Glass.innerEdge,
                    topLeft = Offset(1.5f, 1.5f),
                    size = Size(size.width - 3f, size.height - 3f),
                    cornerRadius = corner,
                    style = Stroke(width = 1.5f)
                )
                // Bottom inner bounce light
                drawRoundRect(
                    brush = Glass.bottomEdge,
                    topLeft = Offset(1.5f, 1.5f),
                    size = Size(size.width - 3f, size.height - 3f),
                    cornerRadius = corner,
                    style = Stroke(width = 1.5f)
                )
            }
            .border(1.dp, if (tint != Color.Transparent) Glass.borderFor(tint) else Glass.border, shape)
            .then(clickModifier)
            .padding(contentPadding),
        content = content
    )
}

/** Round obsidian glass button with a hairline rim and soft shadow. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = NexColors.TextPrimary,
    size: Dp = 42.dp,
    iconSize: Dp = 21.dp,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "glassIconPress"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.4f
            }
            .shadow(10.dp, CircleShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(Glass.darkTint)
            .background(Glass.fill)
            .drawWithContent {
                drawContent()
                drawCircle(
                    brush = Glass.innerEdge,
                    radius = this.size.minDimension / 2f - 1.5f,
                    style = Stroke(width = 1.5f)
                )
            }
            .border(1.dp, Glass.border, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(color = Color.White.copy(alpha = 0.16f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Small obsidian pill with text (badges, labels). */
@Composable
fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = NexColors.Mint,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(50)
    Row3(
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.34f))
            .background(tint.copy(alpha = 0.13f))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), tint.copy(alpha = 0.30f))), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(text, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Row3(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier, contentAlignment = Alignment.Center) { content() }
}
