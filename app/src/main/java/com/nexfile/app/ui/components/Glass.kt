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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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

/** Shared liquid-glass looks: soft frost, bright top edge, deep shadow. */
object Glass {
    val fill: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.035f))
    )
    val border: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.06f))
    )
    val sheen: Brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0f))
    )

    fun fillFor(tint: Color): Brush = Brush.verticalGradient(
        listOf(tint.copy(alpha = 0.26f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.02f))
    )

    fun borderFor(tint: Color): Brush = Brush.verticalGradient(
        listOf(tint.copy(alpha = 0.65f), Color.White.copy(alpha = 0.10f))
    )
}

/** Animated ambient background: soft drifting colour blobs under frosted glass. */
@Composable
fun NexBackground(
    modifier: Modifier = Modifier,
    glowA: Color = Color(0xFF2DD4BF),
    glowB: Color = Color(0xFF6366F1),
    glowC: Color = Color(0xFFA855F7),
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "nexBg")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 26000, easing = LinearEasing)),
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
                        colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
            }
            blob(w * (0.12f + 0.14f * sin(a)), h * (0.08f + 0.06f * cos(a)), glowA, 0.22f, 0.85f)
            blob(w * (0.92f + 0.10f * cos(a * 0.8f + 1f)), h * (0.26f + 0.10f * sin(a * 0.7f)), glowB, 0.30f, 0.95f)
            blob(w * (0.48f + 0.22f * sin(a * 0.6f + 2f)), h * (0.86f + 0.06f * cos(a * 0.9f)), glowC, 0.20f, 1.05f)
            blob(w * (0.80f + 0.12f * sin(a * 1.3f + 4f)), h * (0.62f + 0.08f * cos(a * 1.1f)), glowA, 0.10f, 0.7f)
        }
        content()
    }
}

/** Frosted glass card with subtle press animation. */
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
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "glassPress"
    )
    val glassRipple = ripple(color = Color.White.copy(alpha = 0.22f))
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
            .clip(shape)
            .background(Color.White.copy(alpha = 0.02f))
            .background(if (tint != Color.Transparent) Glass.fillFor(tint) else Glass.fill)
            .border(1.dp, if (tint != Color.Transparent) Glass.borderFor(tint) else Glass.border, shape)
            .then(clickModifier)
            .padding(contentPadding),
        content = content
    )
}

/** Round frosted icon button. */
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
            .clip(CircleShape)
            .background(Glass.fill)
            .border(1.dp, Glass.border, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Small frosted pill with text (badges, labels). */
@Composable
fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = NexColors.Mint,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.38f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}
