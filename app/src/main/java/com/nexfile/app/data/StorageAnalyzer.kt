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

data class StorageReport(
    val categories: List<CategoryUsage>,
    val topFiles: List<FileItem>,
    val topFolders: List<FolderUsage>,
    val totalBytes: Long,
    val totalFiles: Int
)

object StorageAnalyzer {

    private const val MAX_FILES = 150_000
    private const val TOP_FILES = 20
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
}
