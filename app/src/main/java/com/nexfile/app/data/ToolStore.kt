package com.nexfile.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HistoryEntry(val time: Long, val action: String, val detail: String)

/**
 * Persistent store for the extra tools: favorites, tags, folder tints, operation history,
 * rename undo stack, music playlists and tool preferences. All data stays on this device.
 */
class ToolStore(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("nexfile_tools", Context.MODE_PRIVATE)

    // ---------- Favorites ----------

    val favorites: Set<String>
        get() = try {
            sp.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }

    fun setFavorites(paths: Set<String>) {
        sp.edit().putStringSet("favorites", paths).apply()
    }

    fun toggleFavorite(path: String): Boolean {
        val current = favorites.toMutableSet()
        val added = if (path in current) {
            current.remove(path)
            false
        } else {
            current.add(path)
            true
        }
        setFavorites(current)
        addHistory(if (added) "Favorite added" else "Favorite removed", File(path).name)
        return added
    }

    // ---------- Tags ----------

    fun allTags(): Map<String, List<String>> {
        val result = HashMap<String, List<String>>()
        try {
            val obj = JSONObject(sp.getString("tags", "{}") ?: "{}")
            for (key in obj.keys()) {
                val arr = obj.optJSONArray(key) ?: continue
                val list = ArrayList<String>()
                for (i in 0 until arr.length()) list.add(arr.optString(i))
                if (list.isNotEmpty()) result[key] = list
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun tagsFor(path: String): List<String> = allTags()[path] ?: emptyList()

    fun setTags(path: String, tags: List<String>) {
        val clean = tags.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(8)
        val obj = JSONObject()
        for ((key, value) in allTags()) {
            if (key == path) continue
            val arr = JSONArray()
            value.forEach { arr.put(it) }
            obj.put(key, arr)
        }
        if (clean.isNotEmpty()) {
            val arr = JSONArray()
            clean.forEach { arr.put(it) }
            obj.put(path, arr)
        }
        sp.edit().putString("tags", obj.toString()).apply()
        if (clean.isNotEmpty()) addHistory("Tags updated", "${File(path).name} · ${clean.joinToString(", ")}")
    }

    // ---------- Folder colors ----------

    private fun colorMap(): MutableMap<String, String> {
        val map = HashMap<String, String>()
        try {
            val obj = JSONObject(sp.getString("folder_colors", "{}") ?: "{}")
            for (key in obj.keys()) map[key] = obj.optString(key)
        } catch (_: Exception) {
        }
        return map
    }

    val folderColors: Map<String, String>
        get() = colorMap()

    fun setFolderColor(path: String, color: String?) {
        val map = colorMap()
        if (color.isNullOrEmpty()) map.remove(path) else map[path] = color
        val obj = JSONObject()
        for ((key, value) in map) obj.put(key, value)
        sp.edit().putString("folder_colors", obj.toString()).apply()
    }

    // ---------- History & undo ----------

    fun history(): List<HistoryEntry> {
        val list = ArrayList<HistoryEntry>()
        try {
            val arr = JSONArray(sp.getString("history", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(HistoryEntry(o.optLong("time"), o.optString("action"), o.optString("detail")))
            }
        } catch (_: Exception) {
        }
        return list.sortedByDescending { it.time }
    }

    @Synchronized
    fun addHistory(action: String, detail: String, time: Long = System.currentTimeMillis()) {
        try {
            val old = JSONArray(sp.getString("history", "[]") ?: "[]")
            val arr = JSONArray()
            arr.put(JSONObject().put("time", time).put("action", action).put("detail", detail))
            val max = minOf(old.length(), 199)
            for (i in 0 until max) arr.put(old.get(i))
            sp.edit().putString("history", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun clearHistory() {
        sp.edit().putString("history", "[]").apply()
    }

    /** Pushes a rename pair so it can be undone later. from = old path, to = new path. */
    @Synchronized
    fun pushRenameUndo(from: String, to: String) {
        try {
            val old = JSONArray(sp.getString("rename_undo", "[]") ?: "[]")
            val arr = JSONArray()
            arr.put(JSONObject().put("from", from).put("to", to).put("time", System.currentTimeMillis()))
            val max = minOf(old.length(), 499)
            for (i in 0 until max) arr.put(old.get(i))
            sp.edit().putString("rename_undo", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    val canUndoRename: Boolean
        get() = try {
            JSONArray(sp.getString("rename_undo", "[]") ?: "[]").length() > 0
        } catch (_: Exception) {
            false
        }

    /** Reverts the newest batch of renames that can still be reverted. Returns count reverted. */
    @Synchronized
    fun undoLastRename(): Int {
        val arr = try {
            JSONArray(sp.getString("rename_undo", "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        if (arr.length() == 0) return 0
        val entries = ArrayList<JSONObject>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { entries.add(it) }
        val reverted = ArrayList<JSONObject>()
        // entries are newest-first; undo from the oldest one upward until a failure
        for (entry in entries.asReversed()) {
            val from = File(entry.optString("from"))
            val to = File(entry.optString("to"))
            val ok = when {
                to.exists() && !from.exists() -> to.renameTo(from)
                from.exists() && !to.exists() -> true // already reverted
                else -> false
            }
            if (!ok) break
            reverted.add(entry)
        }
        val undone = reverted.size
        val keep = JSONArray()
        val revertedSet = reverted.toSet()
        for (e in entries) if (e !in revertedSet) keep.put(e)
        sp.edit().putString("rename_undo", keep.toString()).apply()
        if (undone > 0) addHistory("Rename undone", "$undone file${if (undone == 1) "" else "s"} reverted")
        return undone
    }

    // ---------- Playlists ----------

    fun playlists(): Map<String, List<String>> {
        val result = LinkedHashMap<String, List<String>>()
        try {
            val obj = JSONObject(sp.getString("playlists", "{}") ?: "{}")
            for (name in obj.keys()) {
                val arr = obj.optJSONArray(name) ?: continue
                val list = ArrayList<String>()
                for (i in 0 until arr.length()) list.add(arr.optString(i))
                result[name] = list
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun savePlaylists(map: Map<String, List<String>>) {
        val obj = JSONObject()
        for ((name, list) in map) {
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            obj.put(name, arr)
        }
        sp.edit().putString("playlists", obj.toString()).apply()
    }

    fun createPlaylist(name: String): String? {
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return "Playlist name cannot be empty"
        val map = playlists().toMutableMap()
        if (map.containsKey(clean)) return "A playlist with this name already exists"
        map[clean] = emptyList()
        savePlaylists(map)
        return null
    }

    fun deletePlaylist(name: String) {
        val map = playlists().toMutableMap()
        map.remove(name)
        savePlaylists(map)
    }

    fun addToPlaylist(name: String, path: String) {
        val map = playlists().toMutableMap()
        val list = (map[name] ?: emptyList()).toMutableList()
        if (path !in list) list.add(path)
        map[name] = list
        savePlaylists(map)
    }

    // ---------- Preferences ----------

    var scheduledCleanup: Boolean
        get() = sp.getBoolean("scheduled_cleanup", false)
        set(value) {
            sp.edit().putBoolean("scheduled_cleanup", value).apply()
        }

    // ---------- Full data export / import ----------

    fun exportJson(): String {
        val obj = JSONObject()
        obj.put("version", 1)
        obj.put("favorites", JSONArray(favorites.toList()))
        val tags = JSONObject()
        for ((k, v) in allTags()) tags.put(k, JSONArray(v))
        obj.put("tags", tags)
        val colors = JSONObject()
        for ((k, v) in folderColors) colors.put(k, v)
        obj.put("folder_colors", colors)
        val pl = JSONObject()
        for ((k, v) in playlists()) pl.put(k, JSONArray(v))
        obj.put("playlists", pl)
        obj.put("scheduled_cleanup", scheduledCleanup)
        return obj.toString()
    }

    fun importJson(text: String): String? {
        return try {
            val obj = JSONObject(text)
            if (obj.optInt("version", 0) != 1) return "Unsupported backup version"
            val fav = obj.optJSONArray("favorites") ?: JSONArray()
            val favSet = HashSet<String>()
            for (i in 0 until fav.length()) favSet.add(fav.optString(i))
            setFavorites(favSet)
            obj.optJSONObject("tags")?.let { sp.edit().putString("tags", it.toString()).apply() }
            obj.optJSONObject("folder_colors")?.let { sp.edit().putString("folder_colors", it.toString()).apply() }
            obj.optJSONObject("playlists")?.let { obj2 ->
                val map = LinkedHashMap<String, List<String>>()
                for (name in obj2.keys()) {
                    val list = ArrayList<String>()
                    val arr = obj2.optJSONArray(name) ?: JSONArray()
                    for (i in 0 until arr.length()) list.add(arr.optString(i))
                    map[name] = list
                }
                savePlaylists(map)
            }
            if (obj.has("scheduled_cleanup")) scheduledCleanup = obj.optBoolean("scheduled_cleanup")
            addHistory("Backup restored", "Favorites, tags, colors and playlists")
            null
        } catch (e: Exception) {
            e.message ?: "Could not read backup file"
        }
    }
}
