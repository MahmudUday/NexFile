package com.nexfile.app.data

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class DuplicateGroup(val hash: String, val size: Long, val files: List<File>) {
    val wasted: Long get() = size * (files.size - 1).coerceAtLeast(0)
}

data class FolderCompareResult(
    val onlyA: List<String>,
    val onlyB: List<String>,
    val changed: List<String>,
    val sameCount: Int
)

data class RenamePlan(val source: File, val target: File)

data class PropertyRow(val label: String, val value: String)

object FileTools {

    private const val MAX_WALK_FILES = 120_000

    // ---------- Hashing ----------

    fun sha256(file: File): String = try {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        ""
    }

    private fun md5(file: File): String = try {
        val digest = MessageDigest.getInstance("MD5")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        ""
    }

    // ---------- Recursive walk with limits ----------

    private fun walkFiles(
        root: File,
        maxDepth: Int = 20,
        skipAndroid: Boolean = true,
        cancelled: () -> Boolean = { false },
        onFile: (File) -> Unit
    ) {
        var count = 0
        fun walk(dir: File, depth: Int) {
            if (cancelled() || count >= MAX_WALK_FILES || depth > maxDepth) return
            val children = try {
                dir.listFiles()
            } catch (_: Exception) {
                null
            } ?: return
            for (child in children) {
                if (cancelled() || count >= MAX_WALK_FILES) return
                if (child.isDirectory) {
                    if (child.isHidden) continue
                    if (skipAndroid && child.name == "Android") continue
                    walk(child, depth + 1)
                } else {
                    count++
                    onFile(child)
                }
            }
        }
        walk(root, 0)
    }

    // ---------- Duplicate finder ----------

    fun findDuplicates(
        root: File,
        imagesOnly: Boolean,
        onProgress: (String) -> Unit = {},
        cancelled: () -> Boolean = { false }
    ): List<DuplicateGroup> {
        val bySize = HashMap<Long, MutableList<File>>()
        var seen = 0
        walkFiles(root, cancelled = cancelled) { file ->
            val len = try {
                file.length()
            } catch (_: Exception) {
                0L
            }
            if (len <= 0L) return@walkFiles
            if (imagesOnly && FileRepository.categoryOf(file) != FileCategory.IMAGES) return@walkFiles
            bySize.getOrPut(len) { ArrayList() }.add(file)
            seen++
            if (seen % 300 == 0) onProgress("Scanning… $seen files")
        }
        val groups = ArrayList<DuplicateGroup>()
        var index = 0
        for ((size, files) in bySize) {
            if (files.size < 2) continue
            if (cancelled()) break
            index++
            onProgress("Comparing group $index of ${bySize.size}…")
            val byHash = HashMap<String, MutableList<File>>()
            for (file in files) {
                if (cancelled()) break
                val hash = sha256(file)
                if (hash.isNotEmpty()) byHash.getOrPut(hash) { ArrayList() }.add(file)
            }
            for ((hash, same) in byHash) {
                if (same.size >= 2) {
                    groups.add(DuplicateGroup(hash, size, same.sortedBy { it.absolutePath }))
                }
            }
        }
        return groups.sortedByDescending { it.wasted }
    }

    // ---------- Folder compare ----------

    fun compareFolders(a: File, b: File, cancelled: () -> Boolean = { false }): FolderCompareResult {
        val listA = (a.listFiles() ?: emptyArray()).filter { !it.isHidden }
        val listB = (b.listFiles() ?: emptyArray()).filter { !it.isHidden }
        val mapA = listA.associateBy { it.name }
        val mapB = listB.associateBy { it.name }
        val onlyA = mapA.keys.filter { it !in mapB }.sorted()
        val onlyB = mapB.keys.filter { it !in mapA }.sorted()
        val changed = ArrayList<String>()
        var same = 0
        for ((name, fa) in mapA) {
            if (cancelled()) break
            val fb = mapB[name] ?: continue
            val diff = when {
                fa.isDirectory != fb.isDirectory -> "type differs"
                fa.isDirectory -> {
                    val s1 = FileRepository.folderStats(fa)
                    val s2 = FileRepository.folderStats(fb)
                    if (s1 != s2) "folder contents differ" else null
                }
                fa.length() != fb.length() ->
                    "size ${FileRepository.formatSize(fa.length())} vs ${FileRepository.formatSize(fb.length())}"
                sha256(fa) != sha256(fb) -> "same size, different content"
                else -> null
            }
            if (diff == null) same++ else changed.add("$name · $diff")
        }
        return FolderCompareResult(onlyA, onlyB, changed.sorted(), same)
    }

    // ---------- Batch rename ----------

    fun planBatchRename(
        files: List<File>,
        prefix: String,
        suffix: String,
        find: String,
        replace: String,
        startNumber: Int,
        padding: Int,
        keepExtension: Boolean
    ): List<RenamePlan> {
        if (files.isEmpty()) return emptyList()
        val reserved = files.map { it.absolutePath }.toSet()
        val used = HashSet<String>()
        val plans = ArrayList<RenamePlan>()
        var counter = if (startNumber > 0) startNumber else 0
        val pad = padding.coerceIn(1, 6)
        for ((i, file) in files.withIndex()) {
            val isDir = file.isDirectory
            val ext = if (!isDir && keepExtension && file.extension.isNotEmpty()) ".${file.extension}" else ""
            var base = if (!isDir && keepExtension) file.nameWithoutExtension else file.name
            if (find.isNotEmpty()) base = base.replace(find, replace)
            if (find.isEmpty() && replace.isNotEmpty()) base = replace + base
            val number = if (counter > 0) counter.toString().padStart(pad, '0') else ""
            if (counter > 0) counter++
            var newName = prefix + base + number + suffix + ext
            if (newName.isBlank()) newName = "file_${i + 1}$ext"
            // Keep names valid for the filesystem
            newName = newName.replace('/', '_').replace('\u0000', '_')
            val dir = file.parentFile ?: file.absoluteFile.parentFile
            var target = File(dir, newName)
            var suffixIndex = 2
            val baseForDup = newName.substring(0, newName.length - ext.length)
            while (true) {
                val path = target.absolutePath
                val conflictsExisting = target.exists() && path !in reserved
                if (!conflictsExisting && path !in used) break
                target = File(dir, "$baseForDup ($suffixIndex)$ext")
                suffixIndex++
            }
            used.add(target.absolutePath)
            plans.add(RenamePlan(file, target))
        }
        return plans
    }

    /** Applies plans safely in two phases. Records undo info and history. Returns (done, failed). */
    fun applyRenamePlans(plans: List<RenamePlan>, store: ToolStore): Pair<Int, Int> {
        val active = plans.filter { it.source.absolutePath != it.target.absolutePath && it.source.exists() }
        if (active.isEmpty()) return 0 to 0
        data class Temp(val plan: RenamePlan, val temp: File)
        val temps = ArrayList<Temp>()
        var failed = 0
        for (plan in active) {
            val dir = plan.source.parentFile ?: continue
            val temp = File(dir, ".nex_rename_${UUID.randomUUID().toString().take(8)}")
            if (plan.source.renameTo(temp)) {
                temps.add(Temp(plan, temp))
            } else {
                failed++
            }
        }
        var done = 0
        for (t in temps) {
            if (t.temp.renameTo(t.plan.target)) {
                done++
                store.pushRenameUndo(t.plan.source.absolutePath, t.plan.target.absolutePath)
            } else {
                failed++
                t.temp.renameTo(t.plan.source)
            }
        }
        if (done > 0) store.addHistory("Batch rename", "$done file${if (done == 1) "" else "s"} renamed")
        return done to failed
    }

    // ---------- Cleaners ----------

    fun findLargeFiles(root: File, minBytes: Long, cancelled: () -> Boolean = { false }): List<FileItem> {
        val result = ArrayList<FileItem>()
        walkFiles(root, cancelled = cancelled) { file ->
            try {
                if (file.length() >= minBytes) result.add(file.toItem())
            } catch (_: Exception) {
            }
        }
        return result.sortedByDescending { it.size }.take(200)
    }

    fun findOldFiles(root: File, olderThanMillis: Long, cancelled: () -> Boolean = { false }): List<FileItem> {
        val cutoff = System.currentTimeMillis() - olderThanMillis
        val result = ArrayList<FileItem>()
        walkFiles(root, cancelled = cancelled) { file ->
            try {
                if (file.lastModified() in 1 until cutoff) result.add(file.toItem())
            } catch (_: Exception) {
            }
        }
        return result.sortedBy { it.lastModified }.take(200)
    }

    fun findEmptyFolders(root: File, cancelled: () -> Boolean = { false }): List<File> {
        val result = ArrayList<File>()
        fun walk(dir: File, depth: Int): Boolean {
            if (cancelled() || depth > 20) return false
            val children = try {
                dir.listFiles()
            } catch (_: Exception) {
                null
            } ?: return false
            var hasContent = false
            for (child in children) {
                if (child.isDirectory) {
                    if (child.isHidden) {
                        hasContent = true
                        continue
                    }
                    val childEmpty = walk(child, depth + 1)
                    if (childEmpty) {
                        if (result.size < 200) result.add(child)
                    } else {
                        hasContent = true
                    }
                } else {
                    hasContent = true
                }
            }
            return !hasContent
        }
        walk(root, 0)
        return result
    }

    fun findZeroByteFiles(root: File, cancelled: () -> Boolean = { false }): List<FileItem> {
        val result = ArrayList<FileItem>()
        walkFiles(root, cancelled = cancelled) { file ->
            try {
                if (file.length() == 0L) result.add(file.toItem())
            } catch (_: Exception) {
            }
        }
        return result.take(200)
    }

    // ---------- JSON ----------

    /** Returns pretty printed JSON, or throws IllegalArgumentException with a clear message. */
    fun formatJson(text: String, indent: Int = 2): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("JSON is empty")
        return if (trimmed.startsWith("[")) {
            JSONArray(trimmed).toString(indent)
        } else {
            JSONObject(trimmed).toString(indent)
        }
    }

    // ---------- Office preview ----------

    fun officeText(file: File, maxChars: Int = 60_000): String {
        val ext = file.extension.lowercase(Locale.US)
        if (ext !in setOf("docx", "xlsx", "pptx")) return ""
        val out = StringBuilder()
        try {
            ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zis ->
                val entries = ArrayList<Pair<String, ByteArray>>()
                var count = 0
                while (true) {
                    val entry: ZipEntry = zis.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val name = entry.name
                    val wanted = when (ext) {
                        "docx" -> name == "word/document.xml"
                        "xlsx" -> name == "xl/sharedStrings.xml" || name.startsWith("xl/worksheets/sheet")
                        "pptx" -> name.startsWith("ppt/slides/slide") && name.endsWith(".xml")
                        else -> false
                    }
                    if (!wanted) continue
                    count++
                    if (count > 200) break
                    val bytes = readLimited(zis, 4 * 1024 * 1024)
                    entries.add(name to bytes)
                }
                entries.sortBy { it.first }
                for ((name, bytes) in entries) {
                    if (out.length >= maxChars) break
                    val label = when {
                        name.contains("document.xml") -> "Document"
                        name.contains("sharedStrings") -> "\nSpreadsheet text"
                        name.contains("sheet") -> "\nSheet"
                        name.contains("slide") -> "\nSlide ${name.substringAfterLast("slide").substringBefore(".")}"
                        else -> ""
                    }
                    if (label.isNotEmpty()) out.append(label).append('\n')
                    out.append(extractXmlText(bytes, maxChars - out.length))
                    out.append('\n')
                }
            }
        } catch (e: Exception) {
            return "Could not read this file: ${e.message ?: "not a valid Office file"}"
        }
        val text = out.toString().trim()
        return text.ifEmpty { "No readable text was found in this file." }
    }

    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        var total = 0
        while (total < limit) {
            val n = input.read(chunk)
            if (n <= 0) break
            val take = minOf(n, limit - total)
            buffer.write(chunk, 0, take)
            total += take
            if (take < n) break
        }
        return buffer.toByteArray()
    }

    private fun extractXmlText(bytes: ByteArray, maxChars: Int): String {
        val sb = StringBuilder()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(bytes.inputStream(), null)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && sb.length < maxChars) {
                when (event) {
                    XmlPullParser.TEXT -> {
                        val t = parser.text?.trim()
                        if (!t.isNullOrEmpty()) {
                            sb.append(t)
                            if (parser.name == "t" || parser.name == "p") sb.append(' ')
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "p" -> sb.append('\n')
                            "row" -> sb.append('\n')
                            "tc" -> sb.append('\t')
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return sb.toString().replace(Regex("[ \\t]+\\n"), "\n").replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    // ---------- Advanced properties ----------

    fun properties(file: File): List<PropertyRow> {
        val rows = ArrayList<PropertyRow>()
        fun add(label: String, value: String) {
            if (value.isNotBlank()) rows.add(PropertyRow(label, value))
        }
        add("Name", file.name)
        add("Full path", file.absolutePath)
        add("Type", if (file.isDirectory) "Folder" else FileRepository.mimeType(file))
        if (file.isDirectory) {
            val (bytes, count) = FileRepository.folderStats(file)
            add("Size", "${FileRepository.formatSize(bytes)} · $count files inside")
            add("Entries", (file.listFiles()?.size ?: 0).toString())
        } else {
            add("Size", "${FileRepository.formatSize(file.length())} (${file.length()} bytes)")
            val hash = sha256(file)
            if (hash.isNotEmpty()) add("SHA-256", hash)
            val md5 = if (file.length() <= 256L * 1024 * 1024) md5(file) else ""
            if (md5.isNotEmpty()) add("MD5", md5)
            val ext = file.extension.lowercase(Locale.US)
            if (FileRepository.categoryOf(file) == FileCategory.IMAGES) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                if (opts.outWidth > 0) add("Dimensions", "${opts.outWidth} × ${opts.outHeight} px")
            }
            if (ext in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "wmv")) {
                try {
                    val mmr = MediaMetadataRetriever()
                    mmr.setDataSource(file.absolutePath)
                    val duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    if (duration != null) add("Duration", formatDuration(duration))
                    val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    if (w != null && h != null) add("Resolution", "$w × $h")
                    val bitrate = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    if (bitrate != null) add("Bitrate", "${bitrate.toLongOrNull()?.div(1000) ?: bitrate} kbps")
                    add("Title", mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: "")
                    add("Artist", mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "")
                    add("Album", mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "")
                    val year = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                    add("Year", year ?: "")
                    add("Has audio", if (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes") "Yes" else "No")
                    add("Has video", if (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes") "Yes" else "No")
                    mmr.release()
                } catch (_: Exception) {
                }
            }
            if (ext == "pdf") {
                try {
                    android.graphics.pdf.PdfRenderer(
                        android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                    ).use { renderer -> add("Pages", renderer.pageCount.toString()) }
                } catch (_: Exception) {
                    add("Pages", "Encrypted or unreadable")
                }
            }
            if (ext in setOf("zip", "apk", "docx", "xlsx", "pptx", "jar")) {
                try {
                    java.util.zip.ZipFile(file).use { zf -> add("ZIP entries", zf.size().toString()) }
                } catch (_: Exception) {
                }
            }
        }
        add("Modified", FileRepository.formatDate(file.lastModified()))
        add("Readable", if (file.canRead()) "Yes" else "No")
        add("Writable", if (file.canWrite()) "Yes" else "No")
        add("Hidden", if (file.isHidden) "Yes" else "No")
        return rows
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun sanitizeFileName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\u0000]"), "_").trim().take(120).ifEmpty { "file" }
}
