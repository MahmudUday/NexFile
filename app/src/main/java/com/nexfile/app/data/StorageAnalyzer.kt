package com.nexfile.app.data

import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.PriorityQueue

data class StorageSummary(val total: Long, val free: Long, val used: Long) {
    val usedFraction: Float
        get() = if (total > 0) (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

data class CategoryUsage(
    val category: FileCategory,
    val totalBytes: Long,
    val fileCount: Int
)

data class FolderUsage(
    val folder: File,
    val totalBytes: Long
)

/** A junk / cache folder found on the device. */
data class CacheGroup(
    val folder: File,
    val label: String,
    val bytes: Long,
    val fileCount: Int
)

data class StorageReport(
    val categories: List<CategoryUsage>,
    val topFiles: List<FileItem>,
    val topFolders: List<FolderUsage>,
    val totalBytes: Long,
    val totalFiles: Int
)

object StorageAnalyzer {

    private const val MAX_FILES = 150_000
    private const val TOP_FILES = 60
    private const val TOP_FOLDERS = 8

    fun summary(): StorageSummary {
        return try {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            StorageSummary(total = total, free = free, used = (total - free).coerceAtLeast(0L))
        } catch (_: Exception) {
            StorageSummary(0L, 0L, 0L)
        }
    }

    fun scan(root: File, onProgress: (Int) -> Unit, cancelled: () -> Boolean): StorageReport {
        val catBytes = LongArray(FileCategory.entries.size)
        val catCount = IntArray(FileCategory.entries.size)
        val folderBytes = HashMap<File, Long>()
        val topFiles = PriorityQueue<FileItem>(TOP_FILES + 1, compareBy { it.size })
        var scanned = 0
        var totalBytes = 0L

        fun walk(dir: File, topFolder: File?) {
            if (cancelled() || scanned >= MAX_FILES) return
            val children = try {
                dir.listFiles()
            } catch (_: Exception) {
                null
            } ?: return
            for (child in children) {
                if (cancelled() || scanned >= MAX_FILES) return
                if (child.isDirectory) {
                    if (child.isHidden || child.name == "Android") continue
                    walk(child, topFolder ?: child)
                } else {
                    val len = try {
                        child.length()
                    } catch (_: Exception) {
                        0L
                    }
                    scanned++
                    totalBytes += len
                    if (topFolder != null) {
                        folderBytes[topFolder] = (folderBytes[topFolder] ?: 0L) + len
                    }
                    val category = FileRepository.categoryOf(child)
                    catBytes[category.ordinal] += len
                    catCount[category.ordinal]++
                    val item = child.toItem()
                    if (topFiles.size < TOP_FILES) {
                        topFiles.add(item)
                    } else if (len > (topFiles.peek()?.size ?: 0L)) {
                        topFiles.poll()
                        topFiles.add(item)
                    }
                    if (scanned % 200 == 0) onProgress(scanned)
                }
            }
        }

        walk(root, null)
        onProgress(scanned)

        val categories = FileCategory.entries
            .map { CategoryUsage(it, catBytes[it.ordinal], catCount[it.ordinal]) }
            .filter { it.fileCount > 0 }
            .sortedByDescending { it.totalBytes }

        val folders = folderBytes.entries
            .map { FolderUsage(it.key, it.value) }
            .sortedByDescending { it.totalBytes }
            .take(TOP_FOLDERS)

        return StorageReport(
            categories = categories,
            topFiles = topFiles.toList().sortedByDescending { it.size },
            topFolders = folders,
            totalBytes = totalBytes,
            totalFiles = scanned
        )
    }

    private fun folderUsage(folder: File, maxFiles: Int = 30_000): Pair<Long, Int> {
        var bytes = 0L
        var files = 0
        try {
            folder.walkTopDown().maxDepth(20).forEach {
                if (files >= maxFiles) return@forEach
                if (it.isFile) {
                    bytes += it.length()
                    files++
                }
            }
        } catch (_: Exception) {
        }
        return bytes to files
    }

    /**
     * Finds app cache / junk folders on shared storage:
     * Android/data/<app>/cache, code_cache, files/cache and hidden .thumbnails / .cache folders.
     */
    fun scanCaches(root: File, cancelled: () -> Boolean): List<CacheGroup> {
        val groups = ArrayList<CacheGroup>()

        fun add(folder: File, label: String) {
            if (cancelled()) return
            if (!folder.exists() || !folder.isDirectory) return
            val (bytes, count) = folderUsage(folder)
            if (bytes > 0 && count > 0) {
                groups.add(CacheGroup(folder = folder, label = label, bytes = bytes, fileCount = count))
            }
        }

        // App caches inside Android/data
        val dataDir = File(root, "Android/data")
        try {
            dataDir.listFiles()?.forEach { pkg ->
                if (cancelled()) return groups
                if (!pkg.isDirectory) return@forEach
                val name = pkg.name
                add(File(pkg, "cache"), "$name · cache")
                add(File(pkg, "code_cache"), "$name · code cache")
                add(File(File(pkg, "files"), "cache"), "$name · files cache")
            }
        } catch (_: Exception) {
        }

        // Thumbnail and hidden caches
        add(File(root, "DCIM/.thumbnails"), "Gallery thumbnails")
        add(File(root, "Pictures/.thumbnails"), "Picture thumbnails")
        add(File(root, "Android/.cache"), "Android cache")
        add(File(root, ".cache"), "Hidden cache")
        add(File(root, ".thumbnails"), "Hidden thumbnails")

        return groups.sortedByDescending { it.bytes }
    }

    /** Deletes the contents of the given cache folders (the folders themselves are kept). Returns bytes freed. */
    fun clearCaches(groups: List<CacheGroup>): Long {
        var freed = 0L
        for (group in groups) {
            try {
                val children = group.folder.listFiles() ?: continue
                for (child in children) {
                    val size = if (child.isDirectory) FileRepository.totalSize(child) else child.length()
                    if (FileRepository.deleteRecursive(child)) freed += size
                }
            } catch (_: Exception) {
            }
        }
        return freed
    }
}
