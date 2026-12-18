package com.nexfile.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Tiny in-memory bitmap cache for grid thumbnails and image previews. */
object ThumbCache {
    private val cache = object : LruCache<String, Bitmap>(28 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = try {
        cache.get(key)
    } catch (_: Exception) {
        null
    }

    fun put(key: String, bitmap: Bitmap) {
        try {
            cache.put(key, bitmap)
        } catch (_: Exception) {
        }
    }
}

/** Decode a downscaled bitmap. Never throws; returns null for unreadable files. */
fun decodeSampled(file: File, maxDim: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxDim || bounds.outHeight / (sample * 2) >= maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    } catch (_: Throwable) {
        null
    }
}

/** Center-cropped square thumbnail for grid cards. */
fun decodeThumbnail(file: File, sizePx: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= sizePx && bounds.outHeight / (sample * 2) >= sizePx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val side = minOf(src.width, src.height)
        if (side <= 0) return null
        val cropped = if (src.width == src.height) src else {
            Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        }
        if (cropped.width > sizePx) Bitmap.createScaledBitmap(cropped, sizePx, sizePx, true) else cropped
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun rememberThumbnail(file: File, sizePx: Int): Bitmap? {
    val key = "t:${file.absolutePath}:$sizePx"
    var bitmap by remember(key) { mutableStateOf(ThumbCache.get(key)) }
    LaunchedEffect(key) {
        if (bitmap == null) {
            val decoded = withContext(Dispatchers.IO) { decodeThumbnail(file, sizePx) }
            if (decoded != null) {
                ThumbCache.put(key, decoded)
                bitmap = decoded
            }
        }
    }
    return bitmap
}
