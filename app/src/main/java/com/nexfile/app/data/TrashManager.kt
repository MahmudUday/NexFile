package com.nexfile.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class TrashEntry(
    val id: String,
    val name: String,
    val originalPath: String,
    val isDirectory: Boolean,
    val size: Long,
    val deletedAt: Long
)

class TrashManager(context: Context) {

    private val appContext = context.applicationContext

    private val trashDir: File
        get() {
            val base = appContext.getExternalFilesDir(null) ?: appContext.filesDir
            val dir = File(base, "trash")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

    private val indexFile: File
        get() = File(trashDir, "index.json")

    private fun readIndex(): MutableList<TrashEntry> {
        val list = ArrayList<TrashEntry>()
        try {
            if (indexFile.exists()) {
                val arr = JSONArray(indexFile.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        TrashEntry(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            originalPath = o.getString("originalPath"),
                            isDirectory = o.optBoolean("isDirectory", false),
                            size = o.optLong("size", 0L),
                            deletedAt = o.optLong("deletedAt", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun writeIndex(list: List<TrashEntry>) {
        val arr = JSONArray()
        for (e in list) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("name", e.name)
                    .put("originalPath", e.originalPath)
                    .put("isDirectory", e.isDirectory)
                    .put("size", e.size)
                    .put("deletedAt", e.deletedAt)
            )
        }
        try {
            indexFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun moveToTrash(file: File): String? {
        if (!file.exists()) return "${file.name} no longer exists"
        val dir = trashDir
        val id = UUID.randomUUID().toString()
        val dest = File(dir, id)
        val name = file.name
        val originalPath = file.absolutePath
        val isDir = file.isDirectory
        val size = if (isDir) FileRepository.totalSize(file) else file.length()
        if (!FileRepository.moveRecursive(file, dest)) return "Could not move $name to Trash"
        val list = readIndex()
        list.add(
            TrashEntry(
                id = id,
                name = name,
                originalPath = originalPath,
                isDirectory = isDir,
                size = size,
                deletedAt = System.currentTimeMillis()
            )
        )
        writeIndex(list)
        return null
    }

    @Synchronized
    fun list(): List<TrashEntry> {
        val list = readIndex()
        val valid = list.filter { File(trashDir, it.id).exists() }
        if (valid.size != list.size) writeIndex(valid)
        return valid.sortedByDescending { it.deletedAt }
    }

    @Synchronized
    fun restore(id: String): String? {
        val list = readIndex()
        val entry = list.firstOrNull { it.id == id } ?: return "Item not found in Trash"
        val stored = File(trashDir, id)
        if (!stored.exists()) {
            list.remove(entry)
            writeIndex(list)
            return "Item is no longer in Trash"
        }
        val original = File(entry.originalPath)
        val parent = original.parentFile ?: return "Cannot restore this item"
        if (!parent.exists() && !parent.mkdirs()) return "Original folder no longer exists"
        val dest = if (original.exists()) FileRepository.uniqueFile(parent, original.name) else original
        if (!FileRepository.moveRecursive(stored, dest)) return "Could not restore ${entry.name}"
        list.remove(entry)
        writeIndex(list)
        return null
    }

    @Synchronized
    fun deleteForever(id: String) {
        File(trashDir, id).deleteRecursively()
        val list = readIndex()
        list.removeAll { it.id == id }
        writeIndex(list)
    }

    @Synchronized
    fun empty() {
        val list = readIndex()
        for (entry in list) {
            File(trashDir, entry.id).deleteRecursively()
        }
        writeIndex(emptyList())
        try {
            trashDir.listFiles()?.forEach { if (it.name != "index.json") it.deleteRecursively() }
        } catch (_: Exception) {
        }
    }
}
