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

    fun zip(sources: List<File>, dest: File, onProgress: (String) -> Unit): String? {
        return try {
            var count = 0
            ZipOutputStream(BufferedOutputStream(FileOutputStream(dest))).use { zos ->
                fun add(file: File, entryName: String) {
                    if (file.isDirectory) {
                        zos.putNextEntry(ZipEntry("$entryName/"))
                        zos.closeEntry()
                        val children = file.listFiles() ?: return
                        for (child in children) add(child, "$entryName/${child.name}")
                    } else {
                        zos.putNextEntry(ZipEntry(entryName))
                        FileInputStream(file).use { input -> input.copyTo(zos) }
                        zos.closeEntry()
                        count++
                        if (count % 20 == 0) onProgress("Compressing… $count files")
                    }
                }
                for (source in sources) add(source, source.name)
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
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val outFile = File(destDir, entry.name)
                    val canonicalOut = outFile.canonicalPath
                    val safe = canonicalOut == canonicalDest || canonicalOut.startsWith(canonicalDest + File.separator)
                    if (!safe) {
                        zis.closeEntry()
                        continue
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { output -> zis.copyTo(output) }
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
