package com.nexfile.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.delay

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    action: @Composable () -> Unit = {}
) {
    val transition = rememberInfiniteTransition(label = "headerShine")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "headerShift"
    )
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(320)) + slideInVertically(tween(380)) { -it / 4 }
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = TextStyle(
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFA7F3E9), Color(0xFF93C5FD), Color(0xFFC4B5FD), Color(0xFFA7F3E9)),
                            start = Offset((shift - 0.3f) * 620f, 0f),
                            end = Offset((shift + 0.7f) * 620f, 150f)
                        ),
                        letterSpacing = 0.2.sp
                    )
                )
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            action()
        }
    }
}

@Composable
fun LoadingBox(label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(58.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, Glass.border, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = NexColors.Mint, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(label, color = NexColors.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
fun TransientNotice(
    message: String?,
    onExpire: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (message == null) return
    val currentOnExpire by rememberUpdatedState(onExpire)
    LaunchedEffect(message) {
        delay(2600)
        currentOnExpire()
    }
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .padding(horizontal = 24.dp)
            .clip(shape)
            .border(1.dp, Glass.borderFor(NexColors.Mint), shape)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(
            message,
            color = NexColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
