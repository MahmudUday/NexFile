package com.nexfile.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassPill
import com.nexfile.app.ui.components.ThumbCache
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private fun pdfPageCount(file: File): Int {
    return try {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val renderer = PdfRenderer(fd)
            try {
                renderer.pageCount
            } finally {
                renderer.close()
            }
        } finally {
            try {
                fd.close()
            } catch (_: Exception) {
            }
        }
    } catch (_: Throwable) {
        -1
    }
}

private fun renderPdfPage(file: File, index: Int, targetWidth: Int): Bitmap? {
    return try {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val renderer = PdfRenderer(fd)
            try {
                if (index < 0 || index >= renderer.pageCount) return null
                val page = renderer.openPage(index)
                try {
                    val width = targetWidth.coerceAtLeast(200)
                    val height = (width.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                } finally {
                    page.close()
                }
            } finally {
                renderer.close()
            }
        } finally {
            try {
                fd.close()
            } catch (_: Exception) {
            }
        }
    } catch (_: Throwable) {
        null
    }
}

/** Built-in PDF reader: crisp pages in a scroll list, pinch / double-tap zoom per page and a page counter. */
@Composable
fun PdfViewer(file: File) {
    val key = file.absolutePath
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val targetWidth = with(density) { (config.screenWidthDp.dp - 20.dp).toPx().toInt().coerceAtLeast(320) }

    var pageCount by remember(key) { mutableIntStateOf(-1) }
    var failed by remember(key) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val currentPage by remember { derivedStateOf { listState.firstVisibleItemIndex } }

    LaunchedEffect(key) {
        val count = withContext(Dispatchers.IO) { pdfPageCount(file) }
        if (count <= 0) failed = true else pageCount = count
    }

    when {
        failed -> ViewerFallback("This PDF cannot be opened in the app. It may be damaged or password protected.", file)
        pageCount < 0 -> LoadingBox("Opening PDF…")
        else -> Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(pageCount) { index ->
                    PdfPageCard(
                        file = file,
                        index = index,
                        targetWidth = targetWidth
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 22.dp)
            ) {
                GlassPill(
                    text = "Page ${(currentPage + 1).coerceAtMost(pageCount)} / $pageCount",
                    tint = NexColors.Mint
                )
            }
        }
    }
}

@Composable
private fun PdfPageCard(file: File, index: Int, targetWidth: Int) {
    val key = "${file.absolutePath}:p$index:$targetWidth"
    var bitmap by remember(key) { mutableStateOf(ThumbCache.get(key)) }
    var zoom by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    LaunchedEffect(key) {
        if (bitmap == null) {
            val bmp = withContext(Dispatchers.IO) { renderPdfPage(file, index, targetWidth) }
            if (bmp != null) {
                ThumbCache.put(key, bmp)
                bitmap = bmp
            }
        }
    }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (zoom * zoomChange).coerceIn(1f, 4f)
        zoom = next
        offset = if (next <= 1f) Offset.Zero else Offset(offset.x + panChange.x, offset.y + panChange.y)
    }
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .padding(horizontal = 10.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Glass.border, shape)
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(key) {
                        detectTapGestures(onDoubleTap = {
                            if (zoom > 1.05f) {
                                zoom = 1f
                                offset = Offset.Zero
                            } else {
                                zoom = 2f
                            }
                        })
                    }
                    .transformable(state = transformState),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Page ${index + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
            Box(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                GlassPill("${index + 1}", tint = NexColors.Lavender)
            }
        } else {
            Box(Modifier.fillMaxWidth().height(380.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NexColors.Mint, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
            }
        }
    }
}
