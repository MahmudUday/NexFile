package com.nexfile.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VaultEntry(
    val id: String,
    val name: String,
    val size: Long,
    val addedAt: Long
)

/**
 * Private Vault: files are encrypted with AES-256-GCM. The key lives in the
 * Android Keystore and never leaves it. Plain files are removed (moved to trash)
 * after they are safely stored in the vault.
 */
class VaultManager(context: Context) {

    private val appContext = context.applicationContext

    val dir: File
        get() {
            val d = File(appContext.filesDir, "vault")
            if (!d.exists()) d.mkdirs()
            return d
        }

    private val indexFile: File
        get() = File(dir, "index.json")

    companion object {
        private const val ALIAS = "nexfile_vault_aes256"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
    }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)
        val existing = ks.getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun readIndex(): MutableList<VaultEntry> {
        val list = ArrayList<VaultEntry>()
        try {
            if (indexFile.exists()) {
                val arr = JSONArray(indexFile.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.getString("id")
                    if (File(dir, "$id.bin").exists()) {
                        list.add(
                            VaultEntry(
                                id = id,
                                name = o.optString("name"),
                                size = o.optLong("size", 0L),
                                addedAt = o.optLong("addedAt", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun writeIndex(list: List<VaultEntry>) {
        val arr = JSONArray()
        for (e in list) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("name", e.name)
                    .put("size", e.size)
                    .put("addedAt", e.addedAt)
            )
        }
        try {
            indexFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun list(): List<VaultEntry> = readIndex().sortedByDescending { it.addedAt }

    fun totalBytes(): Long = list().sumOf { it.size }

    /**
     * Encrypts the given files into the vault and moves the originals to the Recycle Bin.
     * Returns (count imported, error message or null).
     */
    @Synchronized
    fun importFiles(files: List<File>, trash: TrashManager, onProgress: (String) -> Unit): Pair<Int, String?> {
        var imported = 0
        var failed = 0
        var firstError: String? = null
        val entries = readIndex()
        for (file in files) {
            if (!file.exists() || !file.isFile) continue
            onProgress("Encrypting ${file.name}…")
            val id = UUID.randomUUID().toString()
            val temp = File(dir, "$id.tmp")
            val target = File(dir, "$id.bin")
            try {
                val key = secretKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
                cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
                FileOutputStream(temp).use { fos ->
                    fos.write(iv)
                    CipherOutputStream(fos, cipher).use { cos ->
                        FileInputStream(file).use { input -> input.copyTo(cos, 64 * 1024) }
                    }
                }
                if (!temp.renameTo(target)) throw IllegalStateException("Could not save encrypted file")
                entries.add(VaultEntry(id = id, name = file.name, size = file.length(), addedAt = System.currentTimeMillis()))
                writeIndex(entries)
                // Remove the plain original through the Recycle Bin so it can be recovered if needed.
                val trashError = trash.moveToTrash(file)
                if (trashError != null) {
                    try {
                        file.delete()
                    } catch (_: Exception) {
                    }
                }
                imported++
            } catch (e: Exception) {
                try {
                    temp.delete()
                    target.delete()
                } catch (_: Exception) {
                }
                failed++
                if (firstError == null) firstError = e.message ?: "Could not encrypt ${file.name}"
            }
        }
        if (imported > 0) {
            ToolStore(appContext).addHistory(
                "Moved to Vault",
                "$imported file${if (imported == 1) "" else "s"} encrypted with AES-256"
            )
        }
        return imported to (firstError ?: if (failed > 0) "$failed file${if (failed == 1) "" else "s"} could not be imported" else null)
    }

    /** Decrypts an entry to destDir. Returns the written file or an error message. */
    fun exportEntry(entry: VaultEntry, destDir: File): Pair<File?, String?> {
        val src = File(dir, "${entry.id}.bin")
        if (!src.exists()) return null to "Vault item is missing"
        return try {
            if (!destDir.exists() && !destDir.mkdirs()) return null to "Cannot create the output folder"
            val dest = FileRepository.uniqueFile(destDir, entry.name)
            FileInputStream(src).use { fis ->
                val iv = ByteArray(IV_BYTES)
                var read = 0
                while (read < IV_BYTES) {
                    val n = fis.read(iv, read, IV_BYTES - read)
                    if (n <= 0) return null to "Vault item is corrupted"
                    read += n
                }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
                val temp = File(destDir, ".${entry.id}.part")
                FileOutputStream(temp).use { fos ->
                    CipherOutputStream(fos, cipher).use { cos -> fis.copyTo(cos, 64 * 1024) }
                }
                if (dest.exists()) dest.delete()
                if (!temp.renameTo(dest)) {
                    temp.delete()
                    return null to "Could not write the decrypted file"
                }
            }
            ToolStore(appContext).addHistory("Exported from Vault", entry.name)
            dest to null
        } catch (e: Exception) {
            null to (e.message ?: "Could not decrypt the file")
        }
    }

    @Synchronized
    fun deleteEntry(entry: VaultEntry) {
        File(dir, "${entry.id}.bin").delete()
        val list = readIndex()
        list.removeAll { it.id == entry.id }
        writeIndex(list)
        ToolStore(appContext).addHistory("Deleted from Vault", entry.name)
    }
}
