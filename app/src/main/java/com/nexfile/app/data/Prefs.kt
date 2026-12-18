package com.nexfile.app.data

import android.content.Context

class Prefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("nexfile_prefs", Context.MODE_PRIVATE)

    var sort: SortMode
        get() = try {
            SortMode.valueOf(sp.getString("sort", SortMode.NAME.name) ?: SortMode.NAME.name)
        } catch (_: Exception) {
            SortMode.NAME
        }
        set(value) {
            sp.edit().putString("sort", value.name).apply()
        }

    var ascending: Boolean
        get() = sp.getBoolean("ascending", true)
        set(value) {
            sp.edit().putBoolean("ascending", value).apply()
        }

    var showHidden: Boolean
        get() = sp.getBoolean("show_hidden", false)
        set(value) {
            sp.edit().putBoolean("show_hidden", value).apply()
        }

    var grid: Boolean
        get() = sp.getBoolean("grid", false)
        set(value) {
            sp.edit().putBoolean("grid", value).apply()
        }

    var confirmDelete: Boolean
        get() = sp.getBoolean("confirm_delete", false)
        set(value) {
            sp.edit().putBoolean("confirm_delete", value).apply()
        }

    var compact: Boolean
        get() = sp.getBoolean("compact", false)
        set(value) {
            sp.edit().putBoolean("compact", value).apply()
        }

    var thumbnails: Boolean
        get() = sp.getBoolean("thumbnails", true)
        set(value) {
            sp.edit().putBoolean("thumbnails", value).apply()
        }

    var listThumbnails: Boolean
        get() = sp.getBoolean("list_thumbnails", true)
        set(value) {
            sp.edit().putBoolean("list_thumbnails", value).apply()
        }

    var keepScreenOn: Boolean
        get() = sp.getBoolean("keep_screen_on", true)
        set(value) {
            sp.edit().putBoolean("keep_screen_on", value).apply()
        }

    var autoPlayNext: Boolean
        get() = sp.getBoolean("auto_play_next", true)
        set(value) {
            sp.edit().putBoolean("auto_play_next", value).apply()
        }

    var autoUpdateCheck: Boolean
        get() = sp.getBoolean("auto_update_check", true)
        set(value) {
            sp.edit().putBoolean("auto_update_check", value).apply()
        }

    var notifiedBuild: Int
        get() = sp.getInt("notified_build", 0)
        set(value) {
            sp.edit().putInt("notified_build", value).apply()
        }

    fun reset() {
        sp.edit().clear().apply()
    }
}
