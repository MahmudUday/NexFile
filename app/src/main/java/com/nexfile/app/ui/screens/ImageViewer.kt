package com.nexfile.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nexfile.app.ui.components.GlassIconButton
import com.nexfile.app.ui.components.GlassPill
import com.nexfile.app.ui.components.ThumbCache
import com.nexfile.app.ui.components.decodeSampled
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** Full-screen image viewer: pinch zoom, pan, double-tap zoom at the tapped point, rotate and reset. */
@Composable
fun ImageViewer(file: File) {
    val key = file.absolutePath
    val cacheKey = "full:$key"
    var bitmap by remember(key) { mutableStateOf(ThumbCache.get(cacheKey)) }
    var loading by remember(key) { mutableStateOf(bitmap == null) }
    var failed by remember(key) { mutableStateOf(false) }

    LaunchedEffect(key) {
        if (bitmap == null) {
            loading = true
            val decoded = withContext(Dispatchers.IO) { decodeSampled(file, 2560) }
            if (decoded != null) ThumbCache.put(cacheKey, decoded)
            bitmap = decoded
            failed = decoded == null
            loading = false
        }
    }

    var scale by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    var quarterTurns by remember(key) { mutableIntStateOf(0) }
    var boxSize by remember(key) { mutableStateOf(IntSize.Zero) }

    val rotation by animateFloatAsState(
        targetValue = quarterTurns * 90f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "imgRotation"
    )

    fun clamp(o: Offset, s: Float): Offset {
        val maxX = (boxSize.width * (s - 1f)) / 2f
        val maxY = (boxSize.height * (s - 1f)) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 8f)
        scale = next
        offset = if (next <= 1f) Offset.Zero else clamp(Offset(offset.x + panChange.x, offset.y + panChange.y), next)
    }

    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { boxSize = it },
        contentAlignment = Alignment.Center
    ) {
        when {
            loading -> LoadingBox("Opening image…")
            failed || bitmap == null -> ViewerFallback("This image cannot be previewed in the app. It may be a format Android does not support.", file)
            else -> Box(
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .pointerInput(key) {
                        detectTapGestures(onDoubleTap = { tap ->
                            if (scale > 1.05f) {
                                reset()
                            } else {
                                val target = 2.5f
                                val center = Offset(boxSize.width / 2f, boxSize.height / 2f)
                                offset = clamp(Offset(-(tap.x - center.x) * (target - 1f), -(tap.y - center.y) * (target - 1f)), target)
                                scale = target
                            }
                        })
                    }
                    .transformable(state = transformState),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            rotationZ = rotation
                            translationX = offset.x
                            translationY = offset.y
                        }
                )

                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp, top = 10.dp, start = 10.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    GlassPill(text = String.format(Locale.US, "%.1f×", scale), tint = NexColors.Mint)
                    Spacer(Modifier.width(10.dp))
                    GlassIconButton(
                        icon = Icons.Rounded.Rotate90DegreesCw,
                        contentDescription = "Rotate image",
                        onClick = { quarterTurns = (quarterTurns + 1) % 4 },
                        size = 42.dp,
                        iconSize = 21.dp
                    )
                    if (scale > 1.01f || (quarterTurns % 4) != 0) {
                        Spacer(Modifier.width(10.dp))
                        GlassIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Reset zoom and rotation",
                            onClick = {
                                reset()
                                quarterTurns = 0
                            },
                            size = 42.dp,
                            iconSize = 21.dp
                        )
                    }
                }
            }
        }
    }
}
