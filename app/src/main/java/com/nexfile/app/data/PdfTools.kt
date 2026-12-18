package com.nexfile.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * PDF tools built on the platform PdfRenderer. Pages are rendered one at a time and written
 * into a new, valid PDF (one image per page) through a streaming writer, so merge, split,
 * extract and rotate work without a heavy PDF engine and without holding every page in memory.
 */
object PdfTools {

    private const val MAX_PAGES = 300
    private const val RENDER_WIDTH = 1200

    private data class PageJob(val file: File, val pageIndex: Int, val rotate: Int = 0)

    @Throws(Exception::class)
    fun pageCount(file: File): Int {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer -> return renderer.pageCount }
        }
    }

    private fun renderPage(file: File, index: Int, rotateDegrees: Int): Bitmap {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                val count = renderer.pageCount
                if (index !in 0 until count) throw IllegalArgumentException("Page ${index + 1} does not exist")
                renderer.openPage(index).use { page ->
                    val scale = RENDER_WIDTH.toFloat() / page.width.coerceAtLeast(1)
                    val w = (page.width * scale).toInt().coerceAtLeast(1)
                    val h = (page.height * scale).toInt().coerceAtLeast(1)
                    var bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    if (rotateDegrees % 360 != 0) {
                        val matrix = Matrix().apply { postRotate(rotateDegrees.toFloat()) }
                        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                        if (rotated !== bmp) bmp.recycle()
                        bmp = rotated
                    }
                    return bmp
                }
            }
        }
    }

    /** Streams page jobs into a new PDF, one bitmap in memory at a time. */
    private fun writeJobs(jobs: List<PageJob>, out: File, quality: Int = 86): String? {
        if (jobs.isEmpty()) return "No pages to write"
        if (jobs.size > MAX_PAGES) return "Too many pages (${jobs.size}). Maximum is $MAX_PAGES."
        return try {
            val count = jobs.size
            val totalObjects = 2 + count * 3
            val offsets = LongArray(totalObjects + 1)
            FileOutputStream(out).use { fos ->
                var written = 0L
                fun write(bytes: ByteArray) {
                    fos.write(bytes)
                    written += bytes.size
                }
                fun writeText(text: String) = write(text.toByteArray(Charsets.ISO_8859_1))
                fun beginObj(id: Int) {
                    offsets[id] = written
                    writeText("$id 0 obj\n")
                }
                writeText("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")
                // 1: Catalog
                beginObj(1)
                writeText("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
                // 2: Pages
                beginObj(2)
                val kids = (0 until count).joinToString(" ") { "${3 + it * 3} 0 R" }
                writeText("<< /Type /Pages /Kids [$kids] /Count $count >>\nendobj\n")

                for ((i, job) in jobs.withIndex()) {
                    val bmp = renderPage(job.file, job.pageIndex, job.rotate)
                    val jpegStream = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(40, 100), jpegStream)
                    val jpeg = jpegStream.toByteArray()
                    val w = bmp.width
                    val h = bmp.height
                    bmp.recycle()

                    val pageId = 3 + i * 3
                    val contentId = pageId + 1
                    val imageId = pageId + 2
                    val pageW = 595.0
                    val pageH = (pageW * h.toDouble() / w.toDouble()).coerceAtLeast(1.0)
                    val pageHText = String.format(Locale.US, "%.2f", pageH)
                    // Page
                    beginObj(pageId)
                    writeText("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 $pageHText] /Resources << /XObject << /Im0 $imageId 0 R >> >> /Contents $contentId 0 R >>\nendobj\n")
                    // Content stream
                    val content = "q 595 0 0 $pageHText 0 0 cm /Im0 Do Q"
                    beginObj(contentId)
                    writeText("<< /Length ${content.length} >>\nstream\n$content\nendstream\nendobj\n")
                    // Image XObject
                    beginObj(imageId)
                    writeText("<< /Type /XObject /Subtype /Image /Width $w /Height $h /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${jpeg.size} >>\nstream\n")
                    write(jpeg)
                    writeText("\nendstream\nendobj\n")
                }

                val xrefPos = written
                writeText("xref\n0 ${totalObjects + 1}\n")
                writeText("0000000000 65535 f \n")
                for (id in 1..totalObjects) {
                    writeText(String.format(Locale.US, "%010d 00000 n \n", offsets[id]))
                }
                writeText("trailer\n<< /Size ${totalObjects + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
            }
            null
        } catch (e: Exception) {
            try {
                out.delete()
            } catch (_: Exception) {
            }
            "Could not create PDF: ${e.message ?: "it may be password protected or damaged"}"
        }
    }

    fun rotate(source: File, out: File, degrees: Int): String? {
        return try {
            val n = pageCount(source)
            if (n <= 0) return "This PDF has no pages"
            if (n > MAX_PAGES) return "Too many pages ($n). Maximum is $MAX_PAGES."
            writeJobs((0 until n).map { PageJob(source, it, degrees) }, out)
        } catch (e: Exception) {
            "Could not open this PDF: ${e.message ?: "it may be password protected"}"
        }
    }

    /** Splits every page into its own PDF file inside outDir. Returns (files, error). */
    fun splitAll(source: File, outDir: File, baseName: String): Pair<List<File>, String?> {
        val results = ArrayList<File>()
        return try {
            if (!outDir.exists()) outDir.mkdirs()
            val count = pageCount(source)
            if (count > MAX_PAGES) return emptyList<File>() to "This PDF has too many pages ($count)"
            for (i in 0 until count) {
                val out = FileRepository.uniqueFile(outDir, "${baseName}_page_${i + 1}.pdf")
                val err = writeJobs(listOf(PageJob(source, i)), out)
                if (err != null) return results to err
                results.add(out)
            }
            results to null
        } catch (e: Exception) {
            results to "Could not open this PDF: ${e.message ?: "it may be password protected"}"
        }
    }

    /** Parses a page range like "1-3,5,8" (1-based). Returns sorted 0-based indices or null. */
    fun parseRange(spec: String, pageCount: Int): List<Int>? {
        val result = sortedSetOf<Int>()
        try {
            for (part in spec.split(',')) {
                val p = part.trim()
                if (p.isEmpty()) continue
                if (p.contains('-')) {
                    val (a, b) = p.split('-', limit = 2)
                    val start = a.trim().toInt()
                    val end = b.trim().toInt()
                    if (start <= 0 || end < start || end > pageCount) return null
                    for (i in start..end) result.add(i - 1)
                } else {
                    val n = p.toInt()
                    if (n <= 0 || n > pageCount) return null
                    result.add(n - 1)
                }
            }
        } catch (_: Exception) {
            return null
        }
        return if (result.isEmpty()) null else result.toList()
    }

    fun extractPages(source: File, out: File, indices: List<Int>): String? {
        return try {
            val n = pageCount(source)
            val valid = indices.filter { it in 0 until n }
            if (valid.isEmpty()) return "No valid pages were selected"
            writeJobs(valid.map { PageJob(source, it) }, out)
        } catch (e: Exception) {
            "Could not open this PDF: ${e.message ?: "it may be password protected"}"
        }
    }

    fun merge(sources: List<File>, out: File): String? {
        return try {
            val jobs = ArrayList<PageJob>()
            for (src in sources) {
                val count = pageCount(src)
                if (jobs.size + count > MAX_PAGES) {
                    return "Merged PDF would have too many pages (max $MAX_PAGES)"
                }
                for (i in 0 until count) jobs.add(PageJob(src, i))
            }
            if (jobs.isEmpty()) return "The selected PDFs have no pages"
            writeJobs(jobs, out)
        } catch (e: Exception) {
            "Could not merge: ${e.message ?: "a file may be password protected"}"
        }
    }

    /** Small preview thumbnail of the first page. */
    fun firstPageThumb(file: File, sizePx: Int = 360): Bitmap? {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val scale = sizePx.toFloat() / page.width.coerceAtLeast(1)
                        val w = sizePx
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    @Suppress("unused")
    private fun unusedDecode(file: File): Bitmap? = BitmapFactory.decodeFile(file.absolutePath)
}
