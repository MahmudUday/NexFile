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
}
