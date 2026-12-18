package com.nexfile.app.data

import com.github.junrar.Archive
import net.lingala.zip4j.ZipFile as Zip4jFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale

/**
 * Archive support for ZIP (with AES password), 7Z, TAR, GZIP, BZIP2, XZ and RAR (RAR4).
 * Every extraction goes through path-traversal checks and entry-count / total-size limits
 * to stop ZIP Slip and ZIP Bomb style archives.
 */
object ArchiveTools {

    private const val MAX_ENTRIES = 20_000
    private const val MAX_TOTAL_BYTES = 4L * 1024 * 1024 * 1024
    private const val MAX_RATIO = 2000L

    private val extensions = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "zipx")

    fun isArchive(file: File): Boolean = file.extension.lowercase(Locale.US) in extensions

    fun extension(file: File): String = file.extension.lowercase(Locale.US)

    private fun safeChild(destDir: File, name: String): File? {
        return try {
            val base = destDir.canonicalFile
            val out = File(base, name).canonicalFile
            if (out == base || out.path.startsWith(base.path + File.separator)) out else null
        } catch (_: Exception) {
            null
        }
    }

    private class LimitException(message: String) : Exception(message)

    private fun copyLimited(input: InputStream, output: OutputStream, remaining: Long): Long {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > remaining) throw LimitException("Archive is too large to extract safely")
            output.write(buf, 0, n)
        }
        return total
    }

    /**
     * Extracts an archive into destDir. Returns null on success or a short error message.
     * Password is required for encrypted ZIP and 7Z files.
     */
    fun extract(
        archive: File,
        destDir: File,
        password: String? = null,
        onProgress: (String) -> Unit = {},
        cancelled: () -> Boolean = { false }
    ): String? {
        val ext = extension(archive)
        if (ext !in extensions) return "This file is not a supported archive"
        if (!destDir.exists() && !destDir.mkdirs()) return "Could not create the output folder"
        return try {
            when (ext) {
                "zip", "zipx" -> extractZip(archive, destDir, password, onProgress, cancelled)
                "7z" -> extract7z(archive, destDir, password, onProgress, cancelled)
                "rar" -> extractRar(archive, destDir, onProgress, cancelled)
                "tar" -> FileInputStream(archive).use { fis ->
                    extractTar(BufferedInputStream(fis), destDir, onProgress, cancelled)
                }
                "gz", "tgz" -> extractCompressed(archive, destDir, "gz", onProgress, cancelled)
                "bz2", "tbz2" -> extractCompressed(archive, destDir, "bz2", onProgress, cancelled)
                "xz", "txz" -> extractCompressed(archive, destDir, "xz", onProgress, cancelled)
                else -> "Unsupported archive type"
            }
        } catch (e: LimitException) {
            e.message ?: "Archive is too large to extract safely"
        } catch (e: Exception) {
            e.message ?: "Could not extract this archive"
        }
    }

    private fun extractZip(
        archive: File,
        destDir: File,
        password: String?,
        onProgress: (String) -> Unit,
        cancelled: () -> Boolean
    ): String? {
        val zf = Zip4jFile(archive)
        if (zf.isEncrypted) {
            if (password.isNullOrEmpty()) return "This ZIP is password protected. Enter the password."
            zf.setPassword(password.toCharArray())
        }
        val headers = zf.fileHeaders ?: return "Could not read the ZIP archive"
        if (headers.size > MAX_ENTRIES) return "Archive has too many entries (${headers.size})"
        var total = 0L
        var count = 0
        for (h in headers) {
            if (cancelled()) return "Cancelled"
            val name = h.fileName ?: continue
            val out = safeChild(destDir, name) ?: continue
            if (h.isDirectory) {
                out.mkdirs()
                continue
            }
            if (h.uncompressedSize > MAX_TOTAL_BYTES - total) return "Archive is too large to extract safely"
            if (h.compressedSize > 0 && h.uncompressedSize > 10_000_000L &&
                h.uncompressedSize / h.compressedSize > MAX_RATIO
            ) return "Archive entry has a suspicious compression ratio"
            out.parentFile?.mkdirs()
            zf.getInputStream(h).use { input ->
                FileOutputStream(out).use { output ->
                    total += copyLimited(input, output, MAX_TOTAL_BYTES - total)
                }
            }
            count++
            if (count % 10 == 0) onProgress("Extracting… $count files")
        }
        onProgress("Extracted $count files")
        return null
    }

    private fun extractTar(
        input: InputStream,
        destDir: File,
        onProgress: (String) -> Unit,
        cancelled: () -> Boolean
    ): String? {
        TarArchiveInputStream(input).use { tar ->
            var entries = 0
            var total = 0L
            var count = 0
            while (true) {
                if (cancelled()) return "Cancelled"
                val entry = tar.nextEntry ?: break
                entries++
                if (entries > MAX_ENTRIES) return "Archive has too many entries"
                val out = safeChild(destDir, entry.name) ?: continue
                if (entry.isDirectory) {
                    out.mkdirs()
                    continue
                }
                if (entry.size > MAX_TOTAL_BYTES - total) return "Archive is too large to extract safely"
                out.parentFile?.mkdirs()
                FileOutputStream(out).use { output ->
                    total += copyLimited(tar, output, MAX_TOTAL_BYTES - total)
                }
                count++
                if (count % 10 == 0) onProgress("Extracting… $count files")
            }
            onProgress("Extracted $count files")
        }
        return null
    }

    private fun extractCompressed(
        archive: File,
        destDir: File,
        kind: String,
        onProgress: (String) -> Unit,
        cancelled: () -> Boolean
    ): String? {
        val lower = archive.name.lowercase(Locale.US)
        FileInputStream(archive).use { fis ->
            val buffered = BufferedInputStream(fis)
            val decompressed: InputStream = when (kind) {
                "gz" -> GzipCompressorInputStream(buffered)
                "bz2" -> BZip2CompressorInputStream(buffered, true)
                else -> XZCompressorInputStream(buffered)
            }
            decompressed.use { input ->
                if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ||
                    lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
                    lower.endsWith(".tar.xz") || lower.endsWith(".txz")
                ) {
                    return extractTar(input, destDir, onProgress, cancelled)
                }
                var name = archive.name
                val suffixes = listOf(".gz", ".bz2", ".xz", ".bzip2")
                for (s in suffixes) {
                    if (name.lowercase(Locale.US).endsWith(s)) {
                        name = name.substring(0, name.length - s.length)
                        break
                    }
                }
                if (name.isEmpty()) name = archive.nameWithoutExtension
                val out = safeChild(destDir, name) ?: return "Invalid file name in archive"
                out.parentFile?.mkdirs()
                FileOutputStream(out).use { output ->
                    copyLimited(input, output, MAX_TOTAL_BYTES)
                }
                onProgress("Extracted ${out.name}")
            }
        }
        return null
    }

    private fun extract7z(
        archive: File,
        destDir: File,
        password: String?,
        onProgress: (String) -> Unit,
        cancelled: () -> Boolean
    ): String? {
        val builder = SevenZFile.Builder().setFile(archive)
        if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
        builder.get().use { sz ->
            var entries = 0
            var total = 0L
            var count = 0
            val buf = ByteArray(64 * 1024)
            while (true) {
                if (cancelled()) return "Cancelled"
                val entry = sz.nextEntry ?: break
                entries++
                if (entries > MAX_ENTRIES) return "Archive has too many entries"
                val out = safeChild(destDir, entry.name) ?: continue
                if (entry.isDirectory) {
                    out.mkdirs()
                    continue
                }
                if (entry.size > MAX_TOTAL_BYTES - total) return "Archive is too large to extract safely"
                out.parentFile?.mkdirs()
                FileOutputStream(out).use { output ->
                    while (true) {
                        val n = sz.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_TOTAL_BYTES) return "Archive is too large to extract safely"
                        output.write(buf, 0, n)
                    }
                }
                count++
                if (count % 10 == 0) onProgress("Extracting… $count files")
            }
            onProgress("Extracted $count files")
        }
        return null
    }

    private fun extractRar(
        archive: File,
        destDir: File,
        onProgress: (String) -> Unit,
        cancelled: () -> Boolean
    ): String? {
        try {
            Archive(archive).use { rar ->
                val headers = rar.fileHeaders
                if (headers.size > MAX_ENTRIES) return "Archive has too many entries"
                var total = 0L
                var count = 0
                for (h in headers) {
                    if (cancelled()) return "Cancelled"
                    val out = safeChild(destDir, h.fileName) ?: continue
                    if (h.isDirectory) {
                        out.mkdirs()
                        continue
                    }
                    if (h.fullUnpackSize > MAX_TOTAL_BYTES - total) return "Archive is too large to extract safely"
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { output ->
                        rar.extractFile(h, BoundedOutputStream(output, MAX_TOTAL_BYTES - total))
                    }
                    total += out.length()
                    count++
                    if (count % 10 == 0) onProgress("Extracting… $count files")
                }
                onProgress("Extracted $count files")
            }
        } catch (e: com.github.junrar.exception.UnsupportedRarV5Exception) {
            return "RAR5 archives are not supported by the built-in extractor. Use another app for this file."
        } catch (e: com.github.junrar.exception.UnsupportedRarEncryptedException) {
            return "Encrypted RAR archives are not supported by the built-in extractor."
        } catch (e: Exception) {
            return e.message ?: "Could not extract this RAR archive"
        }
        return null
    }

    private class BoundedOutputStream(private val out: OutputStream, private val limit: Long) : OutputStream() {
        private var written = 0L
        override fun write(b: Int) {
            write(byteArrayOf(b.toByte()), 0, 1)
        }
        override fun write(b: ByteArray, off: Int, len: Int) {
            written += len
            if (written > limit) throw LimitException("Archive is too large to extract safely")
            out.write(b, off, len)
        }
        override fun flush() = out.flush()
        override fun close() {
            // The caller owns the real stream; only flush.
            out.flush()
        }
    }

    /** Creates an archive. With a password, uses AES-256 encrypted ZIP. */
    fun createArchive(
        sources: List<File>,
        dest: File,
        password: String?,
        onProgress: (String) -> Unit = {}
    ): String? {
        if (sources.isEmpty()) return "Nothing selected"
        return if (password.isNullOrEmpty()) {
            ZipManager.zip(sources, dest) { onProgress(it) }
        } else {
            try {
                val zf = Zip4jFile(dest, password.toCharArray())
                for ((i, src) in sources.withIndex()) {
                    onProgress("Encrypting ${src.name}…")
                    val params = ZipParameters().apply {
                        compressionMethod = CompressionMethod.DEFLATE
                        isEncryptFiles = true
                        encryptionMethod = EncryptionMethod.AES
                        aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                        isIncludeRootFolder = false
                    }
                    if (src.isDirectory) zf.addFolder(src, params) else zf.addFile(src, params)
                    if (i % 5 == 0) onProgress("Encrypting… ${i + 1}/${sources.size}")
                }
                if (!dest.exists()) return "Could not create archive"
                null
            } catch (e: Exception) {
                try {
                    dest.delete()
                } catch (_: Exception) {
                }
                e.message ?: "Could not create encrypted ZIP"
            }
        }
    }

    /** Quick info about an archive file (entry count for ZIP). */
    fun describe(archive: File): String {
        val ext = extension(archive)
        return try {
            when (ext) {
                "zip", "zipx" -> {
                    val zf = Zip4jFile(archive)
                    val headers = zf.fileHeaders ?: emptyList()
                    val total = headers.sumOf { it.uncompressedSize }
                    val encrypted = if (zf.isEncrypted) " · password protected" else ""
                    "${FileRepository.formatSize(total)} inside · ${headers.size} entries$encrypted"
                }
                else -> "${FileRepository.formatSize(archive.length())} · ${ext.uppercase(Locale.US)} archive"
            }
        } catch (_: Exception) {
            FileRepository.formatSize(archive.length())
        }
    }
}
