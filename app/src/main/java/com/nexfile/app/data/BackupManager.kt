package com.nexfile.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup and restore of settings, favorites, tags, folder colors and playlists.
 * The file is plain JSON with a SHA-256 checksum so a damaged or edited backup is rejected.
 */
object BackupManager {

    private const val FORMAT = "nexfile-backup"
    private const val VERSION = 1

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun backupDir(): File = File(FileRepository.root, "Download/NexFile_Backup")

    fun backup(context: Context): Pair<File?, String?> {
        return try {
            val prefs = Prefs(context)
            val tools = ToolStore(context)
            val payload = JSONObject()
                .put("prefs", JSONObject(prefs.exportJson()))
                .put("tools", JSONObject(tools.exportJson()))
            val payloadText = payload.toString()
            val envelope = JSONObject()
                .put("format", FORMAT)
                .put("version", VERSION)
                .put("createdAt", System.currentTimeMillis())
                .put("checksum", sha256(payloadText))
                .put("payload", payloadText)
            val dir = backupDir()
            if (!dir.exists() && !dir.mkdirs()) return null to "Could not create the backup folder"
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val file = File(dir, "nexfile-backup-$stamp.json")
            file.writeText(envelope.toString(2))
            tools.addHistory("Backup created", file.name)
            file to null
        } catch (e: Exception) {
            null to (e.message ?: "Could not create the backup")
        }
    }

    fun restore(context: Context, file: File): String? {
        return try {
            if (file.length() > 5L * 1024 * 1024) return "Backup file is too large"
            val envelope = JSONObject(file.readText())
            if (envelope.optString("format") != FORMAT) return "This is not a NexFile backup file"
            if (envelope.optInt("version", 0) != VERSION) return "Unsupported backup version"
            val payloadText = envelope.optString("payload")
            val expected = envelope.optString("checksum")
            if (sha256(payloadText) != expected) return "Backup integrity check failed (file is damaged or edited)"
            val payload = JSONObject(payloadText)
            payload.optJSONObject("prefs")?.let { Prefs(context).importJson(it.toString()) }
            payload.optJSONObject("tools")?.let { ToolStore(context).importJson(it.toString()) }
            null
        } catch (e: Exception) {
            e.message ?: "Could not read the backup file"
        }
    }
}
