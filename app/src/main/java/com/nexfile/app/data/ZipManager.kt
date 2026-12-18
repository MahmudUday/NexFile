package com.nexfile.app.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipManager {

    private const val MAX_ENTRIES = 20_000
    private const val MAX_TOTAL_BYTES = 4L * 1024 * 1024 * 1024

    fun zip(sources: List<File>, dest: File, onProgress: (String) -> Unit): String? {
        return try {
            var count = 0
            ZipOutputStream(BufferedOutputStream(FileOutputStream(dest))).use { zos ->
                fun add(file: File, entryName: String, depth: Int) {
                    if (depth > 40) return
                    if (file.isDirectory) {
                        zos.putNextEntry(ZipEntry("$entryName/"))
                        zos.closeEntry()
                        val children = file.listFiles() ?: return
                        for (child in children) add(child, "$entryName/${child.name}", depth + 1)
                    } else {
                        zos.putNextEntry(ZipEntry(entryName))
                        FileInputStream(file).use { input -> input.copyTo(zos) }
                        zos.closeEntry()
                        count++
                        if (count % 20 == 0) onProgress("Compressing… $count files")
                    }
                }
                for (source in sources) add(source, source.name, 0)
            }
            null
        } catch (e: Exception) {
            try {
                dest.delete()
            } catch (_: Exception) {
            }
            e.message ?: "Could not create archive"
        }
    }

    fun unzip(zipFile: File, destDir: File, onProgress: (String) -> Unit): String? {
        return try {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath
            var count = 0
            var entries = 0
            var totalBytes = 0L
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entries++
                    if (entries > MAX_ENTRIES) return "Archive has too many entries"
                    val name = entry.name
                    val outFile = File(destDir, name)
                    val canonicalOut = outFile.canonicalPath
                    // ZIP Slip protection: every entry must stay inside destDir.
                    val safe = canonicalOut == canonicalDest || canonicalOut.startsWith(canonicalDest + File.separator)
                    if (!safe) {
                        zis.closeEntry()
                        continue
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = zis.read(buf)
                                if (n <= 0) break
                                totalBytes += n
                                // ZIP Bomb protection: cap the total size that can be written.
                                if (totalBytes > MAX_TOTAL_BYTES) {
                                    output.close()
                                    outFile.delete()
                                    return "Archive is too large to extract safely"
                                }
                                output.write(buf, 0, n)
                            }
                        }
                        count++
                        if (count % 20 == 0) onProgress("Extracting… $count files")
                    }
                    zis.closeEntry()
                }
            }
            null
        } catch (e: Exception) {
            e.message ?: "Could not extract archive"
        }
    }
}
