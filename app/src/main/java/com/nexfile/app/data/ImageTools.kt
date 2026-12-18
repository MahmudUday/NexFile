package com.nexfile.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ImageProcessResult(
    val output: File? = null,
    val error: String? = null,
    val originalSize: Long = 0,
    val newSize: Long = 0,
    val width: Int = 0,
    val height: Int = 0
)

/** Image compress, resize, format conversion, rotate and center crop. */
object ImageTools {

    val formats = listOf("JPG", "PNG", "WEBP")

    fun process(
        src: File,
        outDir: File = src.parentFile ?: src.absoluteFile.parentFile!!,
        format: String = "JPG",
        quality: Int = 85,
        maxDim: Int = 0,
        rotate: Int = 0,
        squareCrop: Boolean = false
    ): ImageProcessResult {
        val originalSize = src.length()
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(src.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return ImageProcessResult(error = "Could not read this image")
            }
            var sample = 1
            if (maxDim > 0) {
                while ((bounds.outWidth / (sample * 2)) >= maxDim || (bounds.outHeight / (sample * 2)) >= maxDim) {
                    sample *= 2
                }
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bmp = BitmapFactory.decodeFile(src.absolutePath, opts)
                ?: return ImageProcessResult(error = "Could not decode this image")

            // Respect EXIF orientation first
            val exifDegrees = try {
                when (ExifInterface(src.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } catch (_: Exception) {
                0
            }
            val totalRotate = (exifDegrees + rotate) % 360
            if (totalRotate != 0) {
                val matrix = Matrix().apply { postRotate(totalRotate.toFloat()) }
                val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                if (rotated !== bmp) bmp.recycle()
                bmp = rotated
            }
            if (squareCrop) {
                val side = minOf(bmp.width, bmp.height)
                if (side > 0 && bmp.width != bmp.height) {
                    val cropped = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
                    if (cropped !== bmp) bmp.recycle()
                    bmp = cropped
                }
            }
            if (maxDim > 0 && maxOf(bmp.width, bmp.height) > maxDim) {
                val scale = maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
                val w = (bmp.width * scale).toInt().coerceAtLeast(1)
                val h = (bmp.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
                if (scaled !== bmp) bmp.recycle()
                bmp = scaled
            }

            val fmt = format.uppercase(Locale.US)
            val outExt = when (fmt) {
                "PNG" -> "png"
                "WEBP" -> "webp"
                else -> "jpg"
            }
            // JPEG has no alpha channel: flatten on white.
            val exportBitmap = if (fmt == "JPG" && bmp.hasAlpha()) {
                val flat = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(flat)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(bmp, 0f, 0f, null)
                flat
            } else {
                bmp
            }
            val compressFormat = when (fmt) {
                "PNG" -> Bitmap.CompressFormat.PNG
                "WEBP" -> Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            if (!outDir.exists()) outDir.mkdirs()
            val base = src.nameWithoutExtension.ifEmpty { "image" }
            val out = FileRepository.uniqueFile(outDir, "${base}_edited.$outExt")
            FileOutputStream(out).use { fos ->
                exportBitmap.compress(compressFormat, if (fmt == "PNG") 100 else quality.coerceIn(30, 100), fos)
            }
            val w = exportBitmap.width
            val h = exportBitmap.height
            if (exportBitmap !== bmp && !exportBitmap.isRecycled) exportBitmap.recycle()
            if (!bmp.isRecycled) bmp.recycle()
            ImageProcessResult(
                output = out,
                originalSize = originalSize,
                newSize = out.length(),
                width = w,
                height = h
            )
        } catch (e: OutOfMemoryError) {
            ImageProcessResult(error = "Image is too large for this device")
        } catch (e: Exception) {
            ImageProcessResult(error = e.message ?: "Could not process this image")
        }
    }
}
