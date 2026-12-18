package com.nexfile.app.data

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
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
    private val editableExt = codeExt + setOf("ini", "cfg", "conf", "srt", "vtt", "env", "gitignore", "bat", "bat")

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
        val ext = file.extension.lowercase(Locale.US)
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

    fun isTextFile(file: File): Boolean {
        return file.extension.lowercase(Locale.US) in editableExt
    }

    fun isZip(file: File): Boolean {
        return file.extension.equals("zip", ignoreCase = true)
    }

    /** Which built-in viewer opens this file, or null to use another app. */
    fun viewerKind(file: File): ViewerKind? {
        val ext = file.extension.lowercase(Locale.US)
        return when {
            ext in imageExt -> ViewerKind.IMAGE
            ext in videoExt -> ViewerKind.VIDEO
            ext in audioExt -> ViewerKind.AUDIO
            ext == "pdf" -> ViewerKind.PDF
            else -> null
        }
    }

    fun mimeType(file: File): String {
        val ext = file.extension.lowercase(Locale.US)
        if (ext in editableExt) return "text/plain"
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        }
    }

    fun openFile(context: Context, file: File): String? {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with"))
            null
        } catch (_: Exception) {
            "No app found to open this file"
        }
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
