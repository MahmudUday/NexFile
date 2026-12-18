package com.nexfile.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.nexfile.app.ui.components.ThumbCache
import com.nexfile.app.ui.components.decodeSampled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Full-screen image viewer with pinch zoom, pan and double-tap zoom. */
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
            val decoded = withContext(Dispatchers.IO) { decodeSampled(file, 2048) }
            if (decoded != null) ThumbCache.put(cacheKey, decoded)
            bitmap = decoded
            failed = decoded == null
            loading = false
        }
    }

    var scale by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 6f)
        scale = next
        offset = if (next <= 1f) Offset.Zero else Offset(offset.x + panChange.x, offset.y + panChange.y)
    }

    Box(
        Modifier.fillMaxSize().clipToBounds(),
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
                        detectTapGestures(onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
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
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
        }
    }
}
