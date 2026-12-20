package com.nexfile.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SortMode(val label: String) { NAME("Name"), SIZE("Size"), DATE("Date"), TYPE("Type") }

enum class FileCategory(val label: String) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    APKS("APKs"),
    CODE("Code & text"),
    OTHER("Other")
}

data class FileItem(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val childCount: Int = -1
)

fun File.toItem(): FileItem {
    val dir = isDirectory
    val children = if (dir) {
        try {
            listFiles()?.size ?: -1
        } catch (_: Exception) {
            -1
        }
    } else {
        0
    }
    return FileItem(
        file = this,
        name = name,
        isDirectory = dir,
        size = if (dir) 0L else length(),
        lastModified = lastModified(),
        childCount = children
    )
}

enum class ViewerKind { IMAGE, VIDEO, AUDIO, PDF }

/** Choices shown in the "Open as" dialog for files with an unknown type. */
enum class OpenAsKind { TEXT, IMAGE, AUDIO, VIDEO, PDF, APK, OTHER }

object FileRepository {

    val root: File
        get() = Environment.getExternalStorageDirectory()

    private val imageExt = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "ico", "tiff", "avif")
    private val videoExt = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "m4v", "wmv", "ts")
    private val audioExt = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "amr", "mid", "wma")
    private val docExt = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "markdown", "rtf", "odt", "ods", "csv", "log", "epub")
    private val archiveExt = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")
    private val apkExt = setOf("apk", "apks", "xapk", "aab")
    private val codeExt = setOf(
        "kt", "kts", "java", "js", "ts", "tsx", "jsx", "html", "htm", "css", "json", "xml", "py",
        "c", "cpp", "h", "hpp", "sh", "gradle", "properties", "yml", "yaml", "toml", "sql", "rb", "go", "rs", "php", "dart", "swift"
    )
    private val editableExt = codeExt + setOf("ini", "cfg", "conf", "srt", "vtt", "env", "gitignore", "bat", "txt", "log", "csv", "md", "markdown")

    fun list(dir: File, showHidden: Boolean, sort: SortMode, ascending: Boolean): List<FileItem> {
        val children = try {
            dir.listFiles()?.toList() ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val items = children
            .filter { showHidden || !it.isHidden }
            .map { it.toItem() }
        val dirFirst = compareBy<FileItem> { if (it.isDirectory) 0 else 1 }
        val secondary: Comparator<FileItem> = when (sort) {
            SortMode.NAME -> Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
            SortMode.SIZE -> compareBy { it.size }
            SortMode.DATE -> compareBy { it.lastModified }
            SortMode.TYPE -> Comparator { a, b ->
                val ca = if (a.isDirectory) -1 else categoryOf(a.name, false).ordinal
                val cb = if (b.isDirectory) -1 else categoryOf(b.name, false).ordinal
                if (ca != cb) ca.compareTo(cb) else a.name.compareTo(b.name, ignoreCase = true)
            }
        }
        return items.sortedWith(dirFirst.then(if (ascending) secondary else secondary.reversed()))
    }

    fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($i)$ext")
            i++
        }
        return candidate
    }

    fun copyRecursive(src: File, dst: File): Boolean = copyRecursive(src, dst, 0)

    private fun copyRecursive(src: File, dst: File, depth: Int): Boolean {
        if (depth > 40) return false
        return try {
            if (src.isDirectory) {
                // Never copy a folder into itself or into one of its own children.
                if (isInsideOrSame(src, dst)) return false
                if (!dst.exists() && !dst.mkdirs()) return false
                val children = src.listFiles() ?: return true
                for (child in children) {
                    if (!copyRecursive(child, File(dst, child.name), depth + 1)) return false
                }
                true
            } else {
                if (src.canonicalPath == dst.canonicalPath) return false
                dst.parentFile?.mkdirs()
                src.inputStream().use { input ->
                    dst.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun moveRecursive(src: File, dst: File): Boolean {
        // Moving a folder into itself would destroy data.
        if (src.isDirectory && isInsideOrSame(src, dst)) return false
        try {
            if (src.renameTo(dst)) return true
        } catch (_: Exception) {
        }
        return copyRecursive(src, dst) && deleteRecursive(src)
    }

    private fun isInside(parent: File, child: File): Boolean {
        return try {
            child.canonicalPath.startsWith(parent.canonicalPath + File.separator)
        } catch (_: Exception) {
            false
        }
    }

    private fun isInsideOrSame(parent: File, child: File): Boolean {
        return try {
            val p = parent.canonicalPath
            val c = child.canonicalPath
            c == p || c.startsWith(p + File.separator)
        } catch (_: Exception) {
            true
        }
    }

    fun deleteRecursive(file: File): Boolean {
        return try {
            file.deleteRecursively()
        } catch (_: Exception) {
            false
        }
    }

    fun totalSize(file: File): Long {
        return try {
            if (file.isFile) {
                file.length()
            } else {
                var sum = 0L
                file.walkTopDown().forEach { if (it.isFile) sum += it.length() }
                sum
            }
        } catch (_: Exception) {
            0L
        }
    }

    /** Total bytes and number of files inside a folder (recursive). */
    fun folderStats(dir: File): Pair<Long, Int> {
        var bytes = 0L
        var files = 0
        try {
            dir.walkTopDown().maxDepth(30).forEach {
                if (it.isFile) {
                    bytes += it.length()
                    files++
                }
            }
        } catch (_: Exception) {
        }
        return bytes to files
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var i = -1
        do {
            value /= 1024.0
            i++
        } while (value >= 1024.0 && i < units.size - 1)
        return if (value >= 100.0) {
            String.format(Locale.US, "%.0f %s", value, units[i])
        } else {
            String.format(Locale.US, "%.1f %s", value, units[i])
        }
    }

    fun formatDate(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(millis))
    }

    fun categoryOf(file: File): FileCategory {
        val ext = effectiveExtension(file)
        return when {
            ext in imageExt -> FileCategory.IMAGES
            ext in videoExt -> FileCategory.VIDEOS
            ext in audioExt -> FileCategory.AUDIO
            ext in archiveExt -> FileCategory.ARCHIVES
            ext in apkExt -> FileCategory.APKS
            ext in docExt -> FileCategory.DOCUMENTS
            ext in codeExt -> FileCategory.CODE
            else -> FileCategory.OTHER
        }
    }

    fun categoryOf(name: String, isDirectory: Boolean): FileCategory {
        if (isDirectory) return FileCategory.OTHER
        return categoryOf(File(name))
    }

    /** File type from the name, or from the file bytes when the extension is missing or unknown. */
    fun effectiveExtension(file: File): String {
        val ext = file.extension.lowercase(Locale.US)
        if (ext.isNotEmpty() && isKnownExtension(ext)) return ext
        if (!file.isFile) return ext
        return sniffExtension(file) ?: ext
    }

    private fun isKnownExtension(ext: String): Boolean {
        return ext in imageExt || ext in videoExt || ext in audioExt || ext in archiveExt ||
            ext in apkExt || ext in docExt || ext in codeExt || ext in editableExt
    }

    fun isTextFile(file: File): Boolean {
        return effectiveExtension(file) in editableExt
    }

    fun isZip(file: File): Boolean {
        return effectiveExtension(file) == "zip"
    }

    fun isApk(file: File): Boolean {
        return effectiveExtension(file) == "apk"
    }

    /** Which built-in viewer opens this file, or null to use another app. */
    fun viewerKind(file: File): ViewerKind? {
        val ext = effectiveExtension(file)
        return when {
            ext in imageExt -> ViewerKind.IMAGE
            ext in videoExt -> ViewerKind.VIDEO
            ext in audioExt -> ViewerKind.AUDIO
            ext == "pdf" -> ViewerKind.PDF
            else -> null
        }
    }

    fun mimeType(file: File): String {
        return mimeTypeForExt(effectiveExtension(file)) ?: "*/*"
    }

    private fun mimeTypeForExt(ext: String): String? {
        if (ext.isEmpty()) return null
        if (ext in editableExt) return "text/plain"
        val explicit = when (ext) {
            "apk" -> APK_MIME
            "apks", "xapk", "aab" -> "application/octet-stream"
            "zip" -> "application/zip"
            "pdf" -> "application/pdf"
            "7z" -> "application/x-7z-compressed"
            "rar" -> "application/vnd.rar"
            "tar" -> "application/x-tar"
            "gz" -> "application/gzip"
            "bz2" -> "application/x-bzip2"
            "xz" -> "application/x-xz"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "avif" -> "image/avif"
            "tiff" -> "image/tiff"
            "svg" -> "image/svg+xml"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "3gp" -> "video/3gpp"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "ts" -> "video/mp2t"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "aac" -> "audio/aac"
            "ogg" -> "audio/ogg"
            "opus" -> "audio/opus"
            "m4a" -> "audio/mp4"
            "amr" -> "audio/amr"
            "mid" -> "audio/midi"
            "wma" -> "audio/x-ms-wma"
            else -> null
        }
        return explicit ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
    }

    const val APK_MIME = "application/vnd.android.package-archive"

    /** Opens the system package installer for an APK file. Returns an error message, or null. */
    fun installApk(context: Context, file: File): String? {
        if (!file.exists()) return "File not found"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            try {
                val settings = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settings)
            } catch (_: Exception) {
            }
            return "Allow \"Install unknown apps\" for NexFile, then tap the APK again"
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            null
        } catch (_: Exception) {
            openWithOtherApp(context, file) ?: "Could not open the installer"
        }
    }

    /** Opens the "Open with" chooser for another app. */
    fun openWithOtherApp(context: Context, file: File): String? {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            null
        } catch (_: Exception) {
            "No app found to open this file"
        }
    }

    fun openFile(context: Context, file: File): String? {
        if (isApk(file)) return installApk(context, file)
        return openWithOtherApp(context, file)
    }

    // ---------- Content-based type detection ----------

    private val sniffCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String?>>()

    /** Guesses the file type from its first bytes so files without an extension still open. */
    fun sniffExtension(file: File): String? {
        if (!file.isFile) return null
        val stamp = file.length() * 31L + file.lastModified()
        val path = file.absolutePath
        sniffCache[path]?.let { if (it.first == stamp) return it.second }
        val result = try {
            val head = ByteArray(4096)
            var n = 0
            FileInputStream(file).use { input ->
                while (n < head.size) {
                    val r = input.read(head, n, head.size - n)
                    if (r <= 0) break
                    n += r
                }
            }
            detectSignature(head, n)
        } catch (_: Exception) {
            null
        }
        if (sniffCache.size > 800) sniffCache.clear()
        sniffCache[path] = stamp to result
        return result
    }

    private fun ByteArray.u(i: Int): Int = this[i].toInt() and 0xFF

    private fun ByteArray.ascii(offset: Int, text: String): Boolean {
        if (offset + text.length > size) return false
        for (i in text.indices) if (u(offset + i) != text[i].code) return false
        return true
    }

    private fun ByteArray.containsAscii(text: String, limit: Int): Boolean {
        val upper = minOf(limit, size - text.length + 1)
        for (i in 0 until upper) if (ascii(i, text)) return true
        return false
    }

    private fun detectSignature(b: ByteArray, n: Int): String? {
        if (n < 4) return null
        if (b.u(0) == 0xFF && b.u(1) == 0xD8 && b.u(2) == 0xFF) return "jpg"
        if (b.u(0) == 0x89 && b.ascii(1, "PNG")) return "png"
        if (b.ascii(0, "GIF8")) return "gif"
        if (b.ascii(0, "RIFF") && n >= 12) {
            if (b.ascii(8, "WEBP")) return "webp"
            if (b.ascii(8, "WAVE")) return "wav"
            if (b.ascii(8, "AVI ")) return "avi"
        }
        if (n >= 14 && b.ascii(4, "ftyp")) {
            val brand = String(b, 8, 4, Charsets.US_ASCII).lowercase(Locale.US)
            return when {
                brand.startsWith("hei") || brand == "mif1" || brand == "msf1" -> "heic"
                brand == "avif" || brand == "avis" -> "avif"
                brand.startsWith("m4a") || brand.startsWith("m4b") -> "m4a"
                brand.startsWith("3g") -> "3gp"
                brand == "qt  " -> "mov"
                brand == "m4v " -> "m4v"
                else -> "mp4"
            }
        }
        if (b.u(0) == 0x1A && b.u(1) == 0x45 && b.u(2) == 0xDF && b.u(3) == 0xA3) {
            return if (b.containsAscii("webm", minOf(n, 64))) "webm" else "mkv"
        }
        if (b.ascii(0, "FLV")) return "flv"
        if (b.u(0) == 0x30 && b.u(1) == 0x26 && b.u(2) == 0xB2 && b.u(3) == 0x75 && b.u(4) == 0x8E) return "wmv"
        if (b.u(0) == 0x47 && n > 189 && b.u(188) == 0x47) return "ts"
        if (b.ascii(0, "%PDF")) return "pdf"
        if (b.u(0) == 0x50 && b.u(1) == 0x4B && (b.u(2) == 3 || b.u(2) == 5 || b.u(2) == 7)) {
            val apk = b.containsAscii("AndroidManifest.xml", minOf(n, 2048)) ||
                b.containsAscii("classes.dex", minOf(n, 2048))
            return if (apk) "apk" else "zip"
        }
        if (b.u(0) == 0x37 && b.u(1) == 0x7A && b.u(2) == 0xBC && b.u(3) == 0xAF) return "7z"
        if (b.ascii(0, "Rar!")) return "rar"
        if (b.u(0) == 0x1F && b.u(1) == 0x8B) return "gz"
        if (b.ascii(0, "BZh")) return "bz2"
        if (b.u(0) == 0xFD && b.ascii(1, "7zXZ")) return "xz"
        if (b.ascii(0, "OggS")) return "ogg"
        if (b.ascii(0, "fLaC")) return "flac"
        if (b.ascii(0, "ID3") || (b.u(0) == 0xFF && (b.u(1) and 0xE0) == 0xE0 && (b.u(1) and 0x06) != 0)) return "mp3"
        if (b.ascii(0, "#!AMR")) return "amr"
        if (b.ascii(0, "MThd")) return "mid"
        if (b.u(0) == 0x00 && b.u(1) == 0x00 && b.u(2) == 0x01 && b.u(3) == 0x00) return "ico"
        if ((b.ascii(0, "II*") && b.u(3) == 0) || (b.ascii(0, "MM") && b.u(2) == 0 && b.u(3) == 0x2A)) return "tiff"
        if (b.u(0) == 0x42 && b.u(1) == 0x4D && n >= 14) return "bmp"
        // Plain text: valid UTF-8 with no control bytes other than tab, newline and carriage return.
        // This also detects text in Bengali and other non-Latin scripts.
        if (n >= 8) {
            val limit = minOf(n, 512)
            var i = 0
            var ok = true
            while (i < limit) {
                val c = b.u(i)
                if (c < 0x80) {
                    if (c == 9 || c == 10 || c == 13 || c in 32..126) {
                        i++
                    } else {
                        ok = false
                        break
                    }
                } else {
                    val len = when {
                        c and 0xE0 == 0xC0 -> 2
                        c and 0xF0 == 0xE0 -> 3
                        c and 0xF8 == 0xF0 -> 4
                        else -> 0
                    }
                    if (len == 0) {
                        ok = false
                        break
                    }
                    if (i + len > limit) break // sample ends in the middle of a character
                    var cp = c and (0xFF shr len)
                    for (k in 1 until len) {
                        val cc = b.u(i + k)
                        if (cc and 0xC0 != 0x80) {
                            ok = false
                            break
                        }
                        cp = (cp shl 6) or (cc and 0x3F)
                    }
                    if (!ok) break
                    // Reject overlong forms, surrogates, C1 controls and values beyond Unicode.
                    val min = when (len) { 2 -> 0x80; 3 -> 0x800; else -> 0x10000 }
                    if (cp < min || cp in 0x80..0x9F || cp in 0xD800..0xDFFF || cp > 0x10FFFF) {
                        ok = false
                        break
                    }
                    i += len
                }
            }
            if (ok && i >= 8) return "txt"
        }
        return null
    }

    fun shareFile(context: Context, file: File): String? {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType(file)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
            null
        } catch (_: Exception) {
            "No app found to share this file"
        }
    }

    fun search(
        root: File,
        query: String,
        maxResults: Int = 300,
        onResult: (FileItem) -> Unit,
        cancelled: () -> Boolean
    ) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return
        var count = 0

        fun walk(dir: File, depth: Int) {
            if (cancelled() || count >= maxResults || depth > 20) return
            val children = try {
                dir.listFiles()
            } catch (_: Exception) {
                null
            } ?: return
            for (child in children) {
                if (cancelled() || count >= maxResults) return
                if (child.isHidden) continue
                if (child.name.lowercase(Locale.US).contains(q)) {
                    onResult(child.toItem())
                    count++
                    if (count >= maxResults) return
                }
                if (child.isDirectory) walk(child, depth + 1)
            }
        }

        walk(root, 0)
    }
}
